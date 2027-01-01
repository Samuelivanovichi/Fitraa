package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.WorkoutSplitJpaEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkoutSplitJpaRepository extends JpaRepository<WorkoutSplitJpaEntity, UUID> {

    List<WorkoutSplitJpaEntity> findAllByUserIdOrderByActiveDescCreatedAtDesc(UUID userId);

    Optional<WorkoutSplitJpaEntity> findByUserIdAndActiveTrue(UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE WorkoutSplitJpaEntity ws SET ws.active = false, ws.updatedAt = :updatedAt WHERE ws.userId = :userId AND ws.active = true")
    int deactivateAllByUserId(@Param("userId") UUID userId, @Param("updatedAt") Instant updatedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM WorkoutSplitJpaEntity ws WHERE ws.id = :id")
    int deleteDirectById(@Param("id") UUID id);
}
