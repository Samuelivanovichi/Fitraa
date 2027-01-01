package com.fitraa.domain.repository;

import com.fitraa.domain.model.WorkoutSetLog;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkoutSetLogRepository {

    WorkoutSetLog save(WorkoutSetLog setLog);

    default WorkoutSetLog insertNew(WorkoutSetLog setLog) {
        return save(setLog);
    }

    Optional<WorkoutSetLog> findById(UUID id);

    List<WorkoutSetLog> findByTrainingLogIdOrderByCompletedAtAsc(UUID trainingLogId);

    List<WorkoutSetLog> findAllByUserIdOrdered(UUID userId);

    List<WorkoutSetLog> findAllByUserIdInOrdered(Collection<UUID> userIds);

    default List<WorkoutSetLog> findAllByUserIdInSinceOrdered(Collection<UUID> userIds, LocalDate sinceDate) {
        return findAllByUserIdInOrdered(userIds);
    }

    List<WorkoutSetLog> findAllByUserIdAndExerciseIdOrdered(UUID userId, UUID exerciseId);

    void deleteById(UUID id);

    default void deleteAllByTrainingLogId(UUID trainingLogId) {
        for (WorkoutSetLog s : findByTrainingLogIdOrderByCompletedAtAsc(trainingLogId)) {
            deleteById(s.getId());
        }
    }
}
