package com.fitraa.domain.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Locale;

public enum ThemePreset {
    DEFAULT,
    IMPERIAL_SALON,
    EMERALD_REALM,
    DEEP_ABYSS,
    DESERT_ALCHEMY,
    TIME_LABYRINTH,
    REACTOR_ZONE,
    SCARLET_DOMAIN,
    PHANTOM_VIOLET,
    STEEL_AURA,
    STELLAR_GOLD,
    URBAN_WEB,
    NOCTURNE_VELVET,
    GILDED_ROSE;

    @JsonCreator
    public static ThemePreset fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if ("IRON_ECLIPSE".equals(normalized)) {
            return DEFAULT;
        }
        return ThemePreset.valueOf(normalized);
    }
}
