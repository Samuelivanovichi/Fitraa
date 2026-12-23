"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  Check,
  Download,
  ExternalLink,
  Globe,
  KeyRound,
  LogOut,
  Moon,
  Palette,
  Scale,
  Shield,
  Sparkles,
  Sun,
  Volume2,
  VolumeX,
  X,
} from "lucide-react";
import { AvatarUploader } from "@/components/profile/AvatarUploader";
import {
  ACCENT_COLORS,
  PRESET_RECOMMENDED_ACCENT,
  SOUND_PROFILES_LIST,
  THEME_PRESETS,
  useAppearance,
} from "@/contexts/AppearanceContext";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { ModalPortal } from "./ModalPortal";
import { authApi, profileApi } from "@/lib/api/endpoints";
import type {
  AccentColor,
  SoundProfile,
  WeightUnit,
} from "@/lib/api/types";
import type { TranslationKey } from "@/lib/i18n/translations";
import {
  type AppLanguage,
  LANGUAGE_META,
  SUPPORTED_LANGUAGES,
} from "@/lib/i18n/types";
import { timerSoundEngine } from "@/lib/timer/soundEngine";

interface SystemSettingsDrawerProps {
  open: boolean;
  onClose: () => void;
}

const ACCENT_SWATCH_HEX: Record<
  AccentColor,
  { dark: string; light: string; labelKey: TranslationKey }
> = {
  CRIMSON: { dark: "#E11D2E", light: "#E11D2E", labelKey: "sys.accentCRIMSON" },
  WHITE: { dark: "#F5F5F7", light: "#18181B", labelKey: "sys.accentWHITE" },
  SLATE: { dark: "#94A3B8", light: "#334155", labelKey: "sys.accentSLATE" },
  ORANGE: { dark: "#F97316", light: "#EA580C", labelKey: "sys.accentORANGE" },
  GOLD: { dark: "#EAB308", light: "#B45309", labelKey: "sys.accentGOLD" },
  EMERALD: { dark: "#10B981", light: "#059669", labelKey: "sys.accentEMERALD" },
  SAGE: { dark: "#84CC16", light: "#4D7C0F", labelKey: "sys.accentSAGE" },
  TEAL: { dark: "#14B8A6", light: "#0F766E", labelKey: "sys.accentTEAL" },
  BLUE: { dark: "#3B82F6", light: "#2563EB", labelKey: "sys.accentBLUE" },
  PURPLE: { dark: "#8B5CF6", light: "#7C3AED", labelKey: "sys.accentPURPLE" },
  ROSE: { dark: "#F43F5E", light: "#BE185D", labelKey: "sys.accentROSE" },
};

const SOUND_LABEL_KEYS: Record<SoundProfile, TranslationKey> = {
  TACTICAL_BEEP: "sys.soundTACTICAL_BEEP",
  BOXING_BELL: "sys.soundBOXING_BELL",
  CLEAN_DIGITAL: "sys.soundCLEAN_DIGITAL",
  DEEP_PULSE: "sys.soundDEEP_PULSE",
  SOFT_CHIME: "sys.soundSOFT_CHIME",
  GYM_WHISTLE: "sys.soundGYM_WHISTLE",
  CYBER_SYNTH: "sys.soundCYBER_SYNTH",
  ZEN_GONG: "sys.soundZEN_GONG",
};

export function SystemSettingsDrawer({
  open,
  onClose,
}: SystemSettingsDrawerProps) {
  const router = useRouter();
  const { user, logout } = useAuth();
  const { language, setLanguage, t } = useLanguage();
  const {
    themeMode,
    themePreset,
    accentColor,
    soundProfile,
    soundEnabled,
    weightUnit,
    setThemeMode,
    setThemePreset,
    setAccentColor,
    setSoundProfile,
    setSoundEnabled,
    setWeightUnit,
  } = useAppearance();

  const [pwdOpen, setPwdOpen] = useState(false);
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [pwdLoading, setPwdLoading] = useState(false);
  const [pwdMessage, setPwdMessage] = useState<string | null>(null);
  const [pwdError, setPwdError] = useState<string | null>(null);
  const [exporting, setExporting] = useState(false);
  const [exportDone, setExportDone] = useState(false);
  const [loggingOutAll, setLoggingOutAll] = useState(false);

  useBodyScrollLock(open);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  const isDark = themeMode === "DARK";

  const handleSelectLanguage = (code: AppLanguage) => {
    void setLanguage(code, true);
  };

  const handleSelectSoundProfile = (profile: SoundProfile) => {
    void setSoundProfile(profile);
    timerSoundEngine.playPreview(profile);
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setPwdError(null);
    setPwdMessage(null);
    if (newPassword !== confirmPassword) {
      setPwdError(t("sys.passwordMismatch"));
      return;
    }
    setPwdLoading(true);
    try {
      await authApi.changePassword({ currentPassword, newPassword });
      setPwdMessage(t("sys.passwordUpdated"));
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
    } catch (err) {
      setPwdError(
        err instanceof Error ? err.message : t("common.errorUnexpected")
      );
    } finally {
      setPwdLoading(false);
    }
  };

  const handleExportData = async () => {
    setExporting(true);
    setExportDone(false);
    try {
      const bundle = await profileApi.exportData();
      const blob = new Blob([JSON.stringify(bundle, null, 2)], {
        type: "application/json",
      });
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = `fitraa-dados-${new Date().toISOString().slice(0, 10)}.json`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
      setExportDone(true);
      setTimeout(() => setExportDone(false), 3000);
    } finally {
      setExporting(false);
    }
  };

  const handleLogoutAll = async () => {
    setLoggingOutAll(true);
    try {
      await authApi.logoutAll();
      await logout();
      onClose();
      router.replace("/login");
    } finally {
      setLoggingOutAll(false);
    }
  };

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex justify-end bg-black/75 backdrop-blur-[1px]"
        role="dialog"
        aria-modal="true"
        aria-label={t("sys.title")}
        onClick={onClose}
      >
      <aside
        className="animate-drawer-in flex h-full w-full max-w-sm flex-col rounded-l-3xl border-l border-hairline-strong bg-surface shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <header className="flex items-center justify-between border-b border-hairline px-5 py-4">
          <div className="border-l-[3px] border-l-accent pl-3">
            <p className="lab-eyebrow text-accent">{t("sys.eyebrow")}</p>
            <h2 className="lab-heading mt-0.5 text-xl">{t("sys.title")}</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label={t("sys.close")}
            className="flex h-9 w-9 items-center justify-center rounded-xl border border-hairline text-ink-muted transition-colors hover:border-hairline-strong hover:bg-elevated hover:text-ink"
          >
            <X className="h-4 w-4" strokeWidth={2} />
          </button>
        </header>

        {/* Scrollable Preferences */}
        <div className="flex-1 space-y-6 overflow-y-auto px-5 py-5 pb-[calc(1.5rem+env(safe-area-inset-bottom))]">
          {/* Open Full Settings Page CTA */}
          <Link
            href="/settings"
            onClick={onClose}
            className="btn-primary min-h-[42px] w-full text-xs"
          >
            <span>{t("sys.openFullSettings")}</span>
            <ExternalLink className="h-3.5 w-3.5" />
          </Link>

          {/* 1. Account & Avatar */}
          {user && (
            <section className="space-y-3">
              <div className="flex items-center gap-2">
                <Shield className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
                <h3 className="lab-eyebrow text-ink-secondary">
                  {t("sys.accountSection")}
                </h3>
              </div>

              <div className="rounded-xl border border-hairline bg-canvas p-3 space-y-3">
                <AvatarUploader size="md" showControls />
                <div className="border-t border-hairline pt-2.5">
                  <p className="truncate text-sm font-bold text-ink">
                    {user.fullName}
                  </p>
                  <p className="truncate font-mono text-[11px] text-ink-muted">
                    {user.email}
                  </p>
                </div>
              </div>

              {/* Change Password */}
              <div className="space-y-2">
                <button
                  type="button"
                  onClick={() => {
                    setPwdOpen((v) => !v);
                    setPwdError(null);
                    setPwdMessage(null);
                  }}
                  className="btn-secondary min-h-[40px] w-full justify-between text-xs"
                >
                  <span className="inline-flex items-center gap-2">
                    <KeyRound className="h-3.5 w-3.5 text-accent" />
                    <span>{t("sys.changePassword")}</span>
                  </span>
                  <span className="font-mono text-[10px] text-ink-muted">
                    {pwdOpen ? "−" : "+"}
                  </span>
                </button>

                {pwdOpen && (
                  <form
                    onSubmit={(e) => void handleChangePassword(e)}
                    className="space-y-2.5 rounded-xl border border-hairline bg-canvas p-3"
                  >
                    <input
                      type="password"
                      required
                      minLength={8}
                      maxLength={128}
                      value={currentPassword}
                      onChange={(e) => setCurrentPassword(e.target.value)}
                      placeholder={t("sys.currentPassword")}
                      className="editorial-input text-xs"
                    />
                    <input
                      type="password"
                      required
                      minLength={8}
                      maxLength={128}
                      value={newPassword}
                      onChange={(e) => setNewPassword(e.target.value)}
                      placeholder={t("sys.newPassword")}
                      className="editorial-input text-xs"
                    />
                    <input
                      type="password"
                      required
                      minLength={8}
                      maxLength={128}
                      value={confirmPassword}
                      onChange={(e) => setConfirmPassword(e.target.value)}
                      placeholder={t("sys.confirmPassword")}
                      className="editorial-input text-xs"
                    />
                    {pwdError && (
                      <p className="text-xs font-semibold text-accent">
                        {pwdError}
                      </p>
                    )}
                    {pwdMessage && (
                      <p className="text-xs font-semibold text-[#22C55E]">
                        {pwdMessage}
                      </p>
                    )}
                    <button
                      type="submit"
                      disabled={pwdLoading}
                      className="btn-primary min-h-[38px] w-full text-xs"
                    >
                      {t("sys.updatePasswordBtn")}
                    </button>
                  </form>
                )}

                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    disabled={exporting}
                    onClick={() => void handleExportData()}
                    className="btn-secondary min-h-[40px] px-2.5 text-[11px]"
                  >
                    <Download className="h-3.5 w-3.5 text-accent" />
                    <span className="truncate">
                      {exportDone ? t("sys.exportSuccess") : t("sys.exportData")}
                    </span>
                  </button>
                  <button
                    type="button"
                    disabled={loggingOutAll}
                    onClick={() => void handleLogoutAll()}
                    className="btn-secondary min-h-[40px] border-accent-border px-2.5 text-[11px] text-accent"
                  >
                    <LogOut className="h-3.5 w-3.5" />
                    <span className="truncate">{t("sys.logoutAll")}</span>
                  </button>
                </div>
              </div>
            </section>
          )}

          {/* 2. Language */}
          <section className="space-y-2.5 border-t border-hairline pt-5">
            <div className="flex items-center gap-2">
              <Globe className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
              <h3 className="lab-eyebrow text-ink-secondary">
                {t("sys.language")}
              </h3>
            </div>
            <div className="grid grid-cols-3 gap-1.5">
              {SUPPORTED_LANGUAGES.map((code) => {
                const active = language === code;
                const meta = LANGUAGE_META[code];
                return (
                  <button
                    key={code}
                    type="button"
                    aria-pressed={active}
                    onClick={() => handleSelectLanguage(code)}
                    className={`flex min-h-[48px] flex-col items-center justify-center rounded-xl border px-2 py-2 text-center transition-colors ${
                      active
                        ? "border-accent bg-accent text-accent-fg"
                        : "border-hairline-strong bg-elevated text-ink-secondary hover:border-ink-muted hover:text-ink"
                    }`}
                  >
                    <span className="font-mono text-[11px] font-extrabold tracking-widest">
                      {meta.shortLabel}
                    </span>
                    <span className="mt-0.5 text-[10px] font-semibold leading-tight">
                      {meta.nativeLabel}
                    </span>
                  </button>
                );
              })}
            </div>
          </section>

          {/* 3. Theme Mode (Dark / Light) */}
          <section className="space-y-2.5 border-t border-hairline pt-5">
            <div className="flex items-center gap-2">
              {isDark ? (
                <Moon className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
              ) : (
                <Sun className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
              )}
              <h3 className="lab-eyebrow text-ink-secondary">
                {t("sys.theme")}
              </h3>
            </div>
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                aria-pressed={isDark}
                onClick={() => void setThemeMode("DARK")}
                className={`flex min-h-[44px] items-center justify-center gap-2 rounded-xl border text-xs font-bold uppercase tracking-wider transition-colors ${
                  isDark
                    ? "border-accent bg-accent text-accent-fg"
                    : "border-hairline-strong bg-elevated text-ink-secondary hover:text-ink"
                }`}
              >
                <Moon className="h-3.5 w-3.5" strokeWidth={2} />
                <span>{t("sys.themeDark")}</span>
              </button>
              <button
                type="button"
                aria-pressed={!isDark}
                onClick={() => void setThemeMode("LIGHT")}
                className={`flex min-h-[44px] items-center justify-center gap-2 rounded-xl border text-xs font-bold uppercase tracking-wider transition-colors ${
                  !isDark
                    ? "border-accent bg-accent text-accent-fg"
                    : "border-hairline-strong bg-elevated text-ink-secondary hover:text-ink"
                }`}
              >
                <Sun className="h-3.5 w-3.5" strokeWidth={2} />
                <span>{t("sys.themeLight")}</span>
              </button>
            </div>
          </section>

          {/* 4. 14 Original Theme Presets */}
          <section className="space-y-2.5 border-t border-hairline pt-5">
            <div className="flex items-center gap-2">
              <Sparkles className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
              <h3 className="lab-eyebrow text-ink-secondary">
                {t("sys.presetTitle")}
              </h3>
            </div>
            <div className="space-y-1.5">
              {THEME_PRESETS.map((preset) => {
                const meta = PRESET_RECOMMENDED_ACCENT[preset];
                const active = themePreset === preset;
                const nameKey = `sys.preset${preset}` as TranslationKey;
                const descKey = `sys.preset${preset}Desc` as TranslationKey;
                return (
                  <button
                    key={preset}
                    type="button"
                    aria-pressed={active}
                    onClick={() => void setThemePreset(preset)}
                    className={`flex w-full items-center justify-between gap-3 rounded-xl border px-3 py-2 text-left transition-colors ${
                      active
                        ? "border-accent bg-accent-soft text-ink"
                        : "border-hairline-strong bg-elevated text-ink-secondary hover:border-ink-muted hover:text-ink"
                    }`}
                  >
                    <div className="min-w-0">
                      <p className="truncate text-xs font-bold text-ink">
                        {t(nameKey)}
                      </p>
                      <p className="truncate text-[11px] text-ink-muted">
                        {t(descKey)}
                      </p>
                    </div>
                    <div className="flex shrink-0 items-center gap-1.5">
                      <span className="flex items-center -space-x-1">
                        {(isDark ? meta.dots : meta.lightDots).map((hex, i) => (
                          <span
                            key={i}
                            className="h-3.5 w-3.5 rounded-full border border-black/30"
                            style={{ backgroundColor: hex }}
                          />
                        ))}
                      </span>
                      {active && (
                        <Check
                          className="h-3.5 w-3.5 text-accent"
                          strokeWidth={2.5}
                        />
                      )}
                    </div>
                  </button>
                );
              })}
            </div>
          </section>

          {/* 5. System Accent Color (11 Clean Swatches — Dynamic White/Black Label!) */}
          <section className="space-y-2.5 border-t border-hairline pt-5">
            <div className="flex items-center gap-2">
              <Palette className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
              <h3 className="lab-eyebrow text-ink-secondary">
                {t("sys.accentColor")}
              </h3>
            </div>
            <div className="grid grid-cols-2 gap-2">
              {ACCENT_COLORS.map((color) => {
                const meta = ACCENT_SWATCH_HEX[color];
                const swatchHex = isDark ? meta.dark : meta.light;
                const active = accentColor === color;
                const label =
                  color === "WHITE" && !isDark
                    ? t("sys.accentBLACK")
                    : t(meta.labelKey);

                return (
                  <button
                    key={color}
                    type="button"
                    aria-pressed={active}
                    onClick={() => void setAccentColor(color)}
                    className={`flex min-h-[42px] items-center justify-between gap-2 rounded-xl border px-3 py-2 text-left transition-colors ${
                      active
                        ? "border-accent bg-accent-soft text-ink"
                        : "border-hairline-strong bg-elevated text-ink-secondary hover:border-ink-muted hover:text-ink"
                    }`}
                  >
                    <span className="flex min-w-0 items-center gap-2.5">
                      <span
                        className="h-4 w-4 shrink-0 rounded-full border border-black/20 shadow-sm"
                        style={{ backgroundColor: swatchHex }}
                        aria-hidden="true"
                      />
                      <span className="truncate text-xs font-bold">{label}</span>
                    </span>
                    {active && (
                      <Check
                        className="h-3.5 w-3.5 shrink-0 text-accent"
                        strokeWidth={2.5}
                      />
                    )}
                  </button>
                );
              })}
            </div>
          </section>

          {/* 6. Timer Sounds (8 Profiles with Preview) */}
          <section className="space-y-3 border-t border-hairline pt-5">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                {soundEnabled ? (
                  <Volume2 className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
                ) : (
                  <VolumeX
                    className="h-3.5 w-3.5 text-ink-muted"
                    strokeWidth={2}
                  />
                )}
                <h3 className="lab-eyebrow text-ink-secondary">
                  {t("sys.timerSounds")}
                </h3>
              </div>
              <button
                type="button"
                onClick={() => void setSoundEnabled(!soundEnabled)}
                aria-pressed={soundEnabled}
                className={`rounded-xl border px-2.5 py-1 text-[11px] font-bold uppercase tracking-wider transition-colors ${
                  soundEnabled
                    ? "border-accent bg-accent-soft text-accent"
                    : "border-hairline-strong bg-elevated text-ink-muted"
                }`}
              >
                {soundEnabled
                  ? t("settings.soundActive")
                  : t("settings.soundMuted")}
              </button>
            </div>

            <div className="grid grid-cols-2 gap-1.5">
              {SOUND_PROFILES_LIST.map((profile) => {
                const active = soundProfile === profile;
                return (
                  <button
                    key={profile}
                    type="button"
                    aria-pressed={active}
                    onClick={() => handleSelectSoundProfile(profile)}
                    className={`flex min-h-[40px] items-center justify-between gap-1.5 rounded-xl border px-2.5 py-2 text-left text-xs font-semibold transition-colors ${
                      active
                        ? "border-accent bg-accent-soft text-ink"
                        : "border-hairline bg-canvas text-ink-secondary hover:border-hairline-strong hover:text-ink"
                    }`}
                  >
                    <span className="truncate">{t(SOUND_LABEL_KEYS[profile])}</span>
                    {active && (
                      <Check
                        className="h-3.5 w-3.5 shrink-0 text-accent"
                        strokeWidth={2.5}
                      />
                    )}
                  </button>
                );
              })}
            </div>

            <button
              type="button"
              onClick={() => timerSoundEngine.playPreview(soundProfile)}
              className="btn-secondary min-h-[40px] w-full text-xs"
            >
              <Volume2 className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
              <span>{t("sys.testSound")}</span>
            </button>
          </section>

          {/* 7. Weight Unit */}
          <section className="space-y-2.5 border-t border-hairline pt-5">
            <div className="flex items-center gap-2">
              <Scale className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
              <h3 className="lab-eyebrow text-ink-secondary">
                {t("sys.weightUnit")}
              </h3>
            </div>
            <div className="grid grid-cols-2 gap-2">
              {(
                [
                  {
                    unit: "KG" as WeightUnit,
                    labelKey: "sys.unitKg" as TranslationKey,
                  },
                  {
                    unit: "LB" as WeightUnit,
                    labelKey: "sys.unitLb" as TranslationKey,
                  },
                ] as const
              ).map(({ unit, labelKey }) => {
                const active = weightUnit === unit;
                return (
                  <button
                    key={unit}
                    type="button"
                    aria-pressed={active}
                    onClick={() => void setWeightUnit(unit)}
                    className={`min-h-[44px] rounded-xl border px-2.5 py-2 text-xs font-bold transition-colors ${
                      active
                        ? "border-accent bg-accent text-accent-fg"
                        : "border-hairline-strong bg-elevated text-ink-secondary hover:text-ink"
                    }`}
                  >
                    {t(labelKey)}
                  </button>
                );
              })}
            </div>
          </section>
        </div>
      </aside>
    </div>
    </ModalPortal>
  );
}
