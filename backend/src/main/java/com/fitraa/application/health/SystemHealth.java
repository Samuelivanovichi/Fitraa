package com.fitraa.application.health;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.Map;

public record SystemHealth(
        String status,
        Instant timestamp,
        Map<String, ComponentHealth> components
) {
    @JsonIgnore
    public boolean isUp() {
        return "UP".equals(status);
    }
}
