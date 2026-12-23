package com.fitraa.domain.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.util.Locale;

public enum SoundProfile {
    TACTICAL_BEEP,
    BOXING_BELL,
    CLEAN_DIGITAL,
    DEEP_PULSE,
    SOFT_CHIME,
    GYM_WHISTLE,
    CYBER_SYNTH,
    ZEN_GONG;

    @JsonCreator
    public static SoundProfile fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return TACTICAL_BEEP;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "TACTICAL_BEEP", "CLASSIC" -> TACTICAL_BEEP;
            case "BOXING_BELL" -> BOXING_BELL;
            case "CLEAN_DIGITAL", "DIGITAL_PRO" -> CLEAN_DIGITAL;
            case "DEEP_PULSE" -> DEEP_PULSE;
            case "SOFT_CHIME" -> SOFT_CHIME;
            case "GYM_WHISTLE", "WHISTLE" -> GYM_WHISTLE;
            case "CYBER_SYNTH" -> CYBER_SYNTH;
            case "ZEN_GONG" -> ZEN_GONG;
            default -> throw new IllegalArgumentException("Unknown sound profile: " + raw);
        };
    }
}
