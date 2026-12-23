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
import { profileApi } from "@/lib/api/endpoints";
import type {
  AccentColor,
  SoundProfile,
  ThemeMode,
  ThemePreset,
  WeightUnit,
} from "@/lib/api/types";
import {
  normalizeSoundProfile,
  timerSoundEngine,
} from "@/lib/timer/soundEngine";
import { useAuth } from "./AuthContext";

const THEME_STORAGE_KEY = "fitraa-theme";
const ACCENT_STORAGE_KEY = "fitraa-accent";
const PRESET_STORAGE_KEY = "fitraa-theme-preset";
const SOUND_PROFILE_STORAGE_KEY = "fitraa-sound-profile";
const TRAINING_PREFS_STORAGE_KEY = "fitraa-training-prefs-v1";

export interface TrainingDevicePrefs {
  defaultRestSeconds: 60 | 90 | 120 | 180;
  autoStartRest: boolean;
  keepScreenAwake: boolean;
  hapticsEnabled: boolean;
  prepareSeconds: 0 | 3 | 5 | 10;
  barbellWeightKg: 10 | 15 | 20;
}

const DEFAULT_TRAINING_PREFS: TrainingDevicePrefs = {
  defaultRestSeconds: 90,
  autoStartRest: true,
  keepScreenAwake: true,
  hapticsEnabled: true,
  prepareSeconds: 3,
  barbellWeightKg: 20,
};

export const ACCENT_COLORS: readonly AccentColor[] = [
  "CRIMSON",
  "WHITE",
  "SLATE",
  "ORANGE",
  "GOLD",
  "EMERALD",
  "SAGE",
  "TEAL",
  "BLUE",
  "PURPLE",
  "ROSE",
];

export const THEME_PRESETS: readonly ThemePreset[] = [
  "DEFAULT",
  "DESERT_ALCHEMY",
  "TIME_LABYRINTH",
  "REACTOR_ZONE",
  "SCARLET_DOMAIN",
  "PHANTOM_VIOLET",
  "STEEL_AURA",
  "STELLAR_GOLD",
  "URBAN_WEB",
  "NOCTURNE_VELVET",
  "GILDED_ROSE",
  "IMPERIAL_SALON",
  "EMERALD_REALM",
  "DEEP_ABYSS",
];

export const PRESET_RECOMMENDED_ACCENT: Record<
  ThemePreset,
  {
    accent: AccentColor;
    suggestedMode?: ThemeMode;
    dots: [string, string, string];
    lightDots: [string, string, string];
  }
> = {
  DEFAULT: {
    accent: "CRIMSON",
    dots: ["#08080A", "#232329", "#E11D2E"],
    lightDots: ["#F4F4F5", "#D4D4D8", "#E11D2E"],
  },
  DESERT_ALCHEMY: {
    accent: "GOLD",
    suggestedMode: "DARK",
    dots: ["#0C0E0A", "#2E3826", "#EAB308"],
    lightDots: ["#F2E8CF", "#C7B17E", "#B45309"],
  },
  TIME_LABYRINTH: {
    accent: "GOLD",
    suggestedMode: "DARK",
    dots: ["#080B0E", "#3B4B5B", "#EAB308"],
    lightDots: ["#DFE5EA", "#A6B4C2", "#B45309"],
  },
  REACTOR_ZONE: {
    accent: "SAGE",
    suggestedMode: "DARK",
    dots: ["#0B0E0D", "#46574F", "#84CC16"],
    lightDots: ["#DCE4DA", "#A2B39F", "#4D7C0F"],
  },
  SCARLET_DOMAIN: {
    accent: "CRIMSON",
    suggestedMode: "DARK",
    dots: ["#080811", "#2A2A4F", "#E11D2E"],
    lightDots: ["#EAE8F5", "#B4ABD9", "#E11D2E"],
  },
  PHANTOM_VIOLET: {
    accent: "PURPLE",
    suggestedMode: "DARK",
    dots: ["#0C0713", "#372654", "#8B5CF6"],
    lightDots: ["#EEE4F7", "#BC9CD9", "#7C3AED"],
  },
  STEEL_AURA: {
    accent: "BLUE",
    suggestedMode: "DARK",
    dots: ["#070D15", "#253B59", "#3B82F6"],
    lightDots: ["#E3ECF6", "#A1BDDB", "#2563EB"],
  },
  STELLAR_GOLD: {
    accent: "GOLD",
    suggestedMode: "DARK",
    dots: ["#0F0A17", "#3C2959", "#EAB308"],
    lightDots: ["#F5E6EF", "#CBA0BA", "#B45309"],
  },
  URBAN_WEB: {
    accent: "CRIMSON",
    suggestedMode: "DARK",
    dots: ["#070B16", "#263763", "#E11D2E"],
    lightDots: ["#E5EBF7", "#A6B9DF", "#E11D2E"],
  },
  NOCTURNE_VELVET: {
    accent: "ROSE",
    suggestedMode: "DARK",
    dots: ["#090507", "#38202A", "#F43F5E"],
    lightDots: ["#EFE4E3", "#BFA3A0", "#BE185D"],
  },
  GILDED_ROSE: {
    accent: "ROSE",
    suggestedMode: "DARK",
    dots: ["#080D1E", "#293C73", "#F43F5E"],
    lightDots: ["#F5ECDC", "#CCB285", "#BE185D"],
  },
  IMPERIAL_SALON: {
    accent: "BLUE",
    suggestedMode: "LIGHT",
    dots: ["#080E1C", "#24365C", "#3B82F6"],
    lightDots: ["#F3EDE0", "#D4C39F", "#2563EB"],
  },
  EMERALD_REALM: {
    accent: "EMERALD",
    suggestedMode: "DARK",
    dots: ["#06100B", "#21402F", "#10B981"],
    lightDots: ["#E6EFE3", "#AEC9A5", "#059669"],
  },
  DEEP_ABYSS: {
    accent: "TEAL",
    suggestedMode: "DARK",
    dots: ["#040D16", "#1B3B5A", "#14B8A6"],
    lightDots: ["#E1EEF8", "#9DC2E2", "#0F766E"],
  },
};

export const SOUND_PROFILES_LIST: readonly SoundProfile[] = [
  "TACTICAL_BEEP",
  "BOXING_BELL",
  "CLEAN_DIGITAL",
  "DEEP_PULSE",
  "SOFT_CHIME",
  "GYM_WHISTLE",
  "CYBER_SYNTH",
  "ZEN_GONG",
];

const DEFAULT_THEME: ThemeMode = "DARK";
const DEFAULT_ACCENT: AccentColor = "CRIMSON";
const DEFAULT_PRESET: ThemePreset = "DEFAULT";
const DEFAULT_SOUND_PROFILE: SoundProfile = "TACTICAL_BEEP";

function isAccentColor(val: string | null | undefined): val is AccentColor {
  return Boolean(val && (ACCENT_COLORS as readonly string[]).includes(val));
}

function isThemePreset(val: string | null | undefined): val is ThemePreset {
  return Boolean(val && (THEME_PRESETS as readonly string[]).includes(val));
}

function normalizeThemeMode(raw: string | null | undefined): ThemeMode {
  if (!raw) return DEFAULT_THEME;
  return raw.trim().toUpperCase() === "LIGHT" ? "LIGHT" : "DARK";
}

function readStoredTheme(): ThemeMode {
  if (typeof window === "undefined") return DEFAULT_THEME;
  try {
    return normalizeThemeMode(window.localStorage.getItem(THEME_STORAGE_KEY));
  } catch {
    return DEFAULT_THEME;
  }
}

function readStoredAccent(): AccentColor {
  if (typeof window === "undefined") return DEFAULT_ACCENT;
  try {
    const raw = window.localStorage.getItem(ACCENT_STORAGE_KEY);
    return isAccentColor(raw) ? raw : DEFAULT_ACCENT;
  } catch {
    return DEFAULT_ACCENT;
  }
}

function readStoredPreset(): ThemePreset {
  if (typeof window === "undefined") return DEFAULT_PRESET;
  try {
    const raw = window.localStorage.getItem(PRESET_STORAGE_KEY);
    return isThemePreset(raw) ? raw : DEFAULT_PRESET;
  } catch {
    return DEFAULT_PRESET;
  }
}

function readStoredSoundProfile(): SoundProfile {
  if (typeof window === "undefined") return DEFAULT_SOUND_PROFILE;
  try {
    return normalizeSoundProfile(
      window.localStorage.getItem(SOUND_PROFILE_STORAGE_KEY)
    );
  } catch {
    return DEFAULT_SOUND_PROFILE;
  }
}

function readStoredTrainingPrefs(): TrainingDevicePrefs {
  if (typeof window === "undefined") return DEFAULT_TRAINING_PREFS;
  try {
    const raw = window.localStorage.getItem(TRAINING_PREFS_STORAGE_KEY);
    if (!raw) return DEFAULT_TRAINING_PREFS;
    const parsed = JSON.parse(raw) as Partial<TrainingDevicePrefs>;
    return {
      defaultRestSeconds:
        parsed.defaultRestSeconds === 60 ||
        parsed.defaultRestSeconds === 90 ||
        parsed.defaultRestSeconds === 120 ||
        parsed.defaultRestSeconds === 180
          ? parsed.defaultRestSeconds
          : DEFAULT_TRAINING_PREFS.defaultRestSeconds,
      autoStartRest:
        typeof parsed.autoStartRest === "boolean"
          ? parsed.autoStartRest
          : DEFAULT_TRAINING_PREFS.autoStartRest,
      keepScreenAwake:
        typeof parsed.keepScreenAwake === "boolean"
          ? parsed.keepScreenAwake
          : DEFAULT_TRAINING_PREFS.keepScreenAwake,
      hapticsEnabled:
        typeof parsed.hapticsEnabled === "boolean"
          ? parsed.hapticsEnabled
          : DEFAULT_TRAINING_PREFS.hapticsEnabled,
      prepareSeconds:
        parsed.prepareSeconds === 0 ||
        parsed.prepareSeconds === 3 ||
        parsed.prepareSeconds === 5 ||
        parsed.prepareSeconds === 10
          ? parsed.prepareSeconds
          : DEFAULT_TRAINING_PREFS.prepareSeconds,
      barbellWeightKg:
        parsed.barbellWeightKg === 10 ||
        parsed.barbellWeightKg === 15 ||
        parsed.barbellWeightKg === 20
          ? parsed.barbellWeightKg
          : DEFAULT_TRAINING_PREFS.barbellWeightKg,
    };
  } catch {
    return DEFAULT_TRAINING_PREFS;
  }
}

function applyThemeToDom(mode: ThemeMode): void {
  if (typeof document !== "undefined") {
    document.documentElement.classList.toggle("dark", mode === "DARK");
  }
  if (typeof window !== "undefined") {
    try {
      window.localStorage.setItem(
        THEME_STORAGE_KEY,
        mode === "DARK" ? "dark" : "light"
      );
    } catch {
      // Ignore storage errors
    }
  }
}

function applyAccentToDom(color: AccentColor): void {
  if (typeof document !== "undefined") {
    document.documentElement.setAttribute("data-accent", color);
  }
  if (typeof window !== "undefined") {
    try {
      window.localStorage.setItem(ACCENT_STORAGE_KEY, color);
    } catch {
      // Ignore storage errors
    }
  }
}

function applyPresetToDom(preset: ThemePreset): void {
  if (typeof document !== "undefined") {
    document.documentElement.setAttribute("data-theme-preset", preset);
  }
  if (typeof window !== "undefined") {
    try {
      window.localStorage.setItem(PRESET_STORAGE_KEY, preset);
    } catch {
      // Ignore storage errors
    }
  }
}

function applySoundProfile(profile: SoundProfile): void {
  timerSoundEngine.setProfile(profile);
  if (typeof window !== "undefined") {
    try {
      window.localStorage.setItem(SOUND_PROFILE_STORAGE_KEY, profile);
    } catch {
      // Ignore storage errors
    }
  }
}

export function triggerHaptic(pattern: number | number[] = 25): void {
  if (typeof navigator !== "undefined" && typeof navigator.vibrate === "function") {
    try {
      navigator.vibrate(pattern);
    } catch {
      // Ignore unsupported devices
    }
  }
}

interface AppearanceContextValue {
  themeMode: ThemeMode;
  themePreset: ThemePreset;
  accentColor: AccentColor;
  soundProfile: SoundProfile;
  soundEnabled: boolean;
  weightUnit: WeightUnit;
  trainingPrefs: TrainingDevicePrefs;
  settingsOpen: boolean;
  openSettings: () => void;
  closeSettings: () => void;
  setThemeMode: (mode: ThemeMode) => Promise<void>;
  setThemePreset: (preset: ThemePreset) => Promise<void>;
  setAccentColor: (color: AccentColor) => Promise<void>;
  setSoundProfile: (profile: SoundProfile) => Promise<void>;
  setSoundEnabled: (enabled: boolean) => Promise<void>;
  setWeightUnit: (unit: WeightUnit) => Promise<void>;
  updateTrainingPrefs: (patch: Partial<TrainingDevicePrefs>) => void;
}

const AppearanceContext = createContext<AppearanceContextValue | null>(null);

export function AppearanceProvider({
  children,
}: {
  children: React.ReactNode;
}) {
  const { user, isAuthenticated, setUser } = useAuth();

  const [themeMode, setThemeModeState] = useState<ThemeMode>(DEFAULT_THEME);
  const [themePreset, setThemePresetState] =
    useState<ThemePreset>(DEFAULT_PRESET);
  const [accentColor, setAccentColorState] =
    useState<AccentColor>(DEFAULT_ACCENT);
  const [soundProfile, setSoundProfileState] = useState<SoundProfile>(
    DEFAULT_SOUND_PROFILE
  );
  const [soundEnabled, setSoundEnabledState] = useState<boolean>(true);
  const [weightUnit, setWeightUnitState] = useState<WeightUnit>("KG");
  const [trainingPrefs, setTrainingPrefsState] = useState<TrainingDevicePrefs>(
    DEFAULT_TRAINING_PREFS
  );
  const [settingsOpen, setSettingsOpen] = useState<boolean>(false);

  const syncedKeyRef = useRef<string | null>(null);

  useEffect(() => {
    const storedTheme = readStoredTheme();
    const storedAccent = readStoredAccent();
    const storedPreset = readStoredPreset();
    const storedSoundProfile = readStoredSoundProfile();
    const storedTrainingPrefs = readStoredTrainingPrefs();

    setThemeModeState(storedTheme);
    setAccentColorState(storedAccent);
    setThemePresetState(storedPreset);
    setSoundProfileState(storedSoundProfile);
    setTrainingPrefsState(storedTrainingPrefs);

    applyThemeToDom(storedTheme);
    applyAccentToDom(storedAccent);
    applyPresetToDom(storedPreset);
    applySoundProfile(storedSoundProfile);
  }, []);

  useEffect(() => {
    if (!user) {
      syncedKeyRef.current = null;
      return;
    }

    const nextTheme: ThemeMode =
      user.themeMode === "LIGHT" || user.themeMode === "DARK"
        ? user.themeMode
        : DEFAULT_THEME;
    const nextAccent: AccentColor = isAccentColor(user.accentColor)
      ? user.accentColor
      : DEFAULT_ACCENT;
    const nextPreset: ThemePreset = isThemePreset(user.themePreset)
      ? user.themePreset
      : DEFAULT_PRESET;
    const nextSoundProfile: SoundProfile = normalizeSoundProfile(
      user.soundProfile
    );
    const nextSoundEnabled = Boolean(user.soundEnabled);
    const nextWeightUnit: WeightUnit = user.weightUnit === "LB" ? "LB" : "KG";

    const syncKey = `${user.id}:${nextTheme}:${nextPreset}:${nextAccent}:${nextSoundProfile}:${nextSoundEnabled}:${nextWeightUnit}`;
    if (syncedKeyRef.current === syncKey) return;
    syncedKeyRef.current = syncKey;

    setThemeModeState(nextTheme);
    setThemePresetState(nextPreset);
    setAccentColorState(nextAccent);
    setSoundProfileState(nextSoundProfile);
    setSoundEnabledState(nextSoundEnabled);
    setWeightUnitState(nextWeightUnit);

    applyThemeToDom(nextTheme);
    applyPresetToDom(nextPreset);
    applyAccentToDom(nextAccent);
    applySoundProfile(nextSoundProfile);
    timerSoundEngine.setMuted(!nextSoundEnabled);
  }, [user]);

  const setThemeMode = useCallback(
    async (next: ThemeMode) => {
      setThemeModeState(next);
      applyThemeToDom(next);

      if (isAuthenticated && user) {
        syncedKeyRef.current = `${user.id}:${next}:${themePreset}:${accentColor}:${soundProfile}:${soundEnabled}:${weightUnit}`;
        try {
          const updated = await profileApi.updateMe({ themeMode: next });
          setUser(updated);
        } catch {
          // Keep optimistic local change
        }
      }
    },
    [
      isAuthenticated,
      user,
      themePreset,
      accentColor,
      soundProfile,
      soundEnabled,
      weightUnit,
      setUser,
    ]
  );

  const setThemePreset = useCallback(
    async (next: ThemePreset) => {
      const rec = PRESET_RECOMMENDED_ACCENT[next];
      // Always sync accent to the exact accent shown in the preset's preview dots (including DEFAULT -> CRIMSON)
      const nextAccent = rec.accent;
      // Never force themeMode away from Light/Dark — every preset works in BOTH Light and Dark modes
      const nextMode = themeMode;

      setThemePresetState(next);
      applyPresetToDom(next);
      setAccentColorState(nextAccent);
      applyAccentToDom(nextAccent);

      if (isAuthenticated && user) {
        syncedKeyRef.current = `${user.id}:${nextMode}:${next}:${nextAccent}:${soundProfile}:${soundEnabled}:${weightUnit}`;
        try {
          const updated = await profileApi.updateMe({
            themePreset: next,
            accentColor: nextAccent,
            themeMode: nextMode,
          });
          setUser(updated);
        } catch {
          // Keep optimistic local change
        }
      }
    },
    [
      isAuthenticated,
      user,
      themeMode,
      soundProfile,
      soundEnabled,
      weightUnit,
      setUser,
    ]
  );

  const setAccentColor = useCallback(
    async (next: AccentColor) => {
      setAccentColorState(next);
      applyAccentToDom(next);

      if (isAuthenticated && user) {
        syncedKeyRef.current = `${user.id}:${themeMode}:${themePreset}:${next}:${soundProfile}:${soundEnabled}:${weightUnit}`;
        try {
          const updated = await profileApi.updateMe({ accentColor: next });
          setUser(updated);
        } catch {
          // Keep optimistic local change
        }
      }
    },
    [
      isAuthenticated,
      user,
      themeMode,
      themePreset,
      soundProfile,
      soundEnabled,
      weightUnit,
      setUser,
    ]
  );

  const setSoundProfile = useCallback(
    async (next: SoundProfile) => {
      const normalized = normalizeSoundProfile(next);
      setSoundProfileState(normalized);
      applySoundProfile(normalized);

      if (isAuthenticated && user) {
        syncedKeyRef.current = `${user.id}:${themeMode}:${themePreset}:${accentColor}:${normalized}:${soundEnabled}:${weightUnit}`;
        try {
          const updated = await profileApi.updateMe({
            soundProfile: normalized,
          });
          setUser(updated);
        } catch {
          // Keep optimistic local change
        }
      }
    },
    [
      isAuthenticated,
      user,
      themeMode,
      themePreset,
      accentColor,
      soundEnabled,
      weightUnit,
      setUser,
    ]
  );

  const setSoundEnabled = useCallback(
    async (next: boolean) => {
      setSoundEnabledState(next);
      timerSoundEngine.setMuted(!next);

      if (isAuthenticated && user) {
        syncedKeyRef.current = `${user.id}:${themeMode}:${themePreset}:${accentColor}:${soundProfile}:${next}:${weightUnit}`;
        try {
          const updated = await profileApi.updateMe({ soundEnabled: next });
          setUser(updated);
        } catch {
          // Keep optimistic local change
        }
      }
    },
    [
      isAuthenticated,
      user,
      themeMode,
      themePreset,
      accentColor,
      soundProfile,
      weightUnit,
      setUser,
    ]
  );

  const setWeightUnit = useCallback(
    async (next: WeightUnit) => {
      setWeightUnitState(next);

      if (isAuthenticated && user) {
        syncedKeyRef.current = `${user.id}:${themeMode}:${themePreset}:${accentColor}:${soundProfile}:${soundEnabled}:${next}`;
        try {
          const updated = await profileApi.updateMe({ weightUnit: next });
          setUser(updated);
        } catch {
          // Keep optimistic local change
        }
      }
    },
    [
      isAuthenticated,
      user,
      themeMode,
      themePreset,
      accentColor,
      soundProfile,
      soundEnabled,
      setUser,
    ]
  );

  const updateTrainingPrefs = useCallback(
    (patch: Partial<TrainingDevicePrefs>) => {
      setTrainingPrefsState((prev) => {
        const next = { ...prev, ...patch };
        if (typeof window !== "undefined") {
          try {
            window.localStorage.setItem(
              TRAINING_PREFS_STORAGE_KEY,
              JSON.stringify(next)
            );
          } catch {
            // Ignore storage errors
          }
        }
        return next;
      });
    },
    []
  );

  const openSettings = useCallback(() => setSettingsOpen(true), []);
  const closeSettings = useCallback(() => setSettingsOpen(false), []);

  const value = useMemo<AppearanceContextValue>(
    () => ({
      themeMode,
      themePreset,
      accentColor,
      soundProfile,
      soundEnabled,
      weightUnit,
      trainingPrefs,
      settingsOpen,
      openSettings,
      closeSettings,
      setThemeMode,
      setThemePreset,
      setAccentColor,
      setSoundProfile,
      setSoundEnabled,
      setWeightUnit,
      updateTrainingPrefs,
    }),
    [
      themeMode,
      themePreset,
      accentColor,
      soundProfile,
      soundEnabled,
      weightUnit,
      trainingPrefs,
      settingsOpen,
      openSettings,
      closeSettings,
      setThemeMode,
      setThemePreset,
      setAccentColor,
      setSoundProfile,
      setSoundEnabled,
      setWeightUnit,
      updateTrainingPrefs,
    ]
  );

  return (
    <AppearanceContext.Provider value={value}>
      {children}
    </AppearanceContext.Provider>
  );
}

export function useAppearance(): AppearanceContextValue {
  const ctx = useContext(AppearanceContext);
  if (!ctx) {
    throw new Error("useAppearance must be used inside AppearanceProvider.");
  }
  return ctx;
}
