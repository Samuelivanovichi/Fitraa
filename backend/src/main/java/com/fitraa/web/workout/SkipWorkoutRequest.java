package com.fitraa.web.workout;

import jakarta.validation.constraints.Size;

public record SkipWorkoutRequest(
        @Size(max = 1000, message = "notes deve ter no máximo 1000 caracteres.")
        String notes
) {
}
