package com.fitraa.infrastructure.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "fitraa.security")
public record SecurityProperties(
        String googleClientId,
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull Cookie cookie,
        @Valid @NotNull Argon2 argon2,
        @Valid @NotNull RateLimit rateLimit
) {
    @ConstructorBinding
    public SecurityProperties {
    }

    public SecurityProperties(Jwt jwt, Cookie cookie, Argon2 argon2, RateLimit rateLimit) {
        this(null, jwt, cookie, argon2, rateLimit);
    }

    public boolean isGoogleAuthConfigured() {
        return googleClientId != null && !googleClientId.isBlank();
    }

    public record Jwt(
            @NotBlank String secret,
            @NotBlank String issuer,
            @Min(1) long accessTokenTtlMinutes,
            @Min(1) long refreshTokenTtlDays
    ) {
    }

    public record Cookie(
            @NotBlank String refreshTokenName,
            @NotBlank String path,
            boolean secure,
            @NotBlank String sameSite
    ) {
    }

    public record Argon2(
            @Min(16) int saltLength,
            @Min(32) int hashLength,
            @Min(1) int parallelism,
            @Min(1024) int memoryKb,
            @Min(1) int iterations
    ) {
    }

    public record RateLimit(
            boolean enabled,
            boolean trustProxyHeaders,
            @Min(1) int loginMaxRequests,
            @Min(1) long loginWindowSeconds,
            @Min(1) int registerMaxRequests,
            @Min(1) long registerWindowSeconds,
            @Min(1) int refreshMaxRequests,
            @Min(1) long refreshWindowSeconds,
            @Min(1) int shareLookupMaxRequests,
            @Min(1) long shareLookupWindowSeconds,
            @Min(1) int forgotPasswordMaxRequests,
            @Min(1) long forgotPasswordWindowSeconds,
            @Min(1) int resetPasswordMaxRequests,
            @Min(1) long resetPasswordWindowSeconds,
            @Min(1) int changePasswordMaxRequests,
            @Min(1) long changePasswordWindowSeconds,
            @Min(1) int avatarUploadMaxRequests,
            @Min(1) long avatarUploadWindowSeconds
    ) {
        @ConstructorBinding
        public RateLimit {
        }

        public RateLimit(
                boolean enabled,
                boolean trustProxyHeaders,
                int loginMaxRequests,
                long loginWindowSeconds,
                int registerMaxRequests,
                long registerWindowSeconds,
                int refreshMaxRequests,
                long refreshWindowSeconds,
                int shareLookupMaxRequests,
                long shareLookupWindowSeconds
        ) {
            this(
                    enabled,
                    trustProxyHeaders,
                    loginMaxRequests,
                    loginWindowSeconds,
                    registerMaxRequests,
                    registerWindowSeconds,
                    refreshMaxRequests,
                    refreshWindowSeconds,
                    shareLookupMaxRequests,
                    shareLookupWindowSeconds,
                    5,
                    900,
                    10,
                    900,
                    10,
                    900,
                    10,
                    600
            );
        }
    }
}
