package com.fitraa.domain.repository;

import com.fitraa.domain.model.WorkoutItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkoutItemRepository {

    WorkoutItem save(WorkoutItem item);

    default WorkoutItem insertNew(WorkoutItem item) {
        return save(item);
    }

    List<WorkoutItem> saveAll(List<WorkoutItem> items);

    default List<WorkoutItem> insertAllNew(List<WorkoutItem> items) {
        return saveAll(items);
    }

    Optional<WorkoutItem> findById(UUID id);

    List<WorkoutItem> findBySplitDayIdOrderByOrderIndexAsc(UUID splitDayId);

    List<WorkoutItem> findBySplitDayIdInOrderByOrderIndexAsc(Collection<UUID> splitDayIds);

    void deleteById(UUID id);

    void deleteAllBySplitDayId(UUID splitDayId);

    default void deleteAllBySplitDayIdIn(Collection<UUID> splitDayIds) {
        if (splitDayIds == null) return;
        for (UUID id : splitDayIds) {
            deleteAllBySplitDayId(id);
        }
    }
}
