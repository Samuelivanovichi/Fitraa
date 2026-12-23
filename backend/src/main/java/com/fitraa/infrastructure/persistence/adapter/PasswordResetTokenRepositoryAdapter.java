package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.PasswordResetToken;
import com.fitraa.domain.repository.PasswordResetTokenRepository;
import com.fitraa.infrastructure.persistence.entity.PasswordResetTokenJpaEntity;
import com.fitraa.infrastructure.persistence.repository.PasswordResetTokenJpaRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class PasswordResetTokenRepositoryAdapter implements PasswordResetTokenRepository {

    private final PasswordResetTokenJpaRepository jpaRepository;

    public PasswordResetTokenRepositoryAdapter(PasswordResetTokenJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public PasswordResetToken save(PasswordResetToken token) {
        PasswordResetTokenJpaEntity entity = new PasswordResetTokenJpaEntity();
        entity.setId(token.getId());
        entity.setUserId(token.getUserId());
        entity.setTokenHash(token.getTokenHash());
        entity.setExpiresAt(token.getExpiresAt());
        entity.setUsedAt(token.getUsedAt());
        entity.setCreatedAt(token.getCreatedAt());
        PasswordResetTokenJpaEntity saved = jpaRepository.saveAndFlush(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<PasswordResetToken> findByTokenHashForUpdate(String tokenHash) {
        return jpaRepository.findByTokenHashForUpdate(tokenHash).map(this::toDomain);
    }

    @Override
    public int invalidateActiveByUserId(UUID userId, Instant usedAt) {
        return jpaRepository.invalidateActiveByUserId(userId, usedAt);
    }

    private PasswordResetToken toDomain(PasswordResetTokenJpaEntity e) {
        return new PasswordResetToken(
                e.getId(),
                e.getUserId(),
                e.getTokenHash(),
                e.getExpiresAt(),
                e.getUsedAt(),
                e.getCreatedAt()
        );
    }
}
