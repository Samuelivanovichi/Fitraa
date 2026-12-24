"use client";

import React, {
  Suspense,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import dynamic from "next/dynamic";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import {
  ArrowLeftRight,
  Calculator,
  CalendarClock,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Dumbbell,
  Flame,
  Home,
  Layers,
  Play,
  RotateCcw,
  Share2,
  SkipForward,
  SlidersHorizontal,
} from "lucide-react";
import { AiCoachIntelligencePanel } from "@/components/AiCoachIntelligencePanel";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ExerciseMedia } from "@/components/ExerciseMedia";
import {
  ExerciseCoachPill,
  SystemicCoachCard,
} from "@/components/ProgressionCoachBanner";
import { StatusBadge, TechniqueBadge } from "@/components/StatusBadge";

const AdaptiveTimerModal = dynamic(
  () =>
    import("@/components/AdaptiveTimerModal").then((m) => m.AdaptiveTimerModal),
  { ssr: false }
);
const CustomDailyWorkoutModal = dynamic(
  () =>
    import("@/components/CustomDailyWorkoutModal").then(
      (m) => m.CustomDailyWorkoutModal
    ),
  { ssr: false }
);
const ExerciseDetailModal = dynamic(
  () =>
    import("@/components/ExerciseDetailModal").then(
      (m) => m.ExerciseDetailModal
    ),
  { ssr: false }
);
const HomeWorkoutModal = dynamic(
  () => import("@/components/HomeWorkoutModal").then((m) => m.HomeWorkoutModal),
  { ssr: false }
);
const ShareRoutineModal = dynamic(
  () =>
    import("@/components/ShareRoutineModal").then((m) => m.ShareRoutineModal),
  { ssr: false }
);
const TrainingToolsModal = dynamic(
  () =>
    import("@/components/TrainingToolsModal").then((m) => m.TrainingToolsModal),
  { ssr: false }
);
const WorkoutShareCardModal = dynamic(
  () =>
    import("@/components/WorkoutShareCardModal").then(
      (m) => m.WorkoutShareCardModal
    ),
  { ssr: false }
);
const WorkoutCelebrationModal = dynamic(
  () =>
    import("@/components/WorkoutCelebrationModal").then(
      (m) => m.WorkoutCelebrationModal
    ),
  { ssr: false }
);
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { workoutsApi } from "@/lib/api/endpoints";
import { getCached, setCached } from "@/lib/api/swrCache";
import type {
  DailyWorkoutView,
  ExerciseCoachRecommendation,
  WorkoutItemView,
  WorkoutSetLogView,
} from "@/lib/api/types";
import {
  formatBodyPart,
  formatDateLong,
  formatDurationVerbose,
  formatSeconds,
  formatTargetMuscle,
  getTodayIsoDate,
  isValidIsoDate,
  pickExerciseName,
  shiftIsoDate,
  WEIGHT_UNIT_LABELS,
} from "@/lib/format";

function TodayWorkoutContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { user } = useAuth();
  const { language, t } = useLanguage();

  const dateParam = searchParams.get("date");
  const todayIso = getTodayIsoDate();
  const selectedDate = isValidIsoDate(dateParam) ? dateParam : null;
  const displayDate = selectedDate ?? todayIso;

  const cacheKey = `today:${displayDate}`;
  const [workout, setWorkout] = useState<DailyWorkoutView | null>(() =>
    getCached<DailyWorkoutView>(`today:${displayDate}`)
  );
  const [loading, setLoading] = useState(
    () => !getCached<DailyWorkoutView>(`today:${displayDate}`)
  );
  const [actionLoading, setActionLoading] = useState<"complete" | "skip" | null>(
    null
  );
  const [error, setError] = useState<unknown>(null);
  const [selectedItem, setSelectedItem] = useState<WorkoutItemView | null>(null);
  const [timerItem, setTimerItem] = useState<WorkoutItemView | null>(null);
  const [shareOpen, setShareOpen] = useState(false);
  const [shareCardOpen, setShareCardOpen] = useState(false);
  const [celebrationOpen, setCelebrationOpen] = useState(false);
  const [toolsOpen, setToolsOpen] = useState(false);
  const [homeModalOpen, setHomeModalOpen] = useState(false);
  const [customDayModalOpen, setCustomDayModalOpen] = useState(false);
  const [revertingMode, setRevertingMode] = useState(false);
  const requestSeqRef = useRef(0);

  useEffect(() => {
    setSelectedItem(null);
    setTimerItem(null);
  }, [displayDate]);

  const loadWorkout = useCallback(async () => {
    const seq = ++requestSeqRef.current;
    const cached = getCached<DailyWorkoutView>(cacheKey);
    if (cached) {
      setWorkout(cached);
      setLoading(false);
    } else {
      setLoading(true);
    }
    setError(null);
    try {
      const data = await workoutsApi.getByDate(displayDate);
      if (seq !== requestSeqRef.current) return;
      setCached(cacheKey, data);
      setWorkout(data);
    } catch (err) {
      if (seq !== requestSeqRef.current) return;
      if (!cached) {
        setWorkout(null);
      }
      setError(err);
    } finally {
      if (seq === requestSeqRef.current) {
        setLoading(false);
      }
    }
  }, [displayDate, cacheKey]);

  useEffect(() => {
    void loadWorkout();
  }, [loadWorkout]);

  const navigateToDate = (nextIso: string) => {
    if (nextIso === todayIso) {
      router.push("/today");
    } else {
      router.push(`/today?date=${nextIso}`);
    }
  };

  const setsByItemId = useMemo(() => {
    const map = new Map<string, WorkoutSetLogView[]>();
    if (!workout) return map;
    for (const item of workout.items) {
      const matched = workout.completedSets.filter(
        (s) =>
          s.workoutItemId === item.id ||
          (!s.workoutItemId && s.exerciseId === item.exerciseId)
      );
      map.set(item.id, matched);
    }
    return map;
  }, [workout]);

  const coachByExerciseId = useMemo(() => {
    const map = new Map<string, ExerciseCoachRecommendation>();
    for (const rec of workout?.coachRecommendations ?? []) {
      map.set(rec.exerciseId, rec);
    }
    return map;
  }, [workout]);

  const totalPlannedSets = useMemo(() => {
    if (!workout) return 0;
    return workout.items.reduce((acc, item) => acc + item.setsCount, 0);
  }, [workout]);

  const totalCompletedSets = workout?.completedSets.length ?? 0;
  const setsProgressPct =
    totalPlannedSets > 0
      ? Math.min(100, Math.round((totalCompletedSets / totalPlannedSets) * 100))
      : 0;

  // Client-side live computation of the ~20% exercise completion gate (mirrors backend rule!)
  const completionGate = useMemo(() => {
    if (!workout || workout.items.length === 0) {
      return { completedExercises: 0, minRequired: 0, canComplete: true };
    }
    const totalEx = workout.items.length;
    const minRequired = Math.max(1, Math.round(totalEx * 0.2));
    let completedExercises = 0;
    for (const item of workout.items) {
      const done = (setsByItemId.get(item.id) ?? []).length;
      if (done >= item.setsCount) {
        completedExercises++;
      }
    }
    const canComplete =
      totalCompletedSets > 0 &&
      (completedExercises >= minRequired || setsProgressPct >= 20);
    return { completedExercises, minRequired, canComplete };
  }, [workout, setsByItemId, totalCompletedSets, setsProgressPct]);

  const handleRevertMode = async () => {
    if (!workout?.logId) return;
    setRevertingMode(true);
    setError(null);
    try {
      const restored = await workoutsApi.revertHomeMode(workout.logId);
      setCached(cacheKey, restored);
      setWorkout(restored);
    } catch (err) {
      setError(err);
    } finally {
      setRevertingMode(false);
    }
  };

  const handleCompleteWorkout = async () => {
    if (!workout?.logId) return;
    setActionLoading("complete");
    setError(null);
    try {
      const updated = await workoutsApi.complete(workout.logId);
      setCached(cacheKey, updated);
      setWorkout(updated);
      setCelebrationOpen(true);
    } catch (err) {
      setError(err);
    } finally {
      setActionLoading(null);
    }
  };

  const handleSkipWorkout = async () => {
    if (!workout?.logId) return;
    setActionLoading("skip");
    setError(null);
    try {
      const updated = await workoutsApi.skip(workout.logId);
      setCached(cacheKey, updated);
      setWorkout(updated);
    } catch (err) {
      setError(err);
    } finally {
      setActionLoading(null);
    }
  };

  const handleSetRecorded = useCallback((setLog: WorkoutSetLogView) => {
    setWorkout((prev) => {
      if (!prev) return prev;
      if (prev.completedSets.some((s) => s.id === setLog.id)) {
        return prev;
      }
      const next = {
        ...prev,
        completedSets: [...prev.completedSets, setLog],
      };
      setCached(cacheKey, next);
      return next;
    });
  }, [cacheKey]);

  const handleSetDeleted = useCallback((setLogId: string) => {
    setWorkout((prev) => {
      if (!prev) return prev;
      const next = {
        ...prev,
        completedSets: prev.completedSets.filter((s) => s.id !== setLogId),
      };
      setCached(cacheKey, next);
      return next;
    });
  }, [cacheKey]);

  const weightUnit = user?.weightUnit ?? "KG";
  const unitLabel = WEIGHT_UNIT_LABELS[weightUnit];
  const activeDate = workout?.date ?? displayDate;
  const isToday = activeDate === todayIso;

  const selectedItemSets = useMemo(() => {
    if (!selectedItem) return [];
    return setsByItemId.get(selectedItem.id) ?? [];
  }, [selectedItem, setsByItemId]);

  const timerItemSets = useMemo(() => {
    if (!timerItem) return [];
    return setsByItemId.get(timerItem.id) ?? [];
  }, [timerItem, setsByItemId]);

  return (
    <div className="space-y-4">
      {/* Compact Mobile Day Stepper */}
      <header className="space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div className="min-w-0 border-l-[3px] border-l-accent pl-3">
            <div className="flex flex-wrap items-center gap-2">
              <p className="lab-eyebrow text-accent">{t("today.eyebrow")}</p>
              {workout && (workout.currentStreakDays ?? 0) > 0 && (
                <span
                  title={
                    workout.streakAtRisk
                      ? "1 dia de treino faltado — conclua o próximo para manter sua sequência de dias!"
                      : "Sequência de dias seguidos respeitando seu calendário"
                  }
                  className={`inline-flex items-center gap-1 rounded-full border px-2 py-0.5 font-mono text-[10px] font-extrabold tabular-nums ${
                    workout.streakAtRisk
                      ? "border-[#F59E0B]/50 bg-[#F59E0B]/15 text-[#D97706] dark:text-[#FBBF24]"
                      : "border-[#F97316]/50 bg-[#F97316]/15 text-[#EA580C] dark:text-[#FB923C]"
                  }`}
                >
                  <Flame className="h-3 w-3 fill-current" />
                  <span>{workout.currentStreakDays}d</span>
                </span>
              )}
            </div>
            <h1 className="lab-heading mt-0.5 truncate text-xl capitalize sm:text-2xl">
              {formatDateLong(activeDate, language)}
            </h1>
          </div>
          <div className="flex shrink-0 items-center gap-1">
            <button
              type="button"
              onClick={() => navigateToDate(shiftIsoDate(activeDate, -1))}
              className="btn-secondary flex h-10 w-10 items-center justify-center p-0"
              aria-label={t("today.prevDay")}
            >
              <ChevronLeft className="h-4 w-4" strokeWidth={2} />
            </button>
            <button
              type="button"
              onClick={() => navigateToDate(todayIso)}
              disabled={isToday}
              className="btn-secondary h-10 px-3 text-[11px] font-bold uppercase tracking-wider"
            >
              {t("common.today")}
            </button>
            <button
              type="button"
              onClick={() => navigateToDate(shiftIsoDate(activeDate, 1))}
              className="btn-secondary flex h-10 w-10 items-center justify-center p-0"
              aria-label={t("today.nextDay")}
            >
              <ChevronRight className="h-4 w-4" strokeWidth={2} />
            </button>
          </div>
        </div>
      </header>

      <ErrorBanner error={error} />

      {loading ? (
        <div className="space-y-3">
          <div className="h-32 animate-pulse rounded-xl border border-hairline bg-surface" />
          <div className="h-24 animate-pulse rounded-xl border border-hairline bg-surface" />
          <div className="h-24 animate-pulse rounded-xl border border-hairline bg-surface" />
        </div>
      ) : !workout ||
        (!workout.workoutSplitId &&
          workout.sessionMode !== "CUSTOM_AI_DAY" &&
          workout.sessionMode !== "HOME_CALISTHENICS" &&
          workout.items.length === 0) ? (
        <div className="lab-card-accent p-6 text-center">
          <p className="lab-eyebrow text-accent">{t("today.noSplitEyebrow")}</p>
          <h2 className="lab-heading mt-2 text-2xl">
            {t("today.noSplitTitle")}
          </h2>
          <p className="mx-auto mt-2 max-w-md text-sm text-ink-secondary">
            {t("today.noSplitBody")}
          </p>
          <div className="mt-5 flex flex-col gap-2.5 sm:flex-row sm:flex-wrap sm:justify-center">
            <Link
              href="/calendar?tab=ai"
              className="btn-primary min-h-[44px]"
            >
              <SlidersHorizontal className="h-4 w-4" strokeWidth={2} />
              <span>{t("today.ctaAi")}</span>
            </Link>
            {isToday && (
              <button
                type="button"
                onClick={() => setCustomDayModalOpen(true)}
                className="btn-secondary min-h-[44px]"
              >
                <Dumbbell className="h-4 w-4 text-accent" strokeWidth={2} />
                <span>Montar treino para hoje</span>
              </button>
            )}
            <Link
              href="/calendar?tab=routines"
              className="btn-secondary min-h-[44px]"
            >
              <Layers className="h-4 w-4" strokeWidth={1.75} />
              <span>{t("today.ctaManual")}</span>
            </Link>
          </div>
        </div>
      ) : (
        <>
          {/* Non-Today Read-Only Notice */}
          {!isToday && (
            <div className="flex items-center justify-between gap-2.5 rounded-2xl border border-hairline bg-surface px-3.5 py-2.5 text-xs">
              <p className="text-ink-secondary">
                {activeDate < todayIso
                  ? language === "en"
                    ? "Past day — view only. You can only train on today's date."
                    : "Dia anterior — apenas visualização. Só é possível treinar no dia de hoje."
                  : language === "en"
                    ? "Upcoming day — available on its scheduled date."
                    : "Treino futuro — disponível para execução apenas no dia agendado."}
              </p>
              <button
                type="button"
                onClick={() => navigateToDate(todayIso)}
                className="shrink-0 rounded-xl bg-accent-soft px-2.5 py-1.5 text-[11px] font-semibold text-accent"
              >
                Ir para hoje
              </button>
            </div>
          )}

          {/* Holiday / Calendar Adaptation Notice */}
          {(workout.holiday || workout.rescheduled) && (
            <div className="flex items-start gap-2.5 rounded-2xl border border-[#F59E0B]/40 bg-[#F59E0B]/10 px-3.5 py-2.5 text-xs">
              <CalendarClock className="mt-0.5 h-4 w-4 shrink-0 text-[#D97706] dark:text-[#FBBF24]" />
              <div className="min-w-0 space-y-0.5">
                {workout.holiday && workout.holidayName && (
                  <p className="font-bold text-[#B45309] dark:text-[#FBBF24]">
                    Feriado - {workout.holidayName}
                  </p>
                )}
                {workout.rescheduledNote && (
                  <p className="text-ink-secondary">{workout.rescheduledNote}</p>
                )}
              </div>
            </div>
          )}

          {/* Active Split & Planned Day Hero Card */}
          <section className="lab-card-accent p-4 space-y-3">
            <div className="flex items-start justify-between gap-3">
              <div className="min-w-0 space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <StatusBadge status={workout.status} />
                  {workout.sessionMode === "HOME_CALISTHENICS" && (
                    <span className="inline-flex items-center gap-1 rounded-full border border-accent-border bg-accent-soft px-2 py-0.5 font-mono text-[10px] font-bold uppercase text-accent">
                      <Home className="h-3 w-3" />
                      <span>Modo Casa</span>
                    </span>
                  )}
                  {workout.sessionMode === "CUSTOM_AI_DAY" && (
                    <span className="inline-flex items-center gap-1 rounded-full border border-accent-border bg-accent-soft px-2 py-0.5 text-[10px] font-semibold text-accent">
                      <Dumbbell className="h-3 w-3" />
                      <span>Treino do dia</span>
                    </span>
                  )}
                  {workout.splitName && (
                    <span className="truncate font-mono text-[11px] font-semibold text-ink-muted">
                      {workout.splitName}
                    </span>
                  )}
                </div>
                <h2 className="lab-heading text-2xl">
                  {workout.splitDayName ||
                    (workout.restDay
                      ? t("today.restDayTitle")
                      : t("today.sessionDefault"))}
                </h2>
              </div>

              <div className="flex shrink-0 items-center gap-1.5">
                <button
                  type="button"
                  onClick={() => setToolsOpen(true)}
                  className="btn-secondary shrink-0 px-2.5 py-2 text-xs"
                  aria-label={t("tools.openBtn")}
                >
                  <Calculator className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
                  <span className="hidden sm:inline">{t("tools.openBtn")}</span>
                </button>
                <button
                  type="button"
                  onClick={() =>
                    workout.status === "COMPLETED"
                      ? setShareCardOpen(true)
                      : setShareOpen(true)
                  }
                  className="btn-secondary shrink-0 px-2.5 py-2 text-xs"
                  aria-label={t("today.shareRoutine")}
                >
                  <Share2 className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
                  <span>{t("today.shareRoutine")}</span>
                </button>
              </div>
            </div>

            {/* Home Workout / Swap Workout Bar (ONLY on today!) */}
            {isToday && !workout.restDay && workout.logId && workout.status !== "COMPLETED" && (
              <div className="flex flex-wrap items-center gap-2 pt-0.5">
                {workout.sessionMode === "STANDARD" || !workout.sessionMode ? (
                  <>
                    <button
                      type="button"
                      onClick={() => setHomeModalOpen(true)}
                      className="btn-secondary min-h-[36px] px-3 py-1.5 text-[11px]"
                    >
                      <Home className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
                      <span>
                        {language === "en" ? "Home Workout" : "Treino em Casa"}
                      </span>
                    </button>
                    <button
                      type="button"
                      disabled={totalCompletedSets > 0}
                      onClick={() => setCustomDayModalOpen(true)}
                      title={
                        totalCompletedSets > 0
                          ? "Remova as séries registradas para trocar o treino de hoje"
                          : "Trocar hoje por outro treino existente ou personalizado"
                      }
                      className="btn-secondary min-h-[36px] px-3 py-1.5 text-[11px]"
                    >
                      <ArrowLeftRight className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
                      <span>
                        {language === "en" ? "Change Workout" : "Trocar treino"}
                      </span>
                    </button>
                  </>
                ) : (
                  <>
                    <button
                      type="button"
                      disabled={totalCompletedSets > 0}
                      onClick={() => setCustomDayModalOpen(true)}
                      title={
                        totalCompletedSets > 0
                          ? "Remova as séries registradas para trocar o treino de hoje"
                          : "Escolher outro treino existente ou gerar um novo"
                      }
                      className="btn-secondary min-h-[36px] px-3 py-1.5 text-[11px]"
                    >
                      <ArrowLeftRight className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
                      <span>
                        {language === "en" ? "Change Workout" : "Trocar treino"}
                      </span>
                    </button>
                    <button
                      type="button"
                      disabled={revertingMode || totalCompletedSets > 0}
                      onClick={() => void handleRevertMode()}
                      title={
                        totalCompletedSets > 0
                          ? "Remova as séries registradas para voltar ao treino padrão"
                          : "Voltar para o treino original"
                      }
                      className="btn-secondary min-h-[36px] px-3 py-1.5 text-[11px]"
                    >
                      <RotateCcw className="h-3.5 w-3.5 text-accent" />
                      <span>
                        {workout.sessionMode === "HOME_CALISTHENICS"
                          ? "Voltar p/ Academia"
                          : workout.splitDayId
                            ? "Voltar ao original"
                            : "Voltar p/ Descanso"}
                      </span>
                    </button>
                  </>
                )}
              </div>
            )}

            {!workout.restDay && (
              <div className="space-y-2">
                <div className="flex flex-wrap items-center justify-between gap-2 font-mono text-xs text-ink-secondary tabular-nums">
                  <span>
                    {t("today.exercisesCount", { count: workout.items.length })}
                  </span>
                  <div className="flex items-center gap-3">
                    {workout.durationSeconds != null && (
                      <span className="inline-flex items-center gap-1">
                        <Clock className="h-3.5 w-3.5" strokeWidth={2} />
                        {formatDurationVerbose(workout.durationSeconds)}
                      </span>
                    )}
                    <span className="font-bold text-accent">
                      {t("today.setsProgress", {
                        done: totalCompletedSets,
                        total: totalPlannedSets,
                      })}
                    </span>
                  </div>
                </div>
                <div className="h-1.5 w-full overflow-hidden rounded-full bg-hairline">
                  <div
                    className={`h-full transition-all duration-300 ${
                      setsProgressPct >= 100 ? "bg-[#22C55E]" : "bg-accent"
                    }`}
                    style={{ width: `${setsProgressPct}%` }}
                  />
                </div>
              </div>
            )}
          </section>

          {/* Smart Progression Coach Banner + Adaptive AI Intelligence */}
          {!workout.restDay && workout.coachSummary && (
            <SystemicCoachCard summary={workout.coachSummary} compact />
          )}

          {/* Rest Day or Exercise List */}
          {workout.restDay ? (
            <div className="editorial-card p-6 text-center space-y-4">
              <div>
                <p className="lab-eyebrow text-accent">
                  {workout.holiday && workout.holidayName
                    ? `FERIADO - ${workout.holidayName.toUpperCase()}`
                    : t("today.restDayEyebrow")}
                </p>
                <h3 className="lab-heading mt-1.5 text-2xl">
                  {t("today.restDayTitle")}
                </h3>
                <p className="mx-auto mt-1.5 max-w-md text-sm text-ink-secondary">
                  {workout.holiday
                    ? "Dia de descanso no feriado — sua sequência de dias continua protegida. Se quiser treinar hoje mesmo assim, monte uma sessão sob medida."
                    : t("today.restDayBody")}
                </p>
              </div>

              {isToday && (
                <div className="flex flex-col items-center gap-2 pt-1">
                  <button
                    type="button"
                    onClick={() => setCustomDayModalOpen(true)}
                    className="btn-primary min-h-[46px] px-5 text-xs"
                  >
                    <Dumbbell className="h-4 w-4" strokeWidth={2.2} />
                    <span>
                      {language === "en"
                        ? "Build workout for today"
                        : "Montar treino para hoje"}
                    </span>
                  </button>
                  <p className="text-[11px] text-ink-muted">
                    Use um treino já existente das suas rotinas ou gere um sob medida · soma +1 na sequência de dias
                  </p>
                </div>
              )}
            </div>
          ) : workout.items.length === 0 ? (
            <div className="editorial-card p-6 text-center">
              <h3 className="text-base font-bold text-ink">
                {t("today.emptyDayTitle")}
              </h3>
              <p className="mt-1 text-sm text-ink-secondary">
                {t("today.emptyDayBody")}
              </p>
              <div className="mt-4">
                <Link href="/calendar?tab=routines" className="btn-secondary">
                  {t("today.editRoutine")}
                </Link>
              </div>
            </div>
          ) : (
            <section className="space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <h3 className="lab-eyebrow">{t("today.orderTitle")}</h3>
                <span className="text-[11px] text-ink-muted">
                  {t("today.tapHint")}
                </span>
              </div>

              <ul className="space-y-2.5">
                {workout.items
                  .slice()
                  .sort((a, b) => a.orderIndex - b.orderIndex)
                  .map((item) => {
                    const itemSets = setsByItemId.get(item.id) ?? [];
                    const isDone = itemSets.length >= item.setsCount;
                    const coachRec = coachByExerciseId.get(item.exerciseId) ?? null;
                    const exerciseName = pickExerciseName(
                      item.exercise,
                      language
                    );

                    return (
                      <li key={item.id}>
                        <div
                          className={`editorial-card flex items-center gap-3 p-3 transition-colors hover:border-hairline-strong ${
                            isDone ? "border-l-[3px] border-l-[#22C55E]" : ""
                          }`}
                        >
                          <button
                            type="button"
                            onClick={() => setSelectedItem(item)}
                            className="flex min-w-0 flex-1 items-center gap-3 text-left"
                          >
                            <ExerciseMedia
                              src={item.exercise?.mediaUrl}
                              alt={exerciseName}
                              size="md"
                            />

                            <div className="min-w-0 flex-1 space-y-1">
                              <h4 className="truncate text-sm font-bold text-ink">
                                {exerciseName}
                              </h4>
                              <p className="truncate text-xs text-ink-muted">
                                {formatBodyPart(
                                  item.exercise?.bodyPart,
                                  language
                                )}{" "}
                                ·{" "}
                                {formatTargetMuscle(
                                  item.exercise?.targetMuscle,
                                  language
                                )}
                              </p>

                              <div className="flex flex-wrap items-center gap-1.5 pt-0.5">
                                <span className="font-mono text-xs font-bold text-ink tabular-nums">
                                  {item.setsCount} × {item.repsTarget}
                                </span>
                                <span className="font-mono text-[11px] text-ink-muted tabular-nums">
                                  · {formatSeconds(item.restSeconds)}
                                </span>
                                {item.targetWeight != null && (
                                  <span className="font-mono text-[11px] text-ink-secondary tabular-nums">
                                    · {item.targetWeight}
                                    {unitLabel}
                                  </span>
                                )}
                              </div>

                              <div className="flex flex-wrap items-center gap-1 pt-0.5">
                                <TechniqueBadge
                                  technique={item.trainingTechnique}
                                  fallbackMode={item.setMode}
                                />
                                {item.cadence && (
                                  <span className="rounded-xl border border-hairline-strong bg-elevated px-1.5 py-0.5 font-mono text-[10px] font-semibold text-ink-secondary">
                                    {item.cadence}
                                  </span>
                                )}
                                {item.supersetGroup && (
                                  <span className="rounded-xl border border-accent-border bg-accent-tint px-1.5 py-0.5 font-mono text-[10px] font-bold text-accent">
                                    {item.supersetGroup}
                                  </span>
                                )}
                                <ExerciseCoachPill recommendation={coachRec} />
                              </div>
                            </div>
                          </button>

                          <div className="flex shrink-0 flex-col items-end gap-1.5">
                            <span
                              className={`rounded-xl border px-2 py-0.5 font-mono text-[11px] font-bold tabular-nums ${
                                isDone
                                  ? "border-[#1B432C] bg-[#0E2417] text-[#22C55E]"
                                  : "border-hairline-strong bg-elevated text-ink-secondary"
                              }`}
                            >
                              {itemSets.length}/{item.setsCount}
                            </span>
                            {isToday && workout.logId && (
                              <button
                                type="button"
                                onClick={() => setTimerItem(item)}
                                className="btn-primary min-h-[34px] px-2.5 py-1 text-[11px]"
                              >
                                <Play className="h-3 w-3 fill-current" />
                                <span>{t("today.startExercise")}</span>
                              </button>
                            )}
                          </div>
                        </div>
                      </li>
                    );
                  })}
              </ul>
            </section>
          )}

          {/* Bottom Session Completion / Skip Bar */}
          {workout.logId && !workout.restDay && (isToday || workout.status === "COMPLETED") && (
            <div className="space-y-2.5 pt-2">
              {workout.status === "COMPLETED" && (
                <button
                  type="button"
                  onClick={() => setShareCardOpen(true)}
                  className="btn-primary min-h-[46px] w-full text-xs"
                >
                  <Share2 className="h-4 w-4" strokeWidth={2} />
                  <span>{t("shareCard.openBtn")}</span>
                </button>
              )}
              {isToday && (
                <>
                  <div className="grid grid-cols-2 gap-2.5">
                    <button
                      type="button"
                      onClick={handleSkipWorkout}
                      disabled={actionLoading !== null || workout.status === "SKIPPED"}
                      className="btn-secondary min-h-[46px] text-xs"
                    >
                      <SkipForward className="h-4 w-4" strokeWidth={2} />
                      <span>
                        {actionLoading === "skip"
                          ? t("today.skippingDay")
                          : t("today.skipDay")}
                      </span>
                    </button>
                    <button
                      type="button"
                      onClick={handleCompleteWorkout}
                      disabled={
                        actionLoading !== null ||
                        workout.status === "COMPLETED" ||
                        !completionGate.canComplete
                      }
                      title={
                        !completionGate.canComplete
                          ? `Conclua pelo menos 20% dos exercícios (${completionGate.completedExercises}/${completionGate.minRequired}) para finalizar`
                          : undefined
                      }
                      className="btn-primary min-h-[46px] text-xs disabled:opacity-50"
                    >
                      <CheckCircle2 className="h-4 w-4" strokeWidth={2} />
                      <span>
                        {actionLoading === "complete"
                          ? t("today.completingWorkout")
                          : workout.status === "COMPLETED"
                            ? t("today.workoutCompleted")
                            : t("today.completeWorkout")}
                      </span>
                    </button>
                  </div>
                  {workout.status !== "COMPLETED" && !completionGate.canComplete && (
                    <p className="text-center font-mono text-[11px] text-ink-muted tabular-nums">
                      {language === "en"
                        ? `Complete at least ~20% of exercises (${completionGate.completedExercises}/${completionGate.minRequired} done or 20% sets) to finish.`
                        : `Conclua pelo menos ~20% dos exercícios (${completionGate.completedExercises}/${completionGate.minRequired} concluídos ou 20% das séries) para liberar "Concluir Treino".`}
                    </p>
                  )}
                </>
              )}
            </div>
          )}

          {/* Deep Adaptive AI Coach Hub (collapsible) */}
          <AiCoachIntelligencePanel
            compact
            onRoutineChanged={() => {
              void loadWorkout();
            }}
          />
        </>
      )}

      {/* Exercise Detail Modal */}
      <ExerciseDetailModal
        open={Boolean(selectedItem)}
        logId={workout?.logId ?? null}
        canLog={isToday}
        item={selectedItem}
        loggedSets={selectedItemSets}
        weightUnit={weightUnit}
        onClose={() => setSelectedItem(null)}
        onStartTimer={(item) => {
          setSelectedItem(null);
          setTimerItem(item);
        }}
        onSetRecorded={handleSetRecorded}
        onSetDeleted={handleSetDeleted}
      />

      {/* Technique-Driven Adaptive Timer Modal */}
      <AdaptiveTimerModal
        open={Boolean(timerItem)}
        logId={workout?.logId ?? null}
        item={timerItem}
        loggedSets={timerItemSets}
        weightUnit={weightUnit}
        defaultSoundEnabled={user?.soundEnabled ?? true}
        splitDayName={workout?.splitDayName ?? null}
        onClose={() => setTimerItem(null)}
        onSetRecorded={handleSetRecorded}
        onSetDeleted={handleSetDeleted}
      />

      {/* Share Routine Modal */}
      <ShareRoutineModal
        open={shareOpen}
        splitId={workout?.workoutSplitId ?? null}
        splitName={workout?.splitName ?? null}
        onClose={() => setShareOpen(false)}
      />

      {/* Strava-Style Post-Workout Share Card Modal */}
      <WorkoutShareCardModal
        open={shareCardOpen}
        workout={workout}
        weightUnit={weightUnit}
        onClose={() => setShareCardOpen(false)}
      />

      {/* Post-Workout Completion Celebration Modal */}
      <WorkoutCelebrationModal
        open={celebrationOpen}
        workout={workout}
        weightUnit={weightUnit}
        onClose={() => setCelebrationOpen(false)}
        onShare={() => setShareCardOpen(true)}
        onPostToFriends={() => router.push("/friends?post=1")}
      />

      {/* Pro Gym Tools Modal (Plate Calculator, 1RM Zones, Quick Rest) */}
      <TrainingToolsModal
        open={toolsOpen}
        onClose={() => setToolsOpen(false)}
      />

      {/* Home Calisthenics Mode Modal ("Treino em Casa") */}
      <HomeWorkoutModal
        open={homeModalOpen}
        logId={workout?.logId ?? null}
        onClose={() => setHomeModalOpen(false)}
        onActivated={(updated) => {
          setCached(cacheKey, updated);
          setWorkout(updated);
        }}
      />

      {/* Custom / Existing Daily Workout Modal ("Montar / Trocar treino para hoje") */}
      <CustomDailyWorkoutModal
        open={customDayModalOpen}
        date={activeDate}
        isReplacing={Boolean(workout && !workout.restDay && workout.items.length > 0)}
        onClose={() => setCustomDayModalOpen(false)}
        onCreated={(created) => {
          setError(null);
          setCached(cacheKey, created);
          setWorkout(created);
        }}
      />
    </div>
  );
}

export default function TodayPage() {
  return (
    <Suspense
      fallback={
        <div className="space-y-4">
          <div className="h-12 w-56 animate-pulse rounded-xl bg-elevated" />
          <div className="h-32 animate-pulse rounded-xl border border-hairline bg-surface" />
        </div>
      }
    >
      <TodayWorkoutContent />
    </Suspense>
  );
}
