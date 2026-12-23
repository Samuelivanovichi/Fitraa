package com.fitraa.application.auth;

import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.application.auth.port.PasswordHasherPort;
import com.fitraa.application.auth.port.RefreshTokenGeneratorPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.domain.exception.BadRequestException;
import com.fitraa.domain.model.PasswordResetToken;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.PasswordResetTokenRepository;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ResetPasswordUseCase {

    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordHasherPort passwordHasher;
    private final RefreshTokenGeneratorPort tokenGenerator;
    private final TokenBlacklistPort tokenBlacklist;
    private final EmailSenderPort emailSender;
    private final Duration accessTokenTtl;
    private final TransactionTemplate writeTransaction;

    public ResetPasswordUseCase(
            PasswordResetTokenRepository passwordResetTokenRepository,
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordHasherPort passwordHasher,
            RefreshTokenGeneratorPort tokenGenerator,
            TokenBlacklistPort tokenBlacklist,
            EmailSenderPort emailSender,
            SecurityProperties securityProperties,
            TransactionTemplate transactionTemplate
    ) {
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordHasher = passwordHasher;
        this.tokenGenerator = tokenGenerator;
        this.tokenBlacklist = tokenBlacklist;
        this.emailSender = emailSender;
        this.accessTokenTtl = Duration.ofMinutes(securityProperties.jwt().accessTokenTtlMinutes());
        this.writeTransaction = transactionTemplate;
    }

    public void execute(String rawToken, String newPassword) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BadRequestException("invalid-reset-token", "Token de redefinição inválido ou expirado.");
        }
        if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 128) {
            throw new BadRequestException("invalid-password", "A nova senha deve ter entre 8 e 128 caracteres.");
        }

        // Hash Argon2id outside DB transaction to avoid holding connections
        String tokenHash = tokenGenerator.hashToken(rawToken.trim());
        String newPasswordHash = passwordHasher.hash(newPassword);

        Instant now = Instant.now();
        User updatedUser = writeTransaction.execute(status -> {
            PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHashForUpdate(tokenHash)
                    .orElseThrow(() -> new BadRequestException(
                            "invalid-reset-token",
                            "Token de redefinição inválido ou expirado."
                    ));

            if (resetToken.isUsed() || resetToken.isExpired(now)) {
                throw new BadRequestException(
                        "invalid-reset-token",
                        "Token de redefinição inválido ou expirado."
                );
            }

            User user = userRepository.findById(resetToken.getUserId())
                    .orElseThrow(() -> new BadRequestException(
                            "invalid-reset-token",
                            "Token de redefinição inválido ou expirado."
                    ));

            user.changePasswordHash(newPasswordHash, now);
            userRepository.save(user);

            resetToken.markUsed(now);
            passwordResetTokenRepository.save(resetToken);

            // Revoke ALL active sessions for security
            refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
            return user;
        });

        if (updatedUser != null) {
            tokenBlacklist.markUserTokensRevokedBefore(updatedUser.getId(), now, accessTokenTtl);
            emailSender.sendPasswordChangedEmail(
                    updatedUser.getEmail(),
                    updatedUser.getFullName(),
                    updatedUser.getAppLanguage()
            );
        }
    }
}
