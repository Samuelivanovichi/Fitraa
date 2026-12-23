package com.fitraa.application.ailocal;

import com.fitraa.application.calendar.AnnualCalendarView;
import com.fitraa.application.routine.WorkoutSplitDetailView;

public record LocalAiAppliedPlanView(
        WorkoutSplitDetailView split,
        AnnualCalendarView calendar
) {
}
