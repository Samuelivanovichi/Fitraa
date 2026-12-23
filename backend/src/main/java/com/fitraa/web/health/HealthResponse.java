package com.fitraa.web.health;

import com.fitraa.application.health.ComponentHealth;
import com.fitraa.application.health.SystemHealth;
import java.time.Instant;
import java.util.Map;

public record HealthResponse(
        String status,
        String service,
        Instant timestamp,
        Map<String, ComponentHealth> components
) {
    public static HealthResponse from(SystemHealth health) {
        return new HealthResponse(
                health.status(),
                "fitraa-backend",
                health.timestamp(),
                health.components()
        );
    }
}
