package com.fitraa.application.share;

import com.fitraa.application.routine.WorkoutItemView;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.TrainingTechnique;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SharedWorkoutDetailView(
        UUID id,
        String shareCode,
        String creatorDisplayName,
        String splitName,
        String description,
        SplitType splitType,
        int daysPerWeek,
        int importCount,
        Instant createdAt,
        List<SharedDayView> days
) {
    public record SharedDayView(
            int dayOfWeek,
            String name,
            boolean restDay,
            String notes,
            List<SharedItemView> items
    ) {
    }

    public record SharedItemView(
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
            WorkoutItemView.ExerciseSnapshot exercise
    ) {
    }
}
