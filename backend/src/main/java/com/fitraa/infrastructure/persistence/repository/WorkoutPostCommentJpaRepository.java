package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.WorkoutPostCommentJpaEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkoutPostCommentJpaRepository extends JpaRepository<WorkoutPostCommentJpaEntity, UUID> {

    List<WorkoutPostCommentJpaEntity> findByPostIdOrderByCreatedAtAsc(UUID postId);

    @Query("SELECT c.postId, COUNT(c) FROM WorkoutPostCommentJpaEntity c WHERE c.postId IN :postIds GROUP BY c.postId")
    List<Object[]> countByPostIdIn(@Param("postIds") Collection<UUID> postIds);
}
