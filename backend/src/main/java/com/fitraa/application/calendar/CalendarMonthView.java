package com.fitraa.application.calendar;

import java.util.List;

public record CalendarMonthView(
        int month,
        int plannedCount,
        int completedCount,
        int skippedCount,
        int restCount,
        List<CalendarDayView> days
) {
}
