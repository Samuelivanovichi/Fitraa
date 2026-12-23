package com.fitraa.infrastructure.security;

import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenCookieFactory {

    private final SecurityProperties properties;

    public RefreshTokenCookieFactory(SecurityProperties properties) {
        this.properties = properties;
    }

    public String cookieName() {
        return properties.cookie().refreshTokenName();
    }

    public ResponseCookie create(String rawRefreshToken) {
        SecurityProperties.Cookie cfg = properties.cookie();
        Duration maxAge = Duration.ofDays(properties.jwt().refreshTokenTtlDays());
        return ResponseCookie.from(cfg.refreshTokenName(), rawRefreshToken)
                .httpOnly(true)
                .secure(cfg.secure())
                .sameSite(cfg.sameSite())
                .path(cfg.path())
                .maxAge(maxAge)
                .build();
    }

    public ResponseCookie clear() {
        SecurityProperties.Cookie cfg = properties.cookie();
        return ResponseCookie.from(cfg.refreshTokenName(), "")
                .httpOnly(true)
                .secure(cfg.secure())
                .sameSite(cfg.sameSite())
                .path(cfg.path())
                .maxAge(Duration.ZERO)
                .build();
    }
}
