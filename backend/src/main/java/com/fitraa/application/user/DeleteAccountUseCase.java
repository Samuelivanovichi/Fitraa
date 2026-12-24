package com.fitraa.application.user;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.PasswordHasherPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.security.SecurityAuditService;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.exception.UnauthorizedException;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.security.OwnershipGuard;
import com.fitraa.infrastructure.persistence.entity.WorkoutPostJpaEntity;
import com.fitraa.infrastructure.persistence.repository.WorkoutPostJpaRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * LGPD Art. 18, VI — Right to Erasure ("Eliminação dos dados pessoais").
 *
 * <p>Permanently deletes the authenticated user's account and all associated personal,
 * biometric, health, routine, workout, and media records after verifying their current password.
 * Revokes all active JWT and refresh sessions immediately and logs an anonymized audit record.
 */
@Service
public class DeleteAccountUseCase {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordHasherPort passwordHasher;
    private final AccessTokenPort accessTokenPort;
    private final TokenBlacklistPort tokenBlacklistPort;
    private final MediaStoragePort mediaStoragePort;
    private final SecurityAuditService securityAuditService;
    private final WorkoutPostJpaRepository workoutPostJpaRepository;

    public DeleteAccountUseCase(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordHasherPort passwordHasher,
            AccessTokenPort accessTokenPort,
            TokenBlacklistPort tokenBlacklistPort,
            MediaStoragePort mediaStoragePort,
            SecurityAuditService securityAuditService,
            WorkoutPostJpaRepository workoutPostJpaRepository
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordHasher = passwordHasher;
        this.accessTokenPort = accessTokenPort;
        this.tokenBlacklistPort = tokenBlacklistPort;
        this.mediaStoragePort = mediaStoragePort;
        this.securityAuditService = securityAuditService;
        this.workoutPostJpaRepository = workoutPostJpaRepository;
    }

    @Transactional
    public void execute(
            UUID authenticatedUserId,
            String currentPassword,
            String rawAccessToken,
            String clientIp,
            String userAgent
    ) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        OwnershipGuard.assertOwnedBy(user.getId(), authenticatedUserId);

        if (currentPassword == null || !passwordHasher.matches(currentPassword, user.getPasswordHash())) {
            securityAuditService.record(
                    user.getId(),
                    user.getId().toString(),
                    "ACCOUNT_DELETION_DENIED",
                    "FAILURE",
                    clientIp,
                    userAgent,
                    Map.of("reason", "invalid-password")
            );
            throw new UnauthorizedException("Senha atual incorreta. Exclusão não autorizada.");
        }

        Instant now = Instant.now();
        String avatarKey = user.getAvatarObjectKey();
        UUID deletedUserId = user.getId();
        List<String> socialMediaKeys = workoutPostJpaRepository.findByUserId(deletedUserId).stream()
                .map(WorkoutPostJpaEntity::getMediaObjectKey)
                .filter(k -> k != null && !k.isBlank())
                .toList();

        // 1. Revoke all refresh tokens and invalidate active JWTs immediately
        refreshTokenRepository.revokeAllActiveByUserId(deletedUserId, now);
        tokenBlacklistPort.markUserTokensRevokedBefore(deletedUserId, now, Duration.ofHours(2));
        if (rawAccessToken != null && !rawAccessToken.isBlank()) {
            accessTokenPort.parseAndVerify(rawAccessToken).ifPresent(verified ->
                    tokenBlacklistPort.blacklistAccessToken(verified.jti(), verified.expiresAt())
            );
        }

        // 2. Delete user (DB ON DELETE CASCADE removes splits, days, items, logs, sets, tokens, shares, social)
        userRepository.deleteById(deletedUserId);

        // 3. Remove avatar and social post binaries from S3/MinIO storage
        if (avatarKey != null && !avatarKey.isBlank()) {
            mediaStoragePort.delete(avatarKey);
        }
        for (String key : socialMediaKeys) {
            mediaStoragePort.delete(key);
        }

        // 4. Record anonymized audit event (user_id = null, SHA-256 subject hash only — zero PII retained)
        securityAuditService.record(
                null,
                deletedUserId.toString(),
                "ACCOUNT_DELETED",
                "SUCCESS",
                clientIp,
                userAgent,
                Map.of("basis", "LGPD_ART_18_VI")
        );
    }
}
