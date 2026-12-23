"use client";

import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { setApiLanguage } from "@/lib/api/client";
import { profileApi } from "@/lib/api/endpoints";
import { translate, type TranslationKey } from "@/lib/i18n/translations";
import {
  type AppLanguage,
  DEFAULT_LANGUAGE,
  normalizeLanguage,
} from "@/lib/i18n/types";
import { useAuth } from "./AuthContext";

const STORAGE_KEY = "fitraa-lang";

interface LanguageContextValue {
  language: AppLanguage;
  setLanguage: (
    lang: AppLanguage,
    persistToServer?: boolean
  ) => Promise<void>;
  t: (
    key: TranslationKey,
    params?: Record<string, string | number>
  ) => string;
}

const LanguageContext = createContext<LanguageContextValue | null>(null);

function readStoredLanguage(): AppLanguage {
  if (typeof window === "undefined") return DEFAULT_LANGUAGE;
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    return raw ? normalizeLanguage(raw) : DEFAULT_LANGUAGE;
  } catch {
    return DEFAULT_LANGUAGE;
  }
}

function applyLanguageSideEffects(lang: AppLanguage): void {
  setApiLanguage(lang);
  if (typeof document !== "undefined") {
    document.documentElement.lang = lang;
  }
  if (typeof window !== "undefined") {
    try {
      window.localStorage.setItem(STORAGE_KEY, lang);
    } catch {
      // Ignore storage quota or private mode failures
    }
  }
}

export function LanguageProvider({ children }: { children: React.ReactNode }) {
  const { user, isAuthenticated, setUser } = useAuth();
  const [language, setLanguageState] = useState<AppLanguage>(DEFAULT_LANGUAGE);
  const syncedUserRef = useRef<string | null>(null);

  // Hydrate from localStorage on client mount
  useEffect(() => {
    const stored = readStoredLanguage();
    setLanguageState(stored);
    applyLanguageSideEffects(stored);
  }, []);

  // Synchronize with authenticated user.language on auth load / user switch
  useEffect(() => {
    if (!user) {
      syncedUserRef.current = null;
      return;
    }
    const syncKey = `${user.id}:${user.language ?? ""}`;
    if (user.language && syncedUserRef.current !== syncKey) {
      syncedUserRef.current = syncKey;
      const normalized = normalizeLanguage(user.language);
      setLanguageState(normalized);
      applyLanguageSideEffects(normalized);
    }
  }, [user]);

  const setLanguage = useCallback(
    async (next: AppLanguage, persistToServer = false) => {
      const normalized = normalizeLanguage(next);
      setLanguageState(normalized);
      applyLanguageSideEffects(normalized);

      if (persistToServer && isAuthenticated) {
        if (user) {
          syncedUserRef.current = `${user.id}:${normalized}`;
        }
        try {
          const updated = await profileApi.updateMe({ language: normalized });
          setUser(updated);
        } catch {
          // Keep optimistic local switch; caller can inspect or retry if needed
        }
      }
    },
    [isAuthenticated, user, setUser]
  );

  const t = useCallback(
    (key: TranslationKey, params?: Record<string, string | number>) =>
      translate(language, key, params),
    [language]
  );

  const value = useMemo<LanguageContextValue>(
    () => ({ language, setLanguage, t }),
    [language, setLanguage, t]
  );

  return (
    <LanguageContext.Provider value={value}>
      {children}
    </LanguageContext.Provider>
  );
}

export function useLanguage(): LanguageContextValue {
  const ctx = useContext(LanguageContext);
  if (!ctx) {
    throw new Error("useLanguage must be used inside LanguageProvider.");
  }
  return ctx;
}
