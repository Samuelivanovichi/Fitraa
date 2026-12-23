package com.fitraa.web.routine;

import com.fitraa.domain.model.SplitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateSplitRequest(
        @NotBlank(message = "Nome da rotina é obrigatório.")
        @Size(max = 120, message = "Nome da rotina deve ter no máximo 120 caracteres.")
        String name,

        @Size(max = 1000, message = "Descrição deve ter no máximo 1000 caracteres.")
        String description,

        @NotNull(message = "splitType é obrigatório.")
        SplitType splitType,

        @Min(value = 1, message = "daysPerWeek deve estar entre 1 e 7.")
        @Max(value = 7, message = "daysPerWeek deve estar entre 1 e 7.")
        int daysPerWeek,

        boolean activate,

        @Valid
        List<SplitDayRequest> days
) {
}
