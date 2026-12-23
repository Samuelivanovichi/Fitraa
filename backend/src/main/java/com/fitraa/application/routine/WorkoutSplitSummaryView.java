package com.fitraa.application.routine;

import com.fitraa.domain.model.SplitType;
import java.time.Instant;
import java.util.UUID;

public record WorkoutSplitSummaryView(
        UUID id,
        String name,
        String description,
        SplitType splitType,
        int daysPerWeek,
        boolean active,
        boolean generatedByLocalAi,
        int trainingDaysCount,
        int restDaysCount,
        Instant createdAt,
        Instant updatedAt
) {
}
