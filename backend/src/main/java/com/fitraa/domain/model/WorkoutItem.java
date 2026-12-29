package com.fitraa.domain.model;

import com.fitraa.domain.exception.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class WorkoutItem {

    private final UUID id;
    private final UUID splitDayId;
    private UUID exerciseId;
    private int orderIndex;
    private SetMode setMode;
    private TrainingTechnique trainingTechnique;
    private WorkoutItemRole itemRole;
    private String cadence;
    private String supersetGroup;
    private int setsCount;
    private String repsTarget;
    private Integer workSeconds;
    private int restSeconds;
    private Integer intraRestSeconds;
    private Integer clustersPerSet;
    private BigDecimal targetWeight;
    private String notes;
    private final Instant createdAt;
    private Instant updatedAt;

    public WorkoutItem(
            UUID id,
            UUID splitDayId,
            UUID exerciseId,
            int orderIndex,
            SetMode setMode,
            int setsCount,
            String repsTarget,
            Integer workSeconds,
            int restSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet,
            BigDecimal targetWeight,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id,
                splitDayId,
                exerciseId,
                orderIndex,
                setMode,
                TrainingTechnique.STRAIGHT_SETS,
                null,
                null,
                setsCount,
                repsTarget,
                workSeconds,
                restSeconds,
                intraRestSeconds,
                clustersPerSet,
                targetWeight,
                notes,
                createdAt,
                updatedAt
        );
    }

    public WorkoutItem(
            UUID id,
            UUID splitDayId,
            UUID exerciseId,
            int orderIndex,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            String cadence,
            String supersetGroup,
            int setsCount,
            String repsTarget,
            Integer workSeconds,
            int restSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet,
            BigDecimal targetWeight,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.splitDayId = Objects.requireNonNull(splitDayId, "splitDayId must not be null");
        this.exerciseId = Objects.requireNonNull(exerciseId, "exerciseId must not be null");
        this.orderIndex = requireNonNegative(orderIndex, "orderIndex");
        this.setMode = Objects.requireNonNull(setMode, "setMode must not be null");
        this.trainingTechnique = trainingTechnique != null ? trainingTechnique : TrainingTechnique.STRAIGHT_SETS;
        this.itemRole = WorkoutItemRole.resolve(null, notes);
        this.cadence = validateOptionalLength(cadence, 20, "cadence");
        this.supersetGroup = validateOptionalLength(supersetGroup, 20, "supersetGroup");
        this.setsCount = requireRange(setsCount, 1, 30, "setsCount");
        this.repsTarget = requireValidRepsTarget(repsTarget);
        this.workSeconds = validateOptionalRange(workSeconds, 5, 3600, "workSeconds");
        this.restSeconds = requireRange(restSeconds, 0, 1800, "restSeconds");
        this.intraRestSeconds = validateOptionalRange(intraRestSeconds, 5, 300, "intraRestSeconds");
        this.clustersPerSet = validateOptionalRange(clustersPerSet, 2, 10, "clustersPerSet");
        this.targetWeight = validateOptionalWeight(targetWeight);
        this.notes = normalizeOptional(notes);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");

        validateSetModeRules(this.setMode, this.workSeconds, this.intraRestSeconds, this.clustersPerSet);
    }

    public static WorkoutItem createNew(
            UUID splitDayId,
            UUID exerciseId,
            int orderIndex,
            SetMode setMode,
            int setsCount,
            String repsTarget,
            Integer workSeconds,
            int restSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet,
            BigDecimal targetWeight,
            String notes,
            Instant now
    ) {
        return createNew(
                splitDayId,
                exerciseId,
                orderIndex,
                setMode,
                TrainingTechnique.STRAIGHT_SETS,
                null,
                null,
                setsCount,
                repsTarget,
                workSeconds,
                restSeconds,
                intraRestSeconds,
                clustersPerSet,
                targetWeight,
                notes,
                now
        );
    }

    public static WorkoutItem createNew(
            UUID splitDayId,
            UUID exerciseId,
            int orderIndex,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            String cadence,
            String supersetGroup,
            int setsCount,
            String repsTarget,
            Integer workSeconds,
            int restSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet,
            BigDecimal targetWeight,
            String notes,
            Instant now
    ) {
        return new WorkoutItem(
                UUID.randomUUID(),
                splitDayId,
                exerciseId,
                orderIndex,
                setMode != null ? setMode : SetMode.STANDARD,
                trainingTechnique != null ? trainingTechnique : TrainingTechnique.STRAIGHT_SETS,
                cadence,
                supersetGroup,
                setsCount,
                repsTarget,
                workSeconds,
                restSeconds,
                intraRestSeconds,
                clustersPerSet,
                targetWeight,
                notes,
                now,
                now
        );
    }

    public void updateConfiguration(
            UUID exerciseId,
            SetMode setMode,
            int setsCount,
            String repsTarget,
            Integer workSeconds,
            int restSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet,
            BigDecimal targetWeight,
            String notes,
            Instant now
    ) {
        updateConfiguration(
                exerciseId,
                setMode,
                this.trainingTechnique,
                this.cadence,
                this.supersetGroup,
                setsCount,
                repsTarget,
                workSeconds,
                restSeconds,
                intraRestSeconds,
                clustersPerSet,
                targetWeight,
                notes,
                now
        );
    }

    public void updateConfiguration(
            UUID exerciseId,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            String cadence,
            String supersetGroup,
            int setsCount,
            String repsTarget,
            Integer workSeconds,
            int restSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet,
            BigDecimal targetWeight,
            String notes,
            Instant now
    ) {
        SetMode resolvedMode = Objects.requireNonNull(setMode, "setMode must not be null");
        Integer validatedWork = validateOptionalRange(workSeconds, 5, 3600, "workSeconds");
        Integer validatedIntra = validateOptionalRange(intraRestSeconds, 5, 300, "intraRestSeconds");
        Integer validatedClusters = validateOptionalRange(clustersPerSet, 2, 10, "clustersPerSet");
        String validatedCadence = validateOptionalLength(cadence, 20, "cadence");
        String validatedSuperset = validateOptionalLength(supersetGroup, 20, "supersetGroup");

        validateSetModeRules(resolvedMode, validatedWork, validatedIntra, validatedClusters);

        this.exerciseId = Objects.requireNonNull(exerciseId, "exerciseId must not be null");
        this.setMode = resolvedMode;
        this.trainingTechnique = trainingTechnique != null ? trainingTechnique : TrainingTechnique.STRAIGHT_SETS;
        this.cadence = validatedCadence;
        this.supersetGroup = validatedSuperset;
        this.setsCount = requireRange(setsCount, 1, 30, "setsCount");
        this.repsTarget = requireValidRepsTarget(repsTarget);
        this.workSeconds = validatedWork;
        this.restSeconds = requireRange(restSeconds, 0, 1800, "restSeconds");
        this.intraRestSeconds = validatedIntra;
        this.clustersPerSet = validatedClusters;
        this.targetWeight = validateOptionalWeight(targetWeight);
        this.notes = normalizeOptional(notes);
        this.itemRole = WorkoutItemRole.resolve(this.itemRole, this.notes);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void updateItemRole(WorkoutItemRole role, Instant now) {
        this.itemRole = WorkoutItemRole.resolve(role, this.notes);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void restoreItemRole(WorkoutItemRole role) {
        this.itemRole = WorkoutItemRole.resolve(role, this.notes);
    }

    public void updateOrderIndex(int newOrderIndex, Instant now) {
        this.orderIndex = requireNonNegative(newOrderIndex, "orderIndex");
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static void validateSetModeRules(
            SetMode mode,
            Integer workSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet
    ) {
        switch (mode) {
            case CLUSTER -> {
                if (clustersPerSet == null || clustersPerSet < 2) {
                    throw new BusinessRuleException(
                            "invalid-cluster-config",
                            "Modo CLUSTER exige clustersPerSet entre 2 e 10."
                    );
                }
                if (intraRestSeconds == null) {
                    throw new BusinessRuleException(
                            "invalid-cluster-config",
                            "Modo CLUSTER exige intraRestSeconds (microdescanso entre 5 e 300s)."
                    );
                }
            }
            case REST_PAUSE -> {
                if (intraRestSeconds == null) {
                    throw new BusinessRuleException(
                            "invalid-rest-pause-config",
                            "Modo REST_PAUSE exige intraRestSeconds (pausa curta entre 5 e 300s)."
                    );
                }
            }
            case EMOM, AMRAP -> {
                if (workSeconds == null) {
                    throw new BusinessRuleException(
                            "invalid-timed-set-config",
                            "Modo " + mode + " exige workSeconds (tempo de execução entre 5 e 3600s)."
                    );
                }
            }
            case STANDARD, DROPSET, CUSTOM -> {
                // Flexible configuration
            }
        }
    }

    private static int requireNonNegative(int value, String field) {
        if (value < 0) {
            throw new BusinessRuleException("invalid-workout-item", field + " não pode ser negativo.");
        }
        return value;
    }

    private static int requireRange(int value, int min, int max, String field) {
        if (value < min || value > max) {
            throw new BusinessRuleException("invalid-workout-item", field + " deve estar entre " + min + " e " + max + ".");
        }
        return value;
    }

    private static Integer validateOptionalRange(Integer value, int min, int max, String field) {
        if (value == null) {
            return null;
        }
        return requireRange(value, min, max, field);
    }

    private static String validateOptionalLength(String raw, int maxLen, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new BusinessRuleException("invalid-workout-item", field + " deve ter no máximo " + maxLen + " caracteres.");
        }
        return trimmed;
    }

    private static BigDecimal validateOptionalWeight(BigDecimal weight) {
        if (weight == null) {
            return null;
        }
        if (weight.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("invalid-workout-item", "targetWeight não pode ser negativo.");
        }
        return weight;
    }

    private static String requireValidRepsTarget(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException("invalid-workout-item", "repsTarget é obrigatório.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 30) {
            throw new BusinessRuleException("invalid-workout-item", "repsTarget deve ter no máximo 30 caracteres.");
        }
        return trimmed;
    }

    private static String normalizeOptional(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim();
    }

    public UUID getId() {
        return id;
    }

    public UUID getSplitDayId() {
        return splitDayId;
    }

    public UUID getExerciseId() {
        return exerciseId;
    }

    public int getOrderIndex() {
        return orderIndex;
    }

    public SetMode getSetMode() {
        return setMode;
    }

    public TrainingTechnique getTrainingTechnique() {
        return trainingTechnique;
    }

    public WorkoutItemRole getItemRole() {
        return itemRole != null ? itemRole : WorkoutItemRole.MAIN;
    }

    public String getCadence() {
        return cadence;
    }

    public String getSupersetGroup() {
        return supersetGroup;
    }

    public int getSetsCount() {
        return setsCount;
    }

    public String getRepsTarget() {
        return repsTarget;
    }

    public Integer getWorkSeconds() {
        return workSeconds;
    }

    public int getRestSeconds() {
        return restSeconds;
    }

    public Integer getIntraRestSeconds() {
        return intraRestSeconds;
    }

    public Integer getClustersPerSet() {
        return clustersPerSet;
    }

    public BigDecimal getTargetWeight() {
        return targetWeight;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
