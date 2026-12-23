package com.fitraa.application.progress;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExerciseSessionTrendPointView(
        LocalDate date,
        BigDecimal maxWeight,
        BigDecimal bestEstimated1Rm,
        BigDecimal totalVolume,
        int totalReps,
        boolean allCompletedToEnd
) {
}
