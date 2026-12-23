package com.fitraa.application.auth;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LogoutAllSessionsUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final AccessTokenPort accessTokenPort;
    private final TokenBlacklistPort tokenBlacklist;
    private final Duration accessTokenTtl;

    public LogoutAllSessionsUseCase(
            RefreshTokenRepository refreshTokenRepository,
            AccessTokenPort accessTokenPort,
            TokenBlacklistPort tokenBlacklist,
            SecurityProperties securityProperties
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.accessTokenPort = accessTokenPort;
        this.tokenBlacklist = tokenBlacklist;
        this.accessTokenTtl = Duration.ofMinutes(securityProperties.jwt().accessTokenTtlMinutes());
    }

    @Transactional
    public void execute(UUID authenticatedUserId, String rawAccessToken) {
        Instant now = Instant.now();
        refreshTokenRepository.revokeAllActiveByUserId(authenticatedUserId, now);

        if (rawAccessToken != null && !rawAccessToken.isBlank()) {
            accessTokenPort.parseAndVerify(rawAccessToken)
                    .ifPresent(verified -> tokenBlacklist.blacklistAccessToken(verified.jti(), verified.expiresAt()));
        }
        tokenBlacklist.markUserTokensRevokedBefore(authenticatedUserId, now, accessTokenTtl);
    }
}
