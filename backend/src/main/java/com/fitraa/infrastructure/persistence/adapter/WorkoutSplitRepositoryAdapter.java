package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.WorkoutSplit;
import com.fitraa.domain.repository.WorkoutSplitRepository;
import com.fitraa.infrastructure.persistence.entity.WorkoutSplitJpaEntity;
import com.fitraa.infrastructure.persistence.repository.WorkoutSplitJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class WorkoutSplitRepositoryAdapter implements WorkoutSplitRepository {

    private final WorkoutSplitJpaRepository jpaRepository;

    public WorkoutSplitRepositoryAdapter(WorkoutSplitJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public WorkoutSplit save(WorkoutSplit split) {
        return toDomain(jpaRepository.saveAndFlush(toEntity(split)));
    }

    @Override
    public WorkoutSplit insertNew(WorkoutSplit split) {
        return toDomain(jpaRepository.saveAndFlush(toEntity(split).markNew()));
    }

    @Override
    public Optional<WorkoutSplit> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<WorkoutSplit> findAllByUserId(UUID userId) {
        return jpaRepository.findAllByUserIdOrderByActiveDescCreatedAtDesc(userId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<WorkoutSplit> findActiveByUserId(UUID userId) {
        return jpaRepository.findByUserIdAndActiveTrue(userId).map(this::toDomain);
    }

    @Override
    public int deactivateAllByUserId(UUID userId, Instant updatedAt) {
        return jpaRepository.deactivateAllByUserId(userId, updatedAt);
    }

    @Override
    public void deleteById(UUID id) {
        jpaRepository.deleteDirectById(id);
    }

    private WorkoutSplitJpaEntity toEntity(WorkoutSplit split) {
        WorkoutSplitJpaEntity entity = new WorkoutSplitJpaEntity();
        entity.setId(split.getId());
        entity.setUserId(split.getUserId());
        entity.setName(split.getName());
        entity.setDescription(split.getDescription());
        entity.setSplitType(split.getSplitType());
        entity.setDaysPerWeek((short) split.getDaysPerWeek());
        entity.setActive(split.isActive());
        entity.setGeneratedByLocalAi(split.isGeneratedByLocalAi());
        entity.setAiRationale(split.getAiRationale());
        entity.setCreatedAt(split.getCreatedAt());
        entity.setUpdatedAt(split.getUpdatedAt());
        return entity;
    }

    private WorkoutSplit toDomain(WorkoutSplitJpaEntity entity) {
        return new WorkoutSplit(
                entity.getId(),
                entity.getUserId(),
                entity.getName(),
                entity.getDescription(),
                entity.getSplitType(),
                entity.getDaysPerWeek().intValue(),
                entity.isActive(),
                entity.isGeneratedByLocalAi(),
                entity.getAiRationale(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
