package com.fitraa.application.auth;

import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.application.auth.port.PasswordHasherPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.domain.exception.BadRequestException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.exception.UnauthorizedException;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.security.OwnershipGuard;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ChangePasswordUseCase {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordHasherPort passwordHasher;
    private final TokenBlacklistPort tokenBlacklist;
    private final EmailSenderPort emailSender;
    private final Duration accessTokenTtl;
    private final TransactionTemplate writeTransaction;
    private final TransactionTemplate readOnlyTransaction;

    public ChangePasswordUseCase(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordHasherPort passwordHasher,
            TokenBlacklistPort tokenBlacklist,
            EmailSenderPort emailSender,
            SecurityProperties securityProperties,
            TransactionTemplate transactionTemplate
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordHasher = passwordHasher;
        this.tokenBlacklist = tokenBlacklist;
        this.emailSender = emailSender;
        this.accessTokenTtl = Duration.ofMinutes(securityProperties.jwt().accessTokenTtlMinutes());
        this.writeTransaction = transactionTemplate;
        this.readOnlyTransaction = buildReadOnlyTemplate(transactionTemplate);
    }

    public void execute(UUID authenticatedUserId, String currentPassword, String newPassword) {
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new BadRequestException("invalid-password", "Senha atual é obrigatória.");
        }
        if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 128) {
            throw new BadRequestException("invalid-password", "A nova senha deve ter entre 8 e 128 caracteres.");
        }

        User snapshot = readOnlyTransaction.execute(status -> userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado.")));
        OwnershipGuard.assertOwnedBy(snapshot.getId(), authenticatedUserId);

        // Verify current password and hash new password via Argon2id outside DB transaction
        if (!passwordHasher.matches(currentPassword, snapshot.getPasswordHash())) {
            throw new UnauthorizedException("Senha atual incorreta.");
        }

        String newHash = passwordHasher.hash(newPassword);
        Instant now = Instant.now();

        writeTransaction.executeWithoutResult(status -> {
            User user = userRepository.findById(authenticatedUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
            OwnershipGuard.assertOwnedBy(user.getId(), authenticatedUserId);
            user.changePasswordHash(newHash, now);
            userRepository.save(user);
            refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
        });

        tokenBlacklist.markUserTokensRevokedBefore(authenticatedUserId, now, accessTokenTtl);
        emailSender.sendPasswordChangedEmail(snapshot.getEmail(), snapshot.getFullName(), snapshot.getAppLanguage());
    }

    private static TransactionTemplate buildReadOnlyTemplate(TransactionTemplate base) {
        if (base.getTransactionManager() == null) {
            return base;
        }
        TransactionTemplate readOnly = new TransactionTemplate(base.getTransactionManager());
        readOnly.setReadOnly(true);
        return readOnly;
    }
}
