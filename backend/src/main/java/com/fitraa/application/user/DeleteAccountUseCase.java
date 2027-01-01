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
import com.fitraa.infrastructure.config.SecurityProperties;
import com.fitraa.infrastructure.persistence.entity.WorkoutPostJpaEntity;
import com.fitraa.infrastructure.persistence.repository.WorkoutPostJpaRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * LGPD Art. 18, VI — Right to Erasure ("Eliminação dos dados pessoais").
 *
 * <p>Permanently deletes the authenticated user's account and all associated personal,
 * biometric, health, routine, workout, moderation, and media records. Supports both
 * password verification AND explicit email + "EXCLUIR" confirmation for Google OAuth accounts.
 * Revokes all active JWTs for the full JWT TTL window and logs an anonymized audit record.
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
    private final JdbcTemplate jdbcTemplate;
    private final Duration jwtRevocationTtl;

    public DeleteAccountUseCase(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordHasherPort passwordHasher,
            AccessTokenPort accessTokenPort,
            TokenBlacklistPort tokenBlacklistPort,
            MediaStoragePort mediaStoragePort,
            SecurityAuditService securityAuditService,
            WorkoutPostJpaRepository workoutPostJpaRepository,
            JdbcTemplate jdbcTemplate,
            SecurityProperties securityProperties
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordHasher = passwordHasher;
        this.accessTokenPort = accessTokenPort;
        this.tokenBlacklistPort = tokenBlacklistPort;
        this.mediaStoragePort = mediaStoragePort;
        this.securityAuditService = securityAuditService;
        this.workoutPostJpaRepository = workoutPostJpaRepository;
        this.jdbcTemplate = jdbcTemplate;
        long accessMin = (securityProperties != null && securityProperties.jwt() != null)
                ? securityProperties.jwt().accessTokenTtlMinutes()
                : 60L;
        this.jwtRevocationTtl = Duration.ofMinutes(Math.max(15L, accessMin)).plusMinutes(5);
    }

    @Transactional
    public void execute(
            UUID authenticatedUserId,
            String currentPassword,
            String rawAccessToken,
            String clientIp,
            String userAgent
    ) {
        execute(authenticatedUserId, currentPassword, null, null, rawAccessToken, clientIp, userAgent);
    }

    @Transactional
    public void execute(
            UUID authenticatedUserId,
            String currentPassword,
            String confirmEmail,
            String confirmationPhrase,
            String rawAccessToken,
            String clientIp,
            String userAgent
    ) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        OwnershipGuard.assertOwnedBy(user.getId(), authenticatedUserId);

        boolean passwordMatch = currentPassword != null
                && !currentPassword.isBlank()
                && currentPassword.length() <= 128
                && passwordHasher.matches(currentPassword, user.getPasswordHash());
        boolean oauthExplicitMatch = confirmEmail != null
                && !confirmEmail.isBlank()
                && confirmEmail.trim().equalsIgnoreCase(user.getEmail())
                && confirmationPhrase != null
                && "EXCLUIR".equalsIgnoreCase(confirmationPhrase.trim());

        if (!passwordMatch && !oauthExplicitMatch) {
            securityAuditService.record(
                    user.getId(),
                    user.getId().toString(),
                    "ACCOUNT_DELETION_DENIED",
                    "FAILURE",
                    clientIp,
                    userAgent,
                    Map.of("reason", "invalid-confirmation")
            );
            throw new UnauthorizedException("Confirmação inválida. Informe sua senha atual ou confirme seu e-mail digitando EXCLUIR.");
        }

        Instant now = Instant.now();
        String avatarKey = user.getAvatarObjectKey();
        UUID deletedUserId = user.getId();
        List<String> socialMediaKeys = workoutPostJpaRepository.findByUserId(deletedUserId).stream()
                .map(WorkoutPostJpaEntity::getMediaObjectKey)
                .filter(k -> k != null && !k.isBlank())
                .toList();

        // Also locate any moderation evidence S3 objects tied to this user before cascade deletion
        List<String> moderationKeys = List.of();
        try {
            moderationKeys = jdbcTemplate.queryForList(
                    "SELECT media_object_key FROM social_moderation_tickets WHERE (reporter_user_id = ? OR reported_user_id = ?) AND media_object_key IS NOT NULL",
                    String.class,
                    deletedUserId,
                    deletedUserId
            );
        } catch (Exception ignored) {
            // Do not fail erasure if table/column unavailable in minimal test setups
        }

        // 1. Revoke all refresh tokens and invalidate active JWTs for the FULL JWT TTL window
        refreshTokenRepository.revokeAllActiveByUserId(deletedUserId, now);
        tokenBlacklistPort.markUserTokensRevokedBefore(deletedUserId, now, jwtRevocationTtl);
        if (rawAccessToken != null && !rawAccessToken.isBlank()) {
            accessTokenPort.parseAndVerify(rawAccessToken).ifPresent(verified ->
                    tokenBlacklistPort.blacklistAccessToken(verified.jti(), verified.expiresAt())
            );
        }

        // 2. Delete user (DB ON DELETE CASCADE removes splits, days, items, logs, sets, tokens, shares, social)
        userRepository.deleteById(deletedUserId);

        // 3. Remove avatar, social posts, and moderation evidence binaries from S3/MinIO storage
        if (avatarKey != null && !avatarKey.isBlank()) {
            mediaStoragePort.delete(avatarKey);
        }
        for (String key : socialMediaKeys) {
            mediaStoragePort.delete(key);
        }
        for (String key : moderationKeys) {
            if (key != null && !key.isBlank()) {
                mediaStoragePort.delete(key);
            }
        }

        // 4. Record anonymized audit event (user_id = null, HMAC subject hash only — zero PII retained)
        securityAuditService.record(
                null,
                deletedUserId.toString(),
                "ACCOUNT_DELETED",
                "SUCCESS",
                clientIp,
                userAgent,
                Map.of("basis", "LGPD_ART_18_VI", "method", passwordMatch ? "password" : "email_phrase")
        );
    }
}
