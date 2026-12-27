package com.fitraa.domain.repository;

import com.fitraa.domain.model.TrainingLog;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TrainingLogRepository {

    TrainingLog save(TrainingLog log);

    List<TrainingLog> saveAll(List<TrainingLog> logs);

    void insertIfAbsent(TrainingLog log);

    void upsertScheduledBatch(List<TrainingLog> logs);

    Optional<TrainingLog> findById(UUID id);

    Optional<TrainingLog> findByUserIdAndScheduledDate(UUID userId, LocalDate date);

    List<TrainingLog> findByUserIdAndDateRange(UUID userId, LocalDate startDate, LocalDate endDate);

    List<TrainingLog> findByUserIdInAndDateRange(Collection<UUID> userIds, LocalDate startDate, LocalDate endDate);

    List<TrainingLog> findAllByUserIdOrderByScheduledDateAsc(UUID userId);

    void deleteUncompletedStandardByUserIdAndSplitId(UUID userId, UUID splitId);

    void deleteOrphanedUncompletedStandardByUserId(UUID userId);
}
