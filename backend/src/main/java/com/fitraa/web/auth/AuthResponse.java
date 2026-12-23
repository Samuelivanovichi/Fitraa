package com.fitraa.web.auth;

import com.fitraa.application.auth.AuthSessionResult;
import com.fitraa.web.user.UserProfileResponse;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserProfileResponse user
) {
    public static AuthResponse from(AuthSessionResult session) {
        return new AuthResponse(
                session.accessToken(),
                "Bearer",
                session.expiresInSeconds(),
                UserProfileResponse.from(session.user())
        );
    }
}
