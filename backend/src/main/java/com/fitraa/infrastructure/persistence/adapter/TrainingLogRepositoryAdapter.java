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
import java.sql.Array;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.ConnectionCallback;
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

    private static final String BULK_UPSERT_UNNEST_SQL = """
            INSERT INTO training_logs (
                id, user_id, workout_split_id, split_day_id, scheduled_date,
                status, holiday_name, rescheduled_note, created_at, updated_at
            )
            SELECT *
            FROM UNNEST(
                ?::uuid[],
                ?::uuid[],
                ?::uuid[],
                ?::uuid[],
                ?::date[],
                ?::text[],
                ?::text[],
                ?::text[],
                ?::timestamptz[],
                ?::timestamptz[]
            )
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

    @Override
    public void upsertScheduledBatch(List<TrainingLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return;
        }
        entityManager.flush();
        int n = logs.size();
        UUID[] ids = new UUID[n];
        UUID[] userIds = new UUID[n];
        UUID[] splitIds = new UUID[n];
        UUID[] dayIds = new UUID[n];
        Date[] dates = new Date[n];
        String[] statuses = new String[n];
        String[] holidays = new String[n];
        String[] notes = new String[n];
        OffsetDateTime[] createdAts = new OffsetDateTime[n];
        OffsetDateTime[] updatedAts = new OffsetDateTime[n];

        for (int i = 0; i < n; i++) {
            TrainingLog log = logs.get(i);
            ids[i] = log.getId();
            userIds[i] = log.getUserId();
            splitIds[i] = log.getWorkoutSplitId();
            dayIds[i] = log.getSplitDayId();
            dates[i] = Date.valueOf(log.getScheduledDate());
            statuses[i] = log.getStatus().name();
            holidays[i] = log.getHolidayName();
            notes[i] = log.getRescheduledNote();
            createdAts[i] = OffsetDateTime.ofInstant(log.getCreatedAt(), ZoneOffset.UTC);
            updatedAts[i] = OffsetDateTime.ofInstant(log.getUpdatedAt(), ZoneOffset.UTC);
        }

        // Single SQL roundtrip for all 365 days instead of 365 individual statements!
        jdbcTemplate.execute((ConnectionCallback<Void>) (Connection conn) -> {
            Array idArr = conn.createArrayOf("uuid", ids);
            Array userArr = conn.createArrayOf("uuid", userIds);
            Array splitArr = conn.createArrayOf("uuid", splitIds);
            Array dayArr = conn.createArrayOf("uuid", dayIds);
            Array dateArr = conn.createArrayOf("date", dates);
            Array statusArr = conn.createArrayOf("text", statuses);
            Array holidayArr = conn.createArrayOf("text", holidays);
            Array noteArr = conn.createArrayOf("text", notes);
            Array createdArr = conn.createArrayOf("timestamptz", createdAts);
            Array updatedArr = conn.createArrayOf("timestamptz", updatedAts);
            try (PreparedStatement ps = conn.prepareStatement(BULK_UPSERT_UNNEST_SQL)) {
                ps.setArray(1, idArr);
                ps.setArray(2, userArr);
                ps.setArray(3, splitArr);
                ps.setArray(4, dayArr);
                ps.setArray(5, dateArr);
                ps.setArray(6, statusArr);
                ps.setArray(7, holidayArr);
                ps.setArray(8, noteArr);
                ps.setArray(9, createdArr);
                ps.setArray(10, updatedArr);
                ps.executeUpdate();
            } finally {
                idArr.free();
                userArr.free();
                splitArr.free();
                dayArr.free();
                dateArr.free();
                statusArr.free();
                holidayArr.free();
                noteArr.free();
                createdArr.free();
                updatedArr.free();
            }
            return null;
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
    public List<TrainingLog> findByUserIdInAndDateRange(Collection<UUID> userIds, LocalDate startDate, LocalDate endDate) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return jpaRepository.findByUserIdInAndScheduledDateBetweenOrderByScheduledDateAsc(userIds, startDate, endDate)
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
