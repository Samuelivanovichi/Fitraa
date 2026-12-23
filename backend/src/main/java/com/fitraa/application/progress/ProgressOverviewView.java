package com.fitraa.application.progress;

import java.math.BigDecimal;
import java.util.List;

public record ProgressOverviewView(
        int totalWorkoutsCompleted,
        int totalSetsCompleted,
        int totalRepsCompleted,
        BigDecimal totalVolumeLifted,
        BigDecimal completionToEndRatePct,
        int currentStreakDays,
        int longestStreakDays,
        int workoutsThisMonth,
        int workoutsThisYear,
        int selectedYear,
        int selectedMonth,
        List<MonthlyWorkoutCountView> monthlyWorkouts,
        List<MonthlyConsistencyView> monthlyConsistency,
        List<DailyConsistencyView> dailyConsistency,
        List<TrackedExerciseSummaryView> topProgressedExercises,
        List<TrackedExerciseSummaryView> trackedExercises
) {
}
