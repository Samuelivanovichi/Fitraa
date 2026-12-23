package com.fitraa.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SharedSplitSnapshot(
        String name,
        String description,
        SplitType splitType,
        int daysPerWeek,
        List<SharedDaySnapshot> days
) {
    public SharedSplitSnapshot {
        days = days == null ? List.of() : List.copyOf(days);
    }

    public record SharedDaySnapshot(
            int dayOfWeek,
            String name,
            boolean restDay,
            String notes,
            List<SharedItemSnapshot> items
    ) {
        public SharedDaySnapshot {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    public record SharedItemSnapshot(
            UUID exerciseId,
            int orderIndex,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            String cadence,
            String supersetGroup,
            int setsCount,
            String repsTarget,
            Integer workSeconds,
            int restSeconds,
            Integer intraRestSeconds,
            Integer clustersPerSet,
            BigDecimal targetWeight,
            String notes
    ) {
    }
}
