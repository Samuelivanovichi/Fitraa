import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";
import AsyncStorage from "@react-native-async-storage/async-storage";
import { buildThemePalette, type ThemePalette } from "../lib/format";
import { profileApi } from "../lib/endpoints";
import type { AccentColor, ThemeMode } from "../lib/types";
import { useAuth } from "./AuthContext";

const KEY_MODE = "fitraa_theme_mode_v2";
const KEY_ACCENT = "fitraa_accent_v2";
const KEY_SOUND = "fitraa_sound_enabled_v2";
const KEY_HAPTICS = "fitraa_haptics_enabled_v2";
const KEY_BAR_KG = "fitraa_barbell_kg_v2";

interface ThemeContextValue {
  mode: ThemeMode;
  accentColor: AccentColor;
  colors: ThemePalette;
  soundEnabled: boolean;
  hapticsEnabled: boolean;
  barbellWeightKg: 10 | 15 | 20;
  setMode: (mode: ThemeMode) => void;
  setAccentColor: (accent: AccentColor) => void;
  setSoundEnabled: (v: boolean) => void;
  setHapticsEnabled: (v: boolean) => void;
  setBarbellWeightKg: (kg: 10 | 15 | 20) => void;
}

const ThemeContext = createContext<ThemeContextValue | null>(null);

export function ThemeProvider({ children }: { children: React.ReactNode }) {
  const { user, setUser } = useAuth();
  const [mode, setModeState] = useState<ThemeMode>("DARK");
  const [accentColor, setAccentState] = useState<AccentColor>("CRIMSON");
  const [soundEnabled, setSoundState] = useState(true);
  const [hapticsEnabled, setHapticsState] = useState(true);
  const [barbellWeightKg, setBarbellState] = useState<10 | 15 | 20>(20);

  useEffect(() => {
    void (async () => {
      try {
        const [m, a, s, h, b] = await Promise.all([
          AsyncStorage.getItem(KEY_MODE),
          AsyncStorage.getItem(KEY_ACCENT),
          AsyncStorage.getItem(KEY_SOUND),
          AsyncStorage.getItem(KEY_HAPTICS),
          AsyncStorage.getItem(KEY_BAR_KG),
        ]);
        if (m === "DARK" || m === "LIGHT") setModeState(m);
        if (a) setAccentState(a as AccentColor);
        if (s !== null) setSoundState(s === "true");
        if (h !== null) setHapticsState(h === "true");
        if (b === "10" || b === "15" || b === "20") {
          setBarbellState(Number(b) as 10 | 15 | 20);
        }
      } catch {
        /* ignore storage error */
      }
    })();
  }, []);

  useEffect(() => {
    if (!user) return;
    if (user.themeMode === "DARK" || user.themeMode === "LIGHT") {
      setModeState(user.themeMode);
      void AsyncStorage.setItem(KEY_MODE, user.themeMode);
    }
    if (user.accentColor) {
      setAccentState(user.accentColor);
      void AsyncStorage.setItem(KEY_ACCENT, user.accentColor);
    }
    if (typeof user.soundEnabled === "boolean") {
      setSoundState(user.soundEnabled);
    }
  }, [user?.id, user?.themeMode, user?.accentColor, user?.soundEnabled]);

  const setMode = useCallback(
    (next: ThemeMode) => {
      setModeState(next);
      void AsyncStorage.setItem(KEY_MODE, next);
      if (user) {
        setUser((prev) => (prev ? { ...prev, themeMode: next } : prev));
        void profileApi.updateMe({ themeMode: next }).catch(() => undefined);
      }
    },
    [user, setUser]
  );

  const setAccentColor = useCallback(
    (next: AccentColor) => {
      setAccentState(next);
      void AsyncStorage.setItem(KEY_ACCENT, next);
      if (user) {
        setUser((prev) => (prev ? { ...prev, accentColor: next } : prev));
        void profileApi.updateMe({ accentColor: next }).catch(() => undefined);
      }
    },
    [user, setUser]
  );

  const setSoundEnabled = useCallback(
    (next: boolean) => {
      setSoundState(next);
      void AsyncStorage.setItem(KEY_SOUND, String(next));
      if (user) {
        setUser((prev) => (prev ? { ...prev, soundEnabled: next } : prev));
        void profileApi.updateMe({ soundEnabled: next }).catch(() => undefined);
      }
    },
    [user, setUser]
  );

  const setHapticsEnabled = useCallback((next: boolean) => {
    setHapticsState(next);
    void AsyncStorage.setItem(KEY_HAPTICS, String(next));
  }, []);

  const setBarbellWeightKg = useCallback((kg: 10 | 15 | 20) => {
    setBarbellState(kg);
    void AsyncStorage.setItem(KEY_BAR_KG, String(kg));
  }, []);

  const colors = useMemo(
    () => buildThemePalette(mode, accentColor),
    [mode, accentColor]
  );

  const value = useMemo<ThemeContextValue>(
    () => ({
      mode,
      accentColor,
      colors,
      soundEnabled,
      hapticsEnabled,
      barbellWeightKg,
      setMode,
      setAccentColor,
      setSoundEnabled,
      setHapticsEnabled,
      setBarbellWeightKg,
    }),
    [
      mode,
      accentColor,
      colors,
      soundEnabled,
      hapticsEnabled,
      barbellWeightKg,
      setMode,
      setAccentColor,
      setSoundEnabled,
      setHapticsEnabled,
      setBarbellWeightKg,
    ]
  );

  return (
    <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
  );
}

export function useTheme(): ThemeContextValue {
  const ctx = useContext(ThemeContext);
  if (!ctx) throw new Error("useTheme deve ser usado dentro de ThemeProvider");
  return ctx;
}
