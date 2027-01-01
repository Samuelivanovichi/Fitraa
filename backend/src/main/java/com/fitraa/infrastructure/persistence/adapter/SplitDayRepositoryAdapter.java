package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.repository.SplitDayRepository;
import com.fitraa.infrastructure.persistence.entity.SplitDayJpaEntity;
import com.fitraa.infrastructure.persistence.repository.SplitDayJpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class SplitDayRepositoryAdapter implements SplitDayRepository {

    private final SplitDayJpaRepository jpaRepository;

    public SplitDayRepositoryAdapter(SplitDayJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public SplitDay save(SplitDay day) {
        return toDomain(jpaRepository.saveAndFlush(toEntity(day)));
    }

    @Override
    public List<SplitDay> saveAll(List<SplitDay> days) {
        List<SplitDayJpaEntity> entities = days.stream().map(this::toEntity).toList();
        return jpaRepository.saveAllAndFlush(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public List<SplitDay> insertAllNew(List<SplitDay> days) {
        if (days == null || days.isEmpty()) {
            return List.of();
        }
        List<SplitDayJpaEntity> entities = days.stream().map(d -> toEntity(d).markNew()).toList();
        return jpaRepository.saveAllAndFlush(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<SplitDay> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<SplitDay> findAllById(Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findAllById(ids).stream().map(this::toDomain).toList();
    }

    @Override
    public List<SplitDay> findByWorkoutSplitIdOrderByDayOfWeekAsc(UUID workoutSplitId) {
        return jpaRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(workoutSplitId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<SplitDay> findByWorkoutSplitIdInOrderByDayOfWeekAsc(Collection<UUID> workoutSplitIds) {
        if (workoutSplitIds == null || workoutSplitIds.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findByWorkoutSplitIdInOrderByDayOfWeekAsc(workoutSplitIds)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<SplitDay> findByWorkoutSplitIdAndDayOfWeek(UUID workoutSplitId, int dayOfWeek) {
        return jpaRepository.findByWorkoutSplitIdAndDayOfWeek(workoutSplitId, (short) dayOfWeek)
                .map(this::toDomain);
    }

    private SplitDayJpaEntity toEntity(SplitDay day) {
        SplitDayJpaEntity entity = new SplitDayJpaEntity();
        entity.setId(day.getId());
        entity.setWorkoutSplitId(day.getWorkoutSplitId());
        entity.setDayOfWeek((short) day.getDayOfWeek());
        entity.setName(day.getName());
        entity.setRestDay(day.isRestDay());
        entity.setNotes(day.getNotes());
        entity.setCreatedAt(day.getCreatedAt());
        entity.setUpdatedAt(day.getUpdatedAt());
        return entity;
    }

    private SplitDay toDomain(SplitDayJpaEntity entity) {
        return new SplitDay(
                entity.getId(),
                entity.getWorkoutSplitId(),
                entity.getDayOfWeek().intValue(),
                entity.getName(),
                entity.isRestDay(),
                entity.getNotes(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
