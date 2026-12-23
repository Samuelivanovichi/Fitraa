package com.fitraa.domain.repository;

import com.fitraa.domain.model.SharedWorkout;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SharedWorkoutRepository {

    SharedWorkout save(SharedWorkout sharedWorkout);

    Optional<SharedWorkout> findById(UUID id);

    Optional<SharedWorkout> findByShareCode(String normalizedCode);

    boolean existsByShareCode(String normalizedCode);

    List<SharedWorkout> findAllByCreatorUserIdOrderByCreatedAtDesc(UUID creatorUserId);

    void deleteById(UUID id);

    void deleteAllBySourceSplitId(UUID sourceSplitId);
}
