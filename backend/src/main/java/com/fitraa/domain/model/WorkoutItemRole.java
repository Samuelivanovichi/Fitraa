package com.fitraa.domain.model;

import java.util.Locale;

/**
 * Functional role of an exercise within a training day.
 * Supports both AI-prescribed and manually-classified warm-ups and mobility drills.
 */
public enum WorkoutItemRole {
    MAIN,
    WARMUP,
    MOBILITY;

    public static WorkoutItemRole resolve(WorkoutItemRole explicit, String notes) {
        if (explicit != null) {
            return explicit;
        }
        if (notes != null && !notes.isBlank()) {
            String low = notes.toLowerCase(Locale.ROOT);
            if (low.startsWith("aquecimento fisioterap")
                    || low.startsWith("mobilidade")
                    || low.contains("proteger a articulação")
                    || low.contains("perfil articular")
                    || (low.startsWith("aquecimento") && low.contains("mobilidade"))) {
                return MOBILITY;
            }
            if (low.startsWith("aquecimento") || low.startsWith("warm-up") || low.startsWith("calentamiento")) {
                return WARMUP;
            }
        }
        return MAIN;
    }
}
