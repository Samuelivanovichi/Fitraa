package com.fitraa.application.progress;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TrackedExerciseSummaryView(
        UUID exerciseId,
        String namePt,
        String bodyPart,
        String targetMuscle,
        String equipment,
        String mediaUrl,
        int sessionsCount,
        int totalSets,
        BigDecimal lastWeight,
        BigDecimal bestWeight,
        BigDecimal bestEstimated1Rm,
        Integer lastReps,
        boolean lastCompletedToEnd,
        BigDecimal completionToEndRatePct,
        BigDecimal weightProgressionPct,
        Instant lastPerformedAt
) {
}
