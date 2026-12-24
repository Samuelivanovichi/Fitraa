"use client";

import React, { useEffect, useState } from "react";
import dynamic from "next/dynamic";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  AlertTriangle,
  ArrowLeft,
  Calculator,
  Check,
  Copy,
  Download,
  FileText,
  Globe,
  History,
  KeyRound,
  LogOut,
  Mail,
  MessageSquare,
  Moon,
  Palette,
  Scale,
  Send,
  Sliders,
  Smartphone,
  Sparkles,
  Sun,
  Trash2,
  Vibrate,
  Volume2,
  VolumeX,
  X,
} from "lucide-react";
import { ModalPortal } from "@/components/ModalPortal";
const TrainingToolsModal = dynamic(
  () =>
    import("@/components/TrainingToolsModal").then(
      (m) => m.TrainingToolsModal
    ),
  { ssr: false }
);
import {
  ACCENT_COLORS,
  PRESET_RECOMMENDED_ACCENT,
  SOUND_PROFILES_LIST,
  THEME_PRESETS,
  triggerHaptic,
  useAppearance,
} from "@/contexts/AppearanceContext";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { authApi, profileApi, supportApi } from "@/lib/api/endpoints";
import type {
  AccentColor,
  SecurityAuditEventView,
  SoundProfile,
  SupportTicketView,
  WeightUnit,
} from "@/lib/api/types";
import type { TranslationKey } from "@/lib/i18n/translations";
import {
  type AppLanguage,
  LANGUAGE_META,
  SUPPORTED_LANGUAGES,
} from "@/lib/i18n/types";
import { timerSoundEngine } from "@/lib/timer/soundEngine";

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

function ToggleRow({
  label,
  checked,
  onToggle,
}: {
  label: string;
  checked: boolean;
  onToggle: () => void;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      onClick={onToggle}
      className="flex min-h-[44px] w-full items-center justify-between gap-3 rounded-xl border border-hairline bg-canvas px-3 py-2 text-left transition-colors hover:border-hairline-strong"
    >
      <span className="text-xs font-semibold text-ink">{label}</span>
      <span
        className={`relative inline-flex h-5 w-9 shrink-0 items-center rounded-full transition-colors ${
          checked ? "bg-accent" : "bg-hairline-strong"
        }`}
      >
        <span
          className={`inline-block h-3.5 w-3.5 rounded-full bg-white shadow transition-transform ${
            checked ? "translate-x-4" : "translate-x-1"
          }`}
        />
      </span>
    </button>
  );
}

export default function SettingsPage() {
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
    trainingPrefs,
    setThemeMode,
    setThemePreset,
    setAccentColor,
    setSoundProfile,
    setSoundEnabled,
    setWeightUnit,
    updateTrainingPrefs,
  } = useAppearance();

  const [toolsOpen, setToolsOpen] = useState(false);
  const [pwdOpen, setPwdOpen] = useState(false);
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [pwdLoading, setPwdLoading] = useState(false);
  const [pwdMsg, setPwdMsg] = useState<string | null>(null);
  const [pwdErr, setPwdErr] = useState<string | null>(null);
  const [exporting, setExporting] = useState(false);
  const [exportDone, setExportDone] = useState(false);
  const [cacheCleared, setCacheCleared] = useState(false);
  const [copiedLink, setCopiedLink] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);
  const [securityEvents, setSecurityEvents] = useState<SecurityAuditEventView[]>([]);
  const [eventsOpen, setEventsOpen] = useState(false);
  const [deleteOpen, setDeleteOpen] = useState(false);
  const [deletePassword, setDeletePassword] = useState("");
  const [deleteLoading, setDeleteLoading] = useState(false);
  const [deleteError, setDeleteError] = useState<string | null>(null);
  const [supportCategory, setSupportCategory] = useState("TREINO");
  const [supportSubject, setSupportSubject] = useState("");
  const [supportMessage, setSupportMessage] = useState("");
  const [supportSending, setSupportSending] = useState(false);
  const [supportSuccess, setSupportSuccess] = useState<string | null>(null);
  const [supportError, setSupportError] = useState<string | null>(null);
  const [supportTickets, setSupportTickets] = useState<SupportTicketView[]>([]);
  const [ticketsOpen, setTicketsOpen] = useState(false);

  useEffect(() => {
    if (!ticketsOpen || supportTickets.length > 0) return;
    supportApi
      .listMyTickets()
      .then((list) => setSupportTickets(list))
      .catch(() => {});
  }, [ticketsOpen, supportTickets.length]);

  const handleSendSupport = async (e: React.FormEvent) => {
    e.preventDefault();
    setSupportError(null);
    setSupportSuccess(null);
    setSupportSending(true);
    try {
      const created = await supportApi.createTicket({
        category: supportCategory,
        subject: supportSubject.trim(),
        message: supportMessage.trim(),
      });
      setSupportTickets((prev) => [created, ...prev]);
      setSupportSubject("");
      setSupportMessage("");
      setSupportSuccess(
        `Mensagem enviada! Protocolo #${created.protocol}. Responderemos no seu e-mail cadastrado.`
      );
    } catch (err) {
      setSupportError(
        err instanceof Error
          ? err.message
          : "Não foi possível enviar sua mensagem agora."
      );
    } finally {
      setSupportSending(false);
    }
  };

  useEffect(() => {
    if (!eventsOpen || securityEvents.length > 0) return;
    profileApi
      .getSecurityEvents()
      .then((list) => setSecurityEvents(list))
      .catch(() => {});
  }, [eventsOpen, securityEvents.length]);

  const handleDeleteAccount = async (e: React.FormEvent) => {
    e.preventDefault();
    setDeleteError(null);
    if (!deletePassword.trim()) {
      setDeleteError("Informe sua senha atual para confirmar.");
      return;
    }
    setDeleteLoading(true);
    try {
      await profileApi.deleteAccount(deletePassword);
      router.replace("/login");
    } catch (err) {
      setDeleteError(
        err instanceof Error ? err.message : "Não foi possível excluir a conta."
      );
    } finally {
      setDeleteLoading(false);
    }
  };

  const isDark = themeMode === "DARK";

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setPwdErr(null);
    setPwdMsg(null);
    if (newPassword !== confirmPassword) {
      setPwdErr(t("sys.passwordMismatch"));
      return;
    }
    setPwdLoading(true);
    try {
      await authApi.changePassword({ currentPassword, newPassword });
      setPwdMsg(t("sys.passwordUpdated"));
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
    } catch (err) {
      setPwdErr(
        err instanceof Error ? err.message : t("common.errorUnexpected")
      );
    } finally {
      setPwdLoading(false);
    }
  };

  const handleExport = async () => {
    setExporting(true);
    try {
      const bundle = await profileApi.exportData();
      const blob = new Blob([JSON.stringify(bundle, null, 2)], {
        type: "application/json",
      });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `fitraa-dados-${new Date().toISOString().slice(0, 10)}.json`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
      setExportDone(true);
      setTimeout(() => setExportDone(false), 3000);
    } finally {
      setExporting(false);
    }
  };

  const handleClearOfflineCache = async () => {
    if (typeof window !== "undefined" && "caches" in window) {
      const keys = await window.caches.keys();
      await Promise.all(keys.map((k) => window.caches.delete(k)));
    }
    setCacheCleared(true);
    setTimeout(() => setCacheCleared(false), 3000);
  };

  const handleCopyAppLink = async () => {
    if (typeof window === "undefined") return;
    try {
      await navigator.clipboard.writeText(window.location.origin);
      setCopiedLink(true);
      setTimeout(() => setCopiedLink(false), 2500);
    } catch {
      // Ignore clipboard failure
    }
  };

  const handleLogoutAll = async () => {
    setLoggingOut(true);
    try {
      await authApi.logoutAll();
      await logout();
      router.replace("/login");
    } finally {
      setLoggingOut(false);
    }
  };

  const handleSignOut = async () => {
    setLoggingOut(true);
    try {
      await logout();
      router.replace("/login");
    } finally {
      setLoggingOut(false);
    }
  };

  return (
    <div className="space-y-6 pb-8">
      {/* Header */}
      <header className="flex items-center justify-between gap-3 border-b border-hairline pb-4">
        <div className="border-l-[3px] border-l-accent pl-3">
          <p className="lab-eyebrow text-accent">{t("sys.eyebrow")}</p>
          <h1 className="lab-heading mt-0.5 text-2xl">{t("sys.title")}</h1>
        </div>
        <button
          type="button"
          onClick={() => {
            if (typeof window !== "undefined" && window.history.length > 1) {
              router.back();
            } else {
              router.push("/today");
            }
          }}
          className="btn-secondary min-h-[40px] text-xs"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          <span>{language === "en" ? "Back" : language === "es" ? "Volver" : "Voltar"}</span>
        </button>
      </header>

      {/* 1. Appearance: Dark/Light + 14 Theme Presets + 11 Clean Accent Colors */}
      <section className="lab-card-accent p-4 space-y-5">
        <div className="flex items-center gap-2">
          <Sparkles className="h-4 w-4 text-accent" />
          <h2 className="lab-heading text-lg">{t("sys.presetTitle")}</h2>
        </div>

        {/* Light / Dark Mode */}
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
            <Moon className="h-3.5 w-3.5" />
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
            <Sun className="h-3.5 w-3.5" />
            <span>{t("sys.themeLight")}</span>
          </button>
        </div>

        {/* 14 Theme Presets Visual Grid */}
        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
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
                className={`flex items-center justify-between gap-3 rounded-xl border px-3 py-2.5 text-left transition-colors ${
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

        {/* 11 Clean Accent Colors */}
        <div className="space-y-2.5 border-t border-hairline pt-4">
          <div className="flex items-center gap-2">
            <Palette className="h-3.5 w-3.5 text-accent" />
            <h3 className="lab-eyebrow text-ink-secondary">
              {t("sys.accentColor")}
            </h3>
          </div>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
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
                  <span className="flex min-w-0 items-center gap-2">
                    <span
                      className="h-4 w-4 shrink-0 rounded-full border border-black/20"
                      style={{ backgroundColor: swatchHex }}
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
        </div>
      </section>

      {/* 3. Pro Workout & Timer Preferences */}
      <section className="editorial-card p-4 space-y-4">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Sliders className="h-4 w-4 text-accent" />
            <h2 className="lab-heading text-lg">{t("sys.trainingSection")}</h2>
          </div>
          <button
            type="button"
            onClick={() => setToolsOpen(true)}
            className="btn-secondary min-h-[34px] px-2.5 py-1 text-[11px]"
          >
            <Calculator className="h-3.5 w-3.5 text-accent" />
            <span>{t("tools.openBtn")}</span>
          </button>
        </div>

        {/* Default Rest & Prepare Countdown */}
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div className="space-y-1.5">
            <span className="lab-eyebrow text-ink-secondary">
              {t("sys.defaultRest")}
            </span>
            <div className="grid grid-cols-4 gap-1.5">
              {([60, 90, 120, 180] as const).map((sec) => (
                <button
                  key={sec}
                  type="button"
                  onClick={() =>
                    updateTrainingPrefs({ defaultRestSeconds: sec })
                  }
                  className={`min-h-[38px] rounded-xl border font-mono text-xs font-bold ${
                    trainingPrefs.defaultRestSeconds === sec
                      ? "border-accent bg-accent text-accent-fg"
                      : "border-hairline-strong bg-elevated text-ink-secondary"
                  }`}
                >
                  {sec}s
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-1.5">
            <span className="lab-eyebrow text-ink-secondary">
              {t("sys.prepareSeconds")}
            </span>
            <div className="grid grid-cols-4 gap-1.5">
              {([0, 3, 5, 10] as const).map((sec) => (
                <button
                  key={sec}
                  type="button"
                  onClick={() => updateTrainingPrefs({ prepareSeconds: sec })}
                  className={`min-h-[38px] rounded-xl border font-mono text-xs font-bold ${
                    trainingPrefs.prepareSeconds === sec
                      ? "border-accent bg-accent text-accent-fg"
                      : "border-hairline-strong bg-elevated text-ink-secondary"
                  }`}
                >
                  {sec === 0 ? "0s" : `${sec}s`}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Barbell Weight & Weight Unit */}
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div className="space-y-1.5">
            <span className="lab-eyebrow text-ink-secondary">
              {t("sys.barbellWeight")}
            </span>
            <div className="grid grid-cols-3 gap-1.5">
              {([10, 15, 20] as const).map((kg) => (
                <button
                  key={kg}
                  type="button"
                  onClick={() => updateTrainingPrefs({ barbellWeightKg: kg })}
                  className={`min-h-[38px] rounded-xl border font-mono text-xs font-bold ${
                    trainingPrefs.barbellWeightKg === kg
                      ? "border-accent bg-accent text-accent-fg"
                      : "border-hairline-strong bg-elevated text-ink-secondary"
                  }`}
                >
                  {kg} kg
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-1.5">
            <span className="inline-flex items-center gap-1.5 lab-eyebrow text-ink-secondary">
              <Scale className="h-3 w-3 text-accent" />
              {t("sys.weightUnit")}
            </span>
            <div className="grid grid-cols-2 gap-1.5">
              {(
                [
                  { unit: "KG" as WeightUnit, labelKey: "sys.unitKg" as TranslationKey },
                  { unit: "LB" as WeightUnit, labelKey: "sys.unitLb" as TranslationKey },
                ] as const
              ).map(({ unit, labelKey }) => (
                <button
                  key={unit}
                  type="button"
                  onClick={() => void setWeightUnit(unit)}
                  className={`min-h-[38px] rounded-xl border px-2 text-xs font-bold ${
                    weightUnit === unit
                      ? "border-accent bg-accent text-accent-fg"
                      : "border-hairline-strong bg-elevated text-ink-secondary"
                  }`}
                >
                  {t(labelKey)}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Pro Toggles */}
        <div className="space-y-2 pt-1">
          <ToggleRow
            label={t("sys.autoStartRest")}
            checked={trainingPrefs.autoStartRest}
            onToggle={() =>
              updateTrainingPrefs({
                autoStartRest: !trainingPrefs.autoStartRest,
              })
            }
          />
          <ToggleRow
            label={t("sys.keepScreenAwake")}
            checked={trainingPrefs.keepScreenAwake}
            onToggle={() =>
              updateTrainingPrefs({
                keepScreenAwake: !trainingPrefs.keepScreenAwake,
              })
            }
          />
          <ToggleRow
            label={t("sys.hapticsEnabled")}
            checked={trainingPrefs.hapticsEnabled}
            onToggle={() => {
              const next = !trainingPrefs.hapticsEnabled;
              updateTrainingPrefs({ hapticsEnabled: next });
              if (next) triggerHaptic([25, 30, 25]);
            }}
          />
        </div>
      </section>

      {/* 4. Audio & 8 Sound Profiles */}
      <section className="editorial-card p-4 space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            {soundEnabled ? (
              <Volume2 className="h-4 w-4 text-accent" />
            ) : (
              <VolumeX className="h-4 w-4 text-ink-muted" />
            )}
            <h2 className="lab-heading text-lg">{t("sys.timerSounds")}</h2>
          </div>
          <button
            type="button"
            onClick={() => void setSoundEnabled(!soundEnabled)}
            className={`rounded-xl border px-2.5 py-1 text-[11px] font-bold uppercase tracking-wider ${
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

        <div className="grid grid-cols-2 gap-1.5 sm:grid-cols-4">
          {SOUND_PROFILES_LIST.map((profile) => {
            const active = soundProfile === profile;
            return (
              <button
                key={profile}
                type="button"
                onClick={() => {
                  void setSoundProfile(profile);
                  timerSoundEngine.playPreview(profile);
                  if (trainingPrefs.hapticsEnabled) triggerHaptic(18);
                }}
                className={`flex min-h-[42px] items-center justify-between gap-1.5 rounded-xl border px-2.5 py-2 text-left text-xs font-semibold transition-colors ${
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
          onClick={() => {
            timerSoundEngine.playPreview(soundProfile);
            if (trainingPrefs.hapticsEnabled) triggerHaptic(25);
          }}
          className="btn-secondary min-h-[40px] w-full text-xs"
        >
          <Vibrate className="h-3.5 w-3.5 text-accent" />
          <span>{t("sys.testSound")}</span>
        </button>
      </section>

      {/* 5. Language */}
      <section className="editorial-card p-4 space-y-3">
        <div className="flex items-center gap-2">
          <Globe className="h-4 w-4 text-accent" />
          <h2 className="lab-heading text-lg">{t("sys.language")}</h2>
        </div>
        <div className="grid grid-cols-3 gap-2">
          {SUPPORTED_LANGUAGES.map((code: AppLanguage) => {
            const active = language === code;
            const meta = LANGUAGE_META[code];
            return (
              <button
                key={code}
                type="button"
                onClick={() => void setLanguage(code, true)}
                className={`flex min-h-[48px] flex-col items-center justify-center rounded-xl border px-2 py-2 ${
                  active
                    ? "border-accent bg-accent text-accent-fg"
                    : "border-hairline-strong bg-elevated text-ink-secondary hover:text-ink"
                }`}
              >
                <span className="font-mono text-xs font-extrabold tracking-widest">
                  {meta.shortLabel}
                </span>
                <span className="mt-0.5 text-[11px] font-semibold">
                  {meta.nativeLabel}
                </span>
              </button>
            );
          })}
        </div>
      </section>

      {/* 6. Security, Data & Offline Cache */}
      <section className="editorial-card p-4 space-y-3">
        <div className="flex items-center gap-2">
          <KeyRound className="h-4 w-4 text-accent" />
          <h2 className="lab-heading text-lg">{t("sys.accountSection")}</h2>
        </div>

        <button
          type="button"
          onClick={() => {
            setPwdOpen((v) => !v);
            setPwdErr(null);
            setPwdMsg(null);
          }}
          className="btn-secondary min-h-[42px] w-full justify-between text-xs"
        >
          <span className="inline-flex items-center gap-2">
            <KeyRound className="h-3.5 w-3.5 text-accent" />
            <span>{t("sys.changePassword")}</span>
          </span>
          <span className="font-mono">{pwdOpen ? "−" : "+"}</span>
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
            {pwdErr && <p className="text-xs font-semibold text-accent">{pwdErr}</p>}
            {pwdMsg && (
              <p className="text-xs font-semibold text-[#22C55E]">{pwdMsg}</p>
            )}
            <button
              type="submit"
              disabled={pwdLoading}
              className="btn-primary min-h-[40px] w-full text-xs"
            >
              {t("sys.updatePasswordBtn")}
            </button>
          </form>
        )}

        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
          <button
            type="button"
            disabled={exporting}
            onClick={() => void handleExport()}
            className="btn-secondary min-h-[42px] text-xs"
          >
            <Download className="h-3.5 w-3.5 text-accent" />
            <span>{exportDone ? t("sys.exportSuccess") : t("sys.exportData")}</span>
          </button>
          <button
            type="button"
            onClick={() => void handleClearOfflineCache()}
            className="btn-secondary min-h-[42px] text-xs"
          >
            <Trash2 className="h-3.5 w-3.5 text-accent" />
            <span>
              {cacheCleared ? t("sys.cacheCleared") : t("sys.clearOfflineCache")}
            </span>
          </button>
        </div>

        <button
          type="button"
          disabled={loggingOut}
          onClick={() => void handleLogoutAll()}
          className="btn-secondary min-h-[42px] w-full border-accent-border text-xs text-accent"
        >
          <LogOut className="h-3.5 w-3.5" />
          <span>{t("sys.logoutAll")}</span>
        </button>

        {/* LGPD Privacy & Activity Controls */}
        <div className="space-y-2.5 border-t border-hairline pt-3">
          <div className="flex items-center justify-between gap-2">
            <span className="text-xs font-bold text-ink">
              Privacidade &amp; LGPD (Lei nº 13.709/2018)
            </span>
            <Link
              href="/privacy"
              className="inline-flex items-center gap-1 text-xs font-semibold text-accent hover:underline"
            >
              <FileText className="h-3.5 w-3.5" />
              <span>Ler política</span>
            </Link>
          </div>
          {user?.lgpdConsentAcceptedAt && (
            <p className="text-[11px] text-ink-muted">
              Consentimento registrado (v{user.lgpdConsentVersion || "2026-01"}) em{" "}
              {new Date(user.lgpdConsentAcceptedAt).toLocaleDateString("pt-BR")}.
            </p>
          )}

          <button
            type="button"
            onClick={() => setEventsOpen((v) => !v)}
            className="flex min-h-[40px] w-full items-center justify-between rounded-xl border border-hairline bg-canvas px-3 text-xs font-semibold text-ink hover:border-hairline-strong"
          >
            <span className="inline-flex items-center gap-2">
              <History className="h-3.5 w-3.5 text-accent" />
              <span>Atividade de segurança recente</span>
            </span>
            <span className="font-mono text-[10px] text-ink-muted">
              {eventsOpen ? "−" : "+"}
            </span>
          </button>

          {eventsOpen && (
            <div className="max-h-52 space-y-1.5 overflow-y-auto rounded-xl border border-hairline bg-canvas p-2.5">
              {securityEvents.length === 0 ? (
                <p className="py-2 text-center text-[11px] text-ink-muted">
                  Nenhum evento recente registrado.
                </p>
              ) : (
                securityEvents.map((ev) => (
                  <div
                    key={ev.id}
                    className="flex items-center justify-between gap-2 rounded-lg border border-hairline/70 bg-surface px-2.5 py-1.5 text-[11px]"
                  >
                    <div className="min-w-0">
                      <p className="truncate font-semibold text-ink">
                        {ev.eventType.replace(/_/g, " ")}
                      </p>
                      <p className="truncate font-mono text-[10px] text-ink-muted">
                        {new Date(ev.createdAt).toLocaleString("pt-BR")}
                        {ev.maskedIp ? ` · ${ev.maskedIp}` : ""}
                      </p>
                    </div>
                    <span
                      className={`shrink-0 rounded-full px-2 py-0.5 font-mono text-[9px] font-bold ${
                        ev.outcome === "SUCCESS"
                          ? "bg-[#22C55E]/15 text-[#22C55E]"
                          : "bg-accent-soft text-accent"
                      }`}
                    >
                      {ev.outcome}
                    </span>
                  </div>
                ))
              )}
            </div>
          )}

          <button
            type="button"
            onClick={() => {
              setDeletePassword("");
              setDeleteError(null);
              setDeleteOpen(true);
            }}
            className="flex min-h-[42px] w-full items-center justify-center gap-2 rounded-xl border border-[#EF4444]/40 bg-[#EF4444]/10 px-4 text-xs font-bold text-[#EF4444] transition-colors hover:bg-[#EF4444]/15"
          >
            <Trash2 className="h-3.5 w-3.5" />
            <span>Excluir minha conta permanentemente (LGPD)</span>
          </button>
        </div>
      </section>

      {deleteOpen && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-[80] flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
            role="dialog"
            aria-modal="true"
            aria-label="Excluir conta permanentemente"
            onClick={() => !deleteLoading && setDeleteOpen(false)}
          >
            <form
              onSubmit={(e) => void handleDeleteAccount(e)}
              onClick={(e) => e.stopPropagation()}
              className="animate-sheet-up sm:animate-modal-in w-full max-w-sm overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
            >
              <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
                <div className="h-1 w-10 rounded-full bg-hairline-strong" />
              </div>
              <div className="flex items-center justify-between gap-2 border-b border-hairline px-5 py-4">
                <div className="flex items-center gap-2.5">
                  <AlertTriangle className="h-5 w-5 text-[#EF4444]" />
                  <h3 className="text-base font-bold text-ink">Excluir conta</h3>
                </div>
                <button
                  type="button"
                  disabled={deleteLoading}
                  onClick={() => setDeleteOpen(false)}
                  aria-label="Fechar"
                  className="rounded-full p-1 text-ink-muted hover:bg-elevated hover:text-ink"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
              <div className="space-y-3 px-5 py-4">
                <p className="text-xs leading-relaxed text-ink-secondary">
                  Esta ação é irreversível. Seu perfil, ficha, foto, rotinas, histórico de treinos e sessões serão apagados permanentemente conforme a LGPD (Art. 18, VI).
                </p>
                <input
                  type="password"
                  required
                  value={deletePassword}
                  onChange={(e) => setDeletePassword(e.target.value)}
                  placeholder="Digite sua senha atual para confirmar"
                  className="editorial-input text-xs"
                />
                {deleteError && (
                  <p className="text-xs font-semibold text-[#EF4444]">
                    {deleteError}
                  </p>
                )}
              </div>
              <div className="grid grid-cols-2 gap-2 border-t border-hairline bg-canvas/50 px-5 py-3.5">
                <button
                  type="button"
                  disabled={deleteLoading}
                  onClick={() => setDeleteOpen(false)}
                  className="btn-secondary min-h-[42px] text-xs"
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  disabled={deleteLoading}
                  className="min-h-[42px] rounded-xl bg-[#EF4444] px-3 text-xs font-bold text-white transition-colors hover:bg-[#DC2626] disabled:opacity-50"
                >
                  {deleteLoading ? "Excluindo..." : "Confirmar exclusão"}
                </button>
              </div>
            </form>
          </div>
        </ModalPortal>
      )}

      {/* 6.5 Real Support Channel */}
      <section className="editorial-card p-4 space-y-3.5">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <MessageSquare className="h-4 w-4 text-accent" />
            <h2 className="lab-heading text-lg">Falar com o Suporte</h2>
          </div>
          <a
            href="mailto:fitraa.suporte.oficial@gmail.com"
            className="inline-flex items-center gap-1 text-[11px] font-semibold text-accent hover:underline"
          >
            <Mail className="h-3 w-3" />
            <span>E-mail direto</span>
          </a>
        </div>
        <p className="text-xs leading-relaxed text-ink-secondary">
          Dúvidas, bugs ou sugestões? Sua mensagem vai direto para{" "}
          <strong className="text-ink">fitraa.suporte.oficial@gmail.com</strong>{" "}
          e respondemos no seu e-mail cadastrado.
        </p>

        <form onSubmit={(e) => void handleSendSupport(e)} className="space-y-2.5">
          <div className="grid grid-cols-3 gap-1.5">
            {(
              [
                { id: "TREINO", label: "Treino / IA" },
                { id: "BUG", label: "Reportar erro" },
                { id: "CONTA", label: "Conta / Acesso" },
                { id: "SUGESTAO", label: "Sugestão" },
                { id: "LGPD", label: "Privacidade" },
                { id: "OUTRO", label: "Outro" },
              ] as const
            ).map((cat) => (
              <button
                key={cat.id}
                type="button"
                onClick={() => setSupportCategory(cat.id)}
                className={`min-h-[34px] rounded-xl border px-2 text-[11px] font-bold transition-colors ${
                  supportCategory === cat.id
                    ? "border-accent bg-accent text-accent-fg"
                    : "border-hairline bg-canvas text-ink-secondary"
                }`}
              >
                {cat.label}
              </button>
            ))}
          </div>

          <input
            type="text"
            required
            minLength={3}
            maxLength={160}
            value={supportSubject}
            onChange={(e) => setSupportSubject(e.target.value)}
            placeholder="Assunto (ex: Dúvida sobre minha rotina)"
            className="editorial-input text-xs"
          />

          <textarea
            required
            minLength={10}
            maxLength={3000}
            rows={3}
            value={supportMessage}
            onChange={(e) => setSupportMessage(e.target.value)}
            placeholder="Descreva como podemos te ajudar..."
            className="editorial-input resize-none text-xs"
          />

          {supportError && (
            <p className="text-xs font-semibold text-[#EF4444]">{supportError}</p>
          )}
          {supportSuccess && (
            <p className="text-xs font-semibold text-[#22C55E]">{supportSuccess}</p>
          )}

          <div className="flex items-center gap-2">
            <button
              type="submit"
              disabled={supportSending}
              className="btn-primary min-h-[40px] flex-1 rounded-2xl text-xs"
            >
              <Send className="h-3.5 w-3.5" />
              <span>{supportSending ? "Enviando..." : "Enviar ao suporte"}</span>
            </button>
            <button
              type="button"
              onClick={() => setTicketsOpen((v) => !v)}
              className="btn-secondary min-h-[40px] rounded-2xl px-3 text-xs"
            >
              {ticketsOpen ? "Ocultar" : "Meus chamados"}
            </button>
          </div>
        </form>

        {ticketsOpen && (
          <div className="space-y-2 rounded-2xl border border-hairline bg-canvas p-3">
            {supportTickets.length === 0 ? (
              <p className="text-xs text-ink-muted">
                Você ainda não enviou nenhum chamado de suporte.
              </p>
            ) : (
              supportTickets.map((tk) => (
                <div
                  key={tk.id}
                  className="rounded-xl border border-hairline bg-surface px-3 py-2 text-xs"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono font-bold text-accent">
                      #{tk.protocol} · {tk.category}
                    </span>
                    <span className="text-[10px] text-ink-muted">
                      {new Date(tk.createdAt).toLocaleDateString("pt-BR")}
                    </span>
                  </div>
                  <p className="mt-1 font-bold text-ink">{tk.subject}</p>
                  <p className="mt-0.5 line-clamp-2 text-ink-muted">{tk.message}</p>
                </div>
              ))
            )}
          </div>
        )}
      </section>

      {/* 7. Mobile Install & Share with Friends */}
      <section className="editorial-card p-4 space-y-3">
        <div className="flex items-center gap-2">
          <Smartphone className="h-4 w-4 text-accent" />
          <h2 className="lab-heading text-lg">{t("sys.installMobileTitle")}</h2>
        </div>
        <p className="text-xs leading-relaxed text-ink-secondary">
          {t("sys.installMobileDesc")}
        </p>
        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
          <button
            type="button"
            onClick={() => void handleCopyAppLink()}
            className="btn-secondary min-h-[42px] text-xs"
          >
            {copiedLink ? (
              <>
                <Check className="h-3.5 w-3.5 text-[#22C55E]" />
                <span>{t("common.copied")}</span>
              </>
            ) : (
              <>
                <Copy className="h-3.5 w-3.5 text-accent" />
                <span>{t("sys.copyAppLink")}</span>
              </>
            )}
          </button>
          <button
            type="button"
            disabled={loggingOut}
            onClick={() => void handleSignOut()}
            className="btn-secondary min-h-[42px] border-accent-border text-xs text-accent hover:bg-accent-soft"
          >
            <LogOut className="h-3.5 w-3.5" />
            <span>{t("info.signOutBtn")}</span>
          </button>
        </div>
      </section>

      <TrainingToolsModal
        open={toolsOpen}
        onClose={() => setToolsOpen(false)}
      />
    </div>
  );
}
