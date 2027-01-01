package com.fitraa.domain.repository;

import com.fitraa.domain.model.WorkoutSplit;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkoutSplitRepository {

    WorkoutSplit save(WorkoutSplit split);

    default WorkoutSplit insertNew(WorkoutSplit split) {
        return save(split);
    }

    Optional<WorkoutSplit> findById(UUID id);

    List<WorkoutSplit> findAllByUserId(UUID userId);

    Optional<WorkoutSplit> findActiveByUserId(UUID userId);

    int deactivateAllByUserId(UUID userId, Instant updatedAt);

    void deleteById(UUID id);
}
