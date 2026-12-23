package com.fitraa.application.calendar;

import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingSessionMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CalendarDayView(
        LocalDate date,
        int dayOfWeek,
        UUID logId,
        TrainingLogStatus status,
        UUID workoutSplitId,
        UUID splitDayId,
        String splitDayName,
        Instant completedAt,
        Integer durationSeconds,
        boolean holiday,
        String holidayName,
        boolean gymTypicallyClosed,
        boolean rescheduled,
        String rescheduledNote,
        TrainingSessionMode sessionMode
) {
}
