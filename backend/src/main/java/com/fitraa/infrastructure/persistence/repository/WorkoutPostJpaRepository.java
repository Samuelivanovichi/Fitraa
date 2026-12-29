package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.WorkoutPostJpaEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkoutPostJpaRepository extends JpaRepository<WorkoutPostJpaEntity, UUID> {

    @Query("SELECT p FROM WorkoutPostJpaEntity p WHERE p.userId IN :userIds AND p.postType = 'STORY' AND p.expiresAt > :now AND p.createdAt > :minCreatedAt ORDER BY p.createdAt DESC")
    List<WorkoutPostJpaEntity> findActiveStories(
            @Param("userIds") Collection<UUID> userIds,
            @Param("now") Instant now,
            @Param("minCreatedAt") Instant minCreatedAt
    );

    @Query("SELECT p FROM WorkoutPostJpaEntity p WHERE p.userId IN :userIds AND p.postType = 'FEED' AND p.expiresAt > :now ORDER BY p.createdAt DESC")
    List<WorkoutPostJpaEntity> findActiveFeedPosts(@Param("userIds") Collection<UUID> userIds, @Param("now") Instant now);

    List<WorkoutPostJpaEntity> findByUserId(UUID userId);
}
