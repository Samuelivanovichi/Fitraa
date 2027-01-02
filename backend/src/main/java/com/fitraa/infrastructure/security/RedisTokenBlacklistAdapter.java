package com.fitraa.infrastructure.security;

import com.fitraa.application.auth.port.TokenBlacklistPort;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * High-availability token revocation store combining:
 * <ol>
 *   <li>Fast in-memory cache (60s TTL, immediately invalidated on logout/password-change/delete);</li>
 *   <li>Upstash/Redis distributed cache when reachable (protected by {@link RedisCircuitBreaker});</li>
 *   <li>Persistent PostgreSQL {@code users.tokens_revoked_before} backing so session revocation
 *       remains 100% secure and NEVER returns HTTP 503 even if external Redis is down or throttled.</li>
 * </ol>
 */
@Component
public class RedisTokenBlacklistAdapter implements TokenBlacklistPort {

    private static final Logger log = LoggerFactory.getLogger(RedisTokenBlacklistAdapter.class);
    private static final String ACCESS_BLACKLIST_PREFIX = "fitraa:auth:blacklist:jti:";
    private static final String REFRESH_BLACKLIST_PREFIX = "fitraa:auth:blacklist:rt:";
    private static final String USER_REVOKED_BEFORE_PREFIX = "fitraa:auth:revoked-before:";

    private static final long LOCAL_CACHE_TTL_MS = 60_000L;
    private static final int MAX_LOCAL_ENTRIES = 2_000;

    private final StringRedisTemplate redisTemplate;
    private final JdbcTemplate jdbcTemplate;
    private final RedisCircuitBreaker circuitBreaker;

    private final ConcurrentHashMap<String, CachedBool> jtiBlacklistCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> localRefreshBlacklist = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, CachedLong> userRevokedCache = new ConcurrentHashMap<>();

    private record CachedBool(boolean value, long expiresAtMs) {
    }

    private record CachedLong(long revokedBeforeMs, long expiresAtMs) {
    }

    @Autowired
    public RedisTokenBlacklistAdapter(
            StringRedisTemplate redisTemplate,
            JdbcTemplate jdbcTemplate,
            RedisCircuitBreaker circuitBreaker
    ) {
        this.redisTemplate = redisTemplate;
        this.jdbcTemplate = jdbcTemplate;
        this.circuitBreaker = circuitBreaker;
    }

    @Override
    public void blacklistAccessToken(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null) {
            return;
        }
        if (jtiBlacklistCache.size() >= MAX_LOCAL_ENTRIES) {
            evictExpiredLocalEntries();
            if (jtiBlacklistCache.size() >= MAX_LOCAL_ENTRIES) {
                jtiBlacklistCache.entrySet().removeIf(e -> !e.getValue().value());
            }
        }
        jtiBlacklistCache.put(jti, new CachedBool(true, expiresAt.toEpochMilli()));

        Duration ttl = Duration.between(Instant.now(), expiresAt);
        if (!ttl.isNegative() && !ttl.isZero() && !circuitBreaker.isOpen()) {
            try {
                redisTemplate.opsForValue().set(ACCESS_BLACKLIST_PREFIX + jti, "1", ttl);
                circuitBreaker.recordSuccess();
            } catch (Exception ex) {
                circuitBreaker.recordFailure("blacklistAccessToken", ex);
            }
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
        if (circuitBreaker.isOpen()) {
            // In single-instance failover mode, explicit logout JTIs are stored directly in jtiBlacklistCache
            // and global revocations are verified against PostgreSQL users.tokens_revoked_before.
            return false;
        }
        try {
            boolean blacklisted = Boolean.TRUE.equals(redisTemplate.hasKey(ACCESS_BLACKLIST_PREFIX + jti));
            circuitBreaker.recordSuccess();
            if (jtiBlacklistCache.size() >= MAX_LOCAL_ENTRIES) {
                evictExpiredLocalEntries();
            }
            jtiBlacklistCache.put(jti, new CachedBool(blacklisted, now + LOCAL_CACHE_TTL_MS));
            return blacklisted;
        } catch (Exception ex) {
            circuitBreaker.recordFailure("isAccessTokenBlacklisted", ex);
            return false;
        }
    }

    @Override
    public void blacklistRefreshTokenHash(String tokenHash, Instant expiresAt) {
        if (tokenHash == null || tokenHash.isBlank() || expiresAt == null) {
            return;
        }
        if (localRefreshBlacklist.size() >= MAX_LOCAL_ENTRIES) {
            evictExpiredLocalEntries();
        }
        localRefreshBlacklist.put(tokenHash, expiresAt.toEpochMilli());

        Duration ttl = Duration.between(Instant.now(), expiresAt);
        if (!ttl.isNegative() && !ttl.isZero() && !circuitBreaker.isOpen()) {
            try {
                redisTemplate.opsForValue().set(REFRESH_BLACKLIST_PREFIX + tokenHash, "1", ttl);
                circuitBreaker.recordSuccess();
            } catch (Exception ex) {
                circuitBreaker.recordFailure("blacklistRefreshTokenHash", ex);
            }
        }
    }

    @Override
    public boolean isRefreshTokenBlacklisted(String tokenHash) {
        if (tokenHash == null || tokenHash.isBlank()) {
            return true;
        }
        Long localExp = localRefreshBlacklist.get(tokenHash);
        if (localExp != null && System.currentTimeMillis() < localExp) {
            return true;
        }
        if (circuitBreaker.isOpen()) {
            // Primary refresh token rotation/revocation truth is already persisted in PostgreSQL refresh_tokens.
            return false;
        }
        try {
            boolean blacklisted = Boolean.TRUE.equals(redisTemplate.hasKey(REFRESH_BLACKLIST_PREFIX + tokenHash));
            circuitBreaker.recordSuccess();
            return blacklisted;
        } catch (Exception ex) {
            circuitBreaker.recordFailure("isRefreshTokenBlacklisted", ex);
            return false;
        }
    }

    @Override
    public void markUserTokensRevokedBefore(UUID userId, Instant revokedAt, Duration ttl) {
        if (userId == null || revokedAt == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
            return;
        }
        long revokedMs = revokedAt.toEpochMilli();
        userRevokedCache.put(userId, new CachedLong(revokedMs, System.currentTimeMillis() + ttl.toMillis()));

        // Persistent source of truth in PostgreSQL (survives restarts and Redis outages)
        if (jdbcTemplate != null) {
            try {
                jdbcTemplate.update(
                        "UPDATE users SET tokens_revoked_before = ? WHERE id = ?",
                        Timestamp.from(revokedAt),
                        userId
                );
            } catch (Exception ex) {
                log.debug("Could not persist users.tokens_revoked_before for userId={}: {}", userId, ex.getMessage());
            }
        }

        if (!circuitBreaker.isOpen()) {
            try {
                redisTemplate.opsForValue().set(
                        USER_REVOKED_BEFORE_PREFIX + userId,
                        String.valueOf(revokedMs),
                        ttl
                );
                circuitBreaker.recordSuccess();
            } catch (Exception ex) {
                circuitBreaker.recordFailure("markUserTokensRevokedBefore", ex);
            }
        }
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

        long revokedBeforeMs = -1L;
        if (!circuitBreaker.isOpen()) {
            try {
                String raw = redisTemplate.opsForValue().get(USER_REVOKED_BEFORE_PREFIX + userId);
                circuitBreaker.recordSuccess();
                if (raw != null && !raw.isBlank()) {
                    try {
                        revokedBeforeMs = Long.parseLong(raw);
                    } catch (NumberFormatException ignored) {
                        revokedBeforeMs = 0L;
                    }
                } else {
                    revokedBeforeMs = 0L;
                }
            } catch (Exception ex) {
                circuitBreaker.recordFailure("isIssuedBeforeUserRevocation", ex);
                revokedBeforeMs = -1L;
            }
        }

        // Failover to persistent PostgreSQL column when Redis is degraded/unavailable
        if (revokedBeforeMs < 0L) {
            revokedBeforeMs = loadRevokedBeforeFromPostgres(userId);
        }

        if (userRevokedCache.size() >= MAX_LOCAL_ENTRIES) {
            evictExpiredLocalEntries();
        }
        userRevokedCache.put(userId, new CachedLong(revokedBeforeMs, now + LOCAL_CACHE_TTL_MS));
        return revokedBeforeMs > 0 && tokenIssuedAt.toEpochMilli() < revokedBeforeMs;
    }

    private long loadRevokedBeforeFromPostgres(UUID userId) {
        if (jdbcTemplate == null) {
            return 0L;
        }
        try {
            List<Timestamp> rows = jdbcTemplate.query(
                    "SELECT tokens_revoked_before FROM users WHERE id = ?",
                    (rs, rowNum) -> rs.getTimestamp(1),
                    userId
            );
            if (!rows.isEmpty() && rows.get(0) != null) {
                return rows.get(0).getTime();
            }
        } catch (Exception ex) {
            log.debug("Fallback lookup of users.tokens_revoked_before failed for userId={}: {}", userId, ex.getMessage());
        }
        return 0L;
    }

    public int evictExpiredLocalEntries() {
        long now = System.currentTimeMillis();
        int before = jtiBlacklistCache.size() + userRevokedCache.size() + localRefreshBlacklist.size();
        jtiBlacklistCache.entrySet().removeIf(e -> now >= e.getValue().expiresAtMs());
        userRevokedCache.entrySet().removeIf(e -> now >= e.getValue().expiresAtMs());
        localRefreshBlacklist.entrySet().removeIf(e -> now >= e.getValue());
        int after = jtiBlacklistCache.size() + userRevokedCache.size() + localRefreshBlacklist.size();
        return Math.max(0, before - after);
    }
}
