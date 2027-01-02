package com.fitraa.infrastructure.security;

import com.fitraa.application.auth.port.RateLimiterPort;
import java.time.Duration;
import java.util.List;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
public class RedisRateLimiterAdapter implements RateLimiterPort {

    private static final String KEY_PREFIX = "fitraa:ratelimit:";

    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> RATE_LIMIT_SCRIPT = createScript();

    private final StringRedisTemplate redisTemplate;
    private final RedisCircuitBreaker circuitBreaker;

    public RedisRateLimiterAdapter(
            StringRedisTemplate redisTemplate,
            RedisCircuitBreaker circuitBreaker
    ) {
        this.redisTemplate = redisTemplate;
        this.circuitBreaker = circuitBreaker;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RateLimitDecision checkAndConsume(String bucketKey, int maxRequests, Duration window) {
        if (circuitBreaker.isOpen()) {
            // Fast-fail in <0.1ms so AuthRateLimitFilter & LoginUserUseCase immediately engage local in-memory protection
            throw new QueryTimeoutException("Redis circuit breaker open");
        }
        long windowMs = Math.max(1000L, window.toMillis());
        List<Object> result;
        try {
            result = redisTemplate.execute(
                    RATE_LIMIT_SCRIPT,
                    List.of(KEY_PREFIX + bucketKey),
                    String.valueOf(windowMs)
            );
            circuitBreaker.recordSuccess();
        } catch (RuntimeException ex) {
            circuitBreaker.recordFailure("rateLimiter:" + bucketKey, ex);
            throw ex;
        }

        if (result == null || result.size() < 2) {
            return new RateLimitDecision(true, maxRequests, Math.max(0, maxRequests - 1), 0L);
        }

        long currentCount = ((Number) result.get(0)).longValue();
        long ttlMs = ((Number) result.get(1)).longValue();

        boolean allowed = currentCount <= maxRequests;
        int remaining = (int) Math.max(0L, maxRequests - currentCount);
        long retryAfterSeconds = allowed ? 0L : Math.max(1L, (ttlMs + 999L) / 1000L);

        return new RateLimitDecision(allowed, maxRequests, remaining, retryAfterSeconds);
    }

    @SuppressWarnings("rawtypes")
    private static DefaultRedisScript<List> createScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setResultType(List.class);
        script.setScriptText("""
                local current = redis.call('INCR', KEYS[1])
                if current == 1 then
                    redis.call('PEXPIRE', KEYS[1], tonumber(ARGV[1]))
                end
                local ttl = redis.call('PTTL', KEYS[1])
                if ttl < 0 then
                    redis.call('PEXPIRE', KEYS[1], tonumber(ARGV[1]))
                    ttl = tonumber(ARGV[1])
                end
                return {current, ttl}
                """);
        return script;
    }
}
