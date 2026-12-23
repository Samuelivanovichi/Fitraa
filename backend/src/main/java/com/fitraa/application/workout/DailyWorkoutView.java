package com.fitraa.application.workout;

import com.fitraa.application.routine.WorkoutItemView;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingSessionMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DailyWorkoutView(
        UUID logId,
        LocalDate date,
        int dayOfWeek,
        TrainingLogStatus status,
        UUID workoutSplitId,
        String splitName,
        UUID splitDayId,
        String splitDayName,
        boolean restDay,
        Instant startedAt,
        Instant completedAt,
        Integer durationSeconds,
        Integer durationMinutes,
        int currentStreakDays,
        boolean streakAtRisk,
        String notes,
        TrainingSessionMode sessionMode,
        boolean holiday,
        String holidayName,
        boolean rescheduled,
        String rescheduledNote,
        int completedExercisesCount,
        int minExercisesToComplete,
        boolean canCompleteWorkout,
        BigDecimal totalVolumeLifted,
        List<WorkoutItemView> items,
        List<WorkoutSetLogView> completedSets,
        List<WorkoutItemLogSummaryView> itemSummaries,
        SystemicCoachOverview coachSummary,
        List<ExerciseCoachRecommendation> coachRecommendations
) {
}
