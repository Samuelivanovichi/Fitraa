package com.fitraa.application.auth;

import com.fitraa.application.user.UserProfileResult;

public record AuthSessionResult(
        String accessToken,
        long expiresInSeconds,
        String rawRefreshToken,
        UserProfileResult user
) {
}
