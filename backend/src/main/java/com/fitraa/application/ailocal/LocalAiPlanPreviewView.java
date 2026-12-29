package com.fitraa.application.ailocal;

import com.fitraa.application.routine.WorkoutItemView;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutItemRole;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record LocalAiPlanPreviewView(
        String name,
        String description,
        SplitType splitType,
        int daysPerWeek,
        int estimatedSessionMinutes,
        BigDecimal bmi,
        String rationale,
        List<PreviewDayView> days
) {
    public record PreviewDayView(
            int dayOfWeek,
            String name,
            boolean restDay,
            String notes,
            int estimatedMinutes,
            List<PreviewItemView> items
    ) {
    }

    public record PreviewItemView(
            UUID exerciseId,
            int orderIndex,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            WorkoutItemRole itemRole,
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
