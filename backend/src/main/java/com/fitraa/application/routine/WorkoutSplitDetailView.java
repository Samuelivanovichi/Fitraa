package com.fitraa.application.routine;

import com.fitraa.domain.model.SplitType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record WorkoutSplitDetailView(
        UUID id,
        String name,
        String description,
        SplitType splitType,
        int daysPerWeek,
        boolean active,
        boolean generatedByLocalAi,
        String aiRationale,
        Instant createdAt,
        Instant updatedAt,
        List<SplitDayView> days
) {
}
