package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.WorkoutSetLogJpaEntity;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkoutSetLogJpaRepository extends JpaRepository<WorkoutSetLogJpaEntity, UUID> {

    List<WorkoutSetLogJpaEntity> findByTrainingLogIdOrderByCompletedAtAscSetNumberAsc(UUID trainingLogId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM WorkoutSetLogJpaEntity s WHERE s.trainingLogId = :trainingLogId")
    void deleteAllByTrainingLogId(@Param("trainingLogId") UUID trainingLogId);

    @Query("""
            SELECT s
            FROM WorkoutSetLogJpaEntity s
            JOIN TrainingLogJpaEntity tl ON tl.id = s.trainingLogId
            WHERE tl.userId = :userId
            ORDER BY tl.scheduledDate ASC, s.completedAt ASC, s.setNumber ASC
            """)
    List<WorkoutSetLogJpaEntity> findAllByUserIdOrdered(@Param("userId") UUID userId);

    @Query("""
            SELECT s
            FROM WorkoutSetLogJpaEntity s
            JOIN TrainingLogJpaEntity tl ON tl.id = s.trainingLogId
            WHERE tl.userId IN :userIds
            ORDER BY tl.scheduledDate ASC, s.completedAt ASC, s.setNumber ASC
            """)
    List<WorkoutSetLogJpaEntity> findAllByUserIdInOrdered(@Param("userIds") Collection<UUID> userIds);

    @Query("""
            SELECT s
            FROM WorkoutSetLogJpaEntity s
            JOIN TrainingLogJpaEntity tl ON tl.id = s.trainingLogId
            WHERE tl.userId IN :userIds
              AND tl.scheduledDate >= :sinceDate
            ORDER BY tl.scheduledDate ASC, s.completedAt ASC, s.setNumber ASC
            """)
    List<WorkoutSetLogJpaEntity> findAllByUserIdInSinceOrdered(
            @Param("userIds") Collection<UUID> userIds,
            @Param("sinceDate") LocalDate sinceDate
    );

    @Query("""
            SELECT s
            FROM WorkoutSetLogJpaEntity s
            JOIN TrainingLogJpaEntity tl ON tl.id = s.trainingLogId
            WHERE tl.userId = :userId
              AND s.exerciseId = :exerciseId
            ORDER BY tl.scheduledDate ASC, s.completedAt ASC, s.setNumber ASC
            """)
    List<WorkoutSetLogJpaEntity> findAllByUserIdAndExerciseIdOrdered(
            @Param("userId") UUID userId,
            @Param("exerciseId") UUID exerciseId
    );
}
