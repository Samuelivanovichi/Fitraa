package com.fitraa.infrastructure.security;

import com.fitraa.application.auth.port.TokenBlacklistPort;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisTokenBlacklistAdapter implements TokenBlacklistPort {

    private static final String ACCESS_BLACKLIST_PREFIX = "fitraa:auth:blacklist:jti:";
    private static final String REFRESH_BLACKLIST_PREFIX = "fitraa:auth:blacklist:rt:";
    private static final String USER_REVOKED_BEFORE_PREFIX = "fitraa:auth:revoked-before:";

    // Cache curto em memória (60s) evita 2 roundtrips ao Upstash Redis em cada requisição HTTP.
    // Qualquer logout / logout-all / alteração de senha invalida imediatamente este cache local.
    private static final long LOCAL_CACHE_TTL_MS = 60_000L;
    private static final int MAX_LOCAL_ENTRIES = 2_000;

    private final StringRedisTemplate redisTemplate;
    private final ConcurrentHashMap<String, CachedBool> jtiBlacklistCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, CachedLong> userRevokedCache = new ConcurrentHashMap<>();

    private record CachedBool(boolean value, long expiresAtMs) {
    }

    private record CachedLong(long revokedBeforeMs, long expiresAtMs) {
    }

    public RedisTokenBlacklistAdapter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void blacklistAccessToken(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null) {
            return;
        }
        jtiBlacklistCache.put(jti, new CachedBool(true, expiresAt.toEpochMilli()));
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
        long now = System.currentTimeMillis();
        CachedBool cached = jtiBlacklistCache.get(jti);
        if (cached != null && now < cached.expiresAtMs()) {
            return cached.value();
        }
        boolean blacklisted = Boolean.TRUE.equals(redisTemplate.hasKey(ACCESS_BLACKLIST_PREFIX + jti));
        if (jtiBlacklistCache.size() >= MAX_LOCAL_ENTRIES) {
            jtiBlacklistCache.clear();
        }
        jtiBlacklistCache.put(jti, new CachedBool(blacklisted, now + LOCAL_CACHE_TTL_MS));
        return blacklisted;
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
        long revokedMs = revokedAt.toEpochMilli();
        userRevokedCache.put(userId, new CachedLong(revokedMs, System.currentTimeMillis() + ttl.toMillis()));
        redisTemplate.opsForValue().set(
                USER_REVOKED_BEFORE_PREFIX + userId,
                String.valueOf(revokedMs),
                ttl
        );
    }

    @Override
    public boolean isIssuedBeforeUserRevocation(UUID userId, Instant tokenIssuedAt) {
        if (userId == null || tokenIssuedAt == null) {
            return true;
        }
        long now = System.currentTimeMillis();
        CachedLong cached = userRevokedCache.get(userId);
        if (cached != null && now < cached.expiresAtMs()) {
            return cached.revokedBeforeMs() > 0 && tokenIssuedAt.toEpochMilli() < cached.revokedBeforeMs();
        }

        String raw = redisTemplate.opsForValue().get(USER_REVOKED_BEFORE_PREFIX + userId);
        long revokedBeforeMs = 0L;
        if (raw != null && !raw.isBlank()) {
            try {
                revokedBeforeMs = Long.parseLong(raw);
            } catch (NumberFormatException ignored) {
                revokedBeforeMs = 0L;
            }
        }
        if (userRevokedCache.size() >= MAX_LOCAL_ENTRIES) {
            userRevokedCache.clear();
        }
        userRevokedCache.put(userId, new CachedLong(revokedBeforeMs, now + LOCAL_CACHE_TTL_MS));
        return revokedBeforeMs > 0 && tokenIssuedAt.toEpochMilli() < revokedBeforeMs;
    }

    public int evictExpiredLocalEntries() {
        long now = System.currentTimeMillis();
        int before = jtiBlacklistCache.size() + userRevokedCache.size();
        jtiBlacklistCache.entrySet().removeIf(e -> now >= e.getValue().expiresAtMs());
        userRevokedCache.entrySet().removeIf(e -> now >= e.getValue().expiresAtMs());
        int after = jtiBlacklistCache.size() + userRevokedCache.size();
        return Math.max(0, before - after);
    }
}
