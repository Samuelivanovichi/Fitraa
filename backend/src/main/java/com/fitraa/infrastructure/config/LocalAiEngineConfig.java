package com.fitraa.infrastructure.config;

import com.fitraa.domain.engine.LocalWorkoutEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LocalAiEngineConfig {

    @Bean
    public LocalWorkoutEngine localWorkoutEngine() {
        return new LocalWorkoutEngine();
    }
}
