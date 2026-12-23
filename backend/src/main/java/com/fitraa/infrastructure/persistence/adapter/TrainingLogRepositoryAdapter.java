package com.fitraa.infrastructure.persistence.adapter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.domain.model.CustomWorkoutItemSpec;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingSessionMode;
import com.fitraa.domain.repository.TrainingLogRepository;
import com.fitraa.infrastructure.persistence.entity.TrainingLogJpaEntity;
import com.fitraa.infrastructure.persistence.repository.TrainingLogJpaRepository;
import jakarta.persistence.EntityManager;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TrainingLogRepositoryAdapter implements TrainingLogRepository {

    private static final TypeReference<List<CustomWorkoutItemSpec>> CUSTOM_ITEMS_TYPE = new TypeReference<>() {};

    private static final String INSERT_IF_ABSENT_SQL = """
            INSERT INTO training_logs (id, user_id, workout_split_id, split_day_id, scheduled_date, status, holiday_name, rescheduled_note, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (user_id, scheduled_date) DO NOTHING
            """;

    private static final String UPSERT_SCHEDULED_SQL = """
            INSERT INTO training_logs (id, user_id, workout_split_id, split_day_id, scheduled_date, status, holiday_name, rescheduled_note, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (user_id, scheduled_date) DO UPDATE
              SET workout_split_id = EXCLUDED.workout_split_id,
                  split_day_id = EXCLUDED.split_day_id,
                  status = EXCLUDED.status,
                  holiday_name = EXCLUDED.holiday_name,
                  rescheduled_note = EXCLUDED.rescheduled_note,
                  updated_at = EXCLUDED.updated_at
            WHERE training_logs.status NOT IN ('COMPLETED', 'SKIPPED')
              AND training_logs.session_mode = 'STANDARD'
            """;

    private final TrainingLogJpaRepository jpaRepository;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;

    public TrainingLogRepositoryAdapter(
            TrainingLogJpaRepository jpaRepository,
            JdbcTemplate jdbcTemplate,
            EntityManager entityManager,
            ObjectMapper objectMapper
    ) {
        this.jpaRepository = jpaRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.entityManager = entityManager;
        this.objectMapper = objectMapper;
    }

    @Override
    public TrainingLog save(TrainingLog log) {
        return toDomain(jpaRepository.saveAndFlush(toEntity(log)));
    }

    @Override
    public List<TrainingLog> saveAll(List<TrainingLog> logs) {
        List<TrainingLogJpaEntity> entities = logs.stream().map(this::toEntity).toList();
        return jpaRepository.saveAllAndFlush(entities).stream().map(this::toDomain).toList();
    }

    @Override
    public void insertIfAbsent(TrainingLog log) {
        jdbcTemplate.update(INSERT_IF_ABSENT_SQL, ps -> bindScheduledParams(ps, log));
    }

    @Override
    public void upsertScheduledBatch(List<TrainingLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return;
        }
        entityManager.flush();
        jdbcTemplate.batchUpdate(UPSERT_SCHEDULED_SQL, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                bindScheduledParams(ps, logs.get(i));
            }

            @Override
            public int getBatchSize() {
                return logs.size();
            }
        });
        entityManager.clear();
    }

    private static void bindScheduledParams(PreparedStatement ps, TrainingLog log) throws SQLException {
        ps.setObject(1, log.getId(), Types.OTHER);
        ps.setObject(2, log.getUserId(), Types.OTHER);
        ps.setObject(3, log.getWorkoutSplitId(), Types.OTHER);
        ps.setObject(4, log.getSplitDayId(), Types.OTHER);
        ps.setDate(5, Date.valueOf(log.getScheduledDate()));
        ps.setString(6, log.getStatus().name());
        if (log.getHolidayName() != null) {
            ps.setString(7, log.getHolidayName());
        } else {
            ps.setNull(7, Types.VARCHAR);
        }
        if (log.getRescheduledNote() != null) {
            ps.setString(8, log.getRescheduledNote());
        } else {
            ps.setNull(8, Types.VARCHAR);
        }
        ps.setObject(9, OffsetDateTime.ofInstant(log.getCreatedAt(), ZoneOffset.UTC));
        ps.setObject(10, OffsetDateTime.ofInstant(log.getUpdatedAt(), ZoneOffset.UTC));
    }

    @Override
    public Optional<TrainingLog> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<TrainingLog> findByUserIdAndScheduledDate(UUID userId, LocalDate date) {
        return jpaRepository.findByUserIdAndScheduledDate(userId, date).map(this::toDomain);
    }

    @Override
    public List<TrainingLog> findByUserIdAndDateRange(UUID userId, LocalDate startDate, LocalDate endDate) {
        return jpaRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAsc(userId, startDate, endDate)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<TrainingLog> findAllByUserIdOrderByScheduledDateAsc(UUID userId) {
        return jpaRepository.findByUserIdOrderByScheduledDateAsc(userId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public void deleteUncompletedStandardByUserIdAndSplitId(UUID userId, UUID splitId) {
        entityManager.flush();
        jdbcTemplate.update("""
                DELETE FROM training_logs
                WHERE user_id = ?
                  AND workout_split_id = ?
                  AND status IN ('PLANNED', 'REST')
                  AND session_mode = 'STANDARD'
                """, userId, splitId);
        entityManager.clear();
    }

    @Override
    public void deleteOrphanedUncompletedStandardByUserId(UUID userId) {
        entityManager.flush();
        jdbcTemplate.update("""
                DELETE FROM training_logs
                WHERE user_id = ?
                  AND workout_split_id IS NULL
                  AND status IN ('PLANNED', 'REST')
                  AND session_mode = 'STANDARD'
                """, userId);
        entityManager.clear();
    }

    private TrainingLogJpaEntity toEntity(TrainingLog log) {
        TrainingLogJpaEntity entity = new TrainingLogJpaEntity();
        entity.setId(log.getId());
        entity.setUserId(log.getUserId());
        entity.setWorkoutSplitId(log.getWorkoutSplitId());
        entity.setSplitDayId(log.getSplitDayId());
        entity.setScheduledDate(log.getScheduledDate());
        entity.setStatus(log.getStatus());
        entity.setStartedAt(log.getStartedAt());
        entity.setCompletedAt(log.getCompletedAt());
        entity.setDurationSeconds(log.getDurationSeconds());
        entity.setNotes(log.getNotes());
        entity.setSessionMode(log.getSessionMode() != null ? log.getSessionMode() : TrainingSessionMode.STANDARD);
        entity.setCustomTitle(log.getCustomTitle());
        entity.setCustomItemsJson(serializeCustomItems(log.getCustomItems()));
        entity.setHolidayName(log.getHolidayName());
        entity.setRescheduledNote(log.getRescheduledNote());
        entity.setCreatedAt(log.getCreatedAt());
        entity.setUpdatedAt(log.getUpdatedAt());
        return entity;
    }

    private TrainingLog toDomain(TrainingLogJpaEntity entity) {
        return new TrainingLog(
                entity.getId(),
                entity.getUserId(),
                entity.getWorkoutSplitId(),
                entity.getSplitDayId(),
                entity.getScheduledDate(),
                entity.getStatus(),
                entity.getStartedAt(),
                entity.getCompletedAt(),
                entity.getDurationSeconds(),
                entity.getNotes(),
                entity.getSessionMode() != null ? entity.getSessionMode() : TrainingSessionMode.STANDARD,
                entity.getCustomTitle(),
                deserializeCustomItems(entity.getCustomItemsJson()),
                entity.getHolidayName(),
                entity.getRescheduledNote(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private String serializeCustomItems(List<CustomWorkoutItemSpec> items) {
        if (items == null || items.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(items);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize custom workout items", ex);
        }
    }

    private List<CustomWorkoutItemSpec> deserializeCustomItems(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, CUSTOM_ITEMS_TYPE);
        } catch (Exception ex) {
            return List.of();
        }
    }
}
