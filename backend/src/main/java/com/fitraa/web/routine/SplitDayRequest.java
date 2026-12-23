package com.fitraa.web.routine;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SplitDayRequest(
        @Min(value = 1, message = "dayOfWeek deve estar entre 1 e 7.")
        @Max(value = 7, message = "dayOfWeek deve estar entre 1 e 7.")
        int dayOfWeek,

        @NotBlank(message = "Nome do dia é obrigatório.")
        @Size(max = 120, message = "Nome do dia deve ter no máximo 120 caracteres.")
        String name,

        boolean restDay,

        @Size(max = 1000, message = "notes deve ter no máximo 1000 caracteres.")
        String notes,

        @Valid
        List<WorkoutItemRequest> items
) {
}
