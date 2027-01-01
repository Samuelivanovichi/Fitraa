package com.fitraa.infrastructure.persistence.entity;

import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "workout_set_logs")
@Getter
@Setter
@NoArgsConstructor
public class WorkoutSetLogJpaEntity implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Transient
    private boolean newEntity = false;

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public WorkoutSetLogJpaEntity markNew() {
        this.newEntity = true;
        return this;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Column(name = "training_log_id", nullable = false, updatable = false)
    private UUID trainingLogId;

    @Column(name = "workout_item_id")
    private UUID workoutItemId;

    @Column(name = "exercise_id", nullable = false)
    private UUID exerciseId;

    @Column(name = "set_number", nullable = false)
    private Short setNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "set_mode", nullable = false, length = 20)
    private SetMode setMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "training_technique", nullable = false, length = 40)
    private TrainingTechnique trainingTechnique = TrainingTechnique.STRAIGHT_SETS;

    @Column(name = "reps_completed")
    private Short repsCompleted;

    @Column(name = "weight_used", precision = 6, scale = 2)
    private BigDecimal weightUsed;

    @Column(name = "work_seconds_actual")
    private Integer workSecondsActual;

    @Column(name = "rest_seconds_actual")
    private Integer restSecondsActual;

    @Column(name = "intra_rest_seconds_actual")
    private Integer intraRestSecondsActual;

    @Column(name = "clusters_completed")
    private Short clustersCompleted;

    @Column(name = "completed_to_end", nullable = false)
    private boolean completedToEnd = true;

    @Column(name = "rpe")
    private Short rpe;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
