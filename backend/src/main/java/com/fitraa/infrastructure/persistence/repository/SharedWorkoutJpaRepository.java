package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.SharedWorkoutJpaEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SharedWorkoutJpaRepository extends JpaRepository<SharedWorkoutJpaEntity, UUID> {

    Optional<SharedWorkoutJpaEntity> findByShareCode(String shareCode);

    boolean existsByShareCode(String shareCode);

    List<SharedWorkoutJpaEntity> findAllByCreatorUserIdOrderByCreatedAtDesc(UUID creatorUserId);

    void deleteAllBySourceSplitId(UUID sourceSplitId);
}
