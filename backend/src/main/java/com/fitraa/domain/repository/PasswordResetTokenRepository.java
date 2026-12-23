package com.fitraa.domain.repository;

import com.fitraa.domain.model.PasswordResetToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PasswordResetTokenRepository {

    PasswordResetToken save(PasswordResetToken token);

    Optional<PasswordResetToken> findByTokenHashForUpdate(String tokenHash);

    int invalidateActiveByUserId(UUID userId, Instant usedAt);
}
