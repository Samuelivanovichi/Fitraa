package com.fitraa.infrastructure.persistence.entity;

import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutItemRole;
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
@Table(name = "workout_items")
@Getter
@Setter
@NoArgsConstructor
public class WorkoutItemJpaEntity implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Transient
    private boolean newEntity = false;

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public WorkoutItemJpaEntity markNew() {
        this.newEntity = true;
        return this;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Column(name = "split_day_id", nullable = false, updatable = false)
    private UUID splitDayId;

    @Column(name = "exercise_id", nullable = false)
    private UUID exerciseId;

    @Column(name = "order_index", nullable = false)
    private Integer orderIndex;

    @Enumerated(EnumType.STRING)
    @Column(name = "set_mode", nullable = false, length = 20)
    private SetMode setMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "training_technique", nullable = false, length = 40)
    private TrainingTechnique trainingTechnique = TrainingTechnique.STRAIGHT_SETS;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_role", nullable = false, length = 24)
    private WorkoutItemRole itemRole = WorkoutItemRole.MAIN;

    @Column(name = "cadence", length = 20)
    private String cadence;

    @Column(name = "superset_group", length = 20)
    private String supersetGroup;

    @Column(name = "sets_count", nullable = false)
    private Short setsCount;

    @Column(name = "reps_target", nullable = false, length = 30)
    private String repsTarget;

    @Column(name = "work_seconds")
    private Integer workSeconds;

    @Column(name = "rest_seconds", nullable = false)
    private Integer restSeconds;

    @Column(name = "intra_rest_seconds")
    private Integer intraRestSeconds;

    @Column(name = "clusters_per_set")
    private Short clustersPerSet;

    @Column(name = "target_weight", precision = 6, scale = 2)
    private BigDecimal targetWeight;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
