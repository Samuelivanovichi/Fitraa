package com.fitraa.application.health;

import com.fasterxml.jackson.annotation.JsonIgnore;

public record ComponentHealth(
        String status,
        String detail
) {
    public static ComponentHealth up(String detail) {
        return new ComponentHealth("UP", detail);
    }

    public static ComponentHealth down(String detail) {
        return new ComponentHealth("DOWN", detail);
    }

    @JsonIgnore
    public boolean isUp() {
        return "UP".equals(status);
    }
}
