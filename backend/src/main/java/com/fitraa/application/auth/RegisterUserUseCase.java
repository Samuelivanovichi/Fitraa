package com.fitraa.application.auth;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.application.auth.port.PasswordHasherPort;
import com.fitraa.application.auth.port.RefreshTokenGeneratorPort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.security.SecurityAuditService;
import com.fitraa.application.user.UserProfileResult;
import com.fitraa.domain.exception.BadRequestException;
import com.fitraa.domain.exception.ConflictException;
import com.fitraa.domain.model.RefreshToken;
import com.fitraa.domain.model.User;
import com.fitraa.domain.moderation.ContentModerationEngine;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.security.PasswordPolicyValidator;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class RegisterUserUseCase {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordHasherPort passwordHasher;
    private final AccessTokenPort accessTokenPort;
    private final RefreshTokenGeneratorPort refreshTokenGenerator;
    private final MediaStoragePort mediaStoragePort;
    private final EmailSenderPort emailSender;
    private final SecurityAuditService securityAuditService;
    private final Duration refreshTokenTtl;
    private final TransactionTemplate writeTransaction;
    private final TransactionTemplate readOnlyTransaction;

    public RegisterUserUseCase(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordHasherPort passwordHasher,
            AccessTokenPort accessTokenPort,
            RefreshTokenGeneratorPort refreshTokenGenerator,
            MediaStoragePort mediaStoragePort,
            EmailSenderPort emailSender,
            SecurityAuditService securityAuditService,
            SecurityProperties securityProperties,
            TransactionTemplate transactionTemplate
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordHasher = passwordHasher;
        this.accessTokenPort = accessTokenPort;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.mediaStoragePort = mediaStoragePort;
        this.emailSender = emailSender;
        this.securityAuditService = securityAuditService;
        this.refreshTokenTtl = Duration.ofDays(securityProperties.jwt().refreshTokenTtlDays());
        this.writeTransaction = transactionTemplate;
        this.readOnlyTransaction = buildReadOnlyTemplate(transactionTemplate);
    }

    public AuthSessionResult execute(RegisterCommand command) {
        // LGPD Art. 7º I & Art. 8º: explicit opt-in required (rejects null AND false)
        if (!Boolean.TRUE.equals(command.lgpdConsentAccepted())) {
            throw new BadRequestException(
                    "lgpd-consent-required",
                    "É necessário aceitar expressamente a Política de Privacidade (LGPD) para criar sua conta."
            );
        }
        String normalizedEmail = User.normalizeEmail(command.email());
        PasswordPolicyValidator.validateForAccount(command.password(), normalizedEmail, command.fullName());
        ContentModerationEngine.assertTextAllowed(command.fullName());
        boolean existsBeforeHash = Boolean.TRUE.equals(
                readOnlyTransaction.execute(status -> userRepository.existsByEmail(normalizedEmail))
        );
        if (existsBeforeHash) {
            throw new ConflictException("Já existe uma conta cadastrada com este e-mail.");
        }

        // Execute Argon2id hashing outside any DB transaction to avoid holding HikariCP connections
        String passwordHash = passwordHasher.hash(command.password());
        String rawRefreshToken = refreshTokenGenerator.generateOpaqueToken();
        String refreshTokenHash = refreshTokenGenerator.hashToken(rawRefreshToken);

        User savedUser = writeTransaction.execute(status -> {
            if (userRepository.existsByEmail(normalizedEmail)) {
                throw new ConflictException("Já existe uma conta cadastrada com este e-mail.");
            }
            Instant now = Instant.now();
            User user = User.registerNew(normalizedEmail, passwordHash, command.fullName(), now);
            // LGPD Art. 11º I: sensitive health data consent must be explicit opt-in (never silently assumed true)
            boolean healthConsent = Boolean.TRUE.equals(command.healthDataConsentAccepted());
            user.updatePrivacyConsent(true, healthConsent, SecurityAuditService.CURRENT_LGPD_POLICY_VERSION, now);
            User persistedUser = userRepository.save(user);

            RefreshToken refreshToken = RefreshToken.issue(
                    persistedUser.getId(),
                    refreshTokenHash,
                    UUID.randomUUID(),
                    now,
                    now.plus(refreshTokenTtl),
                    command.userAgent(),
                    command.ipAddress(),
                    command.mobileClient() ? "MOBILE" : "WEB"
            );
            refreshTokenRepository.save(refreshToken);
            return persistedUser;
        });

        AccessTokenPort.IssuedAccessToken accessToken = accessTokenPort.issue(savedUser);
        securityAuditService.record(
                savedUser.getId(),
                savedUser.getId().toString(),
                "REGISTER",
                "SUCCESS",
                command.ipAddress(),
                command.userAgent(),
                Map.of(
                        "lgpdVersion", SecurityAuditService.CURRENT_LGPD_POLICY_VERSION,
                        "healthDataConsentAccepted", Boolean.TRUE.equals(command.healthDataConsentAccepted())
                )
        );
        emailSender.sendWelcomeEmail(savedUser.getEmail(), savedUser.getFullName(), savedUser.getAppLanguage());

        return new AuthSessionResult(
                accessToken.token(),
                accessToken.expiresInSeconds(),
                rawRefreshToken,
                UserProfileResult.from(savedUser, mediaStoragePort.resolveUrl(savedUser.getAvatarObjectKey()))
        );
    }

    private static TransactionTemplate buildReadOnlyTemplate(TransactionTemplate base) {
        if (base.getTransactionManager() == null) {
            return base;
        }
        TransactionTemplate readOnly = new TransactionTemplate(base.getTransactionManager());
        readOnly.setReadOnly(true);
        return readOnly;
    }

    public record RegisterCommand(
            String email,
            String password,
            String fullName,
            String userAgent,
            String ipAddress,
            Boolean lgpdConsentAccepted,
            Boolean healthDataConsentAccepted,
            boolean mobileClient
    ) {
        public RegisterCommand(
                String email,
                String password,
                String fullName,
                String userAgent,
                String ipAddress,
                Boolean lgpdConsentAccepted,
                Boolean healthDataConsentAccepted
        ) {
            this(email, password, fullName, userAgent, ipAddress, lgpdConsentAccepted, healthDataConsentAccepted, false);
        }

        public RegisterCommand(String email, String password, String fullName, String userAgent, String ipAddress) {
            this(email, password, fullName, userAgent, ipAddress, true, true, false);
        }
    }
}
