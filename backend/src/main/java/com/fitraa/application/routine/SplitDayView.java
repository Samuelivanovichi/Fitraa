package com.fitraa.application.routine;

import java.util.List;
import java.util.UUID;

public record SplitDayView(
        UUID id,
        int dayOfWeek,
        String name,
        boolean restDay,
        String notes,
        List<WorkoutItemView> items
) {
}
