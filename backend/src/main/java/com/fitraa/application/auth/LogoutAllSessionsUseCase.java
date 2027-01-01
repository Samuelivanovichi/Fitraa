package com.fitraa.application.auth;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.application.security.SecurityAuditService;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LogoutAllSessionsUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final AccessTokenPort accessTokenPort;
    private final TokenBlacklistPort tokenBlacklist;
    private final SecurityAuditService securityAuditService;
    private final Duration accessTokenTtl;

    public LogoutAllSessionsUseCase(
            RefreshTokenRepository refreshTokenRepository,
            AccessTokenPort accessTokenPort,
            TokenBlacklistPort tokenBlacklist,
            SecurityAuditService securityAuditService,
            SecurityProperties securityProperties
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.accessTokenPort = accessTokenPort;
        this.tokenBlacklist = tokenBlacklist;
        this.securityAuditService = securityAuditService;
        this.accessTokenTtl = Duration.ofMinutes(securityProperties.jwt().accessTokenTtlMinutes()).plusMinutes(5);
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
        securityAuditService.record(
                authenticatedUserId, authenticatedUserId.toString(),
                "LOGOUT_ALL", "SUCCESS", null, null, Map.of()
        );
    }
}
