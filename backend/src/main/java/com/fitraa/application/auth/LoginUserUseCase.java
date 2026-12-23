package com.fitraa.application.auth;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.PasswordHasherPort;
import com.fitraa.application.auth.port.RateLimiterPort;
import com.fitraa.application.auth.port.RefreshTokenGeneratorPort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.security.SecurityAuditService;
import com.fitraa.application.user.UserProfileResult;
import com.fitraa.domain.exception.UnauthorizedException;
import com.fitraa.domain.model.RefreshToken;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoginUserUseCase {

    private static final int ACCOUNT_LOCKOUT_MAX_FAILURES = 10;
    private static final Duration ACCOUNT_LOCKOUT_WINDOW = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordHasherPort passwordHasher;
    private final AccessTokenPort accessTokenPort;
    private final RefreshTokenGeneratorPort refreshTokenGenerator;
    private final MediaStoragePort mediaStoragePort;
    private final RateLimiterPort rateLimiter;
    private final SecurityAuditService securityAuditService;
    private final Duration refreshTokenTtl;
    private final TransactionTemplate writeTransaction;
    private final TransactionTemplate readOnlyTransaction;

    public LoginUserUseCase(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordHasherPort passwordHasher,
            AccessTokenPort accessTokenPort,
            RefreshTokenGeneratorPort refreshTokenGenerator,
            MediaStoragePort mediaStoragePort,
            RateLimiterPort rateLimiter,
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
        this.rateLimiter = rateLimiter;
        this.securityAuditService = securityAuditService;
        this.refreshTokenTtl = Duration.ofDays(securityProperties.jwt().refreshTokenTtlDays());
        this.writeTransaction = transactionTemplate;
        this.readOnlyTransaction = buildReadOnlyTemplate(transactionTemplate);
    }

    public AuthSessionResult execute(LoginCommand command) {
        String normalizedEmail = User.normalizeEmail(command.email());
        String emailHash = SecurityAuditService.sha256Hex(normalizedEmail);
        Optional<User> userOpt = readOnlyTransaction.execute(status -> userRepository.findByEmail(normalizedEmail));

        // Execute Argon2id verification outside any DB transaction to avoid holding HikariCP connections
        if (userOpt == null || userOpt.isEmpty()) {
            passwordHasher.performDummyCheck(command.password());
            recordFailureAndCheckLockout(null, emailHash, command);
            throw new UnauthorizedException("E-mail ou senha inválidos.");
        }

        User user = userOpt.get();
        if (!passwordHasher.matches(command.password(), user.getPasswordHash())) {
            boolean locked = recordFailureAndCheckLockout(user.getId(), emailHash, command);
            if (locked) {
                throw new UnauthorizedException("Muitas tentativas incorretas nesta conta. Aguarde alguns minutos e tente novamente.");
            }
            throw new UnauthorizedException("E-mail ou senha inválidos.");
        }

        Instant now = Instant.now();
        String rawRefreshToken = refreshTokenGenerator.generateOpaqueToken();
        String refreshTokenHash = refreshTokenGenerator.hashToken(rawRefreshToken);

        RefreshToken refreshToken = RefreshToken.issue(
                user.getId(),
                refreshTokenHash,
                UUID.randomUUID(),
                now,
                now.plus(refreshTokenTtl),
                command.userAgent(),
                command.ipAddress()
        );
        writeTransaction.executeWithoutResult(status -> refreshTokenRepository.save(refreshToken));

        AccessTokenPort.IssuedAccessToken accessToken = accessTokenPort.issue(user);
        securityAuditService.record(
                user.getId(),
                user.getId().toString(),
                "LOGIN_SUCCESS",
                "SUCCESS",
                command.ipAddress(),
                command.userAgent(),
                Map.of()
        );

        return new AuthSessionResult(
                accessToken.token(),
                accessToken.expiresInSeconds(),
                rawRefreshToken,
                UserProfileResult.from(user, mediaStoragePort.resolveUrl(user.getAvatarObjectKey()))
        );
    }

    private boolean recordFailureAndCheckLockout(UUID userId, String emailHash, LoginCommand command) {
        boolean locked = false;
        try {
            RateLimiterPort.RateLimitDecision decision = rateLimiter.checkAndConsume(
                    "auth:acct-fail:" + emailHash,
                    ACCOUNT_LOCKOUT_MAX_FAILURES,
                    ACCOUNT_LOCKOUT_WINDOW
            );
            locked = !decision.allowed();
        } catch (DataAccessException ignored) {
            // Do not block auth if Redis lockout counter is transiently unavailable
        }
        securityAuditService.record(
                userId,
                userId != null ? userId.toString() : emailHash,
                locked ? "LOGIN_LOCKED" : "LOGIN_FAILED",
                "FAILURE",
                command.ipAddress(),
                command.userAgent(),
                Map.of("accountLockoutTriggered", locked)
        );
        return locked;
    }

    private static TransactionTemplate buildReadOnlyTemplate(TransactionTemplate base) {
        if (base.getTransactionManager() == null) {
            return base;
        }
        TransactionTemplate readOnly = new TransactionTemplate(base.getTransactionManager());
        readOnly.setReadOnly(true);
        return readOnly;
    }

    public record LoginCommand(
            String email,
            String password,
            String userAgent,
            String ipAddress
    ) {
    }
}
