package com.fitraa.domain.engine;

import com.fitraa.domain.model.SplitType;
import java.math.BigDecimal;
import java.util.List;

public record GeneratedWorkoutPlan(
        String name,
        String description,
        SplitType splitType,
        int daysPerWeek,
        int estimatedSessionMinutes,
        BigDecimal bmi,
        String rationale,
        List<GeneratedDay> days
) {
    public GeneratedWorkoutPlan {
        days = days == null ? List.of() : List.copyOf(days);
    }
}
