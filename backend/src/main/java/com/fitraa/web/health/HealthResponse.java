package com.fitraa.web.health;

import com.fitraa.application.health.ComponentHealth;
import com.fitraa.application.health.SystemHealth;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public record HealthResponse(
        String status,
        String service,
        Instant timestamp,
        Map<String, ComponentHealth> components
) {
    public static HealthResponse from(SystemHealth health) {
        // Sanitize internal component details (never expose S3 bucket names, hostnames, or raw errors publicly)
        Map<String, ComponentHealth> sanitized = new LinkedHashMap<>();
        if (health.components() != null) {
            for (Map.Entry<String, ComponentHealth> entry : health.components().entrySet()) {
                ComponentHealth c = entry.getValue();
                boolean isUp = c != null && "UP".equalsIgnoreCase(c.status());
                sanitized.put(entry.getKey(), isUp ? ComponentHealth.up("OK") : ComponentHealth.down("Unavailable"));
            }
        }
        return new HealthResponse(
                health.status(),
                "fitraa-backend",
                health.timestamp(),
                sanitized
        );
    }
}
