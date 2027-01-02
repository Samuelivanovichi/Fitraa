package com.fitraa.infrastructure.security;

import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Lightweight circuit breaker protecting the backend against slow or unavailable
 * external Redis instances (e.g., Upstash free-tier quota exhaustion, idle TCP resets,
 * or cross-region stalls).
 *
 * <p>When a Redis call fails or times out, the circuit opens for 60 seconds so all
 * subsequent requests immediately use the fast PostgreSQL + in-memory failover path
 * in &lt;0.1 ms instead of stalling for seconds per request.
 */
@Component
public class RedisCircuitBreaker {

    private static final Logger log = LoggerFactory.getLogger(RedisCircuitBreaker.class);
    private static final long OPEN_COOLDOWN_MS = 60_000L;

    private final AtomicLong openUntilMs = new AtomicLong(0L);

    public boolean isOpen() {
        return System.currentTimeMillis() < openUntilMs.get();
    }

    public void recordSuccess() {
        long prev = openUntilMs.getAndSet(0L);
        if (prev > 0L) {
            log.info("Redis circuit breaker CLOSED: connectivity restored.");
        }
    }

    public void recordFailure(String operation, Throwable cause) {
        long now = System.currentTimeMillis();
        long prev = openUntilMs.get();
        long nextOpenUntil = now + OPEN_COOLDOWN_MS;
        openUntilMs.set(nextOpenUntil);
        if (now >= prev) {
            String msg = cause != null ? cause.getMessage() : "unknown error";
            log.warn(
                    "Redis circuit breaker OPEN for {}s after failure in '{}': {} (engaging PostgreSQL + local memory failover)",
                    OPEN_COOLDOWN_MS / 1000L,
                    operation,
                    msg
            );
        }
    }
}
