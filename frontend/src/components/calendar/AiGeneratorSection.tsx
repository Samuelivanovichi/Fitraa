"use client";

import React, { useEffect, useMemo, useState } from "react";
import Link from "next/link";
import {
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  ArrowUp,
  CalendarDays,
  Check,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  Dumbbell,
  Edit3,
  Plus,
  RotateCcw,
  SlidersHorizontal,
  Trash2,
  Zap,
} from "lucide-react";
import { AppSelect } from "@/components/AppSelect";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ExerciseMedia } from "@/components/ExerciseMedia";
import { ExercisePickerModal } from "@/components/ExercisePickerModal";
import { TechniqueBadge } from "@/components/StatusBadge";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { aiLocalApi, catalogApi } from "@/lib/api/endpoints";
import type {
  ExerciseSummary,
  LocalAiAppliedPlanView,
  LocalAiPlanPreviewView,
  LocalAiPreviewDayView,
  LocalAiPreviewItemView,
  QuestionnaireMode,
  QuestionnaireQuestion,
  SetTechniqueProfile,
  SplitDayRequest,
  SplitType,
  TrainingTechnique,
} from "@/lib/api/types";
import {
  ALL_TRAINING_TECHNIQUES,
  formatBodyPart,
  formatEquipmentAccess,
  formatFitnessLevel,
  formatGoal,
  formatInjuryLabel,
  formatSplitType,
  formatTargetMuscle,
  formatTechnique,
  formatTechniqueCategory,
  formatWeekdayLong,
  formatWeekdayShort,
  pickExerciseName,
  PRIMARY_SPLIT_TYPES,
  TECHNIQUE_CATEGORY_ORDER,
} from "@/lib/format";

type GeneratorPhase = "SELECT_MODE" | "QUESTIONNAIRE" | "PREVIEW";

interface EditablePreviewItem extends LocalAiPreviewItemView {
  clientKey: string;
  setsCountDraft: string;
  restSecondsDraft: string;
  workSecondsDraft: string;
  intraRestSecondsDraft: string;
  clustersPerSetDraft: string;
}

interface EditablePreviewDay extends Omit<LocalAiPreviewDayView, "items"> {
  items: EditablePreviewItem[];
}

function toEditableItem(
  item: LocalAiPreviewItemView,
  index: number
): EditablePreviewItem {
  return {
    ...item,
    trainingTechnique: item.trainingTechnique ?? "STRAIGHT_SETS",
    cadence: item.cadence ?? null,
    supersetGroup: item.supersetGroup ?? null,
    clientKey: `${item.exerciseId}-${index}-${Math.random().toString(36).slice(2, 7)}`,
    setsCountDraft: String(item.setsCount),
    restSecondsDraft: String(item.restSeconds),
    workSecondsDraft: item.workSeconds != null ? String(item.workSeconds) : "",
    intraRestSecondsDraft:
      item.intraRestSeconds != null ? String(item.intraRestSeconds) : "",
    clustersPerSetDraft:
      item.clustersPerSet != null ? String(item.clustersPerSet) : "",
  };
}

function parseOptionalInt(raw: string): number | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const n = Number.parseInt(trimmed, 10);
  return Number.isFinite(n) ? n : Number.NaN;
}

interface AiGeneratorSectionProps {
  onSwitchToAgenda: () => void;
}

export function AiGeneratorSection({
  onSwitchToAgenda,
}: AiGeneratorSectionProps) {
  const { user, refreshProfile } = useAuth();
  const { language, t } = useLanguage();
  const currentYear = new Date().getFullYear();

  const [phase, setPhase] = useState<GeneratorPhase>("SELECT_MODE");
  const [questionnaireMode, setQuestionnaireMode] =
    useState<QuestionnaireMode>("SHORT");
  const [questions, setQuestions] = useState<QuestionnaireQuestion[]>([]);
  const [loadingQuestions, setLoadingQuestions] = useState(false);
  const [currentIdx, setCurrentIdx] = useState(0);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [allowAdvancedSetModes, setAllowAdvancedSetModes] = useState(true);

  const [techniques, setTechniques] = useState<SetTechniqueProfile[]>([]);

  // Preview state
  const [preview, setPreview] = useState<LocalAiPlanPreviewView | null>(null);
  const [planName, setPlanName] = useState("");
  const [planDescription, setPlanDescription] = useState("");
  const [planSplitType, setPlanSplitType] = useState<SplitType>("UPPER_LOWER");
  const [editableDays, setEditableDays] = useState<EditablePreviewDay[]>([]);
  const [selectedDay, setSelectedDay] = useState<number>(1);
  const [calendarYear, setCalendarYear] = useState(String(currentYear));
  const [syncProfile, setSyncProfile] = useState(true);
  const [pickerOpen, setPickerOpen] = useState(false);

  const [generating, setGenerating] = useState(false);
  const [applying, setApplying] = useState(false);
  const [appliedResult, setAppliedResult] =
    useState<LocalAiAppliedPlanView | null>(null);
  const [localError, setLocalError] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => {
    let active = true;
    catalogApi
      .getTechniques(language)
      .then((list) => {
        if (active) setTechniques(list);
      })
      .catch(() => {
        // Non-blocking
      });
    return () => {
      active = false;
    };
  }, [language]);

  // Reload active questionnaire in the new language if user switches language mid-quiz
  useEffect(() => {
    if (phase !== "QUESTIONNAIRE") return;
    let active = true;
    aiLocalApi
      .getQuestionnaire(questionnaireMode, language)
      .then((list) => {
        if (!active) return;
        setQuestions([...list].sort((a, b) => a.order - b.order));
      })
      .catch(() => {
        // Non-blocking
      });
    return () => {
      active = false;
    };
  }, [phase, questionnaireMode, language]);

  const techniqueByCode = useMemo(() => {
    const map = new Map<TrainingTechnique, SetTechniqueProfile>();
    for (const tech of techniques) {
      map.set(tech.code, tech);
    }
    return map;
  }, [techniques]);

  const groupedTechniques = useMemo(() => {
    const groups = new Map<string, SetTechniqueProfile[]>();
    for (const cat of TECHNIQUE_CATEGORY_ORDER) {
      groups.set(cat, []);
    }
    for (const tech of techniques) {
      const arr = groups.get(tech.category) ?? [];
      arr.push(tech);
      groups.set(tech.category, arr);
    }
    return groups;
  }, [techniques]);

  const buildBaseProfilePayload = () => {
    const weightKg = user?.weightKg ?? 75;
    const heightCm = user?.heightCm ?? 175;
    const age = user?.age ?? 28;
    const sex = user?.sex ?? "MALE";
    const fitnessLevel = user?.fitnessLevel ?? "INTERMEDIATE";
    const sessionDurationMinutes = user?.sessionDurationMinutes ?? 60;

    return {
      weightKg,
      heightCm,
      age,
      sex,
      fitnessLevel,
      sessionDurationMinutes,
      daysPerWeek: user?.daysPerWeekAvailable ?? null,
      allowAdvancedSetModes,
      primaryGoal: user?.primaryGoal ?? null,
      trainingExperienceMonths: user?.trainingExperienceMonths ?? null,
      equipmentAccess: user?.equipmentAccess ?? null,
      sleepHoursAvg: user?.sleepHoursAvg ?? null,
      stressLevel: user?.stressLevel ?? null,
      recoveryCapacity: user?.recoveryCapacity ?? null,
      activityLevel: user?.activityLevel ?? null,
      injuriesLimitations: user?.injuriesLimitations ?? [],
      priorityMuscleGroups: user?.priorityMuscleGroups ?? [],
      preferredSplitType: user?.preferredSplitType ?? null,
      language,
    };
  };

  const handleStartQuestionnaire = async (mode: QuestionnaireMode) => {
    setError(null);
    setLocalError(null);
    setAppliedResult(null);
    setQuestionnaireMode(mode);
    setLoadingQuestions(true);
    try {
      const list = await aiLocalApi.getQuestionnaire(mode, language);
      const sorted = [...list].sort((a, b) => a.order - b.order);
      setQuestions(sorted);
      setCurrentIdx(0);
      setAnswers({});
      setPhase("QUESTIONNAIRE");
    } catch (err) {
      setError(err);
    } finally {
      setLoadingQuestions(false);
    }
  };

  const handleGenerateFromAnswers = async (
    overrideAnswers?: Record<string, string>,
    overrideMode?: QuestionnaireMode
  ) => {
    setError(null);
    setLocalError(null);
    setAppliedResult(null);
    setGenerating(true);

    try {
      const finalAnswers = overrideAnswers ?? answers;
      const finalMode = overrideMode ?? questionnaireMode;

      const result = await aiLocalApi.preview({
        ...buildBaseProfilePayload(),
        questionnaireMode: finalMode,
        questionnaireAnswers: finalAnswers,
      });

      setPreview(result);
      setPlanName(result.name);
      setPlanDescription(result.description ?? "");
      setPlanSplitType(result.splitType);
      setEditableDays(
        result.days.map((d) => ({
          ...d,
          items: d.items.map((item, idx) => toEditableItem(item, idx)),
        }))
      );
      const firstTrainingDay = result.days.find((d) => !d.restDay);
      setSelectedDay(firstTrainingDay?.dayOfWeek ?? 1);
      setPhase("PREVIEW");
    } catch (err) {
      setError(err);
    } finally {
      setGenerating(false);
    }
  };

  const currentQuestion = questions[currentIdx] ?? null;
  const isLastQuestion =
    questions.length > 0 && currentIdx === questions.length - 1;
  const currentAnswered = Boolean(
    currentQuestion && answers[currentQuestion.id]
  );
  const allQuestionsAnswered =
    questions.length > 0 && questions.every((q) => Boolean(answers[q.id]));

  const handleSelectOption = (questionId: string, value: string) => {
    setAnswers((prev) => ({ ...prev, [questionId]: value }));
  };

  const updateDay = (
    dayOfWeek: number,
    updater: (day: EditablePreviewDay) => EditablePreviewDay
  ) => {
    setEditableDays((prev) =>
      prev.map((d) => (d.dayOfWeek === dayOfWeek ? updater(d) : d))
    );
  };

  const updateItem = (
    dayOfWeek: number,
    index: number,
    patch: Partial<EditablePreviewItem>
  ) => {
    updateDay(dayOfWeek, (day) => ({
      ...day,
      items: day.items.map((item, i) => {
        if (i !== index) return item;
        const next: EditablePreviewItem = { ...item, ...patch };
        if (patch.trainingTechnique) {
          const prof = techniqueByCode.get(patch.trainingTechnique);
          if (prof) {
            next.setMode = prof.timerMode;
            next.setsCountDraft = String(prof.defaultSets);
            next.repsTarget = prof.defaultReps;
            next.restSecondsDraft = String(prof.defaultRestSeconds);
            next.intraRestSecondsDraft =
              prof.defaultIntraRestSeconds != null
                ? String(prof.defaultIntraRestSeconds)
                : "";
            next.clustersPerSetDraft =
              prof.defaultClustersPerSet != null
                ? String(prof.defaultClustersPerSet)
                : "";
            next.workSecondsDraft =
              prof.defaultWorkSeconds != null
                ? String(prof.defaultWorkSeconds)
                : "";
            next.cadence = prof.defaultCadence ?? null;
          }
        }
        return next;
      }),
    }));
  };

  const removeItem = (dayOfWeek: number, index: number) => {
    updateDay(dayOfWeek, (day) => ({
      ...day,
      items: day.items.filter((_, i) => i !== index),
    }));
  };

  const moveItem = (dayOfWeek: number, index: number, direction: -1 | 1) => {
    updateDay(dayOfWeek, (day) => {
      const targetIndex = index + direction;
      if (targetIndex < 0 || targetIndex >= day.items.length) return day;
      const nextItems = [...day.items];
      const [moved] = nextItems.splice(index, 1);
      nextItems.splice(targetIndex, 0, moved);
      return {
        ...day,
        items: nextItems.map((it, idx) => ({ ...it, orderIndex: idx })),
      };
    });
  };

  const handleAddExerciseToActiveDay = (exercise: ExerciseSummary) => {
    updateDay(selectedDay, (day) => {
      const newItem: EditablePreviewItem = {
        clientKey: `${exercise.id}-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
        exerciseId: exercise.id,
        orderIndex: day.items.length,
        setMode: "STANDARD",
        trainingTechnique: "STRAIGHT_SETS",
        cadence: null,
        supersetGroup: null,
        setsCount: 3,
        repsTarget: "8-12",
        workSeconds: null,
        restSeconds: 90,
        intraRestSeconds: null,
        clustersPerSet: null,
        targetWeight: null,
        notes: null,
        exercise: {
          ...exercise,
          instructionsPt: [],
        },
        setsCountDraft: "3",
        restSecondsDraft: "90",
        workSecondsDraft: "",
        intraRestSecondsDraft: "",
        clustersPerSetDraft: "",
      };
      return {
        ...day,
        restDay: false,
        items: [...day.items, newItem],
      };
    });
    setPickerOpen(false);
  };

  const handleApplyPlan = async () => {
    if (!preview) return;
    setLocalError(null);
    setError(null);

    const parsedYear = Number.parseInt(calendarYear, 10);
    if (!Number.isFinite(parsedYear) || parsedYear < 2020 || parsedYear > 2100) {
      setLocalError(t("ai.errYear"));
      return;
    }

    const daysPayload: SplitDayRequest[] = [];
    for (const day of editableDays) {
      const dayLabel =
        day.name.trim() || formatWeekdayLong(day.dayOfWeek, language);
      if (day.restDay) {
        daysPayload.push({
          dayOfWeek: day.dayOfWeek,
          name: dayLabel,
          restDay: true,
          notes: day.notes || null,
          items: [],
        });
        continue;
      }

      const itemsPayload: NonNullable<SplitDayRequest["items"]> = [];
      for (const item of day.items) {
        const exName = pickExerciseName(item.exercise, language);
        const sets = Number.parseInt(item.setsCountDraft.trim(), 10);
        if (!Number.isFinite(sets) || sets < 1 || sets > 30) {
          setLocalError(t("ai.errSets", { day: dayLabel, exercise: exName }));
          return;
        }
        const rest = Number.parseInt(item.restSecondsDraft.trim(), 10);
        if (!Number.isFinite(rest) || rest < 0 || rest > 1800) {
          setLocalError(t("ai.errRest", { day: dayLabel, exercise: exName }));
          return;
        }

        const showWork =
          item.setMode === "EMOM" ||
          item.setMode === "AMRAP" ||
          item.setMode === "CUSTOM";
        const showClusters =
          item.setMode === "CLUSTER" ||
          item.setMode === "DROPSET" ||
          item.setMode === "CUSTOM";
        const showIntra =
          item.setMode === "CLUSTER" ||
          item.setMode === "REST_PAUSE" ||
          item.setMode === "DROPSET" ||
          item.setMode === "CUSTOM";

        const parsedWork = showWork
          ? parseOptionalInt(item.workSecondsDraft)
          : null;
        if (
          (item.setMode === "EMOM" || item.setMode === "AMRAP") &&
          (parsedWork === null ||
            Number.isNaN(parsedWork) ||
            parsedWork < 5 ||
            parsedWork > 3600)
        ) {
          setLocalError(t("ai.errWork", { day: dayLabel, exercise: exName }));
          return;
        }
        const parsedClusters = showClusters
          ? parseOptionalInt(item.clustersPerSetDraft)
          : null;
        if (
          item.setMode === "CLUSTER" &&
          (parsedClusters === null ||
            Number.isNaN(parsedClusters) ||
            parsedClusters < 2 ||
            parsedClusters > 10)
        ) {
          setLocalError(
            t("ai.errClusters", { day: dayLabel, exercise: exName })
          );
          return;
        }
        const parsedIntra = showIntra
          ? parseOptionalInt(item.intraRestSecondsDraft)
          : null;
        if (
          (item.setMode === "CLUSTER" || item.setMode === "REST_PAUSE") &&
          (parsedIntra === null ||
            Number.isNaN(parsedIntra) ||
            parsedIntra < 5 ||
            parsedIntra > 300)
        ) {
          setLocalError(t("ai.errIntra", { day: dayLabel, exercise: exName }));
          return;
        }

        itemsPayload.push({
          exerciseId: item.exerciseId,
          setMode: item.setMode,
          trainingTechnique: item.trainingTechnique ?? "STRAIGHT_SETS",
          cadence: item.cadence?.trim() || null,
          supersetGroup: item.supersetGroup?.trim() || null,
          setsCount: sets,
          repsTarget: item.repsTarget.trim() || "8-12",
          workSeconds:
            parsedWork !== null && !Number.isNaN(parsedWork)
              ? parsedWork
              : null,
          restSeconds: rest,
          intraRestSeconds:
            parsedIntra !== null && !Number.isNaN(parsedIntra)
              ? parsedIntra
              : null,
          clustersPerSet:
            parsedClusters !== null && !Number.isNaN(parsedClusters)
              ? parsedClusters
              : null,
          targetWeight: item.targetWeight,
          notes: item.notes,
        });
      }

      daysPayload.push({
        dayOfWeek: day.dayOfWeek,
        name: dayLabel,
        restDay: false,
        notes: day.notes || null,
        items: itemsPayload,
      });
    }

    setApplying(true);
    try {
      const trainingDaysCount = editableDays.filter((d) => !d.restDay).length;
      const applied = await aiLocalApi.apply({
        ...buildBaseProfilePayload(),
        daysPerWeek: Math.max(1, Math.min(7, trainingDaysCount)),
        questionnaireMode,
        questionnaireAnswers: answers,
        name: planName.trim() || preview.name,
        description: planDescription.trim() || preview.description,
        splitType: planSplitType,
        rationale: preview.rationale,
        days: daysPayload,
        calendarYear: parsedYear,
        syncProfile,
      });

      setAppliedResult(applied);
      if (syncProfile) {
        await refreshProfile();
      }
    } catch (err) {
      setError(err);
    } finally {
      setApplying(false);
    }
  };

  const activeDay = editableDays.find((d) => d.dayOfWeek === selectedDay);
  const trainingDaysTotal = editableDays.filter((d) => !d.restDay).length;
  const answeredCount = Object.keys(answers).length;

  return (
    <div className="space-y-4">
      {/* Compact Ficha Técnica Badge Strip */}
      <section className="editorial-card flex flex-wrap items-center justify-between gap-2.5 px-3.5 py-3">
        <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
          <span className="lab-eyebrow text-accent">{t("ai.activeProfile")}</span>
          <span className="font-mono text-ink tabular-nums">
            {user?.weightKg ?? "—"} kg · {user?.heightCm ?? "—"} cm ·{" "}
            {user?.age ?? "—"} {t("common.years")}
          </span>
          {user?.primaryGoal && (
            <span className="font-semibold text-ink">
              {formatGoal(user.primaryGoal, language)}
            </span>
          )}
          {user?.fitnessLevel && (
            <span className="text-ink-secondary">
              {formatFitnessLevel(user.fitnessLevel, language)}
            </span>
          )}
          {user?.daysPerWeekAvailable != null && (
            <span className="font-mono text-ink-secondary tabular-nums">
              {user.daysPerWeekAvailable}
              {t("common.perWeek")} · {user.sessionDurationMinutes ?? 60}{" "}
              {t("common.min")}
            </span>
          )}
          {user?.equipmentAccess && (
            <span className="text-ink-muted">
              {formatEquipmentAccess(user.equipmentAccess, language)}
            </span>
          )}
          {user?.injuriesLimitations && user.injuriesLimitations.length > 0 && (
            <span className="font-semibold text-accent">
              {t("ai.restrictions")}{" "}
              {user.injuriesLimitations
                .map((inj) => formatInjuryLabel(inj, language))
                .join(", ")}
            </span>
          )}
        </div>

        <div className="flex items-center gap-2">
          {phase !== "SELECT_MODE" && (
            <button
              type="button"
              onClick={() => {
                setPhase("SELECT_MODE");
                setError(null);
                setLocalError(null);
              }}
              className="btn-ghost px-2 py-1 text-[11px]"
            >
              <RotateCcw className="h-3 w-3" strokeWidth={2} />
              <span>{t("ai.newDiagnosis")}</span>
            </button>
          )}
          <Link
            href="/profile"
            className="inline-flex items-center gap-1 text-[11px] font-bold uppercase tracking-wider text-accent hover:text-accent-hover"
          >
            <Edit3 className="h-3 w-3" strokeWidth={2} />
            <span>{t("ai.editProfile")}</span>
          </Link>
        </div>
      </section>

      {localError && (
        <div
          role="alert"
          className="rounded-xl border border-[#FCA5A5] border-l-[3px] border-l-accent bg-[#FEF2F2] px-4 py-3 text-xs font-semibold text-[#991B1B] dark:border-[#591D23] dark:border-l-accent dark:bg-[#2A1215] dark:text-[#FCA5A5]"
        >
          {localError}
        </div>
      )}
      <ErrorBanner error={error} />

      {/* Applied Success State */}
      {appliedResult && (
        <section className="editorial-card border-[#1B432C] border-l-[3px] border-l-[#22C55E] bg-[#0E2417]/80 p-4 space-y-3">
          <div className="flex items-center gap-2 text-[#22C55E]">
            <CheckCircle2 className="h-5 w-5 shrink-0" strokeWidth={2} />
            <h2 className="font-display text-lg font-extrabold uppercase tracking-wide">
              {t("ai.appliedTitle")}
            </h2>
          </div>
          <p className="font-mono text-xs text-[#A7F3D0] tabular-nums">
            {t("ai.appliedStats", {
              name: appliedResult.split.name,
              year: appliedResult.calendar.year,
              planned: appliedResult.calendar.totalPlanned,
              rest: appliedResult.calendar.totalRest,
            })}
          </p>
          <div className="flex flex-wrap gap-2">
            <Link href="/today" className="btn-primary text-xs">
              <Dumbbell className="h-4 w-4" strokeWidth={2} />
              <span>{t("ai.goToday")}</span>
            </Link>
            <button
              type="button"
              onClick={onSwitchToAgenda}
              className="btn-secondary text-xs"
            >
              <CalendarDays className="h-4 w-4" strokeWidth={1.75} />
              <span>{t("ai.goAgenda")}</span>
            </button>
          </div>
        </section>
      )}

      {/* PHASE 1: SELECT QUESTIONNAIRE MODE */}
      {phase === "SELECT_MODE" && (
        <div className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2">
            {/* SHORT: 10 QUESTIONS */}
            <button
              type="button"
              disabled={loadingQuestions}
              onClick={() => handleStartQuestionnaire("SHORT")}
              className="lab-card-accent group flex flex-col justify-between p-5 text-left transition-colors hover:border-accent"
            >
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex items-center gap-1 rounded-xl border border-accent-border bg-accent-tint px-2 py-0.5 font-mono text-[10px] font-bold uppercase tracking-widest text-accent">
                    <Zap className="h-3 w-3" strokeWidth={2.25} />
                    <span>{t("ai.shortBadge")}</span>
                  </span>
                  <span className="font-mono text-[11px] font-bold text-ink-muted">
                    {t("ai.shortMode")}
                  </span>
                </div>
                <h2 className="lab-heading mt-3 text-xl group-hover:text-accent">
                  {t("ai.shortTitle")}
                </h2>
                <p className="mt-1.5 text-xs leading-relaxed text-ink-secondary">
                  {t("ai.shortDesc")}
                </p>
              </div>
              <div className="mt-4 flex items-center justify-between border-t border-hairline pt-3">
                <span className="lab-eyebrow text-ink-secondary">
                  {t("ai.shortFooter")}
                </span>
                <span className="inline-flex items-center gap-1 text-xs font-bold uppercase tracking-wider text-accent">
                  <span>{t("ai.startQuiz")}</span>
                  <ArrowRight className="h-3.5 w-3.5" strokeWidth={2} />
                </span>
              </div>
            </button>

            {/* LONG: 30 QUESTIONS */}
            <button
              type="button"
              disabled={loadingQuestions}
              onClick={() => handleStartQuestionnaire("LONG")}
              className="lab-card-accent group flex flex-col justify-between p-5 text-left transition-colors hover:border-accent"
            >
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex items-center gap-1 rounded-xl border border-hairline-strong bg-elevated px-2 py-0.5 font-mono text-[10px] font-bold uppercase tracking-widest text-ink">
                    <SlidersHorizontal
                      className="h-3 w-3 text-accent"
                      strokeWidth={2.25}
                    />
                    <span>{t("ai.longBadge")}</span>
                  </span>
                  <span className="font-mono text-[11px] font-bold text-ink-muted">
                    {t("ai.longMode")}
                  </span>
                </div>
                <h2 className="lab-heading mt-3 text-xl group-hover:text-accent">
                  {t("ai.longTitle")}
                </h2>
                <p className="mt-1.5 text-xs leading-relaxed text-ink-secondary">
                  {t("ai.longDesc")}
                </p>
              </div>
              <div className="mt-4 flex items-center justify-between border-t border-hairline pt-3">
                <span className="lab-eyebrow text-ink-secondary">
                  {t("ai.longFooter")}
                </span>
                <span className="inline-flex items-center gap-1 text-xs font-bold uppercase tracking-wider text-accent">
                  <span>{t("ai.startQuiz")}</span>
                  <ArrowRight className="h-3.5 w-3.5" strokeWidth={2} />
                </span>
              </div>
            </button>
          </div>

          <div className="editorial-card space-y-3 p-4">
            <label className="flex cursor-pointer items-start gap-2.5 text-xs font-semibold text-ink">
              <input
                type="checkbox"
                checked={allowAdvancedSetModes}
                onChange={(e) => setAllowAdvancedSetModes(e.target.checked)}
                className="mt-0.5 h-4 w-4 shrink-0 accent-accent"
              />
              <span>{t("ai.allowAdvanced")}</span>
            </label>

            <button
              type="button"
              disabled={generating}
              onClick={() => handleGenerateFromAnswers({}, "SHORT")}
              className="btn-secondary min-h-[44px] w-full text-xs"
            >
              <ClipboardCheck className="h-4 w-4 text-accent" strokeWidth={2} />
              <span>
                {generating ? t("ai.generating") : t("ai.quickGenerate")}
              </span>
            </button>
          </div>
        </div>
      )}

      {/* PHASE 2: INTERACTIVE QUESTIONNAIRE */}
      {phase === "QUESTIONNAIRE" && currentQuestion && (
        <section className="lab-card-accent space-y-5 p-5">
          <div className="space-y-2">
            <div className="flex items-center justify-between gap-2 font-mono text-[11px]">
              <span className="font-bold uppercase tracking-wider text-accent">
                {currentQuestion.category}
              </span>
              <span className="text-ink-muted tabular-nums">
                {t("ai.questionProgress", {
                  current: currentIdx + 1,
                  total: questions.length,
                })}
              </span>
            </div>
            <div className="h-1.5 w-full bg-hairline">
              <div
                className="h-full bg-accent transition-all duration-200"
                style={{
                  width: `${((currentIdx + 1) / Math.max(1, questions.length)) * 100}%`,
                }}
              />
            </div>
          </div>

          <h2 className="lab-heading text-xl sm:text-2xl">
            {currentQuestion.prompt}
          </h2>

          <div className="space-y-2">
            {currentQuestion.options.map((opt, idx) => {
              const selected = answers[currentQuestion.id] === opt.value;
              return (
                <button
                  key={opt.value}
                  type="button"
                  onClick={() =>
                    handleSelectOption(currentQuestion.id, opt.value)
                  }
                  className={`flex min-h-[56px] w-full items-start gap-3 rounded-xl border p-3.5 text-left transition-colors ${
                    selected
                      ? "border-accent bg-accent-tint"
                      : "border-hairline bg-canvas hover:border-hairline-strong"
                  }`}
                >
                  <span
                    className={`mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-xl border font-mono text-xs font-bold ${
                      selected
                        ? "border-accent bg-accent text-accent-fg"
                        : "border-hairline-strong bg-elevated text-ink-secondary"
                    }`}
                  >
                    {selected ? (
                      <Check className="h-3.5 w-3.5" strokeWidth={2.5} />
                    ) : (
                      idx + 1
                    )}
                  </span>
                  <div className="min-w-0 flex-1">
                    <p className="text-sm font-bold text-ink">{opt.label}</p>
                    {opt.hint && (
                      <p className="mt-0.5 text-xs text-ink-muted">
                        {opt.hint}
                      </p>
                    )}
                  </div>
                </button>
              );
            })}
          </div>

          {!currentAnswered && (
            <p className="text-center text-xs font-medium text-ink-muted">
              {t("ai.selectOptionHint")}
            </p>
          )}

          <div className="flex items-center justify-between gap-2 border-t border-hairline pt-4">
            <button
              type="button"
              onClick={() => setCurrentIdx((i) => Math.max(0, i - 1))}
              disabled={currentIdx === 0}
              className="btn-secondary min-h-[42px] text-xs"
            >
              <ArrowLeft className="h-4 w-4" />
              <span>{t("common.previous")}</span>
            </button>

            <span className="font-mono text-[11px] text-ink-muted tabular-nums">
              {t("ai.answeredProgress", {
                answered: answeredCount,
                total: questions.length,
              })}
            </span>

            {isLastQuestion ? (
              <button
                type="button"
                disabled={generating || !currentAnswered || !allQuestionsAnswered}
                onClick={() => void handleGenerateFromAnswers()}
                className="btn-primary min-h-[42px] text-xs"
              >
                <ClipboardCheck className="h-4 w-4" />
                <span>
                  {generating ? t("ai.generating") : t("ai.generatePreview")}
                </span>
              </button>
            ) : (
              <button
                type="button"
                disabled={!currentAnswered}
                onClick={() => {
                  if (!currentAnswered) return;
                  setCurrentIdx((i) => Math.min(questions.length - 1, i + 1));
                }}
                className="btn-primary min-h-[42px] text-xs"
              >
                <span>{t("common.next")}</span>
                <ArrowRight className="h-4 w-4" />
              </button>
            )}
          </div>
        </section>
      )}

      {/* PHASE 3: EDITABLE PLAN PREVIEW */}
      {phase === "PREVIEW" && preview && (
        <div className="space-y-4">
          {/* Rationale & Metadata */}
          <section className="lab-card-accent space-y-4 p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <p className="lab-eyebrow text-accent">{t("ai.previewTitle")}</p>
                <div className="mt-1 flex flex-wrap items-center gap-2 font-mono text-xs text-ink-secondary tabular-nums">
                  <span>{formatSplitType(planSplitType, language)}</span>
                  <span>·</span>
                  <span>
                    {t("ai.trainingDays", { count: trainingDaysTotal })}
                  </span>
                  <span>·</span>
                  <span className="inline-flex items-center gap-1">
                    <Clock className="h-3.5 w-3.5 text-accent" />
                    {t("ai.estSession", {
                      min: preview.estimatedSessionMinutes,
                    })}
                  </span>
                </div>
              </div>
            </div>

            <div className="rounded-xl border border-hairline border-l-2 border-l-accent bg-canvas p-3">
              <p className="lab-eyebrow text-accent">{t("ai.rationaleTitle")}</p>
              <p className="mt-1 whitespace-pre-line text-xs leading-relaxed text-ink-secondary">
                {preview.rationale}
              </p>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label
                  htmlFor="ai-plan-name"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.nameLabel")}
                </label>
                <input
                  id="ai-plan-name"
                  type="text"
                  maxLength={120}
                  value={planName}
                  onChange={(e) => setPlanName(e.target.value)}
                  className="editorial-input"
                />
              </div>
              <div>
                <label
                  htmlFor="ai-plan-split"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.splitTypeLabel")}
                </label>
                <AppSelect
                  id="ai-plan-split"
                  title={t("routines.splitTypeLabel")}
                  value={planSplitType}
                  onChange={(val) => setPlanSplitType(val as SplitType)}
                  triggerSize="sm"
                  searchable
                  options={PRIMARY_SPLIT_TYPES.map((st) => ({
                    value: st,
                    label: formatSplitType(st, language),
                  }))}
                />
              </div>
            </div>
          </section>

          {/* Editable 7-Day Preview */}
          <section className="editorial-card space-y-3.5 p-4">
            <div className="grid grid-cols-7 gap-1">
              {editableDays.map((d) => {
                const selected = d.dayOfWeek === selectedDay;
                return (
                  <button
                    key={d.dayOfWeek}
                    type="button"
                    onClick={() => setSelectedDay(d.dayOfWeek)}
                    className={`flex min-h-[46px] flex-col items-center justify-center rounded-xl border py-1 text-center transition-colors ${
                      selected
                        ? "border-accent bg-accent-tint text-accent"
                        : "border-hairline bg-canvas text-ink-secondary"
                    }`}
                  >
                    <span className="font-mono text-[11px] font-bold uppercase">
                      {formatWeekdayShort(d.dayOfWeek, language)}
                    </span>
                    <span className="font-mono text-[9px] text-ink-muted">
                      {d.restDay ? "—" : d.items.length}
                    </span>
                  </button>
                );
              })}
            </div>

            {activeDay && (
              <div className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <input
                    type="text"
                    value={activeDay.name}
                    onChange={(e) =>
                      updateDay(activeDay.dayOfWeek, (day) => ({
                        ...day,
                        name: e.target.value,
                      }))
                    }
                    className="editorial-input max-w-xs text-sm font-bold"
                  />
                  <div className="flex items-center gap-2">
                    <label className="flex cursor-pointer items-center gap-1.5 text-xs text-ink">
                      <input
                        type="checkbox"
                        checked={activeDay.restDay}
                        onChange={(e) =>
                          updateDay(activeDay.dayOfWeek, (day) => ({
                            ...day,
                            restDay: e.target.checked,
                          }))
                        }
                        className="h-4 w-4 accent-accent"
                      />
                      <span>{t("routines.restDayToggle")}</span>
                    </label>
                    {!activeDay.restDay && (
                      <button
                        type="button"
                        onClick={() => setPickerOpen(true)}
                        className="btn-secondary px-2.5 py-1.5 text-xs"
                      >
                        <Plus className="h-3.5 w-3.5" />
                        <span>{t("common.add")}</span>
                      </button>
                    )}
                  </div>
                </div>

                {activeDay.restDay ? (
                  <p className="rounded-xl border border-dashed border-hairline p-5 text-center text-xs text-ink-muted">
                    {t("routines.restDayNotice")}
                  </p>
                ) : (
                  <ul className="space-y-2.5">
                    {activeDay.items.map((item, idx) => {
                      const exName = pickExerciseName(item.exercise, language);
                      return (
                        <li
                          key={item.clientKey}
                          className="space-y-2.5 rounded-xl border border-hairline bg-canvas p-3"
                        >
                          <div className="flex items-center gap-2.5">
                            <ExerciseMedia
                              src={item.exercise?.mediaUrl}
                              alt={exName}
                              size="sm"
                            />
                            <div className="min-w-0 flex-1">
                              <p className="truncate text-xs font-bold text-ink">
                                {exName}
                              </p>
                              <p className="truncate text-[11px] text-ink-muted">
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
                            </div>
                            <div className="flex shrink-0 items-center gap-0.5">
                              <button
                                type="button"
                                disabled={idx === 0}
                                onClick={() =>
                                  moveItem(activeDay.dayOfWeek, idx, -1)
                                }
                                aria-label={t("routines.moveUp")}
                                className="rounded-xl p-1 text-ink-muted hover:text-ink disabled:opacity-30"
                              >
                                <ArrowUp className="h-3.5 w-3.5" />
                              </button>
                              <button
                                type="button"
                                disabled={idx === activeDay.items.length - 1}
                                onClick={() =>
                                  moveItem(activeDay.dayOfWeek, idx, 1)
                                }
                                aria-label={t("routines.moveDown")}
                                className="rounded-xl p-1 text-ink-muted hover:text-ink disabled:opacity-30"
                              >
                                <ArrowDown className="h-3.5 w-3.5" />
                              </button>
                              <button
                                type="button"
                                onClick={() =>
                                  removeItem(activeDay.dayOfWeek, idx)
                                }
                                aria-label={t("common.delete")}
                                className="rounded-xl p-1 text-ink-muted hover:text-accent"
                              >
                                <Trash2 className="h-3.5 w-3.5" />
                              </button>
                            </div>
                          </div>

                          <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                            <div className="col-span-2">
                              <AppSelect
                                title={t("itemForm.techniqueLabel")}
                                value={item.trainingTechnique}
                                onChange={(val) =>
                                  updateItem(activeDay.dayOfWeek, idx, {
                                    trainingTechnique: val as TrainingTechnique,
                                  })
                                }
                                triggerSize="sm"
                                searchable
                                groups={
                                  techniques.length > 0
                                    ? TECHNIQUE_CATEGORY_ORDER.map((cat) => ({
                                        label: formatTechniqueCategory(cat, language),
                                        options: (groupedTechniques.get(cat) ?? []).map(
                                          (tech) => ({
                                            value: tech.code,
                                            label: tech.namePt,
                                            description: tech.purposePt,
                                          })
                                        ),
                                      })).filter((g) => g.options.length > 0)
                                    : undefined
                                }
                                options={
                                  techniques.length === 0
                                    ? ALL_TRAINING_TECHNIQUES.map((code) => ({
                                        value: code,
                                        label: formatTechnique(code, language),
                                      }))
                                    : undefined
                                }
                              />
                            </div>

                            <input
                              type="number"
                              min={1}
                              max={30}
                              aria-label={t("common.sets")}
                              value={item.setsCountDraft}
                              onChange={(e) =>
                                updateItem(activeDay.dayOfWeek, idx, {
                                  setsCountDraft: e.target.value,
                                })
                              }
                              className="editorial-input py-1.5 font-mono text-xs tabular-nums"
                              placeholder={t("common.sets")}
                            />

                            <input
                              type="text"
                              aria-label={t("common.reps")}
                              value={item.repsTarget}
                              onChange={(e) =>
                                updateItem(activeDay.dayOfWeek, idx, {
                                  repsTarget: e.target.value,
                                })
                              }
                              className="editorial-input py-1.5 font-mono text-xs tabular-nums"
                              placeholder={t("common.reps")}
                            />

                            <input
                              type="number"
                              min={0}
                              max={1800}
                              aria-label={t("itemForm.restSec")}
                              value={item.restSecondsDraft}
                              onChange={(e) =>
                                updateItem(activeDay.dayOfWeek, idx, {
                                  restSecondsDraft: e.target.value,
                                })
                              }
                              className="editorial-input py-1.5 font-mono text-xs tabular-nums"
                              placeholder={t("itemForm.restSec")}
                            />

                            <input
                              type="text"
                              aria-label={t("itemForm.cadenceOpt")}
                              value={item.cadence ?? ""}
                              onChange={(e) =>
                                updateItem(activeDay.dayOfWeek, idx, {
                                  cadence: e.target.value,
                                })
                              }
                              className="editorial-input py-1.5 font-mono text-xs tabular-nums"
                              placeholder="3-1-1-0"
                            />

                            <div className="col-span-2 flex items-center justify-end gap-1.5">
                              <TechniqueBadge
                                technique={item.trainingTechnique}
                                fallbackMode={item.setMode}
                              />
                            </div>
                          </div>
                        </li>
                      );
                    })}
                  </ul>
                )}
              </div>
            )}
          </section>

          {/* Apply & Project Footer Card */}
          <section className="lab-card-accent space-y-3 p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                <label
                  htmlFor="ai-calendar-year"
                  className="lab-eyebrow text-ink-secondary"
                >
                  {t("ai.calendarYear")}
                </label>
                <input
                  id="ai-calendar-year"
                  type="number"
                  min={2020}
                  max={2100}
                  value={calendarYear}
                  onChange={(e) => setCalendarYear(e.target.value)}
                  className="editorial-input w-24 py-1.5 text-center font-mono text-xs tabular-nums"
                />
              </div>

              <label className="flex cursor-pointer items-center gap-2 text-xs font-semibold text-ink">
                <input
                  type="checkbox"
                  checked={syncProfile}
                  onChange={(e) => setSyncProfile(e.target.checked)}
                  className="h-4 w-4 accent-accent"
                />
                <span>{t("ai.syncProfile")}</span>
              </label>
            </div>

            <button
              type="button"
              disabled={applying}
              onClick={handleApplyPlan}
              className="btn-primary min-h-[48px] w-full"
            >
              <CheckCircle2 className="h-4 w-4" strokeWidth={2} />
              <span>
                {applying ? t("ai.applyingBtn") : t("ai.applyBtn")}
              </span>
            </button>
          </section>
        </div>
      )}

      <ExercisePickerModal
        open={pickerOpen}
        onClose={() => setPickerOpen(false)}
        onSelect={handleAddExerciseToActiveDay}
      />
    </div>
  );
}
