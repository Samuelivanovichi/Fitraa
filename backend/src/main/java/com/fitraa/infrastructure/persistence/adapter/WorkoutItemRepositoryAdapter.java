package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutItemRole;
import com.fitraa.domain.repository.WorkoutItemRepository;
import com.fitraa.infrastructure.persistence.entity.WorkoutItemJpaEntity;
import com.fitraa.infrastructure.persistence.repository.WorkoutItemJpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class WorkoutItemRepositoryAdapter implements WorkoutItemRepository {

    private final WorkoutItemJpaRepository jpaRepository;

    public WorkoutItemRepositoryAdapter(WorkoutItemJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public WorkoutItem save(WorkoutItem item) {
        return toDomain(jpaRepository.saveAndFlush(toEntity(item)));
    }

    @Override
    public WorkoutItem insertNew(WorkoutItem item) {
        return toDomain(jpaRepository.saveAndFlush(toEntity(item).markNew()));
    }

    @Override
    public List<WorkoutItem> saveAll(List<WorkoutItem> items) {
        List<WorkoutItemJpaEntity> entities = items.stream().map(this::toEntity).toList();
        return jpaRepository.saveAllAndFlush(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public List<WorkoutItem> insertAllNew(List<WorkoutItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<WorkoutItemJpaEntity> entities = items.stream().map(i -> toEntity(i).markNew()).toList();
        return jpaRepository.saveAllAndFlush(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<WorkoutItem> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<WorkoutItem> findBySplitDayIdOrderByOrderIndexAsc(UUID splitDayId) {
        return jpaRepository.findBySplitDayIdOrderByOrderIndexAsc(splitDayId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<WorkoutItem> findBySplitDayIdInOrderByOrderIndexAsc(Collection<UUID> splitDayIds) {
        if (splitDayIds == null || splitDayIds.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findBySplitDayIdInOrderBySplitDayIdAscOrderIndexAsc(splitDayIds)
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
    public void deleteAllBySplitDayId(UUID splitDayId) {
        jpaRepository.deleteAllBySplitDayId(splitDayId);
    }

    @Override
    public void deleteAllBySplitDayIdIn(Collection<UUID> splitDayIds) {
        if (splitDayIds == null || splitDayIds.isEmpty()) {
            return;
        }
        jpaRepository.deleteAllBySplitDayIdIn(splitDayIds);
    }

    private WorkoutItemJpaEntity toEntity(WorkoutItem item) {
        WorkoutItemJpaEntity entity = new WorkoutItemJpaEntity();
        entity.setId(item.getId());
        entity.setSplitDayId(item.getSplitDayId());
        entity.setExerciseId(item.getExerciseId());
        entity.setOrderIndex(item.getOrderIndex());
        entity.setSetMode(item.getSetMode());
        entity.setTrainingTechnique(
                item.getTrainingTechnique() != null ? item.getTrainingTechnique() : TrainingTechnique.STRAIGHT_SETS
        );
        entity.setItemRole(item.getItemRole());
        entity.setCadence(item.getCadence());
        entity.setSupersetGroup(item.getSupersetGroup());
        entity.setSetsCount((short) item.getSetsCount());
        entity.setRepsTarget(item.getRepsTarget());
        entity.setWorkSeconds(item.getWorkSeconds());
        entity.setRestSeconds(item.getRestSeconds());
        entity.setIntraRestSeconds(item.getIntraRestSeconds());
        entity.setClustersPerSet(item.getClustersPerSet() != null ? item.getClustersPerSet().shortValue() : null);
        entity.setTargetWeight(item.getTargetWeight());
        entity.setNotes(item.getNotes());
        entity.setCreatedAt(item.getCreatedAt());
        entity.setUpdatedAt(item.getUpdatedAt());
        return entity;
    }

    private WorkoutItem toDomain(WorkoutItemJpaEntity entity) {
        WorkoutItem domain = new WorkoutItem(
                entity.getId(),
                entity.getSplitDayId(),
                entity.getExerciseId(),
                entity.getOrderIndex(),
                entity.getSetMode(),
                entity.getTrainingTechnique() != null ? entity.getTrainingTechnique() : TrainingTechnique.STRAIGHT_SETS,
                entity.getCadence(),
                entity.getSupersetGroup(),
                entity.getSetsCount().intValue(),
                entity.getRepsTarget(),
                entity.getWorkSeconds(),
                entity.getRestSeconds(),
                entity.getIntraRestSeconds(),
                entity.getClustersPerSet() != null ? entity.getClustersPerSet().intValue() : null,
                entity.getTargetWeight(),
                entity.getNotes(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
        domain.restoreItemRole(entity.getItemRole());
        return domain;
    }
}
