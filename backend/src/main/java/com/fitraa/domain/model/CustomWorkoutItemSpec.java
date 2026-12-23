package com.fitraa.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Snapshot/specification of a single exercise inside a daily HOME_CALISTHENICS
 * or CUSTOM_AI_DAY session stored in training_logs.custom_items_json.
 */
public record CustomWorkoutItemSpec(
        UUID itemId,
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
        String originalExerciseName
) {
}
