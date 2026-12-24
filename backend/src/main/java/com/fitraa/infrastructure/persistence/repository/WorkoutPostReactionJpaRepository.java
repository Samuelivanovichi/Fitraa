package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.WorkoutPostReactionJpaEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkoutPostReactionJpaRepository extends JpaRepository<WorkoutPostReactionJpaEntity, UUID> {

    List<WorkoutPostReactionJpaEntity> findByPostIdIn(Collection<UUID> postIds);

    Optional<WorkoutPostReactionJpaEntity> findByPostIdAndUserId(UUID postId, UUID userId);
}
