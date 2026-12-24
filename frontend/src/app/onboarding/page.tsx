"use client";

import React, { Suspense, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import {
  ArrowLeft,
  ArrowRight,
  Check,
  CheckCircle2,
  Dumbbell,
  LogOut,
  SlidersHorizontal,
  Volume2,
  VolumeX,
} from "lucide-react";
import { AppSelect } from "@/components/AppSelect";
import { ErrorBanner } from "@/components/ErrorBanner";
import { FitraaLogo } from "@/components/FitraaLogo";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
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
  WeightUnit,
} from "@/lib/api/types";
import {
  calculateBmi,
  formatActivityLevel,
  formatEquipmentAccess,
  formatFitnessLevel,
  formatGoal,
  formatGoalDescription,
  formatRecoveryCapacity,
  formatSex,
  formatSplitType,
  formatStressLevel,
  getInjuryOptions,
  getPriorityMuscleOptions,
  PRIMARY_SPLIT_TYPES,
  sanitizeNextPath,
} from "@/lib/format";
import type { TranslationKey } from "@/lib/i18n/translations";

const STEPS: { id: number; tag: string; shortKey: TranslationKey }[] = [
  { id: 1, tag: "01", shortKey: "onboarding.step1Short" },
  { id: 2, tag: "02", shortKey: "onboarding.step2Short" },
  { id: 3, tag: "03", shortKey: "onboarding.step3Short" },
  { id: 4, tag: "04", shortKey: "onboarding.step4Short" },
];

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
const FITNESS_LEVELS: FitnessLevel[] = ["BEGINNER", "INTERMEDIATE", "ADVANCED"];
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

function OnboardingContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const nextPath = sanitizeNextPath(searchParams.get("next"));
  const { user, isLoading, isAuthenticated, setUser, logout } = useAuth();
  const { language, t } = useLanguage();

  const [step, setStep] = useState(1);
  const [completed, setCompleted] = useState(false);

  // Step 1
  const [weightKg, setWeightKg] = useState("75");
  const [heightCm, setHeightCm] = useState("175");
  const [age, setAge] = useState("26");
  const [sex, setSex] = useState<Sex>("MALE");
  const [bodyFatPercentage, setBodyFatPercentage] = useState("");

  // Step 2
  const [primaryGoal, setPrimaryGoal] = useState<TrainingGoal>("HYPERTROPHY");
  const [fitnessLevel, setFitnessLevel] =
    useState<FitnessLevel>("INTERMEDIATE");
  const [trainingExperienceMonths, setTrainingExperienceMonths] =
    useState("12");
  const [daysPerWeekAvailable, setDaysPerWeekAvailable] = useState(4);
  const [sessionDurationMinutes, setSessionDurationMinutes] = useState("60");

  // Step 3
  const [equipmentAccess, setEquipmentAccess] =
    useState<EquipmentAccess>("FULL_GYM");
  const [sleepHoursAvg, setSleepHoursAvg] = useState("7.5");
  const [stressLevel, setStressLevel] = useState<StressLevel>("MODERATE");
  const [recoveryCapacity, setRecoveryCapacity] =
    useState<RecoveryCapacity>("MODERATE");
  const [activityLevel, setActivityLevel] = useState<ActivityLevel>("MODERATE");

  // Step 4
  const [injuries, setInjuries] = useState<string[]>([]);
  const [priorityMuscles, setPriorityMuscles] = useState<string[]>([]);
  const [preferredSplitType, setPreferredSplitType] = useState<SplitType | "">(
    ""
  );
  const [weightUnit, setWeightUnit] = useState<WeightUnit>("KG");
  const [soundEnabled, setSoundEnabled] = useState(true);

  const [initialized, setInitialized] = useState(false);
  const [localError, setLocalError] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!isLoading && !isAuthenticated) {
      router.replace("/login");
    }
  }, [isLoading, isAuthenticated, router]);

  useEffect(() => {
    if (!user || initialized) return;
    if (user.weightKg != null) setWeightKg(String(user.weightKg));
    if (user.heightCm != null) setHeightCm(String(user.heightCm));
    if (user.age != null) setAge(String(user.age));
    if (user.sex) setSex(user.sex);
    if (user.bodyFatPercentage != null)
      setBodyFatPercentage(String(user.bodyFatPercentage));
    if (user.primaryGoal) setPrimaryGoal(user.primaryGoal);
    if (user.fitnessLevel) setFitnessLevel(user.fitnessLevel);
    if (user.trainingExperienceMonths != null)
      setTrainingExperienceMonths(String(user.trainingExperienceMonths));
    if (user.daysPerWeekAvailable != null)
      setDaysPerWeekAvailable(user.daysPerWeekAvailable);
    if (user.sessionDurationMinutes != null)
      setSessionDurationMinutes(String(user.sessionDurationMinutes));
    if (user.equipmentAccess) setEquipmentAccess(user.equipmentAccess);
    if (user.sleepHoursAvg != null)
      setSleepHoursAvg(String(user.sleepHoursAvg));
    if (user.stressLevel) setStressLevel(user.stressLevel);
    if (user.recoveryCapacity) setRecoveryCapacity(user.recoveryCapacity);
    if (user.activityLevel) setActivityLevel(user.activityLevel);
    if (user.injuriesLimitations?.length)
      setInjuries(user.injuriesLimitations);
    if (user.priorityMuscleGroups?.length)
      setPriorityMuscles(user.priorityMuscleGroups);
    if (user.preferredSplitType) setPreferredSplitType(user.preferredSplitType);
    if (user.weightUnit) setWeightUnit(user.weightUnit);
    setSoundEnabled(user.soundEnabled);
    setInitialized(true);
  }, [user, initialized]);

  const liveBmi = useMemo(() => {
    const w = Number.parseFloat(weightKg.replace(",", "."));
    const h = Number.parseFloat(heightCm.replace(",", "."));
    return calculateBmi(
      Number.isFinite(w) ? w : null,
      Number.isFinite(h) ? h : null,
      language
    );
  }, [weightKg, heightCm, language]);

  const injuryOptions = useMemo(() => getInjuryOptions(language), [language]);
  const priorityOptions = useMemo(
    () => getPriorityMuscleOptions(language),
    [language]
  );

  const toggleInjury = (val: string) => {
    setInjuries((prev) =>
      prev.includes(val) ? prev.filter((x) => x !== val) : [...prev, val]
    );
  };

  const togglePriorityMuscle = (val: string) => {
    setPriorityMuscles((prev) =>
      prev.includes(val)
        ? prev.filter((x) => x !== val)
        : prev.length < 10
          ? [...prev, val]
          : prev
    );
  };

  const validateCurrentStep = (): boolean => {
    setLocalError(null);
    if (step === 1) {
      const w = Number.parseFloat(weightKg.replace(",", "."));
      if (!Number.isFinite(w) || w < 20 || w > 400) {
        setLocalError(t("onboarding.errWeight"));
        return false;
      }
      const h = Number.parseFloat(heightCm.replace(",", "."));
      if (!Number.isFinite(h) || h < 80 || h > 260) {
        setLocalError(t("onboarding.errHeight"));
        return false;
      }
      const a = Number.parseInt(age, 10);
      if (!Number.isFinite(a) || a < 13 || a > 120) {
        setLocalError(t("onboarding.errAge"));
        return false;
      }
      if (bodyFatPercentage.trim() !== "") {
        const bf = Number.parseFloat(bodyFatPercentage.replace(",", "."));
        if (!Number.isFinite(bf) || bf < 3 || bf > 65) {
          setLocalError(t("onboarding.errBodyFat"));
          return false;
        }
      }
    } else if (step === 2) {
      const exp = Number.parseInt(trainingExperienceMonths, 10);
      if (!Number.isFinite(exp) || exp < 0 || exp > 600) {
        setLocalError(t("onboarding.errExp"));
        return false;
      }
      const dur = Number.parseInt(sessionDurationMinutes, 10);
      if (!Number.isFinite(dur) || dur < 15 || dur > 240) {
        setLocalError(t("onboarding.errDuration"));
        return false;
      }
    } else if (step === 3) {
      const sl = Number.parseFloat(sleepHoursAvg.replace(",", "."));
      if (!Number.isFinite(sl) || sl < 3 || sl > 14) {
        setLocalError(t("onboarding.errSleep"));
        return false;
      }
    }
    return true;
  };

  const handleNext = () => {
    if (!validateCurrentStep()) return;
    setStep((s) => Math.min(4, s + 1));
  };

  const handleFinish = async () => {
    if (!validateCurrentStep()) return;
    setError(null);
    setLocalError(null);
    setSubmitting(true);

    try {
      const parsedWeight = Number.parseFloat(weightKg.replace(",", "."));
      const parsedHeight = Number.parseFloat(heightCm.replace(",", "."));
      const parsedAge = Number.parseInt(age, 10);
      const parsedBf =
        bodyFatPercentage.trim() !== ""
          ? Number.parseFloat(bodyFatPercentage.replace(",", "."))
          : null;
      const parsedExp = Number.parseInt(trainingExperienceMonths, 10);
      const parsedDur = Number.parseInt(sessionDurationMinutes, 10);
      const parsedSleep = Number.parseFloat(sleepHoursAvg.replace(",", "."));

      const updated = await profileApi.updateMe({
        fullName: user?.fullName ?? null,
        weightKg: parsedWeight,
        heightCm: parsedHeight,
        age: parsedAge,
        sex,
        fitnessLevel,
        sessionDurationMinutes: parsedDur,
        weightUnit,
        soundEnabled,
        language,
        onboardingCompleted: true,
        primaryGoal,
        trainingExperienceMonths: parsedExp,
        daysPerWeekAvailable,
        equipmentAccess,
        sleepHoursAvg: parsedSleep,
        stressLevel,
        recoveryCapacity,
        bodyFatPercentage:
          parsedBf !== null && Number.isFinite(parsedBf) ? parsedBf : null,
        activityLevel,
        injuriesLimitations: injuries,
        priorityMuscleGroups: priorityMuscles,
        preferredSplitType: preferredSplitType || null,
      });

      setUser(updated);
      setCompleted(true);
      router.prefetch("/today");
      router.prefetch("/calendar");
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  };

  if (isLoading || !isAuthenticated) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
        <div className="flex flex-col items-center gap-3 text-center">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
          <p className="lab-eyebrow">{t("onboarding.loading")}</p>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-canvas text-ink">
      <header className="sticky top-0 z-20 border-b border-hairline bg-surface/95 backdrop-blur">
        <div className="mx-auto flex h-14 max-w-2xl items-center justify-between gap-2 px-4">
          <FitraaLogo size="sm" />
          <div className="flex items-center gap-2">
            <LanguageSwitcher />
            <button
              type="button"
              onClick={async () => {
                await logout();
                router.replace("/login");
              }}
              className="btn-ghost px-2 text-xs"
            >
              <LogOut className="h-3.5 w-3.5" strokeWidth={1.75} />
              <span className="hidden sm:inline">{t("onboarding.exit")}</span>
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-2xl px-4 py-6">
        {completed ? (
          <section className="lab-card-accent p-6 text-center sm:p-8">
            <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-xl border border-[#1B432C] bg-[#0E2417] text-[#22C55E]">
              <CheckCircle2 className="h-6 w-6" strokeWidth={2} />
            </div>
            <p className="mt-4 lab-eyebrow text-accent">
              {t("onboarding.doneEyebrow")}
            </p>
            <h1 className="lab-heading mt-1.5 text-3xl">
              {t("onboarding.doneTitle")}
            </h1>
            <p className="mx-auto mt-2.5 max-w-md text-sm leading-relaxed text-ink-secondary">
              {t("onboarding.doneSubtitle")}
            </p>

            <div className="mt-6 flex flex-col gap-2.5">
              {nextPath ? (
                <Link href={nextPath} className="btn-primary min-h-[48px] w-full">
                  <span>{t("onboarding.doneContinueShare")}</span>
                  <ArrowRight className="h-4 w-4" strokeWidth={2} />
                </Link>
              ) : (
                <Link
                  href="/calendar?tab=ai"
                  className="btn-primary min-h-[48px] w-full"
                >
                  <SlidersHorizontal className="h-4 w-4" strokeWidth={2} />
                  <span>{t("onboarding.doneGoAi")}</span>
                </Link>
              )}
              <Link
                href="/today"
                className="btn-secondary min-h-[46px] w-full"
              >
                <Dumbbell className="h-4 w-4" strokeWidth={1.75} />
                <span>{t("onboarding.doneGoToday")}</span>
              </Link>
            </div>
          </section>
        ) : (
          <div className="space-y-5">
            <div className="border-l-[3px] border-l-accent pl-3.5">
              <p className="lab-eyebrow text-accent">
                {t("onboarding.eyebrow")}
              </p>
              <h1 className="lab-heading mt-1 text-3xl">
                {t("onboarding.title")}
              </h1>
              <p className="mt-1 text-sm text-ink-secondary">
                {t("onboarding.subtitle")}
              </p>
            </div>

            {/* Step Progress Rail */}
            <div className="space-y-2.5">
              <div className="grid grid-cols-4 gap-1.5">
                {STEPS.map((s) => {
                  const active = step === s.id;
                  const done = step > s.id;
                  return (
                    <button
                      key={s.id}
                      type="button"
                      onClick={() => {
                        if (s.id < step) setStep(s.id);
                      }}
                      disabled={s.id > step}
                      className={`flex flex-col items-start rounded-xl border p-2.5 text-left transition-colors ${
                        active
                          ? "border-accent bg-accent-tint"
                          : done
                            ? "border-hairline-strong bg-surface hover:border-ink-muted"
                            : "border-hairline bg-surface/50 opacity-55"
                      }`}
                    >
                      <div className="flex w-full items-center justify-between">
                        <span
                          className={`font-mono text-[10px] font-bold ${
                            active
                              ? "text-accent"
                              : done
                                ? "text-[#22C55E]"
                                : "text-ink-muted"
                          }`}
                        >
                          {s.tag}
                        </span>
                        {done && (
                          <Check
                            className="h-3 w-3 text-[#22C55E]"
                            strokeWidth={2.5}
                          />
                        )}
                      </div>
                      <span className="mt-1 truncate text-[11px] font-semibold text-ink w-full">
                        {t(s.shortKey)}
                      </span>
                    </button>
                  );
                })}
              </div>
              <div className="h-1 w-full bg-hairline">
                <div
                  className="h-full bg-accent transition-all duration-200"
                  style={{ width: `${(step / 4) * 100}%` }}
                />
              </div>
            </div>

            {localError && (
              <div
                role="alert"
                className="rounded-xl border border-[#FCA5A5] border-l-[3px] border-l-accent bg-[#FEF2F2] px-4 py-3 text-xs font-semibold text-[#991B1B] dark:border-[#591D23] dark:border-l-accent dark:bg-[#2A1215] dark:text-[#FCA5A5]"
              >
                {localError}
              </div>
            )}
            <ErrorBanner error={error} />

            {/* Step Form Body */}
            <div className="editorial-card p-5 sm:p-6">
              {step === 1 && (
                <div className="space-y-5">
                  <div>
                    <p className="lab-eyebrow text-accent">
                      {t("onboarding.stepCounter", { current: "01" })}
                    </p>
                    <h2 className="lab-heading mt-1 text-2xl">
                      {t("onboarding.step1Title")}
                    </h2>
                  </div>

                  <div className="grid gap-4 sm:grid-cols-2">
                    <div>
                      <label
                        htmlFor="ob-weight"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.weightKg")}
                      </label>
                      <input
                        id="ob-weight"
                        type="number"
                        min={20}
                        max={400}
                        step="0.1"
                        value={weightKg}
                        onChange={(e) => setWeightKg(e.target.value)}
                        className="editorial-input font-mono tabular-nums"
                      />
                    </div>

                    <div>
                      <label
                        htmlFor="ob-height"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.heightCm")}
                      </label>
                      <input
                        id="ob-height"
                        type="number"
                        min={80}
                        max={260}
                        step="0.5"
                        value={heightCm}
                        onChange={(e) => setHeightCm(e.target.value)}
                        className="editorial-input font-mono tabular-nums"
                      />
                    </div>

                    <div>
                      <label
                        htmlFor="ob-age"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.age")}
                      </label>
                      <input
                        id="ob-age"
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
                        htmlFor="ob-sex"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.sex")}
                      </label>
                      <AppSelect
                        id="ob-sex"
                        title={t("onboarding.sex").replace(" *", "")}
                        value={sex}
                        onChange={(val) => setSex(val as Sex)}
                        options={SEX_OPTIONS.map((opt) => ({
                          value: opt,
                          label: formatSex(opt, language),
                        }))}
                      />
                    </div>

                    <div>
                      <label
                        htmlFor="ob-bf"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.bodyFat")}
                      </label>
                      <input
                        id="ob-bf"
                        type="number"
                        min={3}
                        max={65}
                        step="0.5"
                        value={bodyFatPercentage}
                        onChange={(e) => setBodyFatPercentage(e.target.value)}
                        placeholder="15.5"
                        className="editorial-input font-mono tabular-nums"
                      />
                    </div>

                    <div className="rounded-xl border border-hairline-strong bg-canvas px-4 py-3">
                      <p className="lab-eyebrow">{t("onboarding.bmiLive")}</p>
                      {liveBmi ? (
                        <div className="mt-1 flex items-baseline justify-between gap-2">
                          <span className="font-mono text-2xl font-bold text-ink tabular-nums">
                            {liveBmi.value.toFixed(1)}
                          </span>
                          <span className="text-xs font-semibold text-accent">
                            {liveBmi.category}
                          </span>
                        </div>
                      ) : (
                        <p className="mt-1 font-mono text-sm text-ink-muted">—</p>
                      )}
                    </div>
                  </div>
                </div>
              )}

              {step === 2 && (
                <div className="space-y-5">
                  <div>
                    <p className="lab-eyebrow text-accent">
                      {t("onboarding.stepCounter", { current: "02" })}
                    </p>
                    <h2 className="lab-heading mt-1 text-2xl">
                      {t("onboarding.step2Title")}
                    </h2>
                  </div>

                  <div>
                    <span className="mb-2 block lab-eyebrow text-ink-secondary">
                      {t("onboarding.primaryGoal")}
                    </span>
                    <div className="grid gap-2 sm:grid-cols-2">
                      {GOALS.map((goal) => {
                        const selected = primaryGoal === goal;
                        return (
                          <button
                            key={goal}
                            type="button"
                            onClick={() => setPrimaryGoal(goal)}
                            className={`rounded-xl border p-3 text-left transition-colors ${
                              selected
                                ? "border-accent bg-accent-tint"
                                : "border-hairline bg-elevated/60 hover:border-hairline-strong"
                            }`}
                          >
                            <p className="text-sm font-bold text-ink">
                              {formatGoal(goal, language)}
                            </p>
                            <p className="mt-0.5 text-xs text-ink-secondary">
                              {formatGoalDescription(goal, language)}
                            </p>
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  <div>
                    <span className="mb-2 block lab-eyebrow text-ink-secondary">
                      {t("onboarding.fitnessLevel")}
                    </span>
                    <div className="grid grid-cols-3 gap-2">
                      {FITNESS_LEVELS.map((lvl) => (
                        <button
                          key={lvl}
                          type="button"
                          onClick={() => setFitnessLevel(lvl)}
                          className={`min-h-[42px] rounded-xl border px-2.5 py-2 text-center text-xs font-bold uppercase tracking-wider transition-colors ${
                            fitnessLevel === lvl
                              ? "border-accent bg-accent-tint text-accent"
                              : "border-hairline bg-elevated/60 text-ink-secondary hover:border-hairline-strong hover:text-ink"
                          }`}
                        >
                          {formatFitnessLevel(lvl, language)}
                        </button>
                      ))}
                    </div>
                  </div>

                  <div className="grid gap-4 sm:grid-cols-2">
                    <div>
                      <label
                        htmlFor="ob-exp"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.expMonths")}
                      </label>
                      <input
                        id="ob-exp"
                        type="number"
                        min={0}
                        max={600}
                        value={trainingExperienceMonths}
                        onChange={(e) =>
                          setTrainingExperienceMonths(e.target.value)
                        }
                        className="editorial-input font-mono tabular-nums"
                      />
                      <p className="mt-1 text-[11px] text-ink-muted">
                        {t("onboarding.expHint")}
                      </p>
                    </div>

                    <div>
                      <label
                        htmlFor="ob-duration"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.durationMin")}
                      </label>
                      <input
                        id="ob-duration"
                        type="number"
                        min={15}
                        max={240}
                        value={sessionDurationMinutes}
                        onChange={(e) =>
                          setSessionDurationMinutes(e.target.value)
                        }
                        className="editorial-input font-mono tabular-nums"
                      />
                      <p className="mt-1 text-[11px] text-ink-muted">
                        {t("onboarding.durationHint")}
                      </p>
                    </div>
                  </div>

                  <div>
                    <span className="mb-2 block lab-eyebrow text-ink-secondary">
                      {t("onboarding.daysPerWeek")}
                    </span>
                    <div className="grid grid-cols-7 gap-1.5">
                      {[1, 2, 3, 4, 5, 6, 7].map((d) => (
                        <button
                          key={d}
                          type="button"
                          onClick={() => setDaysPerWeekAvailable(d)}
                          className={`min-h-[44px] rounded-xl border py-2 font-mono text-sm font-bold transition-colors ${
                            daysPerWeekAvailable === d
                              ? "border-accent bg-accent text-accent-fg"
                              : "border-hairline-strong bg-elevated text-ink hover:border-ink-muted"
                          }`}
                        >
                          {d}×
                        </button>
                      ))}
                    </div>
                  </div>
                </div>
              )}

              {step === 3 && (
                <div className="space-y-5">
                  <div>
                    <p className="lab-eyebrow text-accent">
                      {t("onboarding.stepCounter", { current: "03" })}
                    </p>
                    <h2 className="lab-heading mt-1 text-2xl">
                      {t("onboarding.step3Title")}
                    </h2>
                  </div>

                  <div>
                    <span className="mb-2 block lab-eyebrow text-ink-secondary">
                      {t("onboarding.equipmentAccess")}
                    </span>
                    <div className="grid gap-2 sm:grid-cols-2">
                      {EQUIPMENT_OPTIONS.map((eq) => (
                        <button
                          key={eq}
                          type="button"
                          onClick={() => setEquipmentAccess(eq)}
                          className={`min-h-[44px] rounded-xl border p-3 text-left text-xs font-semibold transition-colors ${
                            equipmentAccess === eq
                              ? "border-accent bg-accent-tint text-ink"
                              : "border-hairline bg-elevated/60 text-ink-secondary hover:border-hairline-strong hover:text-ink"
                          }`}
                        >
                          {formatEquipmentAccess(eq, language)}
                        </button>
                      ))}
                    </div>
                  </div>

                  <div className="grid gap-4 sm:grid-cols-2">
                    <div>
                      <label
                        htmlFor="ob-sleep"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.sleepHours")}
                      </label>
                      <input
                        id="ob-sleep"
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
                        htmlFor="ob-stress"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.stressLevel")}
                      </label>
                      <AppSelect
                        id="ob-stress"
                        title={t("onboarding.stressLevel")}
                        value={stressLevel}
                        onChange={(val) => setStressLevel(val as StressLevel)}
                        options={STRESS_OPTIONS.map((opt) => ({
                          value: opt,
                          label: formatStressLevel(opt, language),
                        }))}
                      />
                    </div>

                    <div>
                      <label
                        htmlFor="ob-recovery"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.recoveryCapacity")}
                      </label>
                      <AppSelect
                        id="ob-recovery"
                        title={t("onboarding.recoveryCapacity")}
                        value={recoveryCapacity}
                        onChange={(val) =>
                          setRecoveryCapacity(val as RecoveryCapacity)
                        }
                        options={RECOVERY_OPTIONS.map((opt) => ({
                          value: opt,
                          label: formatRecoveryCapacity(opt, language),
                        }))}
                      />
                    </div>

                    <div>
                      <label
                        htmlFor="ob-activity"
                        className="mb-1.5 block lab-eyebrow text-ink-secondary"
                      >
                        {t("onboarding.activityLevel")}
                      </label>
                      <AppSelect
                        id="ob-activity"
                        title={t("onboarding.activityLevel")}
                        value={activityLevel}
                        onChange={(val) =>
                          setActivityLevel(val as ActivityLevel)
                        }
                        options={ACTIVITY_OPTIONS.map((opt) => ({
                          value: opt,
                          label: formatActivityLevel(opt, language),
                        }))}
                      />
                    </div>
                  </div>
                </div>
              )}

              {step === 4 && (
                <div className="space-y-5">
                  <div>
                    <p className="lab-eyebrow text-accent">
                      {t("onboarding.stepCounter", { current: "04" })}
                    </p>
                    <h2 className="lab-heading mt-1 text-2xl">
                      {t("onboarding.step4Title")}
                    </h2>
                  </div>

                  <div className="space-y-2.5">
                    <div>
                      <span className="block lab-eyebrow text-ink-secondary">
                        {t("onboarding.injuries")}
                      </span>
                      <p className="mt-0.5 text-[11px] text-ink-muted">
                        {language === "en"
                          ? "Used to filter unsafe movements and calibrate loads."
                          : "Usado para filtrar exercícios de risco e proteger suas articulações."}
                      </p>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      {injuryOptions.map((opt) => {
                        const active = injuries.includes(opt.value);
                        return (
                          <button
                            key={opt.value}
                            type="button"
                            onClick={() => toggleInjury(opt.value)}
                            className={`min-h-[38px] rounded-xl border px-3 py-1.5 text-xs font-semibold transition-colors ${
                              active
                                ? "border-accent bg-accent-tint text-accent"
                                : "border-hairline bg-elevated text-ink-secondary hover:border-hairline-strong"
                            }`}
                          >
                            {opt.label}
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  <div>
                    <span className="mb-2 block lab-eyebrow text-ink-secondary">
                      {t("onboarding.priorityMuscles")}
                    </span>
                    <div className="flex flex-wrap gap-2">
                      {priorityOptions.map((opt) => {
                        const active = priorityMuscles.includes(opt.value);
                        return (
                          <button
                            key={opt.value}
                            type="button"
                            onClick={() => togglePriorityMuscle(opt.value)}
                            className={`min-h-[38px] rounded-xl border px-3 py-1.5 text-xs font-semibold transition-colors ${
                              active
                                ? "border-accent bg-accent-tint text-accent"
                                : "border-hairline bg-elevated text-ink-secondary hover:border-hairline-strong"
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
                      htmlFor="ob-split"
                      className="mb-1.5 block lab-eyebrow text-ink-secondary"
                    >
                      {t("onboarding.preferredSplit")}
                    </label>
                    <AppSelect
                      id="ob-split"
                      title={t("onboarding.preferredSplit")}
                      value={preferredSplitType}
                      onChange={(val) =>
                        setPreferredSplitType(val as SplitType | "")
                      }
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

                  <div className="grid gap-4 sm:grid-cols-2">
                    <div>
                      <span className="mb-1.5 block lab-eyebrow text-ink-secondary">
                        {t("onboarding.weightUnit")}
                      </span>
                      <div className="grid grid-cols-2 gap-2">
                        {(["KG", "LB"] as WeightUnit[]).map((unit) => (
                          <button
                            key={unit}
                            type="button"
                            onClick={() => setWeightUnit(unit)}
                            className={`min-h-[42px] rounded-xl border py-2 font-mono text-xs font-bold transition-colors ${
                              weightUnit === unit
                                ? "border-accent bg-accent-tint text-accent"
                                : "border-hairline-strong bg-elevated text-ink-secondary"
                            }`}
                          >
                            {unit}
                          </button>
                        ))}
                      </div>
                    </div>

                    <div>
                      <span className="mb-1.5 block lab-eyebrow text-ink-secondary">
                        {t("onboarding.soundCues")}
                      </span>
                      <button
                        type="button"
                        onClick={() => setSoundEnabled((s) => !s)}
                        className={`flex min-h-[42px] w-full items-center justify-center gap-2 rounded-xl border py-2 text-xs font-bold uppercase tracking-wider transition-colors ${
                          soundEnabled
                            ? "border-accent bg-accent-tint text-accent"
                            : "border-hairline-strong bg-elevated text-ink-muted"
                        }`}
                      >
                        {soundEnabled ? (
                          <>
                            <Volume2 className="h-4 w-4" />
                            <span>{t("onboarding.soundOn")}</span>
                          </>
                        ) : (
                          <>
                            <VolumeX className="h-4 w-4" />
                            <span>{t("onboarding.soundOff")}</span>
                          </>
                        )}
                      </button>
                    </div>
                  </div>
                </div>
              )}

              {/* Navigation Buttons */}
              <div className="mt-6 flex items-center justify-between gap-3 border-t border-hairline pt-4">
                <button
                  type="button"
                  onClick={() => setStep((s) => Math.max(1, s - 1))}
                  disabled={step === 1 || submitting}
                  className="btn-secondary min-h-[44px]"
                >
                  <ArrowLeft className="h-4 w-4" strokeWidth={2} />
                  <span>{t("common.back")}</span>
                </button>

                {step < 4 ? (
                  <button
                    type="button"
                    onClick={handleNext}
                    className="btn-primary min-h-[44px] px-6"
                  >
                    <span>{t("common.next")}</span>
                    <ArrowRight className="h-4 w-4" strokeWidth={2} />
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={handleFinish}
                    disabled={submitting}
                    className="btn-primary min-h-[44px] px-6"
                  >
                    <Check className="h-4 w-4" strokeWidth={2.5} />
                    <span>
                      {submitting
                        ? t("onboarding.finishingButton")
                        : t("onboarding.finishButton")}
                    </span>
                  </button>
                )}
              </div>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}

export default function OnboardingPage() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
        </div>
      }
    >
      <OnboardingContent />
    </Suspense>
  );
}
