package com.fitraa.application.progress;

import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ExerciseSetHistoryEntryView(
        UUID setLogId,
        UUID trainingLogId,
        LocalDate date,
        int setNumber,
        SetMode setMode,
        TrainingTechnique trainingTechnique,
        BigDecimal weightUsed,
        Integer repsCompleted,
        boolean completedToEnd,
        Integer rpe,
        BigDecimal estimated1Rm,
        BigDecimal volume,
        Integer workSecondsActual,
        Integer restSecondsActual,
        Instant completedAt,
        String notes
) {
}
