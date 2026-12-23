package com.fitraa.application.workout;

import java.math.BigDecimal;
import java.util.UUID;

public record WorkoutItemLogSummaryView(
        UUID workoutItemId,
        UUID exerciseId,
        String exerciseNamePt,
        String exerciseNameEn,
        String exerciseNameEs,
        int loggedSetsCount,
        BigDecimal maxWeightUsed,
        int totalRepsDone,
        BigDecimal totalVolume
) {
}
