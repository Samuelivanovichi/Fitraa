package com.fitraa.domain.repository;

import com.fitraa.domain.model.WorkoutItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkoutItemRepository {

    WorkoutItem save(WorkoutItem item);

    List<WorkoutItem> saveAll(List<WorkoutItem> items);

    Optional<WorkoutItem> findById(UUID id);

    List<WorkoutItem> findBySplitDayIdOrderByOrderIndexAsc(UUID splitDayId);

    List<WorkoutItem> findBySplitDayIdInOrderByOrderIndexAsc(Collection<UUID> splitDayIds);

    void deleteById(UUID id);

    void deleteAllBySplitDayId(UUID splitDayId);
}
