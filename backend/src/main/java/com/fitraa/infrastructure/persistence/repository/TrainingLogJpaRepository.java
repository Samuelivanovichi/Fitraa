package com.fitraa.infrastructure.persistence.repository;

import com.fitraa.infrastructure.persistence.entity.TrainingLogJpaEntity;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainingLogJpaRepository extends JpaRepository<TrainingLogJpaEntity, UUID> {

    Optional<TrainingLogJpaEntity> findByUserIdAndScheduledDate(UUID userId, LocalDate scheduledDate);

    List<TrainingLogJpaEntity> findByUserIdAndScheduledDateBetweenOrderByScheduledDateAsc(
            UUID userId,
            LocalDate startDate,
            LocalDate endDate
    );

    List<TrainingLogJpaEntity> findByUserIdInAndScheduledDateBetweenOrderByScheduledDateAsc(
            Collection<UUID> userIds,
            LocalDate startDate,
            LocalDate endDate
    );

    List<TrainingLogJpaEntity> findByUserIdOrderByScheduledDateAsc(UUID userId);
}
