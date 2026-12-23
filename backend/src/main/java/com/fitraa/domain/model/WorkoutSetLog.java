package com.fitraa.domain.model;

import com.fitraa.domain.exception.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class WorkoutSetLog {

    private final UUID id;
    private final UUID trainingLogId;
    private final UUID workoutItemId;
    private final UUID exerciseId;
    private final int setNumber;
    private final SetMode setMode;
    private final TrainingTechnique trainingTechnique;
    private final Integer repsCompleted;
    private final BigDecimal weightUsed;
    private final Integer workSecondsActual;
    private final Integer restSecondsActual;
    private final Integer intraRestSecondsActual;
    private final Integer clustersCompleted;
    private final boolean completedToEnd;
    private final Integer rpe;
    private final Instant completedAt;
    private final String notes;
    private final Instant createdAt;

    public WorkoutSetLog(
            UUID id,
            UUID trainingLogId,
            UUID workoutItemId,
            UUID exerciseId,
            int setNumber,
            SetMode setMode,
            Integer repsCompleted,
            BigDecimal weightUsed,
            Integer workSecondsActual,
            Integer restSecondsActual,
            Integer intraRestSecondsActual,
            Integer clustersCompleted,
            Instant completedAt,
            String notes,
            Instant createdAt
    ) {
        this(
                id,
                trainingLogId,
                workoutItemId,
                exerciseId,
                setNumber,
                setMode,
                TrainingTechnique.STRAIGHT_SETS,
                repsCompleted,
                weightUsed,
                workSecondsActual,
                restSecondsActual,
                intraRestSecondsActual,
                clustersCompleted,
                true,
                null,
                completedAt,
                notes,
                createdAt
        );
    }

    public WorkoutSetLog(
            UUID id,
            UUID trainingLogId,
            UUID workoutItemId,
            UUID exerciseId,
            int setNumber,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            Integer repsCompleted,
            BigDecimal weightUsed,
            Integer workSecondsActual,
            Integer restSecondsActual,
            Integer intraRestSecondsActual,
            Integer clustersCompleted,
            boolean completedToEnd,
            Integer rpe,
            Instant completedAt,
            String notes,
            Instant createdAt
    ) {
        if (rpe != null && (rpe < 1 || rpe > 10)) {
            throw new BusinessRuleException("invalid-set-log", "RPE deve estar entre 1 e 10.");
        }
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.trainingLogId = Objects.requireNonNull(trainingLogId, "trainingLogId must not be null");
        this.workoutItemId = workoutItemId;
        this.exerciseId = Objects.requireNonNull(exerciseId, "exerciseId must not be null");
        this.setNumber = setNumber;
        this.setMode = setMode != null ? setMode : SetMode.STANDARD;
        this.trainingTechnique = trainingTechnique != null ? trainingTechnique : TrainingTechnique.STRAIGHT_SETS;
        this.repsCompleted = repsCompleted;
        this.weightUsed = weightUsed;
        this.workSecondsActual = workSecondsActual;
        this.restSecondsActual = restSecondsActual;
        this.intraRestSecondsActual = intraRestSecondsActual;
        this.clustersCompleted = clustersCompleted;
        this.completedToEnd = completedToEnd;
        this.rpe = rpe;
        this.completedAt = Objects.requireNonNull(completedAt, "completedAt must not be null");
        this.notes = (notes == null || notes.isBlank()) ? null : notes.trim();
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static WorkoutSetLog record(
            UUID trainingLogId,
            UUID workoutItemId,
            UUID exerciseId,
            int setNumber,
            SetMode setMode,
            Integer repsCompleted,
            BigDecimal weightUsed,
            Integer workSecondsActual,
            Integer restSecondsActual,
            Integer intraRestSecondsActual,
            Integer clustersCompleted,
            String notes,
            Instant now
    ) {
        return record(
                trainingLogId,
                workoutItemId,
                exerciseId,
                setNumber,
                setMode,
                TrainingTechnique.STRAIGHT_SETS,
                repsCompleted,
                weightUsed,
                workSecondsActual,
                restSecondsActual,
                intraRestSecondsActual,
                clustersCompleted,
                true,
                null,
                notes,
                now
        );
    }

    public static WorkoutSetLog record(
            UUID trainingLogId,
            UUID workoutItemId,
            UUID exerciseId,
            int setNumber,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            Integer repsCompleted,
            BigDecimal weightUsed,
            Integer workSecondsActual,
            Integer restSecondsActual,
            Integer intraRestSecondsActual,
            Integer clustersCompleted,
            Boolean completedToEnd,
            Integer rpe,
            String notes,
            Instant now
    ) {
        return new WorkoutSetLog(
                UUID.randomUUID(),
                trainingLogId,
                workoutItemId,
                exerciseId,
                setNumber,
                setMode,
                trainingTechnique != null ? trainingTechnique : TrainingTechnique.STRAIGHT_SETS,
                repsCompleted,
                weightUsed,
                workSecondsActual,
                restSecondsActual,
                intraRestSecondsActual,
                clustersCompleted,
                completedToEnd == null || completedToEnd,
                rpe,
                now,
                notes,
                now
        );
    }

    public UUID getId() {
        return id;
    }

    public UUID getTrainingLogId() {
        return trainingLogId;
    }

    public UUID getWorkoutItemId() {
        return workoutItemId;
    }

    public UUID getExerciseId() {
        return exerciseId;
    }

    public int getSetNumber() {
        return setNumber;
    }

    public SetMode getSetMode() {
        return setMode;
    }

    public TrainingTechnique getTrainingTechnique() {
        return trainingTechnique;
    }

    public Integer getRepsCompleted() {
        return repsCompleted;
    }

    public BigDecimal getWeightUsed() {
        return weightUsed;
    }

    public Integer getWorkSecondsActual() {
        return workSecondsActual;
    }

    public Integer getRestSecondsActual() {
        return restSecondsActual;
    }

    public Integer getIntraRestSecondsActual() {
        return intraRestSecondsActual;
    }

    public Integer getClustersCompleted() {
        return clustersCompleted;
    }

    public boolean isCompletedToEnd() {
        return completedToEnd;
    }

    public Integer getRpe() {
        return rpe;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
