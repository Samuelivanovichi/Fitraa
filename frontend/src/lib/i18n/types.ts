export type AppLanguage = "pt-BR" | "en" | "es";

export const DEFAULT_LANGUAGE: AppLanguage = "pt-BR";

export const SUPPORTED_LANGUAGES: readonly AppLanguage[] = [
  "pt-BR",
  "en",
  "es",
] as const;

export const LANGUAGE_META: Record<
  AppLanguage,
  { code: AppLanguage; shortLabel: string; nativeLabel: string; locale: string }
> = {
  "pt-BR": {
    code: "pt-BR",
    shortLabel: "PT",
    nativeLabel: "Português (BR)",
    locale: "pt-BR",
  },
  en: {
    code: "en",
    shortLabel: "EN",
    nativeLabel: "English",
    locale: "en-US",
  },
  es: {
    code: "es",
    shortLabel: "ES",
    nativeLabel: "Español",
    locale: "es-ES",
  },
};

export function normalizeLanguage(
  raw: string | null | undefined
): AppLanguage {
  if (!raw) return DEFAULT_LANGUAGE;
  const cleaned = raw.trim().toLowerCase();
  if (cleaned === "pt-br" || cleaned === "pt" || cleaned.startsWith("pt-")) {
    return "pt-BR";
  }
  if (cleaned === "en" || cleaned.startsWith("en-")) {
    return "en";
  }
  if (cleaned === "es" || cleaned.startsWith("es-")) {
    return "es";
  }
  return DEFAULT_LANGUAGE;
}
