package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.RefreshToken;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.infrastructure.persistence.entity.RefreshTokenJpaEntity;
import com.fitraa.infrastructure.persistence.repository.RefreshTokenJpaRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class RefreshTokenRepositoryAdapter implements RefreshTokenRepository {

    private final RefreshTokenJpaRepository jpaRepository;

    public RefreshTokenRepositoryAdapter(RefreshTokenJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public RefreshToken save(RefreshToken refreshToken) {
        RefreshTokenJpaEntity saved = jpaRepository.saveAndFlush(toEntity(refreshToken));
        return toDomain(saved);
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return jpaRepository.findByTokenHash(tokenHash).map(this::toDomain);
    }

    @Override
    public Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash) {
        return jpaRepository.findByTokenHashForUpdate(tokenHash).map(this::toDomain);
    }

    @Override
    public int revokeAllActiveByFamilyId(UUID tokenFamilyId, Instant revokedAt) {
        return jpaRepository.revokeAllActiveByFamilyId(tokenFamilyId, revokedAt);
    }

    @Override
    public int revokeAllActiveByUserId(UUID userId, Instant revokedAt) {
        return jpaRepository.revokeAllActiveByUserId(userId, revokedAt);
    }

    private RefreshTokenJpaEntity toEntity(RefreshToken token) {
        RefreshTokenJpaEntity entity = new RefreshTokenJpaEntity();
        entity.setId(token.getId());
        entity.setUserId(token.getUserId());
        entity.setTokenHash(token.getTokenHash());
        entity.setTokenFamilyId(token.getTokenFamilyId());
        entity.setExpiresAt(token.getExpiresAt());
        entity.setRevokedAt(token.getRevokedAt());
        entity.setReplacedByTokenId(token.getReplacedByTokenId());
        entity.setUserAgent(token.getUserAgent());
        entity.setIpAddress(token.getIpAddress());
        entity.setClientType(token.getClientType());
        entity.setCreatedAt(token.getCreatedAt());
        return entity;
    }

    private RefreshToken toDomain(RefreshTokenJpaEntity entity) {
        return new RefreshToken(
                entity.getId(),
                entity.getUserId(),
                entity.getTokenHash(),
                entity.getTokenFamilyId(),
                entity.getExpiresAt(),
                entity.getRevokedAt(),
                entity.getReplacedByTokenId(),
                entity.getUserAgent(),
                entity.getIpAddress(),
                entity.getClientType(),
                entity.getCreatedAt()
        );
    }
}
