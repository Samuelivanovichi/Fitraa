package com.fitraa.web.workout;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record CompleteWorkoutRequest(
        @Min(value = 0, message = "durationSeconds não pode ser negativo.")
        Integer durationSeconds,

        @Size(max = 1000, message = "notes deve ter no máximo 1000 caracteres.")
        String notes
) {
}
