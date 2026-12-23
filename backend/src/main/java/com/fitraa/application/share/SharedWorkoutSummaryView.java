package com.fitraa.application.share;

import com.fitraa.domain.model.SplitType;
import java.time.Instant;
import java.util.UUID;

public record SharedWorkoutSummaryView(
        UUID id,
        String shareCode,
        UUID sourceSplitId,
        String creatorDisplayName,
        String splitName,
        SplitType splitType,
        int daysPerWeek,
        int importCount,
        boolean active,
        Instant createdAt
) {
}
