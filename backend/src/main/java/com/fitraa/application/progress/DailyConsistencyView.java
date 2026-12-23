package com.fitraa.application.progress;

import java.time.LocalDate;

public record DailyConsistencyView(
        LocalDate date,
        int dayOfMonth,
        int dayOfWeek,
        String status,
        String workoutLabel,
        int setsCompleted,
        int exercisesExecuted,
        boolean trainingDay,
        Integer durationMinutes
) {
}
