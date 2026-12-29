package com.fitraa.web.routine;

import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutItemRole;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record WorkoutItemRequest(
        @NotNull(message = "exerciseId é obrigatório.")
        UUID exerciseId,

        @NotNull(message = "setMode é obrigatório.")
        SetMode setMode,

        TrainingTechnique trainingTechnique,

        WorkoutItemRole itemRole,

        @Size(max = 20, message = "cadence deve ter no máximo 20 caracteres.")
        String cadence,

        @Size(max = 20, message = "supersetGroup deve ter no máximo 20 caracteres.")
        String supersetGroup,

        @Min(value = 1, message = "setsCount deve ser no mínimo 1.")
        @Max(value = 30, message = "setsCount deve ser no máximo 30.")
        int setsCount,

        @NotBlank(message = "repsTarget é obrigatório.")
        @Size(max = 30, message = "repsTarget deve ter no máximo 30 caracteres.")
        String repsTarget,

        @Min(value = 5, message = "workSeconds deve ser no mínimo 5.")
        @Max(value = 3600, message = "workSeconds deve ser no máximo 3600.")
        Integer workSeconds,

        @Min(value = 0, message = "restSeconds deve ser >= 0.")
        @Max(value = 1800, message = "restSeconds deve ser <= 1800.")
        int restSeconds,

        @Min(value = 5, message = "intraRestSeconds deve ser no mínimo 5.")
        @Max(value = 300, message = "intraRestSeconds deve ser no máximo 300.")
        Integer intraRestSeconds,

        @Min(value = 2, message = "clustersPerSet deve ser no mínimo 2.")
        @Max(value = 10, message = "clustersPerSet deve ser no máximo 10.")
        Integer clustersPerSet,

        @DecimalMin(value = "0.00", message = "targetWeight não pode ser negativo.")
        @Digits(integer = 4, fraction = 2, message = "targetWeight inválido.")
        BigDecimal targetWeight,

        @Size(max = 1000, message = "notes deve ter no máximo 1000 caracteres.")
        String notes
) {
    public TrainingTechnique resolveTrainingTechnique() {
        return trainingTechnique != null ? trainingTechnique : TrainingTechnique.STRAIGHT_SETS;
    }

    public WorkoutItemRole resolveItemRole() {
        return WorkoutItemRole.resolve(itemRole, notes);
    }
}
