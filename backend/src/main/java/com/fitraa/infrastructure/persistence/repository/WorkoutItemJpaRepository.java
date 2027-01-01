package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.WorkoutItemJpaEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkoutItemJpaRepository extends JpaRepository<WorkoutItemJpaEntity, UUID> {

    List<WorkoutItemJpaEntity> findBySplitDayIdOrderByOrderIndexAsc(UUID splitDayId);

    List<WorkoutItemJpaEntity> findBySplitDayIdInOrderBySplitDayIdAscOrderIndexAsc(Collection<UUID> splitDayIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM WorkoutItemJpaEntity wi WHERE wi.splitDayId = :splitDayId")
    void deleteAllBySplitDayId(@Param("splitDayId") UUID splitDayId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM WorkoutItemJpaEntity wi WHERE wi.splitDayId IN :splitDayIds")
    void deleteAllBySplitDayIdIn(@Param("splitDayIds") Collection<UUID> splitDayIds);
}
