package com.fitraa.domain.repository;

import com.fitraa.domain.model.WorkoutSetLog;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkoutSetLogRepository {

    WorkoutSetLog save(WorkoutSetLog setLog);

    Optional<WorkoutSetLog> findById(UUID id);

    List<WorkoutSetLog> findByTrainingLogIdOrderByCompletedAtAsc(UUID trainingLogId);

    List<WorkoutSetLog> findAllByUserIdOrdered(UUID userId);

    List<WorkoutSetLog> findAllByUserIdInOrdered(Collection<UUID> userIds);

    List<WorkoutSetLog> findAllByUserIdAndExerciseIdOrdered(UUID userId, UUID exerciseId);

    void deleteById(UUID id);
}
