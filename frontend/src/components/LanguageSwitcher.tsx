"use client";

import React from "react";
import { useLanguage } from "@/contexts/LanguageContext";
import {
  type AppLanguage,
  LANGUAGE_META,
  SUPPORTED_LANGUAGES,
} from "@/lib/i18n/types";

interface LanguageSwitcherProps {
  persistToServer?: boolean;
  className?: string;
}

export function LanguageSwitcher({
  persistToServer = false,
  className = "",
}: LanguageSwitcherProps) {
  const { language, setLanguage } = useLanguage();

  return (
    <div
      role="group"
      aria-label="Language"
      className={`inline-flex items-center rounded-xl border border-hairline-strong bg-elevated p-0.5 ${className}`}
    >
      {SUPPORTED_LANGUAGES.map((code: AppLanguage) => {
        const active = language === code;
        const meta = LANGUAGE_META[code];
        return (
          <button
            key={code}
            type="button"
            onClick={() => void setLanguage(code, persistToServer)}
            aria-pressed={active}
            title={meta.nativeLabel}
            className={`rounded-xl px-2 py-1 font-mono text-[10px] font-bold uppercase tracking-wider transition-colors ${
              active
                ? "bg-accent text-accent-fg"
                : "text-ink-muted hover:text-ink"
            }`}
          >
            {meta.shortLabel}
          </button>
        );
      })}
    </div>
  );
}
