package com.fitraa.application.auth;

import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.application.auth.port.RefreshTokenGeneratorPort;
import com.fitraa.domain.model.PasswordResetToken;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.PasswordResetTokenRepository;
import com.fitraa.domain.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ForgotPasswordUseCase {

    public static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(30);

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenGeneratorPort tokenGenerator;
    private final EmailSenderPort emailSender;
    private final TransactionTemplate writeTransaction;

    public ForgotPasswordUseCase(
            UserRepository userRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            RefreshTokenGeneratorPort tokenGenerator,
            EmailSenderPort emailSender,
            TransactionTemplate transactionTemplate
    ) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.tokenGenerator = tokenGenerator;
        this.emailSender = emailSender;
        this.writeTransaction = transactionTemplate;
    }

    public void execute(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            return;
        }
        String normalizedEmail = User.normalizeEmail(rawEmail);

        DispatchPayload payload = writeTransaction.execute(status -> {
            Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
            if (userOpt.isEmpty()) {
                return null;
            }
            User user = userOpt.get();
            Instant now = Instant.now();

            // Invalidate any prior unused reset tokens for this user
            passwordResetTokenRepository.invalidateActiveByUserId(user.getId(), now);

            String rawToken = tokenGenerator.generateOpaqueToken();
            String tokenHash = tokenGenerator.hashToken(rawToken);
            PasswordResetToken resetToken = PasswordResetToken.issue(
                    user.getId(),
                    tokenHash,
                    now,
                    now.plus(RESET_TOKEN_TTL)
            );
            passwordResetTokenRepository.save(resetToken);

            return new DispatchPayload(user.getEmail(), user.getFullName(), rawToken, user.getAppLanguage());
        });

        // Dispatch email outside DB transaction to avoid holding HikariCP connections during SMTP I/O
        if (payload != null) {
            emailSender.sendPasswordResetEmail(
                    payload.email(),
                    payload.fullName(),
                    payload.rawToken(),
                    payload.language()
            );
        }
    }

    private record DispatchPayload(
            String email,
            String fullName,
            String rawToken,
            com.fitraa.domain.model.AppLanguage language
    ) {
    }
}
