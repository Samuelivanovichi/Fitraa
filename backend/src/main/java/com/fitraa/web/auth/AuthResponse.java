package com.fitraa.web.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fitraa.application.auth.AuthSessionResult;
import com.fitraa.web.user.UserProfileResponse;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserProfileResponse user,
        String refreshToken
) {
    public static AuthResponse from(AuthSessionResult session) {
        return from(session, false);
    }

    public static AuthResponse from(AuthSessionResult session, boolean includeRefreshToken) {
        return new AuthResponse(
                session.accessToken(),
                "Bearer",
                session.expiresInSeconds(),
                UserProfileResponse.from(session.user()),
                includeRefreshToken ? session.rawRefreshToken() : null
        );
    }
}
