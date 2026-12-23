package com.fitraa.web.progress;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record EvaluateLoadRequest(
        @NotNull(message = "Carga é obrigatória.")
        @DecimalMin(value = "0.0", message = "Carga não pode ser negativa.")
        @DecimalMax(value = "2000.0", message = "Carga excede o limite suportado.")
        BigDecimal weight
) {
}
