package com.fitraa.domain.repository;

import com.fitraa.domain.model.SplitDay;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SplitDayRepository {

    SplitDay save(SplitDay day);

    List<SplitDay> saveAll(List<SplitDay> days);

    Optional<SplitDay> findById(UUID id);

    List<SplitDay> findAllById(Collection<UUID> ids);

    List<SplitDay> findByWorkoutSplitIdOrderByDayOfWeekAsc(UUID workoutSplitId);

    List<SplitDay> findByWorkoutSplitIdInOrderByDayOfWeekAsc(Collection<UUID> workoutSplitIds);

    Optional<SplitDay> findByWorkoutSplitIdAndDayOfWeek(UUID workoutSplitId, int dayOfWeek);
}
