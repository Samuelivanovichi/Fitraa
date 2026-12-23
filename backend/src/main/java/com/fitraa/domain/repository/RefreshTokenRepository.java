package com.fitraa.domain.repository;

import com.fitraa.domain.model.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {

    RefreshToken save(RefreshToken refreshToken);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

    int revokeAllActiveByFamilyId(UUID tokenFamilyId, Instant revokedAt);

    int revokeAllActiveByUserId(UUID userId, Instant revokedAt);
}
