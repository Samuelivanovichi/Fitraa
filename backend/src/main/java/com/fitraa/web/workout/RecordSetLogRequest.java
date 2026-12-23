package com.fitraa.web.workout;

import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record RecordSetLogRequest(
        UUID workoutItemId,

        @NotNull(message = "exerciseId é obrigatório.")
        UUID exerciseId,

        @Min(value = 1, message = "setNumber deve estar entre 1 e 50.")
        @Max(value = 50, message = "setNumber deve estar entre 1 e 50.")
        int setNumber,

        SetMode setMode,

        TrainingTechnique trainingTechnique,

        @Min(value = 0, message = "repsCompleted não pode ser negativo.")
        @Max(value = 1000, message = "repsCompleted inválido.")
        Integer repsCompleted,

        @DecimalMin(value = "0.00", message = "weightUsed não pode ser negativo.")
        @Digits(integer = 4, fraction = 2, message = "weightUsed inválido.")
        BigDecimal weightUsed,

        @Min(value = 0, message = "workSecondsActual não pode ser negativo.")
        @Max(value = 7200, message = "workSecondsActual inválido.")
        Integer workSecondsActual,

        @Min(value = 0, message = "restSecondsActual não pode ser negativo.")
        @Max(value = 7200, message = "restSecondsActual inválido.")
        Integer restSecondsActual,

        @Min(value = 0, message = "intraRestSecondsActual não pode ser negativo.")
        @Max(value = 1800, message = "intraRestSecondsActual inválido.")
        Integer intraRestSecondsActual,

        @Min(value = 1, message = "clustersCompleted deve ser >= 1.")
        @Max(value = 50, message = "clustersCompleted inválido.")
        Integer clustersCompleted,

        Boolean completedToEnd,

        @Min(value = 1, message = "rpe deve estar entre 1 e 10.")
        @Max(value = 10, message = "rpe deve estar entre 1 e 10.")
        Integer rpe,

        @Size(max = 1000, message = "notes deve ter no máximo 1000 caracteres.")
        String notes
) {
    public TrainingTechnique resolveTrainingTechnique() {
        return trainingTechnique != null ? trainingTechnique : TrainingTechnique.STRAIGHT_SETS;
    }

    public boolean resolveCompletedToEnd() {
        return completedToEnd == null || completedToEnd;
    }
}
