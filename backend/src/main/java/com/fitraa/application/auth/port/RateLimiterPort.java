package com.fitraa.application.auth.port;

import java.time.Duration;

public interface RateLimiterPort {

    RateLimitDecision checkAndConsume(String bucketKey, int maxRequests, Duration window);

    record RateLimitDecision(
            boolean allowed,
            int limit,
            int remaining,
            long retryAfterSeconds
    ) {
    }
}
