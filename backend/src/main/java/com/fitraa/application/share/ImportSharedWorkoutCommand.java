package com.fitraa.application.share;

public record ImportSharedWorkoutCommand(
        String customName,
        boolean activate,
        Integer calendarYear
) {
}
