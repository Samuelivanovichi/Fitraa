package com.fitraa.infrastructure.security;

import com.fitraa.application.auth.port.TokenBlacklistPort;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisTokenBlacklistAdapter implements TokenBlacklistPort {

    private static final String ACCESS_BLACKLIST_PREFIX = "fitraa:auth:blacklist:jti:";
    private static final String REFRESH_BLACKLIST_PREFIX = "fitraa:auth:blacklist:rt:";
    private static final String USER_REVOKED_BEFORE_PREFIX = "fitraa:auth:revoked-before:";

    private final StringRedisTemplate redisTemplate;

    public RedisTokenBlacklistAdapter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void blacklistAccessToken(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null) {
            return;
        }
        Duration ttl = Duration.between(Instant.now(), expiresAt);
        if (!ttl.isNegative() && !ttl.isZero()) {
            redisTemplate.opsForValue().set(ACCESS_BLACKLIST_PREFIX + jti, "1", ttl);
        }
    }

    @Override
    public boolean isAccessTokenBlacklisted(String jti) {
        if (jti == null || jti.isBlank()) {
            return true;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(ACCESS_BLACKLIST_PREFIX + jti));
    }

    @Override
    public void blacklistRefreshTokenHash(String tokenHash, Instant expiresAt) {
        if (tokenHash == null || tokenHash.isBlank() || expiresAt == null) {
            return;
        }
        Duration ttl = Duration.between(Instant.now(), expiresAt);
        if (!ttl.isNegative() && !ttl.isZero()) {
            redisTemplate.opsForValue().set(REFRESH_BLACKLIST_PREFIX + tokenHash, "1", ttl);
        }
    }

    @Override
    public boolean isRefreshTokenBlacklisted(String tokenHash) {
        if (tokenHash == null || tokenHash.isBlank()) {
            return true;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(REFRESH_BLACKLIST_PREFIX + tokenHash));
    }

    @Override
    public void markUserTokensRevokedBefore(UUID userId, Instant revokedAt, Duration ttl) {
        if (userId == null || revokedAt == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
            return;
        }
        redisTemplate.opsForValue().set(
                USER_REVOKED_BEFORE_PREFIX + userId,
                String.valueOf(revokedAt.toEpochMilli()),
                ttl
        );
    }

    @Override
    public boolean isIssuedBeforeUserRevocation(UUID userId, Instant tokenIssuedAt) {
        if (userId == null || tokenIssuedAt == null) {
            return true;
        }
        String raw = redisTemplate.opsForValue().get(USER_REVOKED_BEFORE_PREFIX + userId);
        if (raw == null || raw.isBlank()) {
            return false;
        }
        try {
            long revokedBeforeMs = Long.parseLong(raw);
            return tokenIssuedAt.toEpochMilli() < revokedBeforeMs;
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}
