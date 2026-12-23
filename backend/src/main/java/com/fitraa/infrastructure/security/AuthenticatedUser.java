package com.fitraa.infrastructure.security;

import java.time.Instant;
import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String email,
        String jti,
        Instant tokenExpiresAt
) {
}
