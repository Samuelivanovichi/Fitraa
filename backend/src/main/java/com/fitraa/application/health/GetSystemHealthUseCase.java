package com.fitraa.application.health;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Service;

@Service
public class GetSystemHealthUseCase {

    private static final long HEALTH_CACHE_TTL_MS = 60_000L;
    private static final ExecutorService HEALTH_EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    private final HealthCheckPort healthCheckPort;
    private volatile CachedHealth cached;

    private record CachedHealth(SystemHealth value, long expiresAtMs) {
    }

    public GetSystemHealthUseCase(HealthCheckPort healthCheckPort) {
        this.healthCheckPort = healthCheckPort;
    }

    public SystemHealth execute() {
        long now = System.currentTimeMillis();
        CachedHealth hit = this.cached;
        if (hit != null && now < hit.expiresAtMs() && "UP".equals(hit.value().status())) {
            return hit.value();
        }

        // Executa os 3 checks em paralelo (em vez de sequenciais) reduzindo a latência em ~3x
        CompletableFuture<ComponentHealth> dbFuture =
                CompletableFuture.supplyAsync(healthCheckPort::checkDatabase, HEALTH_EXECUTOR);
        CompletableFuture<ComponentHealth> redisFuture =
                CompletableFuture.supplyAsync(healthCheckPort::checkRedis, HEALTH_EXECUTOR);
        CompletableFuture<ComponentHealth> storageFuture =
                CompletableFuture.supplyAsync(healthCheckPort::checkStorage, HEALTH_EXECUTOR);

        Map<String, ComponentHealth> components = new LinkedHashMap<>();
        ComponentHealth dbHealth = dbFuture.join();
        ComponentHealth redisHealth = redisFuture.join();
        ComponentHealth storageHealth = storageFuture.join();
        components.put("database", dbHealth);
        components.put("redis", redisHealth);
        components.put("storage", storageHealth);

        // PostgreSQL is the critical source of truth; Redis seamlessly fails over to Postgres+RAM
        // so Render's health check (/api/v1/health) never kills a healthy instance during Upstash hiccups.
        boolean coreUp = dbHealth.isUp();
        String overallStatus = coreUp ? "UP" : "DEGRADED";

        SystemHealth result = new SystemHealth(overallStatus, Instant.now(), components);
        if (coreUp) {
            this.cached = new CachedHealth(result, now + HEALTH_CACHE_TTL_MS);
        }
        return result;
    }
}
