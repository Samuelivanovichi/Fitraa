package com.fitraa.application.calendar;

import java.util.List;
import java.util.UUID;

public record AnnualCalendarView(
        int year,
        UUID activeSplitId,
        String activeSplitName,
        int totalPlanned,
        int totalCompleted,
        int totalSkipped,
        int totalRest,
        List<CalendarMonthView> months
) {
}
