package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.SupportTicketJpaEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupportTicketJpaRepository extends JpaRepository<SupportTicketJpaEntity, UUID> {

    List<SupportTicketJpaEntity> findTop20ByUserIdOrderByCreatedAtDesc(UUID userId);
}
