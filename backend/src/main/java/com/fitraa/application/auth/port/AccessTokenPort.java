package com.fitraa.application.auth.port;

import com.fitraa.domain.model.User;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AccessTokenPort {

    IssuedAccessToken issue(User user);

    Optional<VerifiedAccessToken> parseAndVerify(String rawToken);

    record IssuedAccessToken(
            String token,
            String jti,
            Instant issuedAt,
            Instant expiresAt,
            long expiresInSeconds
    ) {
    }

    record VerifiedAccessToken(
            UUID userId,
            String email,
            String jti,
            Instant issuedAt,
            Instant expiresAt
    ) {
    }
}
