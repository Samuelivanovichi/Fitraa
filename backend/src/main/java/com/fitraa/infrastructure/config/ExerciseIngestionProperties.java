package com.fitraa.infrastructure.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "fitraa.ingestion")
public record ExerciseIngestionProperties(
        boolean runOnStartup,
        boolean seedWhenEmpty,
        boolean exitAfterRun,
        String sourceFile,
        String sourceUrl,
        String apiKeyHeader,
        String apiKey,
        boolean downloadMedia,
        @Min(1) int mediaTimeoutSeconds,
        @Min(0) int maxItems
) {
}
