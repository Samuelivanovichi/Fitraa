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
import { fitraaNative } from "../lib/nativeBridge";
import type {
  AccentColor,
  SoundProfile,
  ThemeMode,
  ThemePreset,
  WeightUnit,
} from "../lib/types";
import { useAuth } from "./AuthContext";

const KEY_MODE = "fitraa_theme_mode_v2";
const KEY_ACCENT = "fitraa_accent_v2";
const KEY_PRESET = "fitraa_preset_v2";
const KEY_SOUND = "fitraa_sound_enabled_v2";
const KEY_SOUND_PROFILE = "fitraa_sound_profile_v2";
const KEY_HAPTICS = "fitraa_haptics_enabled_v2";
const KEY_BAR_KG = "fitraa_barbell_kg_v2";
const KEY_PREPARE_SEC = "fitraa_prepare_sec_v2";
const KEY_DEFAULT_REST = "fitraa_default_rest_v2";
const KEY_KEEP_AWAKE = "fitraa_keep_awake_v2";

interface ThemeContextValue {
  mode: ThemeMode;
  accentColor: AccentColor;
  themePreset: ThemePreset;
  colors: ThemePalette;
  soundEnabled: boolean;
  soundProfile: SoundProfile;
  hapticsEnabled: boolean;
  keepScreenAwake: boolean;
  barbellWeightKg: 10 | 15 | 20;
  prepareSeconds: 0 | 3 | 5 | 10;
  defaultRestSeconds: 60 | 90 | 120 | 180;
  weightUnit: WeightUnit;
  setMode: (mode: ThemeMode) => void;
  setAccentColor: (accent: AccentColor) => void;
  setThemePreset: (preset: ThemePreset) => void;
  setSoundEnabled: (v: boolean) => void;
  setSoundProfile: (p: SoundProfile) => void;
  setHapticsEnabled: (v: boolean) => void;
  setKeepScreenAwake: (v: boolean) => void;
  setBarbellWeightKg: (kg: 10 | 15 | 20) => void;
  setPrepareSeconds: (sec: 0 | 3 | 5 | 10) => void;
  setDefaultRestSeconds: (sec: 60 | 90 | 120 | 180) => void;
  setWeightUnit: (unit: WeightUnit) => void;
}

const ThemeContext = createContext<ThemeContextValue | null>(null);

export function ThemeProvider({ children }: { children: React.ReactNode }) {
  const { user, setUser } = useAuth();
  const [mode, setModeState] = useState<ThemeMode>("DARK");
  const [accentColor, setAccentState] = useState<AccentColor>("CRIMSON");
  const [themePreset, setPresetState] = useState<ThemePreset>("DEFAULT");
  const [soundEnabled, setSoundState] = useState(true);
  const [soundProfile, setSoundProfileState] =
    useState<SoundProfile>("TACTICAL_BEEP");
  const [hapticsEnabled, setHapticsState] = useState(true);
  const [keepScreenAwake, setKeepAwakeState] = useState(true);
  const [barbellWeightKg, setBarbellState] = useState<10 | 15 | 20>(20);
  const [prepareSeconds, setPrepareState] = useState<0 | 3 | 5 | 10>(3);
  const [defaultRestSeconds, setDefaultRestState] = useState<
    60 | 90 | 120 | 180
  >(90);

  useEffect(() => {
    void (async () => {
      try {
        const [m, a, p, s, sp, h, b, prep, dr, ka] = await Promise.all([
          AsyncStorage.getItem(KEY_MODE),
          AsyncStorage.getItem(KEY_ACCENT),
          AsyncStorage.getItem(KEY_PRESET),
          AsyncStorage.getItem(KEY_SOUND),
          AsyncStorage.getItem(KEY_SOUND_PROFILE),
          AsyncStorage.getItem(KEY_HAPTICS),
          AsyncStorage.getItem(KEY_BAR_KG),
          AsyncStorage.getItem(KEY_PREPARE_SEC),
          AsyncStorage.getItem(KEY_DEFAULT_REST),
          AsyncStorage.getItem(KEY_KEEP_AWAKE),
        ]);
        if (m === "DARK" || m === "LIGHT") setModeState(m);
        if (a) setAccentState(a as AccentColor);
        if (p) setPresetState(p as ThemePreset);
        if (s !== null) setSoundState(s === "true");
        if (sp) {
          setSoundProfileState(sp as SoundProfile);
          fitraaNative.setSoundProfile(sp as SoundProfile);
        }
        if (h !== null) setHapticsState(h === "true");
        if (ka !== null) setKeepAwakeState(ka === "true");
        if (b === "10" || b === "15" || b === "20")
          setBarbellState(Number(b) as 10 | 15 | 20);
        if (prep === "0" || prep === "3" || prep === "5" || prep === "10")
          setPrepareState(Number(prep) as 0 | 3 | 5 | 10);
        if (dr === "60" || dr === "90" || dr === "120" || dr === "180")
          setDefaultRestState(Number(dr) as 60 | 90 | 120 | 180);
      } catch {
        /* ignore */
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
    if (user.themePreset) {
      setPresetState(user.themePreset);
      void AsyncStorage.setItem(KEY_PRESET, user.themePreset);
    }
    if (typeof user.soundEnabled === "boolean") setSoundState(user.soundEnabled);
    if (user.soundProfile) {
      setSoundProfileState(user.soundProfile);
      fitraaNative.setSoundProfile(user.soundProfile);
    }
  }, [
    user?.id,
    user?.themeMode,
    user?.accentColor,
    user?.themePreset,
    user?.soundEnabled,
    user?.soundProfile,
  ]);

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

  const setThemePreset = useCallback(
    (next: ThemePreset) => {
      setPresetState(next);
      void AsyncStorage.setItem(KEY_PRESET, next);
      if (user) {
        setUser((prev) => (prev ? { ...prev, themePreset: next } : prev));
        void profileApi.updateMe({ themePreset: next }).catch(() => undefined);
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

  const setSoundProfile = useCallback(
    (next: SoundProfile) => {
      setSoundProfileState(next);
      fitraaNative.setSoundProfile(next);
      void AsyncStorage.setItem(KEY_SOUND_PROFILE, next);
      if (user) {
        setUser((prev) => (prev ? { ...prev, soundProfile: next } : prev));
        void profileApi.updateMe({ soundProfile: next }).catch(() => undefined);
      }
    },
    [user, setUser]
  );

  const setHapticsEnabled = useCallback((next: boolean) => {
    setHapticsState(next);
    void AsyncStorage.setItem(KEY_HAPTICS, String(next));
  }, []);

  const setKeepScreenAwake = useCallback((next: boolean) => {
    setKeepAwakeState(next);
    void AsyncStorage.setItem(KEY_KEEP_AWAKE, String(next));
  }, []);

  const setBarbellWeightKg = useCallback((kg: 10 | 15 | 20) => {
    setBarbellState(kg);
    void AsyncStorage.setItem(KEY_BAR_KG, String(kg));
  }, []);

  const setPrepareSeconds = useCallback((sec: 0 | 3 | 5 | 10) => {
    setPrepareState(sec);
    void AsyncStorage.setItem(KEY_PREPARE_SEC, String(sec));
  }, []);

  const setDefaultRestSeconds = useCallback((sec: 60 | 90 | 120 | 180) => {
    setDefaultRestState(sec);
    void AsyncStorage.setItem(KEY_DEFAULT_REST, String(sec));
  }, []);

  const setWeightUnit = useCallback(
    (unit: WeightUnit) => {
      if (user) {
        setUser((prev) => (prev ? { ...prev, weightUnit: unit } : prev));
        void profileApi.updateMe({ weightUnit: unit }).catch(() => undefined);
      }
    },
    [user, setUser]
  );

  const colors = useMemo(
    () => buildThemePalette(mode, accentColor, themePreset),
    [mode, accentColor, themePreset]
  );

  const value = useMemo<ThemeContextValue>(
    () => ({
      mode,
      accentColor,
      themePreset,
      colors,
      soundEnabled,
      soundProfile,
      hapticsEnabled,
      keepScreenAwake,
      barbellWeightKg,
      prepareSeconds,
      defaultRestSeconds,
      weightUnit: user?.weightUnit ?? "KG",
      setMode,
      setAccentColor,
      setThemePreset,
      setSoundEnabled,
      setSoundProfile,
      setHapticsEnabled,
      setKeepScreenAwake,
      setBarbellWeightKg,
      setPrepareSeconds,
      setDefaultRestSeconds,
      setWeightUnit,
    }),
    [
      mode,
      accentColor,
      themePreset,
      colors,
      soundEnabled,
      soundProfile,
      hapticsEnabled,
      keepScreenAwake,
      barbellWeightKg,
      prepareSeconds,
      defaultRestSeconds,
      user?.weightUnit,
      setMode,
      setAccentColor,
      setThemePreset,
      setSoundEnabled,
      setSoundProfile,
      setHapticsEnabled,
      setKeepScreenAwake,
      setBarbellWeightKg,
      setPrepareSeconds,
      setDefaultRestSeconds,
      setWeightUnit,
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
