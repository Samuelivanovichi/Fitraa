package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.SharedWorkoutJpaEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SharedWorkoutJpaRepository extends JpaRepository<SharedWorkoutJpaEntity, UUID> {

    Optional<SharedWorkoutJpaEntity> findByShareCode(String shareCode);

    boolean existsByShareCode(String shareCode);

    List<SharedWorkoutJpaEntity> findAllByCreatorUserIdOrderByCreatedAtDesc(UUID creatorUserId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM SharedWorkoutJpaEntity sw WHERE sw.sourceSplitId = :sourceSplitId")
    void deleteAllBySourceSplitId(@Param("sourceSplitId") UUID sourceSplitId);
}
