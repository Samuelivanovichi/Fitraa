package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.SocialModerationTicketJpaEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocialModerationTicketJpaRepository
        extends JpaRepository<SocialModerationTicketJpaEntity, UUID> {

    boolean existsByReporterUserIdAndPostId(UUID reporterUserId, UUID postId);

    @Query("SELECT DISTINCT t.postId FROM SocialModerationTicketJpaEntity t WHERE t.reporterUserId = :reporterId AND t.hideForReporter = true AND t.postId IS NOT NULL")
    List<UUID> findHiddenPostIdsForReporter(@Param("reporterId") UUID reporterId);
}
