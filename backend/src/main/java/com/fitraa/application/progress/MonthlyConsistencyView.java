package com.fitraa.application.progress;

import java.math.BigDecimal;

public record MonthlyConsistencyView(
        int month,
        int planned,
        int completed,
        int skipped,
        int rest,
        BigDecimal adherencePercent
) {
}
