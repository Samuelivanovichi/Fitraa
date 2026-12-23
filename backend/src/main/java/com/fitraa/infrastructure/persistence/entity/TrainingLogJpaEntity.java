package com.fitraa.infrastructure.persistence.entity;

import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingSessionMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "training_logs")
@Getter
@Setter
@NoArgsConstructor
public class TrainingLogJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "workout_split_id")
    private UUID workoutSplitId;

    @Column(name = "split_day_id")
    private UUID splitDayId;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TrainingLogStatus status;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_mode", nullable = false, length = 30)
    private TrainingSessionMode sessionMode = TrainingSessionMode.STANDARD;

    @Column(name = "custom_title", length = 180)
    private String customTitle;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_items_json", columnDefinition = "jsonb")
    private String customItemsJson;

    @Column(name = "holiday_name", length = 120)
    private String holidayName;

    @Column(name = "rescheduled_note", length = 255)
    private String rescheduledNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
