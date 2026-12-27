package com.fitraa.application.auth.port;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public interface TokenBlacklistPort {

    void blacklistAccessToken(String jti, Instant expiresAt);

    boolean isAccessTokenBlacklisted(String jti);

    void blacklistRefreshTokenHash(String tokenHash, Instant expiresAt);

    boolean isRefreshTokenBlacklisted(String tokenHash);

    void markUserTokensRevokedBefore(UUID userId, Instant revokedAt, Duration ttl);

    boolean isIssuedBeforeUserRevocation(UUID userId, Instant tokenIssuedAt);

    default boolean isAccessTokenRevoked(String jti, UUID userId, Instant tokenIssuedAt) {
        return isAccessTokenBlacklisted(jti) || isIssuedBeforeUserRevocation(userId, tokenIssuedAt);
    }
}
