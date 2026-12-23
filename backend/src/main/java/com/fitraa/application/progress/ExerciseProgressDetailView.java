package com.fitraa.application.progress;

import com.fitraa.domain.engine.LoadSafetyEvaluator.LoadSafetyProfile;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ExerciseProgressDetailView(
        UUID exerciseId,
        String namePt,
        String bodyPart,
        String targetMuscle,
        String equipment,
        String mediaUrl,
        int sessionsCount,
        int totalSets,
        BigDecimal personalRecordWeight,
        BigDecimal bestEstimated1Rm,
        BigDecimal lastWeight,
        Integer lastReps,
        boolean lastCompletedToEnd,
        BigDecimal completionToEndRatePct,
        BigDecimal weightProgressionDelta,
        BigDecimal weightProgressionPct,
        LoadSafetyProfile loadSafety,
        ExerciseCoachRecommendation coachRecommendation,
        List<ExerciseSetHistoryEntryView> history,
        List<ExerciseSessionTrendPointView> sessionTrend
) {
}
