package com.fitraa.application.health;

public interface HealthCheckPort {

    ComponentHealth checkDatabase();

    ComponentHealth checkRedis();

    ComponentHealth checkStorage();
}
