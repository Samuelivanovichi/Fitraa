package com.fitraa.application.auth;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.RefreshTokenGeneratorPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.user.UserProfileResult;
import com.fitraa.domain.exception.ConflictException;
import com.fitraa.domain.exception.UnauthorizedException;
import com.fitraa.domain.model.RefreshToken;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class RefreshSessionUseCase {

    private static final Logger log = LoggerFactory.getLogger(RefreshSessionUseCase.class);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AccessTokenPort accessTokenPort;
    private final RefreshTokenGeneratorPort refreshTokenGenerator;
    private final TokenBlacklistPort tokenBlacklist;
    private final MediaStoragePort mediaStoragePort;
    private final Duration refreshTokenTtl;
    private final Duration accessTokenTtl;

    public RefreshSessionUseCase(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AccessTokenPort accessTokenPort,
            RefreshTokenGeneratorPort refreshTokenGenerator,
            TokenBlacklistPort tokenBlacklist,
            MediaStoragePort mediaStoragePort,
            SecurityProperties securityProperties
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.accessTokenPort = accessTokenPort;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.tokenBlacklist = tokenBlacklist;
        this.mediaStoragePort = mediaStoragePort;
        this.refreshTokenTtl = Duration.ofDays(securityProperties.jwt().refreshTokenTtlDays());
        this.accessTokenTtl = Duration.ofMinutes(securityProperties.jwt().accessTokenTtlMinutes());
    }

    @Transactional(noRollbackFor = {UnauthorizedException.class, ConflictException.class})
    public AuthSessionResult execute(RefreshCommand command) {
        if (command.rawRefreshToken() == null || command.rawRefreshToken().isBlank()) {
            throw new UnauthorizedException("Token de atualização ausente.");
        }

        Instant now = Instant.now();
        String presentedHash = refreshTokenGenerator.hashToken(command.rawRefreshToken());

        RefreshToken existing = refreshTokenRepository.findByTokenHashForUpdate(presentedHash)
                .orElseThrow(() -> new UnauthorizedException("Sessão inválida. Faça login novamente."));

        if (existing.isRevoked() || existing.isReplaced() || tokenBlacklist.isRefreshTokenBlacklisted(presentedHash)) {
            // Allow a brief 25-second grace window ONLY for native MOBILE tokens during flaky 4G retry races
            // without triggering family-wide revocation; any replay beyond 25s or any WEB token replay revokes family.
            boolean withinMobileRetryGrace = existing.isMobileClient()
                    && command.mobilePersistent()
                    && existing.isReplaced()
                    && existing.getRevokedAt() != null
                    && Duration.between(existing.getRevokedAt(), now).getSeconds() <= 25;
            if (withinMobileRetryGrace) {
                throw new ConflictException("Sessão sincronizada recentemente. Tente novamente.");
            }
            int revokedCount = refreshTokenRepository.revokeAllActiveByFamilyId(existing.getTokenFamilyId(), now);
            if (existing.isReplaced() || revokedCount > 0) {
                tokenBlacklist.markUserTokensRevokedBefore(existing.getUserId(), now, accessTokenTtl);
                log.warn(
                        "Refresh token reuse attack detected for userId={} familyId={}; revoked {} active token(s) in family.",
                        existing.getUserId(),
                        existing.getTokenFamilyId(),
                        revokedCount
                );
            }
            throw new UnauthorizedException("Sessão revogada por segurança. Faça login novamente.");
        }

        if (existing.isExpired(now)) {
            existing.revoke(now);
            refreshTokenRepository.save(existing);
            throw new UnauthorizedException("Sessão expirada. Faça login novamente.");
        }

        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> {
                    refreshTokenRepository.revokeAllActiveByFamilyId(existing.getTokenFamilyId(), now);
                    return new UnauthorizedException("Usuário não encontrado para esta sessão.");
                });

        // Always enforce refresh token rotation for BOTH WEB and MOBILE sessions!
        // Bind replacement clientType strictly to existing token's clientType (prevents X-Fitraa-Client header spoofing).
        String nextRawRefreshToken = refreshTokenGenerator.generateOpaqueToken();
        String nextRefreshHash = refreshTokenGenerator.hashToken(nextRawRefreshToken);

        RefreshToken replacement = RefreshToken.issue(
                user.getId(),
                nextRefreshHash,
                existing.getTokenFamilyId(),
                now,
                now.plus(refreshTokenTtl),
                command.userAgent(),
                command.ipAddress(),
                existing.getClientType()
        );
        // Persist replacement first to satisfy self-referencing FK replaced_by_token_id
        refreshTokenRepository.save(replacement);

        existing.markRotated(replacement.getId(), now);
        refreshTokenRepository.save(existing);
        Instant previousExpiresAt = existing.getExpiresAt();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        tokenBlacklist.blacklistRefreshTokenHash(presentedHash, previousExpiresAt);
                    } catch (Exception ex) {
                        log.warn("Failed to blacklist rotated refresh token hash in Redis after commit: {}", ex.getMessage());
                    }
                }
            });
        } else {
            tokenBlacklist.blacklistRefreshTokenHash(presentedHash, previousExpiresAt);
        }

        AccessTokenPort.IssuedAccessToken accessToken = accessTokenPort.issue(user);

        return new AuthSessionResult(
                accessToken.token(),
                accessToken.expiresInSeconds(),
                nextRawRefreshToken,
                UserProfileResult.from(user, mediaStoragePort.resolveUrl(user.getAvatarObjectKey()))
        );
    }

    public record RefreshCommand(
            String rawRefreshToken,
            String userAgent,
            String ipAddress,
            boolean mobilePersistent
    ) {
        public RefreshCommand(String rawRefreshToken, String userAgent, String ipAddress) {
            this(rawRefreshToken, userAgent, ipAddress, false);
        }
    }
}
