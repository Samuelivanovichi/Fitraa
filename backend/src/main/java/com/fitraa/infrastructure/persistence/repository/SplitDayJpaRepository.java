package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.SplitDayJpaEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SplitDayJpaRepository extends JpaRepository<SplitDayJpaEntity, UUID> {

    List<SplitDayJpaEntity> findByWorkoutSplitIdOrderByDayOfWeekAsc(UUID workoutSplitId);

    List<SplitDayJpaEntity> findByWorkoutSplitIdInOrderByDayOfWeekAsc(Collection<UUID> workoutSplitIds);

    Optional<SplitDayJpaEntity> findByWorkoutSplitIdAndDayOfWeek(UUID workoutSplitId, Short dayOfWeek);
}
