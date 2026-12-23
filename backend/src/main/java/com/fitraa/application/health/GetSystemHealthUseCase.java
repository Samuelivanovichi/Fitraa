package com.fitraa.application.health;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class GetSystemHealthUseCase {

    private final HealthCheckPort healthCheckPort;

    public GetSystemHealthUseCase(HealthCheckPort healthCheckPort) {
        this.healthCheckPort = healthCheckPort;
    }

    public SystemHealth execute() {
        Map<String, ComponentHealth> components = new LinkedHashMap<>();
        components.put("database", healthCheckPort.checkDatabase());
        components.put("redis", healthCheckPort.checkRedis());
        components.put("storage", healthCheckPort.checkStorage());

        boolean allUp = components.values().stream().allMatch(ComponentHealth::isUp);
        String overallStatus = allUp ? "UP" : "DEGRADED";

        return new SystemHealth(overallStatus, Instant.now(), components);
    }
}
