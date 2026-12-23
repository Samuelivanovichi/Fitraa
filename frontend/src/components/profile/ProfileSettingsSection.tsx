"use client";

import React, { useEffect, useMemo, useRef, useState } from "react";
import { Check, ChevronDown, ChevronUp, Save } from "lucide-react";
import { AppSelect } from "@/components/AppSelect";
import { ErrorBanner } from "@/components/ErrorBanner";
import { AvatarUploader } from "@/components/profile/AvatarUploader";
import { useAppearance } from "@/contexts/AppearanceContext";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { profileApi } from "@/lib/api/endpoints";
import type {
  ActivityLevel,
  EquipmentAccess,
  FitnessLevel,
  RecoveryCapacity,
  Sex,
  SplitType,
  StressLevel,
  TrainingGoal,
} from "@/lib/api/types";
import {
  formatActivityLevel,
  formatEquipmentAccess,
  formatFitnessLevel,
  formatGoal,
  formatRecoveryCapacity,
  formatSex,
  formatSplitType,
  formatStressLevel,
  getInjuryOptions,
  getPriorityMuscleOptions,
  PRIMARY_SPLIT_TYPES,
} from "@/lib/format";

const FITNESS_LEVELS: FitnessLevel[] = ["BEGINNER", "INTERMEDIATE", "ADVANCED"];
const SEX_OPTIONS: Sex[] = ["MALE", "FEMALE", "OTHER", "PREFER_NOT_TO_SAY"];
const GOALS: TrainingGoal[] = [
  "HYPERTROPHY",
  "STRENGTH",
  "FAT_LOSS",
  "BODY_RECOMPOSITION",
  "ENDURANCE",
  "GENERAL_HEALTH",
  "ATHLETIC_PERFORMANCE",
];
const EQUIPMENT_OPTIONS: EquipmentAccess[] = [
  "FULL_GYM",
  "HOME_DUMBBELLS",
  "HOME_BARBELL",
  "CALISTHENICS",
  "MINIMAL_BANDS",
];
const STRESS_OPTIONS: StressLevel[] = ["LOW", "MODERATE", "HIGH"];
const RECOVERY_OPTIONS: RecoveryCapacity[] = ["LOW", "MODERATE", "HIGH"];
const ACTIVITY_OPTIONS: ActivityLevel[] = [
  "SEDENTARY",
  "LIGHT",
  "MODERATE",
  "ACTIVE",
  "VERY_ACTIVE",
];

export function ProfileSettingsSection() {
  const { user, setUser } = useAuth();
  const { language, t } = useLanguage();
  const { soundEnabled, weightUnit } = useAppearance();

  const [fichaExpanded, setFichaExpanded] = useState(false);

  // Full Ficha Técnica fields
  const [fullName, setFullName] = useState("");
  const [weightKg, setWeightKg] = useState("");
  const [heightCm, setHeightCm] = useState("");
  const [age, setAge] = useState("");
  const [sex, setSex] = useState<Sex | "">("");
  const [bodyFatPercentage, setBodyFatPercentage] = useState("");
  const [primaryGoal, setPrimaryGoal] = useState<TrainingGoal | "">("");
  const [fitnessLevel, setFitnessLevel] = useState<FitnessLevel | "">("");
  const [trainingExperienceMonths, setTrainingExperienceMonths] = useState("");
  const [daysPerWeekAvailable, setDaysPerWeekAvailable] = useState("");
  const [sessionDurationMinutes, setSessionDurationMinutes] = useState("");
  const [equipmentAccess, setEquipmentAccess] = useState<EquipmentAccess | "">(
    ""
  );
  const [sleepHoursAvg, setSleepHoursAvg] = useState("");
  const [stressLevel, setStressLevel] = useState<StressLevel | "">("");
  const [recoveryCapacity, setRecoveryCapacity] = useState<
    RecoveryCapacity | ""
  >("");
  const [activityLevel, setActivityLevel] = useState<ActivityLevel | "">("");
  const [injuriesLimitations, setInjuriesLimitations] = useState<string[]>([]);
  const [priorityMuscleGroups, setPriorityMuscleGroups] = useState<string[]>(
    []
  );
  const [preferredSplitType, setPreferredSplitType] = useState<SplitType | "">(
    ""
  );

  const [saving, setSaving] = useState(false);
  const [savedNotice, setSavedNotice] = useState(false);
  const [localError, setLocalError] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);
  const savedNoticeTimerRef = useRef<ReturnType<typeof setTimeout> | null>(
    null
  );

  useEffect(() => {
    return () => {
      if (savedNoticeTimerRef.current) {
        clearTimeout(savedNoticeTimerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    if (!user) return;
    setFullName(user.fullName ?? "");
    setWeightKg(user.weightKg != null ? String(user.weightKg) : "");
    setHeightCm(user.heightCm != null ? String(user.heightCm) : "");
    setAge(user.age != null ? String(user.age) : "");
    setSex(user.sex ?? "");
    setBodyFatPercentage(
      user.bodyFatPercentage != null ? String(user.bodyFatPercentage) : ""
    );
    setPrimaryGoal(user.primaryGoal ?? "");
    setFitnessLevel(user.fitnessLevel ?? "");
    setTrainingExperienceMonths(
      user.trainingExperienceMonths != null
        ? String(user.trainingExperienceMonths)
        : ""
    );
    setDaysPerWeekAvailable(
      user.daysPerWeekAvailable != null ? String(user.daysPerWeekAvailable) : ""
    );
    setSessionDurationMinutes(
      user.sessionDurationMinutes != null
        ? String(user.sessionDurationMinutes)
        : ""
    );
    setEquipmentAccess(user.equipmentAccess ?? "");
    setSleepHoursAvg(
      user.sleepHoursAvg != null ? String(user.sleepHoursAvg) : ""
    );
    setStressLevel(user.stressLevel ?? "");
    setRecoveryCapacity(user.recoveryCapacity ?? "");
    setActivityLevel(user.activityLevel ?? "");
    setInjuriesLimitations(user.injuriesLimitations ?? []);
    setPriorityMuscleGroups(user.priorityMuscleGroups ?? []);
    setPreferredSplitType(user.preferredSplitType ?? "");
  }, [user]);

  const injuryOptions = useMemo(() => getInjuryOptions(language), [language]);
  const priorityOptions = useMemo(
    () => getPriorityMuscleOptions(language),
    [language]
  );

  const toggleInjury = (val: string) => {
    setInjuriesLimitations((prev) =>
      prev.includes(val) ? prev.filter((x) => x !== val) : [...prev, val]
    );
  };

  const togglePriority = (val: string) => {
    setPriorityMuscleGroups((prev) =>
      prev.includes(val)
        ? prev.filter((x) => x !== val)
        : prev.length < 10
          ? [...prev, val]
          : prev
    );
  };

  const handleSubmitFicha = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    setSavedNotice(false);
    setError(null);

    if (fullName.trim().length < 2) {
      setLocalError(t("auth.errFullNameMin"));
      return;
    }

    setSaving(true);
    try {
      const parseOptFloat = (s: string) => {
        if (!s.trim()) return null;
        const n = Number.parseFloat(s.replace(",", "."));
        return Number.isFinite(n) ? n : null;
      };
      const parseOptInt = (s: string) => {
        if (!s.trim()) return null;
        const n = Number.parseInt(s, 10);
        return Number.isFinite(n) ? n : null;
      };

      const updated = await profileApi.updateMe({
        fullName: fullName.trim(),
        weightKg: parseOptFloat(weightKg),
        heightCm: parseOptFloat(heightCm),
        age: parseOptInt(age),
        sex: sex || null,
        fitnessLevel: fitnessLevel || null,
        sessionDurationMinutes: parseOptInt(sessionDurationMinutes),
        weightUnit,
        soundEnabled,
        language,
        onboardingCompleted: true,
        primaryGoal: primaryGoal || null,
        trainingExperienceMonths: parseOptInt(trainingExperienceMonths),
        daysPerWeekAvailable: parseOptInt(daysPerWeekAvailable),
        equipmentAccess: equipmentAccess || null,
        sleepHoursAvg: parseOptFloat(sleepHoursAvg),
        stressLevel: stressLevel || null,
        recoveryCapacity: recoveryCapacity || null,
        bodyFatPercentage: parseOptFloat(bodyFatPercentage),
        activityLevel: activityLevel || null,
        injuriesLimitations,
        priorityMuscleGroups,
        preferredSplitType: preferredSplitType || null,
      });

      setUser(updated);
      setSavedNotice(true);
      if (savedNoticeTimerRef.current) {
        clearTimeout(savedNoticeTimerRef.current);
      }
      savedNoticeTimerRef.current = setTimeout(() => {
        setSavedNotice(false);
      }, 3000);
    } catch (err) {
      setError(err);
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="space-y-4">
      <div className="border-l-[3px] border-l-accent pl-3">
        <p className="lab-eyebrow text-accent">
          {t("settings.sectionEyebrow")}
        </p>
        <h2 className="lab-heading mt-0.5 text-2xl">
          {t("settings.sectionTitle")}
        </h2>
      </div>

      {/* Profile Photo Upload + Crop Card */}
      <div className="editorial-card p-4 space-y-2.5">
        <p className="lab-eyebrow text-accent">{t("sys.avatarChange")}</p>
        <AvatarUploader size="lg" showControls />
      </div>

      {/* Collapsible Scientific Athlete Sheet (Ficha Técnica) */}
      <div className="editorial-card overflow-hidden">
        <button
          type="button"
          onClick={() => setFichaExpanded((v) => !v)}
          aria-expanded={fichaExpanded}
          className="flex w-full items-center justify-between gap-3 p-4 text-left transition-colors hover:bg-canvas/50"
        >
          <div className="min-w-0">
            <p className="lab-eyebrow text-accent">{t("settings.fichaTitle")}</p>
            <p className="mt-1 truncate font-mono text-xs text-ink-secondary tabular-nums">
              {t("settings.fichaSummary", {
                weight: user?.weightKg ?? "—",
                height: user?.heightCm ?? "—",
                days: user?.daysPerWeekAvailable ?? "—",
                duration: user?.sessionDurationMinutes ?? "—",
              })}
            </p>
          </div>
          <span className="inline-flex shrink-0 items-center gap-1 rounded-xl border border-hairline-strong bg-elevated px-2.5 py-1.5 text-[11px] font-bold uppercase tracking-wider text-ink">
            <span>
              {fichaExpanded
                ? t("settings.fichaCollapse")
                : t("settings.fichaExpand")}
            </span>
            {fichaExpanded ? (
              <ChevronUp className="h-3.5 w-3.5 text-accent" />
            ) : (
              <ChevronDown className="h-3.5 w-3.5 text-accent" />
            )}
          </span>
        </button>

        {fichaExpanded && (
          <form
            onSubmit={handleSubmitFicha}
            className="space-y-5 border-t border-hairline p-4"
          >
            {localError && (
              <div
                role="alert"
                className="rounded-xl border border-[#FCA5A5] border-l-[3px] border-l-accent bg-[#FEF2F2] px-3.5 py-2.5 text-xs font-semibold text-[#991B1B] dark:border-[#591D23] dark:border-l-accent dark:bg-[#2A1215] dark:text-[#FCA5A5]"
              >
                {localError}
              </div>
            )}
            <ErrorBanner error={error} />

            {savedNotice && (
              <div className="flex items-center gap-2 rounded-xl border border-[#1B432C] bg-[#0E2417] px-3.5 py-2.5 text-xs font-bold uppercase tracking-wider text-[#22C55E]">
                <Check className="h-4 w-4" strokeWidth={2.5} />
                <span>{t("settings.savedSuccess")}</span>
              </div>
            )}

            {/* Identity */}
            <div className="space-y-3">
              <h4 className="lab-eyebrow text-accent">
                {t("settings.sectionIdentity")}
              </h4>
              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label
                    htmlFor="profile-full-name"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("auth.fullNameLabel")}
                  </label>
                  <input
                    id="profile-full-name"
                    type="text"
                    required
                    minLength={2}
                    maxLength={120}
                    value={fullName}
                    onChange={(e) => setFullName(e.target.value)}
                    className="editorial-input"
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-email"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("auth.emailLabel")}
                  </label>
                  <input
                    id="profile-email"
                    type="email"
                    value={user?.email ?? ""}
                    disabled
                    className="editorial-input cursor-not-allowed font-mono opacity-60"
                  />
                </div>
              </div>
            </div>

            {/* Biometrics */}
            <div className="space-y-3 border-t border-hairline pt-4">
              <h4 className="lab-eyebrow text-accent">
                {t("settings.sectionBiometrics")}
              </h4>
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
                <div>
                  <label
                    htmlFor="profile-weight"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("onboarding.weightKg").replace(" *", "")}
                  </label>
                  <input
                    id="profile-weight"
                    type="number"
                    min={20}
                    max={400}
                    step="0.01"
                    value={weightKg}
                    onChange={(e) => setWeightKg(e.target.value)}
                    className="editorial-input font-mono tabular-nums"
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-height"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("onboarding.heightCm").replace(" *", "")}
                  </label>
                  <input
                    id="profile-height"
                    type="number"
                    min={80}
                    max={260}
                    step="0.01"
                    value={heightCm}
                    onChange={(e) => setHeightCm(e.target.value)}
                    className="editorial-input font-mono tabular-nums"
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-age"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("onboarding.age").replace(" *", "")}
                  </label>
                  <input
                    id="profile-age"
                    type="number"
                    min={13}
                    max={120}
                    value={age}
                    onChange={(e) => setAge(e.target.value)}
                    className="editorial-input font-mono tabular-nums"
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-sex"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("onboarding.sex").replace(" *", "")}
                  </label>
                  <AppSelect
                    id="profile-sex"
                    title={t("onboarding.sex").replace(" *", "")}
                    value={sex}
                    onChange={(val) => setSex(val as Sex | "")}
                    triggerSize="sm"
                    options={[
                      { value: "", label: t("common.notInformed") },
                      ...SEX_OPTIONS.map((opt) => ({
                        value: opt,
                        label: formatSex(opt, language),
                      })),
                    ]}
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-bf"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.bodyFatOpt")}
                  </label>
                  <input
                    id="profile-bf"
                    type="number"
                    min={3}
                    max={65}
                    step="0.1"
                    value={bodyFatPercentage}
                    onChange={(e) => setBodyFatPercentage(e.target.value)}
                    className="editorial-input font-mono tabular-nums"
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-activity"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.dailyActivity")}
                  </label>
                  <AppSelect
                    id="profile-activity"
                    title={t("settings.dailyActivity")}
                    value={activityLevel}
                    onChange={(val) =>
                      setActivityLevel(val as ActivityLevel | "")
                    }
                    triggerSize="sm"
                    options={[
                      { value: "", label: t("common.notInformed") },
                      ...ACTIVITY_OPTIONS.map((opt) => ({
                        value: opt,
                        label: formatActivityLevel(opt, language),
                      })),
                    ]}
                  />
                </div>
              </div>
            </div>

            {/* Training & Equipment */}
            <div className="space-y-3 border-t border-hairline pt-4">
              <h4 className="lab-eyebrow text-accent">
                {t("settings.sectionTraining")}
              </h4>
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
                <div>
                  <label
                    htmlFor="profile-goal"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("onboarding.primaryGoal").replace(" *", "")}
                  </label>
                  <AppSelect
                    id="profile-goal"
                    title={t("onboarding.primaryGoal").replace(" *", "")}
                    value={primaryGoal}
                    onChange={(val) =>
                      setPrimaryGoal(val as TrainingGoal | "")
                    }
                    triggerSize="sm"
                    options={[
                      { value: "", label: t("common.notInformed") },
                      ...GOALS.map((g) => ({
                        value: g,
                        label: formatGoal(g, language),
                      })),
                    ]}
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-level"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("onboarding.fitnessLevel").replace(" *", "")}
                  </label>
                  <AppSelect
                    id="profile-level"
                    title={t("onboarding.fitnessLevel").replace(" *", "")}
                    value={fitnessLevel}
                    onChange={(val) =>
                      setFitnessLevel(val as FitnessLevel | "")
                    }
                    triggerSize="sm"
                    options={[
                      { value: "", label: t("common.notInformed") },
                      ...FITNESS_LEVELS.map((lvl) => ({
                        value: lvl,
                        label: formatFitnessLevel(lvl, language),
                      })),
                    ]}
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-exp"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.expMonths")}
                  </label>
                  <input
                    id="profile-exp"
                    type="number"
                    min={0}
                    max={600}
                    value={trainingExperienceMonths}
                    onChange={(e) =>
                      setTrainingExperienceMonths(e.target.value)
                    }
                    className="editorial-input font-mono tabular-nums"
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-days"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.daysAvailable")}
                  </label>
                  <AppSelect
                    id="profile-days"
                    title={t("settings.daysAvailable")}
                    value={daysPerWeekAvailable}
                    onChange={setDaysPerWeekAvailable}
                    triggerSize="sm"
                    options={[
                      { value: "", label: t("common.notInformed") },
                      ...[1, 2, 3, 4, 5, 6, 7].map((d) => ({
                        value: String(d),
                        label: `${d} ${t("common.days")}`,
                      })),
                    ]}
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-duration"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.targetDuration")}
                  </label>
                  <input
                    id="profile-duration"
                    type="number"
                    min={15}
                    max={240}
                    value={sessionDurationMinutes}
                    onChange={(e) => setSessionDurationMinutes(e.target.value)}
                    className="editorial-input font-mono tabular-nums"
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-equipment"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.equipment")}
                  </label>
                  <AppSelect
                    id="profile-equipment"
                    title={t("settings.equipment")}
                    value={equipmentAccess}
                    onChange={(val) =>
                      setEquipmentAccess(val as EquipmentAccess | "")
                    }
                    triggerSize="sm"
                    options={[
                      { value: "", label: t("common.notInformed") },
                      ...EQUIPMENT_OPTIONS.map((eq) => ({
                        value: eq,
                        label: formatEquipmentAccess(eq, language),
                      })),
                    ]}
                  />
                </div>
              </div>
            </div>

            {/* Recovery */}
            <div className="space-y-3 border-t border-hairline pt-4">
              <h4 className="lab-eyebrow text-accent">
                {t("settings.sectionRecovery")}
              </h4>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <div>
                  <label
                    htmlFor="profile-sleep"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.sleepAvg")}
                  </label>
                  <input
                    id="profile-sleep"
                    type="number"
                    min={3}
                    max={14}
                    step="0.5"
                    value={sleepHoursAvg}
                    onChange={(e) => setSleepHoursAvg(e.target.value)}
                    className="editorial-input font-mono tabular-nums"
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-stress"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.stress")}
                  </label>
                  <AppSelect
                    id="profile-stress"
                    title={t("settings.stress")}
                    value={stressLevel}
                    onChange={(val) => setStressLevel(val as StressLevel | "")}
                    triggerSize="sm"
                    options={[
                      { value: "", label: t("common.notInformed") },
                      ...STRESS_OPTIONS.map((s) => ({
                        value: s,
                        label: formatStressLevel(s, language),
                      })),
                    ]}
                  />
                </div>
                <div>
                  <label
                    htmlFor="profile-recovery"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("settings.recovery")}
                  </label>
                  <AppSelect
                    id="profile-recovery"
                    title={t("settings.recovery")}
                    value={recoveryCapacity}
                    onChange={(val) =>
                      setRecoveryCapacity(val as RecoveryCapacity | "")
                    }
                    triggerSize="sm"
                    options={[
                      { value: "", label: t("common.notInformed") },
                      ...RECOVERY_OPTIONS.map((r) => ({
                        value: r,
                        label: formatRecoveryCapacity(r, language),
                      })),
                    ]}
                  />
                </div>
              </div>
            </div>

            {/* Joints, Priorities, Split */}
            <div className="space-y-3 border-t border-hairline pt-4">
              <h4 className="lab-eyebrow text-accent">
                {t("settings.sectionJoints")}
              </h4>

              <div className="space-y-2.5">
                <div>
                  <span className="block lab-eyebrow text-ink-secondary">
                    {t("settings.injuries")}
                  </span>
                  <p className="mt-0.5 text-[11px] text-ink-muted">
                    {language === "en"
                      ? "Exercises and loads automatically adapt to protect selected areas."
                      : "Exercícios e cargas se adaptam automaticamente para proteger essas áreas."}
                  </p>
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {injuryOptions.map((opt) => {
                    const active = injuriesLimitations.includes(opt.value);
                    return (
                      <button
                        key={opt.value}
                        type="button"
                        onClick={() => toggleInjury(opt.value)}
                        className={`rounded-xl border px-2.5 py-1.5 text-xs font-semibold transition-colors ${
                          active
                            ? "border-accent bg-accent-tint text-accent"
                            : "border-hairline bg-elevated text-ink-secondary"
                        }`}
                      >
                        {opt.label}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <span className="mb-1.5 block lab-eyebrow text-ink-secondary">
                  {t("settings.priorities")}
                </span>
                <div className="flex flex-wrap gap-1.5">
                  {priorityOptions.map((opt) => {
                    const active = priorityMuscleGroups.includes(opt.value);
                    return (
                      <button
                        key={opt.value}
                        type="button"
                        onClick={() => togglePriority(opt.value)}
                        className={`rounded-xl border px-2.5 py-1.5 text-xs font-semibold transition-colors ${
                          active
                            ? "border-accent bg-accent-tint text-accent"
                            : "border-hairline bg-elevated text-ink-secondary"
                        }`}
                      >
                        {opt.label}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <label
                  htmlFor="profile-split"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("settings.preferredSplit")}
                </label>
                <AppSelect
                  id="profile-split"
                  title={t("settings.preferredSplit")}
                  value={preferredSplitType}
                  onChange={(val) =>
                    setPreferredSplitType(val as SplitType | "")
                  }
                  triggerSize="sm"
                  searchable
                  options={[
                    { value: "", label: t("common.automatic") },
                    ...PRIMARY_SPLIT_TYPES.map((st) => ({
                      value: st,
                      label: formatSplitType(st, language),
                    })),
                  ]}
                />
              </div>
            </div>

            <button
              type="submit"
              disabled={saving}
              className="btn-primary min-h-[46px] w-full"
            >
              <Save className="h-4 w-4" strokeWidth={2} />
              <span>
                {saving ? t("common.saving") : t("settings.saveFicha")}
              </span>
            </button>
          </form>
        )}
      </div>
    </section>
  );
}
