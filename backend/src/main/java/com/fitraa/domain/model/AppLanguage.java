package com.fitraa.domain.model;

import java.util.Locale;

public enum AppLanguage {
    PT_BR("pt-BR"),
    EN("en"),
    ES("es");

    private final String code;

    AppLanguage(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static AppLanguage fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return PT_BR;
        }
        String cleaned = raw.trim().toLowerCase(Locale.ROOT);
        // Support Accept-Language header lists such as "es-ES,es;q=0.9,en;q=0.8"
        int commaIdx = cleaned.indexOf(',');
        if (commaIdx > 0) {
            cleaned = cleaned.substring(0, commaIdx).trim();
        }
        int semiIdx = cleaned.indexOf(';');
        if (semiIdx > 0) {
            cleaned = cleaned.substring(0, semiIdx).trim();
        }
        cleaned = cleaned.replace('_', '-');
        if (cleaned.equals("en") || cleaned.startsWith("en-")) {
            return EN;
        }
        if (cleaned.equals("es") || cleaned.startsWith("es-")) {
            return ES;
        }
        if (cleaned.equals("pt") || cleaned.startsWith("pt-")) {
            return PT_BR;
        }
        return PT_BR;
    }

    public static String normalizeCodeOrDefault(String raw) {
        return fromCode(raw).code();
    }

    public static boolean isValidCode(String raw) {
        return "pt-BR".equals(raw) || "en".equals(raw) || "es".equals(raw);
    }
}
