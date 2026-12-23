package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.SharedWorkout;
import com.fitraa.domain.repository.SharedWorkoutRepository;
import com.fitraa.infrastructure.persistence.entity.SharedWorkoutJpaEntity;
import com.fitraa.infrastructure.persistence.repository.SharedWorkoutJpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class SharedWorkoutRepositoryAdapter implements SharedWorkoutRepository {

    private final SharedWorkoutJpaRepository jpaRepository;

    public SharedWorkoutRepositoryAdapter(SharedWorkoutJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public SharedWorkout save(SharedWorkout sharedWorkout) {
        SharedWorkoutJpaEntity saved = jpaRepository.saveAndFlush(toEntity(sharedWorkout));
        return toDomain(saved);
    }

    @Override
    public Optional<SharedWorkout> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<SharedWorkout> findByShareCode(String normalizedCode) {
        return jpaRepository.findByShareCode(normalizedCode).map(this::toDomain);
    }

    @Override
    public boolean existsByShareCode(String normalizedCode) {
        return jpaRepository.existsByShareCode(normalizedCode);
    }

    @Override
    public List<SharedWorkout> findAllByCreatorUserIdOrderByCreatedAtDesc(UUID creatorUserId) {
        return jpaRepository.findAllByCreatorUserIdOrderByCreatedAtDesc(creatorUserId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteById(id);
        jpaRepository.flush();
    }

    @Override
    public void deleteAllBySourceSplitId(UUID sourceSplitId) {
        jpaRepository.deleteAllBySourceSplitId(sourceSplitId);
        jpaRepository.flush();
    }

    private SharedWorkoutJpaEntity toEntity(SharedWorkout domain) {
        SharedWorkoutJpaEntity entity = new SharedWorkoutJpaEntity();
        entity.setId(domain.getId());
        entity.setShareCode(domain.getShareCode());
        entity.setCreatorUserId(domain.getCreatorUserId());
        entity.setSourceSplitId(domain.getSourceSplitId());
        entity.setCreatorDisplayName(domain.getCreatorDisplayName());
        entity.setSplitName(domain.getSplitName());
        entity.setSplitType(domain.getSplitType());
        entity.setDaysPerWeek((short) domain.getDaysPerWeek());
        entity.setSplitSnapshot(domain.getSplitSnapshot());
        entity.setImportCount(domain.getImportCount());
        entity.setActive(domain.isActive());
        entity.setCreatedAt(domain.getCreatedAt());
        return entity;
    }

    private SharedWorkout toDomain(SharedWorkoutJpaEntity entity) {
        return new SharedWorkout(
                entity.getId(),
                entity.getShareCode(),
                entity.getCreatorUserId(),
                entity.getSourceSplitId(),
                entity.getCreatorDisplayName(),
                entity.getSplitName(),
                entity.getSplitType(),
                entity.getDaysPerWeek(),
                entity.getSplitSnapshot(),
                entity.getImportCount(),
                entity.isActive(),
                entity.getCreatedAt()
        );
    }
}
