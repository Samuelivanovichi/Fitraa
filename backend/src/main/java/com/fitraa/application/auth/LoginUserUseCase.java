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
    private final java.util.concurrent.ConcurrentHashMap<String, LockoutState> localLockoutMap =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static final class LockoutState {
        final long expiresAtMs;
        final java.util.concurrent.atomic.AtomicInteger failures = new java.util.concurrent.atomic.AtomicInteger(0);

        LockoutState(long expiresAtMs) {
            this.expiresAtMs = expiresAtMs;
        }
    }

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
        String emailHash = securityAuditService.hmacHex(normalizedEmail);

        // 1. Pre-check per-account lockout BEFORE verifying password (blocks brute-force & email enumeration oracle)
        if (isAccountLockedOut(emailHash)) {
            passwordHasher.performDummyCheck(command.password());
            securityAuditService.record(
                    null,
                    emailHash,
                    "LOGIN_LOCKED_BLOCKED",
                    "FAILURE",
                    command.ipAddress(),
                    command.userAgent(),
                    Map.of("reason", "account-lockout-active")
            );
            throw new UnauthorizedException(
                    "Muitas tentativas incorretas nesta conta. Aguarde alguns minutos e tente novamente."
            );
        }

        Optional<User> userOpt = readOnlyTransaction.execute(status -> userRepository.findByEmail(normalizedEmail));

        // Execute Argon2id verification outside any DB transaction to avoid holding HikariCP connections
        if (userOpt == null || userOpt.isEmpty()) {
            passwordHasher.performDummyCheck(command.password());
            boolean locked = recordFailureAndCheckLockout(null, emailHash, command);
            if (locked) {
                throw new UnauthorizedException(
                        "Muitas tentativas incorretas nesta conta. Aguarde alguns minutos e tente novamente."
                );
            }
            throw new UnauthorizedException("E-mail ou senha inválidos.");
        }

        User user = userOpt.get();
        if (!passwordHasher.matches(command.password(), user.getPasswordHash())) {
            boolean locked = recordFailureAndCheckLockout(user.getId(), emailHash, command);
            if (locked) {
                throw new UnauthorizedException(
                        "Muitas tentativas incorretas nesta conta. Aguarde alguns minutos e tente novamente."
                );
            }
            throw new UnauthorizedException("E-mail ou senha inválidos.");
        }

        // Reset local lockout state on verified login
        localLockoutMap.remove(emailHash);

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
                command.ipAddress(),
                command.mobileClient() ? "MOBILE" : "WEB"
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
                Map.of("clientType", command.mobileClient() ? "MOBILE" : "WEB")
        );

        return new AuthSessionResult(
                accessToken.token(),
                accessToken.expiresInSeconds(),
                rawRefreshToken,
                UserProfileResult.from(user, mediaStoragePort.resolveUrl(user.getAvatarObjectKey()))
        );
    }

    private boolean isAccountLockedOut(String emailHash) {
        long nowMs = System.currentTimeMillis();
        LockoutState state = localLockoutMap.get(emailHash);
        if (state != null) {
            if (state.expiresAtMs > nowMs && state.failures.get() >= ACCOUNT_LOCKOUT_MAX_FAILURES) {
                return true;
            }
            if (state.expiresAtMs <= nowMs) {
                localLockoutMap.remove(emailHash, state);
            }
        }
        return false;
    }

    private boolean recordFailureAndCheckLockout(UUID userId, String emailHash, LoginCommand command) {
        long nowMs = System.currentTimeMillis();
        if (localLockoutMap.size() > 4096) {
            localLockoutMap.entrySet().removeIf(e -> e.getValue().expiresAtMs <= nowMs);
        }
        LockoutState state = localLockoutMap.compute(emailHash, (k, existing) -> {
            if (existing == null || existing.expiresAtMs <= nowMs) {
                return new LockoutState(nowMs + ACCOUNT_LOCKOUT_WINDOW.toMillis());
            }
            return existing;
        });
        int localCount = state.failures.incrementAndGet();
        boolean locked = localCount >= ACCOUNT_LOCKOUT_MAX_FAILURES;
        try {
            RateLimiterPort.RateLimitDecision decision = rateLimiter.checkAndConsume(
                    "auth:acct-fail:" + emailHash,
                    ACCOUNT_LOCKOUT_MAX_FAILURES,
                    ACCOUNT_LOCKOUT_WINDOW
            );
            if (!decision.allowed()) {
                locked = true;
                state.failures.set(ACCOUNT_LOCKOUT_MAX_FAILURES);
            }
        } catch (DataAccessException ignored) {
            // Local lockout state continues enforcing account lockout even if Redis is unreachable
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
            String ipAddress,
            boolean mobileClient
    ) {
        public LoginCommand(String email, String password, String userAgent, String ipAddress) {
            this(email, password, userAgent, ipAddress, false);
        }
    }
}
