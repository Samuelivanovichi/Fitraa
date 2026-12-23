package com.fitraa.web.share;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record ImportSharedWorkoutRequest(
        @Size(max = 120, message = "Nome da rotina deve ter no máximo 120 caracteres.")
        String customName,

        Boolean activate,

        @Min(value = 2020, message = "Ano do calendário deve ser no mínimo 2020.")
        @Max(value = 2100, message = "Ano do calendário deve ser no máximo 2100.")
        Integer calendarYear
) {
    public boolean resolveActivate() {
        return Boolean.TRUE.equals(activate);
    }
}
