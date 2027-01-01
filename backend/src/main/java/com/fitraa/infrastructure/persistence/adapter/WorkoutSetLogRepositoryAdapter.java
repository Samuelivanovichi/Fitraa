package com.fitraa.infrastructure.persistence.adapter;

import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutSetLog;
import com.fitraa.domain.repository.WorkoutSetLogRepository;
import com.fitraa.infrastructure.persistence.entity.WorkoutSetLogJpaEntity;
import com.fitraa.infrastructure.persistence.repository.WorkoutSetLogJpaRepository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class WorkoutSetLogRepositoryAdapter implements WorkoutSetLogRepository {

    private final WorkoutSetLogJpaRepository jpaRepository;

    public WorkoutSetLogRepositoryAdapter(WorkoutSetLogJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public WorkoutSetLog save(WorkoutSetLog setLog) {
        return toDomain(jpaRepository.saveAndFlush(toEntity(setLog)));
    }

    @Override
    public WorkoutSetLog insertNew(WorkoutSetLog setLog) {
        return toDomain(jpaRepository.saveAndFlush(toEntity(setLog).markNew()));
    }

    @Override
    public Optional<WorkoutSetLog> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<WorkoutSetLog> findByTrainingLogIdOrderByCompletedAtAsc(UUID trainingLogId) {
        return jpaRepository.findByTrainingLogIdOrderByCompletedAtAscSetNumberAsc(trainingLogId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<WorkoutSetLog> findAllByUserIdOrdered(UUID userId) {
        return jpaRepository.findAllByUserIdOrdered(userId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<WorkoutSetLog> findAllByUserIdInOrdered(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findAllByUserIdInOrdered(userIds)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<WorkoutSetLog> findAllByUserIdInSinceOrdered(Collection<UUID> userIds, LocalDate sinceDate) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findAllByUserIdInSinceOrdered(userIds, sinceDate)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<WorkoutSetLog> findAllByUserIdAndExerciseIdOrdered(UUID userId, UUID exerciseId) {
        return jpaRepository.findAllByUserIdAndExerciseIdOrdered(userId, exerciseId)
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
    public void deleteAllByTrainingLogId(UUID trainingLogId) {
        jpaRepository.deleteAllByTrainingLogId(trainingLogId);
    }

    private WorkoutSetLogJpaEntity toEntity(WorkoutSetLog setLog) {
        WorkoutSetLogJpaEntity entity = new WorkoutSetLogJpaEntity();
        entity.setId(setLog.getId());
        entity.setTrainingLogId(setLog.getTrainingLogId());
        entity.setWorkoutItemId(setLog.getWorkoutItemId());
        entity.setExerciseId(setLog.getExerciseId());
        entity.setSetNumber((short) setLog.getSetNumber());
        entity.setSetMode(setLog.getSetMode());
        entity.setTrainingTechnique(
                setLog.getTrainingTechnique() != null ? setLog.getTrainingTechnique() : TrainingTechnique.STRAIGHT_SETS
        );
        entity.setRepsCompleted(setLog.getRepsCompleted() != null ? setLog.getRepsCompleted().shortValue() : null);
        entity.setWeightUsed(setLog.getWeightUsed());
        entity.setWorkSecondsActual(setLog.getWorkSecondsActual());
        entity.setRestSecondsActual(setLog.getRestSecondsActual());
        entity.setIntraRestSecondsActual(setLog.getIntraRestSecondsActual());
        entity.setClustersCompleted(setLog.getClustersCompleted() != null ? setLog.getClustersCompleted().shortValue() : null);
        entity.setCompletedToEnd(setLog.isCompletedToEnd());
        entity.setRpe(setLog.getRpe() != null ? setLog.getRpe().shortValue() : null);
        entity.setCompletedAt(setLog.getCompletedAt());
        entity.setNotes(setLog.getNotes());
        entity.setCreatedAt(setLog.getCreatedAt());
        return entity;
    }

    private WorkoutSetLog toDomain(WorkoutSetLogJpaEntity entity) {
        return new WorkoutSetLog(
                entity.getId(),
                entity.getTrainingLogId(),
                entity.getWorkoutItemId(),
                entity.getExerciseId(),
                entity.getSetNumber().intValue(),
                entity.getSetMode(),
                entity.getTrainingTechnique() != null ? entity.getTrainingTechnique() : TrainingTechnique.STRAIGHT_SETS,
                entity.getRepsCompleted() != null ? entity.getRepsCompleted().intValue() : null,
                entity.getWeightUsed(),
                entity.getWorkSecondsActual(),
                entity.getRestSecondsActual(),
                entity.getIntraRestSecondsActual(),
                entity.getClustersCompleted() != null ? entity.getClustersCompleted().intValue() : null,
                entity.isCompletedToEnd(),
                entity.getRpe() != null ? entity.getRpe().intValue() : null,
                entity.getCompletedAt(),
                entity.getNotes(),
                entity.getCreatedAt()
        );
    }
}
