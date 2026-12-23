package com.fitraa.infrastructure.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "fitraa.storage")
public record S3StorageProperties(
        @NotBlank String endpoint,
        @NotBlank String publicUrl,
        @NotBlank String region,
        @NotBlank String accessKey,
        @NotBlank String secretKey,
        @NotBlank String bucket,
        boolean pathStyleAccess,
        boolean presignedUrls,
        @Min(1) long presignedUrlTtlMinutes
) {
}
