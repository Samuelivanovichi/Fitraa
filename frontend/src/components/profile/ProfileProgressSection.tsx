"use client";

import React, { useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import {
  Activity,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  Dumbbell,
  Flame,
  Search,
  TrendingUp,
  Trophy,
  X,
} from "lucide-react";
import { AiCoachIntelligencePanel } from "@/components/AiCoachIntelligencePanel";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ExerciseMedia } from "@/components/ExerciseMedia";
import {
  ExerciseCoachCard,
  SystemicCoachCard,
} from "@/components/ProgressionCoachBanner";
import { TechniqueBadge } from "@/components/StatusBadge";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { progressApi } from "@/lib/api/endpoints";
import { getCached, setCached } from "@/lib/api/swrCache";
import type {
  DailyConsistencyView,
  ExerciseProgressDetailResponse,
  ExerciseSessionTrendPointView,
  MonthlyConsistencyView,
  MonthlyWorkoutCountView,
  ProgressOverviewResponse,
  SystemicCoachOverview,
  WeightUnit,
} from "@/lib/api/types";
import {
  formatBodyPart,
  formatEquipment,
  formatMonthShort,
  formatShortDate,
  formatTargetMuscle,
  WEIGHT_UNIT_LABELS,
} from "@/lib/format";
import type { AppLanguage } from "@/lib/i18n/types";

function MonthlyConsistencyChart({
  data,
  consistency,
  lang,
  ariaLabel,
  selectedMonth,
  onSelectMonth,
}: {
  data: MonthlyWorkoutCountView[];
  consistency?: MonthlyConsistencyView[];
  lang: AppLanguage;
  ariaLabel: string;
  selectedMonth: number;
  onSelectMonth: (month: number) => void;
}) {
  const full12 = useMemo(() => {
    const byMonth = new Map<number, number>();
    for (const m of data) {
      byMonth.set(m.month, m.completedCount);
    }
    const consByMonth = new Map<number, MonthlyConsistencyView>();
    for (const c of consistency ?? []) {
      consByMonth.set(c.month, c);
    }
    return Array.from({ length: 12 }, (_, idx) => {
      const m = idx + 1;
      const c = consByMonth.get(m);
      return {
        month: m,
        completedCount: c ? c.completed : (byMonth.get(m) ?? 0),
        skippedCount: c?.skipped ?? 0,
        adherencePct: c?.adherencePercent ?? 0,
      };
    });
  }, [data, consistency]);

  const maxVal = Math.max(4, ...full12.map((d) => d.completedCount));
  const chartHeight = 120;
  const barWidth = 24;
  const gap = 14;
  const paddingX = 12;
  const svgWidth = paddingX * 2 + 12 * barWidth + 11 * gap;
  const svgHeight = chartHeight + 34;

  return (
    <div className="w-full overflow-x-auto">
      <svg
        viewBox={`0 0 ${svgWidth} ${svgHeight}`}
        className="h-40 w-full min-w-[380px]"
        role="img"
        aria-label={ariaLabel}
      >
        {[0, 0.5, 1].map((ratio) => {
          const y = Math.round(14 + chartHeight * (1 - ratio));
          return (
            <line
              key={ratio}
              x1={paddingX}
              x2={svgWidth - paddingX}
              y1={y}
              y2={y}
              stroke="var(--color-hairline)"
              strokeDasharray={ratio === 0 ? undefined : "3 3"}
              strokeWidth="1"
            />
          );
        })}

        {full12.map((d, i) => {
          const x = paddingX + i * (barWidth + gap);
          const barH =
            d.completedCount > 0
              ? Math.max(
                  6,
                  Math.round((d.completedCount / maxVal) * (chartHeight - 10))
                )
              : 2;
          const y = 14 + chartHeight - barH;
          const isPositive = d.completedCount > 0;
          const isSelected = d.month === selectedMonth;

          return (
            <g
              key={d.month}
              onClick={() => onSelectMonth(d.month)}
              className="cursor-pointer"
            >
              <rect
                x={x - 3}
                y={10}
                width={barWidth + 6}
                height={chartHeight + 22}
                rx="2"
                fill={isSelected ? "var(--accent-soft)" : "transparent"}
              />
              <rect
                x={x}
                y={y}
                width={barWidth}
                height={barH}
                rx="1"
                fill={isPositive ? "var(--accent)" : "var(--color-hairline-strong)"}
              />
              {isPositive && (
                <text
                  x={x + barWidth / 2}
                  y={Math.max(11, y - 4)}
                  textAnchor="middle"
                  fill="var(--color-ink)"
                  fontSize="10"
                  fontFamily="var(--font-mono), monospace"
                  fontWeight="700"
                >
                  {d.completedCount}
                </text>
              )}
              <text
                x={x + barWidth / 2}
                y={chartHeight + 27}
                textAnchor="middle"
                fill={isSelected ? "var(--accent)" : "var(--color-ink-muted)"}
                fontSize="9"
                fontFamily="var(--font-mono), monospace"
                fontWeight={isSelected ? "800" : "600"}
              >
                {formatMonthShort(d.month, lang).toUpperCase()}
              </text>
            </g>
          );
        })}
      </svg>
    </div>
  );
}

function DailyConsistencyGrid({
  days,
  selectedDay,
  onSelectDay,
  labels,
}: {
  days: DailyConsistencyView[];
  selectedDay: DailyConsistencyView | null;
  onSelectDay: (d: DailyConsistencyView) => void;
  labels: {
    completed: string;
    skipped: string;
    rest: string;
    empty: string;
    setsWord: string;
  };
}) {
  // Plot ONLY scheduled training days from the calendar (missed training days = 0 exercises)
  const trainingDays = useMemo(() => {
    const todayIso = new Date().toISOString().slice(0, 10);
    return days.filter((d) => {
      if (typeof d.trainingDay === "boolean") return d.trainingDay;
      if (d.status === "COMPLETED" || d.status === "SKIPPED") return true;
      if (d.status === "PLANNED" && d.date <= todayIso) return true;
      return false;
    });
  }, [days]);

  if (trainingDays.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-hairline px-4 py-8 text-center text-xs text-ink-muted">
        Nenhum dia de treino registrado ou agendado neste mês até o momento.
      </div>
    );
  }

  const width = 540;
  const height = 205;
  const padLeft = 36;
  const padRight = 18;
  const padTop = 20;
  const padBottom = 34;
  const innerW = width - padLeft - padRight;
  const innerH = height - padTop - padBottom;

  const counts = trainingDays.map((d) => d.exercisesExecuted ?? 0);
  const maxVal = Math.max(6, ...counts);
  const yTicks = [0, Math.round(maxVal / 2), maxVal];

  const getX = (idx: number) =>
    trainingDays.length === 1
      ? padLeft + innerW / 2
      : padLeft + (idx / (trainingDays.length - 1)) * innerW;

  const getY = (val: number) =>
    padTop + innerH - (val / Math.max(1, maxVal)) * innerH;

  const coords = trainingDays.map((d, idx) => {
    const val = d.exercisesExecuted ?? 0;
    return {
      day: d,
      val,
      missed: val === 0 && d.status !== "COMPLETED",
      x: getX(idx),
      y: getY(val),
    };
  });

  const linePath = coords
    .map((c, i) => `${i === 0 ? "M" : "L"} ${c.x.toFixed(1)} ${c.y.toFixed(1)}`)
    .join(" ");

  const areaPath =
    coords.length > 1
      ? `${linePath} L ${coords[coords.length - 1].x.toFixed(1)} ${(padTop + innerH).toFixed(1)} L ${coords[0].x.toFixed(1)} ${(padTop + innerH).toFixed(1)} Z`
      : "";

  const labelEvery = trainingDays.length > 14 ? 2 : 1;

  return (
    <div className="space-y-3">
      <div className="w-full overflow-x-auto">
        <svg
          viewBox={`0 0 ${width} ${height}`}
          className="h-52 w-full min-w-[340px]"
          role="img"
          aria-label="Gráfico linear de exercícios executados nos dias de treino"
        >
          <defs>
            <linearGradient id="dailyLineFill" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="var(--accent)" stopOpacity="0.22" />
              <stop offset="100%" stopColor="var(--accent)" stopOpacity="0.01" />
            </linearGradient>
          </defs>

          {/* Horizontal Y gridlines */}
          {yTicks.map((tick) => {
            const y = getY(tick);
            return (
              <g key={tick}>
                <line
                  x1={padLeft}
                  x2={width - padRight}
                  y1={y}
                  y2={y}
                  stroke="var(--color-hairline)"
                  strokeDasharray={tick === 0 ? undefined : "3 3"}
                  strokeWidth="1"
                />
                <text
                  x={padLeft - 8}
                  y={y + 3.5}
                  textAnchor="end"
                  fill="var(--color-ink-muted)"
                  fontSize="10"
                  fontFamily="var(--font-mono), monospace"
                >
                  {tick}
                </text>
              </g>
            );
          })}

          {/* Area under line */}
          {areaPath && <path d={areaPath} fill="url(#dailyLineFill)" />}

          {/* Linear chart line */}
          {coords.length > 1 && (
            <path
              d={linePath}
              fill="none"
              stroke="var(--accent)"
              strokeWidth="2.5"
              strokeLinecap="round"
              strokeLinejoin="round"
            />
          )}

          {/* Data points & X-axis day labels */}
          {coords.map((c, idx) => {
            const isSelected = selectedDay?.date === c.day.date;
            const showLabel =
              idx % labelEvery === 0 ||
              idx === coords.length - 1 ||
              isSelected;
            return (
              <g
                key={c.day.date}
                onClick={() => onSelectDay(c.day)}
                className="cursor-pointer"
              >
                <title>
                  {`${c.day.date}: ${c.val} exercício(s)`}
                </title>
                {/* Larger invisible tap target */}
                <circle cx={c.x} cy={c.y} r="13" fill="transparent" />
                {isSelected && (
                  <circle
                    cx={c.x}
                    cy={c.y}
                    r="8"
                    fill={c.missed ? "rgba(239,68,68,0.22)" : "var(--accent-soft)"}
                  />
                )}
                <circle
                  cx={c.x}
                  cy={c.y}
                  r={isSelected ? "5.2" : "4"}
                  fill={c.missed ? "#EF4444" : "var(--accent)"}
                  stroke="var(--color-surface)"
                  strokeWidth="1.8"
                />
                {showLabel && (
                  <text
                    x={c.x}
                    y={height - 10}
                    textAnchor="middle"
                    fill={isSelected ? "var(--color-ink)" : "var(--color-ink-muted)"}
                    fontSize="10"
                    fontWeight={isSelected ? "700" : "500"}
                    fontFamily="var(--font-mono), monospace"
                  >
                    {String(c.day.dayOfMonth).padStart(2, "0")}
                  </text>
                )}
              </g>
            );
          })}
        </svg>
      </div>

      {/* Clean Legend */}
      <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-ink-muted">
        <div className="flex items-center gap-4">
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-full bg-accent" />
            Treino realizado
          </span>
          <span className="inline-flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-full bg-[#EF4444]" />
            Falta (0 exercícios)
          </span>
        </div>
        <span>Apenas dias de treino do calendário</span>
      </div>

      {/* Selected Day Detail Bar */}
      {selectedDay && (
        <div className="rounded-xl border border-hairline bg-canvas px-3.5 py-2.5 text-xs">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="font-mono font-bold text-ink tabular-nums">
              {selectedDay.date}
            </span>
            <span
              className={`font-semibold ${
                (selectedDay.exercisesExecuted ?? 0) === 0 &&
                selectedDay.status !== "COMPLETED"
                  ? "text-[#EF4444]"
                  : "text-accent"
              }`}
            >
              {selectedDay.exercisesExecuted ?? 0}{" "}
              {(selectedDay.exercisesExecuted ?? 0) === 1
                ? "exercício executado"
                : "exercícios executados"}
            </span>
          </div>
          <p className="mt-1 text-ink-secondary">
            {selectedDay.workoutLabel || labels.empty}
            {selectedDay.setsCompleted > 0
              ? ` · ${selectedDay.setsCompleted} ${labels.setsWord}`
              : ""}
            {selectedDay.durationMinutes != null &&
            selectedDay.durationMinutes > 0
              ? ` · ${selectedDay.durationMinutes} min`
              : ""}
          </p>
        </div>
      )}
    </div>
  );
}

function ExerciseProgressionChart({
  trend,
  unit,
  title,
  emptyText,
  ariaLabel,
  maxWeightLabel,
}: {
  trend: ExerciseSessionTrendPointView[];
  unit: WeightUnit;
  title: string;
  emptyText: string;
  ariaLabel: string;
  maxWeightLabel: string;
}) {
  const points = useMemo(
    () =>
      trend.filter((p) => p.maxWeight != null || p.bestEstimated1Rm != null),
    [trend]
  );

  if (points.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-hairline px-4 py-6 text-center font-mono text-xs text-ink-muted">
        {emptyText}
      </div>
    );
  }

  const width = 500;
  const height = 175;
  const padLeft = 40;
  const padRight = 14;
  const padTop = 16;
  const padBottom = 28;
  const innerW = width - padLeft - padRight;
  const innerH = height - padTop - padBottom;

  const allValues = points.flatMap((p) => [
    p.maxWeight ?? 0,
    p.bestEstimated1Rm ?? 0,
  ]);
  const rawMax = Math.max(...allValues, 10);
  const rawMin = Math.min(...allValues.filter((v) => v > 0), rawMax);
  const yMin = Math.max(0, Math.floor((rawMin * 0.85) / 5) * 5);
  const yMax = Math.ceil((rawMax * 1.1) / 5) * 5;
  const span = Math.max(1, yMax - yMin);

  const getX = (idx: number) =>
    points.length === 1
      ? padLeft + innerW / 2
      : padLeft + (idx / (points.length - 1)) * innerW;

  const getY = (val: number) =>
    padTop + innerH - ((val - yMin) / span) * innerH;

  const e1rmCoords = points.map((p, idx) => ({
    x: getX(idx),
    y: getY(p.bestEstimated1Rm ?? p.maxWeight ?? 0),
  }));

  const weightCoords = points.map((p, idx) => ({
    x: getX(idx),
    y: getY(p.maxWeight ?? 0),
  }));

  const toPolyline = (coords: { x: number; y: number }[]) =>
    coords.map((c) => `${c.x.toFixed(1)},${c.y.toFixed(1)}`).join(" ");

  const areaPath =
    e1rmCoords.length > 1
      ? `M ${e1rmCoords[0].x.toFixed(1)} ${(padTop + innerH).toFixed(1)} ` +
        e1rmCoords
          .map((c) => `L ${c.x.toFixed(1)} ${c.y.toFixed(1)}`)
          .join(" ") +
        ` L ${e1rmCoords[e1rmCoords.length - 1].x.toFixed(1)} ${(padTop + innerH).toFixed(1)} Z`
      : "";

  const unitLabel = WEIGHT_UNIT_LABELS[unit];

  return (
    <div className="space-y-2">
      <div className="flex flex-wrap items-center justify-between gap-2 text-[11px]">
        <span className="lab-eyebrow">{title}</span>
        <div className="flex items-center gap-3 font-mono text-[10px]">
          <span className="inline-flex items-center gap-1.5 text-ink">
            <span className="h-2 w-2 bg-accent" />
            e1RM ({unitLabel})
          </span>
          <span className="inline-flex items-center gap-1.5 text-ink-secondary">
            <span className="h-2 w-2 bg-ink" />
            {maxWeightLabel}
          </span>
        </div>
      </div>

      <div className="w-full overflow-x-auto">
        <svg
          viewBox={`0 0 ${width} ${height}`}
          className="h-44 w-full min-w-[340px]"
          role="img"
          aria-label={ariaLabel}
        >
          {[0, 0.5, 1].map((r) => {
            const val = yMin + span * r;
            const y = padTop + innerH * (1 - r);
            return (
              <g key={r}>
                <line
                  x1={padLeft}
                  x2={width - padRight}
                  y1={y}
                  y2={y}
                  stroke="var(--color-hairline)"
                  strokeDasharray={r === 0 ? undefined : "3 3"}
                  strokeWidth="1"
                />
                <text
                  x={padLeft - 6}
                  y={y + 3}
                  textAnchor="end"
                  fill="var(--color-ink-muted)"
                  fontSize="10"
                  fontFamily="var(--font-mono), monospace"
                >
                  {Math.round(val)}
                </text>
              </g>
            );
          })}

          {areaPath && <path d={areaPath} fill="var(--accent-soft)" />}

          {weightCoords.length > 1 && (
            <polyline
              fill="none"
              stroke="var(--color-ink)"
              strokeWidth="1.75"
              strokeDasharray="4 3"
              points={toPolyline(weightCoords)}
            />
          )}

          {e1rmCoords.length > 1 && (
            <polyline
              fill="none"
              stroke="var(--accent)"
              strokeWidth="2.5"
              points={toPolyline(e1rmCoords)}
            />
          )}

          {weightCoords.map((c, idx) => (
            <circle
              key={`w-${idx}`}
              cx={c.x}
              cy={c.y}
              r="3"
              fill="var(--color-ink)"
            />
          ))}
          {e1rmCoords.map((c, idx) => (
            <circle
              key={`e-${idx}`}
              cx={c.x}
              cy={c.y}
              r="4"
              fill="var(--accent)"
              stroke="var(--color-surface)"
              strokeWidth="1.5"
            />
          ))}

          {points.map((p, idx) => {
            const showLabel =
              points.length <= 5 ||
              idx === 0 ||
              idx === points.length - 1 ||
              idx === Math.floor(points.length / 2);
            if (!showLabel) return null;
            return (
              <text
                key={`d-${idx}`}
                x={getX(idx)}
                y={height - 8}
                textAnchor="middle"
                fill="var(--color-ink-muted)"
                fontSize="10"
                fontFamily="var(--font-mono), monospace"
              >
                {p.date.slice(5)}
              </text>
            );
          })}
        </svg>
      </div>
    </div>
  );
}

export function ProfileProgressSection() {
  const { user } = useAuth();
  const { language, t } = useLanguage();
  const weightUnit = user?.weightUnit ?? "KG";
  const unitLabel = WEIGHT_UNIT_LABELS[weightUnit];

  const now = useMemo(() => new Date(), []);
  const [selectedYear, setSelectedYear] = useState<number>(now.getFullYear());
  const [selectedMonth, setSelectedMonth] = useState<number>(now.getMonth() + 1);
  const [consistencyView, setConsistencyView] = useState<"ANNUAL" | "MONTHLY">(
    "ANNUAL"
  );
  const [selectedDay, setSelectedDay] = useState<DailyConsistencyView | null>(
    null
  );

  const initialKey = `progress:${selectedYear}-${selectedMonth}`;
  const [overview, setOverview] = useState<ProgressOverviewResponse | null>(() =>
    getCached<ProgressOverviewResponse>(initialKey)
  );
  const [coachOverview, setCoachOverview] =
    useState<SystemicCoachOverview | null>(() =>
      getCached<SystemicCoachOverview>(`coach:${language}`)
    );
  const [loading, setLoading] = useState(
    () => !getCached<ProgressOverviewResponse>(initialKey)
  );
  const [error, setError] = useState<unknown>(null);

  const [search, setSearch] = useState("");
  const [expandedExerciseId, setExpandedExerciseId] = useState<string | null>(
    null
  );
  const [exerciseDetail, setExerciseDetail] =
    useState<ExerciseProgressDetailResponse | null>(null);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [detailError, setDetailError] = useState<unknown>(null);
  const detailSeqRef = useRef(0);

  useEffect(() => {
    let active = true;
    const key = `progress:${selectedYear}-${selectedMonth}`;
    const coachKey = `coach:${language}`;
    const cached = getCached<ProgressOverviewResponse>(key);
    const cachedCoach = getCached<SystemicCoachOverview>(coachKey);
    if (cached) {
      setOverview(cached);
      if (cachedCoach) setCoachOverview(cachedCoach);
      setLoading(false);
    } else {
      setLoading(true);
    }
    const loadOverview = async () => {
      setError(null);
      try {
        const [res, coachRes] = await Promise.all([
          progressApi.getOverview({
            year: selectedYear,
            month: selectedMonth,
          }),
          progressApi.getCoach(language).catch(() => null),
        ]);
        if (!active) return;
        setCached(key, res);
        if (coachRes) setCached(coachKey, coachRes);
        setOverview(res);
        setCoachOverview(coachRes);
        setSelectedDay(null);
      } catch (err) {
        if (active && !cached) setError(err);
      } finally {
        if (active) setLoading(false);
      }
    };
    void loadOverview();
    return () => {
      active = false;
    };
  }, [selectedYear, selectedMonth, language]);

  const shiftMonth = (delta: number) => {
    let nextM = selectedMonth + delta;
    let nextY = selectedYear;
    if (nextM < 1) {
      nextM = 12;
      nextY -= 1;
    } else if (nextM > 12) {
      nextM = 1;
      nextY += 1;
    }
    setSelectedYear(nextY);
    setSelectedMonth(nextM);
  };

  const activeMonthConsistency = useMemo(() => {
    return (
      overview?.monthlyConsistency?.find((m) => m.month === selectedMonth) ??
      null
    );
  }, [overview, selectedMonth]);

  useEffect(() => {
    if (!expandedExerciseId) {
      setExerciseDetail(null);
      return;
    }
    const seq = ++detailSeqRef.current;
    setLoadingDetail(true);
    setDetailError(null);
    progressApi
      .getExerciseProgress(expandedExerciseId)
      .then((res) => {
        if (seq !== detailSeqRef.current) return;
        setExerciseDetail(res);
      })
      .catch((err) => {
        if (seq !== detailSeqRef.current) return;
        setDetailError(err);
      })
      .finally(() => {
        if (seq === detailSeqRef.current) setLoadingDetail(false);
      });
  }, [expandedExerciseId]);

  const filteredExercises = useMemo(() => {
    if (!overview) return [];
    const q = search.trim().toLowerCase();
    if (!q) return overview.trackedExercises;
    return overview.trackedExercises.filter(
      (ex) =>
        ex.namePt.toLowerCase().includes(q) ||
        formatBodyPart(ex.bodyPart, language).toLowerCase().includes(q) ||
        formatTargetMuscle(ex.targetMuscle, language).toLowerCase().includes(q)
    );
  }, [overview, search, language]);

  const toggleExercise = (exerciseId: string) => {
    setExpandedExerciseId((cur) => (cur === exerciseId ? null : exerciseId));
  };

  return (
    <section className="space-y-4">
      <div className="border-l-[3px] border-l-accent pl-3">
        <p className="lab-eyebrow text-accent">
          {t("progress.sectionEyebrow")}
        </p>
        <h2 className="lab-heading mt-0.5 text-2xl">
          {t("progress.sectionTitle")}
        </h2>
      </div>

      <ErrorBanner error={error} />

      {loading ? (
        <div className="space-y-3">
          <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
            {Array.from({ length: 4 }).map((_, i) => (
              <div
                key={i}
                className="h-20 animate-pulse rounded-xl border border-hairline bg-surface"
              />
            ))}
          </div>
          <div className="h-44 animate-pulse rounded-xl border border-hairline bg-surface" />
        </div>
      ) : !overview ? (
        <div className="editorial-card p-6 text-center text-sm text-ink-muted">
          {t("progress.loadError")}
        </div>
      ) : (
        <>
          {/* KPI Telemetry Strip (Clean 4 High-Level Overview KPIs) */}
          <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
            <div className="lab-card-accent p-3">
              <p className="lab-eyebrow">{t("progress.kpiWorkouts")}</p>
              <p className="mt-1 font-mono text-xl font-bold text-ink tabular-nums">
                {overview.totalWorkoutsCompleted}
              </p>
              <p className="font-mono text-[10px] text-ink-muted tabular-nums">
                {t("progress.kpiWorkoutsSub", {
                  year: overview.workoutsThisYear,
                })}
              </p>
            </div>

            <div className="editorial-card p-3">
              <p className="lab-eyebrow inline-flex items-center gap-1">
                <Flame className="h-3 w-3 text-accent" />
                <span>{t("progress.kpiStreak")}</span>
              </p>
              <p className="mt-1 font-mono text-xl font-bold text-ink tabular-nums">
                {overview.currentStreakDays}
                <span className="ml-0.5 text-xs font-normal text-ink-muted">
                  d
                </span>
              </p>
              <p className="font-mono text-[10px] text-ink-muted tabular-nums">
                {t("progress.kpiStreakBest", {
                  days: overview.longestStreakDays,
                })}
              </p>
            </div>

            <div className="editorial-card border-t-2 border-t-[#22C55E] p-3">
              <p className="lab-eyebrow text-[#22C55E]">
                {t("progress.kpiToEnd")}
              </p>
              <p className="mt-1 font-mono text-xl font-bold text-[#22C55E] tabular-nums">
                {overview.completionToEndRatePct != null
                  ? `${Math.round(overview.completionToEndRatePct)}%`
                  : "—"}
              </p>
              <p className="font-mono text-[10px] text-ink-muted">
                {t("progress.kpiToEndSub")}
              </p>
            </div>

            <div className="editorial-card p-3">
              <p className="lab-eyebrow">{t("progress.kpiMonthWorkouts")}</p>
              <p className="mt-1 font-mono text-xl font-bold text-ink tabular-nums">
                {overview.workoutsThisMonth}
              </p>
              <p className="font-mono text-[10px] text-ink-muted">
                {t("progress.kpiMonthWorkoutsSub")}
              </p>
            </div>
          </div>

          {/* Interactive Annual (Monthly) & Specific Month (Daily) Consistency Chart */}
          <div className="editorial-card p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Activity className="h-4 w-4 text-accent" strokeWidth={2} />
                <h3 className="lab-heading text-lg">
                  {consistencyView === "ANNUAL"
                    ? `${t("progress.monthlyTitle")} · ${selectedYear}`
                    : `${t("progress.dailyTitle")} · ${formatMonthShort(selectedMonth, language).toUpperCase()} ${selectedYear}`}
                </h3>
              </div>

              <div className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={() =>
                    consistencyView === "ANNUAL"
                      ? setSelectedYear((y) => y - 1)
                      : shiftMonth(-1)
                  }
                  className="btn-secondary flex h-8 w-8 items-center justify-center p-0"
                  aria-label="Anterior"
                >
                  <ChevronLeft className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() =>
                    consistencyView === "ANNUAL"
                      ? setSelectedYear((y) => y + 1)
                      : shiftMonth(1)
                  }
                  className="btn-secondary flex h-8 w-8 items-center justify-center p-0"
                  aria-label="Próximo"
                >
                  <ChevronRight className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-1.5">
              <button
                type="button"
                onClick={() => setConsistencyView("ANNUAL")}
                className={`min-h-[34px] rounded-xl border text-xs font-bold transition-colors ${
                  consistencyView === "ANNUAL"
                    ? "border-accent bg-accent text-accent-fg"
                    : "border-hairline-strong bg-elevated text-ink-secondary hover:text-ink"
                }`}
              >
                {t("progress.viewAnnual")}
              </button>
              <button
                type="button"
                onClick={() => setConsistencyView("MONTHLY")}
                className={`min-h-[34px] rounded-xl border text-xs font-bold transition-colors ${
                  consistencyView === "MONTHLY"
                    ? "border-accent bg-accent text-accent-fg"
                    : "border-hairline-strong bg-elevated text-ink-secondary hover:text-ink"
                }`}
              >
                {t("progress.viewMonthly")}
              </button>
            </div>

            {consistencyView === "ANNUAL" ? (
              <MonthlyConsistencyChart
                data={overview.monthlyWorkouts}
                consistency={overview.monthlyConsistency}
                lang={language}
                ariaLabel={t("progress.monthlyAria")}
                selectedMonth={selectedMonth}
                onSelectMonth={(m) => {
                  setSelectedMonth(m);
                  setConsistencyView("MONTHLY");
                }}
              />
            ) : (
              <>
                {activeMonthConsistency && (
                  <div className="grid grid-cols-3 gap-2 font-mono text-[11px] tabular-nums">
                    <div className="rounded-xl border border-hairline bg-canvas p-2">
                      <p className="text-[10px] uppercase text-ink-muted">
                        {t("progress.adherence")}
                      </p>
                      <p className="font-bold text-accent">
                        {Math.round(activeMonthConsistency.adherencePercent)}%
                      </p>
                    </div>
                    <div className="rounded-xl border border-hairline bg-canvas p-2">
                      <p className="text-[10px] uppercase text-ink-muted">
                        {t("progress.completedDays")}
                      </p>
                      <p className="font-bold text-ink">
                        {activeMonthConsistency.completed}
                      </p>
                    </div>
                    <div className="rounded-xl border border-hairline bg-canvas p-2">
                      <p className="text-[10px] uppercase text-ink-muted">
                        {t("progress.skippedDays")}
                      </p>
                      <p className="font-bold text-ink-secondary">
                        {activeMonthConsistency.skipped}
                      </p>
                    </div>
                  </div>
                )}
                <DailyConsistencyGrid
                  days={overview.dailyConsistency ?? []}
                  selectedDay={selectedDay}
                  onSelectDay={setSelectedDay}
                  labels={{
                    completed: t("progress.completedDays"),
                    skipped: t("progress.skippedDays"),
                    rest: t("progress.restDays"),
                    empty: t("progress.dayTooltipEmpty"),
                    setsWord: t("shareCard.setsWord"),
                  }}
                />
              </>
            )}
          </div>

          {/* Top Progressed Exercises */}
          <div className="editorial-card p-4">
            <div className="mb-2 flex items-center justify-between gap-2">
              <h3 className="lab-heading text-lg">{t("progress.topTitle")}</h3>
              <TrendingUp className="h-4 w-4 text-[#22C55E]" strokeWidth={2} />
            </div>

            {overview.topProgressedExercises.length === 0 ? (
              <p className="rounded-xl border border-dashed border-hairline px-3 py-5 text-center text-xs text-ink-muted">
                {t("progress.topEmpty")}
              </p>
            ) : (
              <ul className="divide-y divide-hairline">
                {overview.topProgressedExercises.map((ex) => (
                  <li key={ex.exerciseId}>
                    <button
                      type="button"
                      onClick={() => toggleExercise(ex.exerciseId)}
                      className="flex w-full items-center justify-between gap-3 py-2.5 text-left transition-colors hover:text-accent"
                    >
                      <div className="min-w-0">
                        <p className="truncate text-sm font-bold text-ink">
                          {ex.namePt}
                        </p>
                        <p className="font-mono text-[11px] text-ink-muted tabular-nums">
                          PR {ex.bestWeight ?? "—"} {unitLabel} · e1RM{" "}
                          {ex.bestEstimated1Rm != null
                            ? ex.bestEstimated1Rm.toFixed(1)
                            : "—"}
                        </p>
                      </div>
                      <span className="shrink-0 rounded-xl border border-[#1B432C] bg-[#0E2417] px-2 py-0.5 font-mono text-xs font-bold text-[#22C55E] tabular-nums">
                        {ex.weightProgressionPct != null
                          ? `${ex.weightProgressionPct >= 0 ? "+" : ""}${ex.weightProgressionPct.toFixed(1)}%`
                          : "PR"}
                      </span>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>

          {/* Scientific Progression Coach Dashboard */}
          {coachOverview && <SystemicCoachCard summary={coachOverview} />}

          {/* Deep Adaptive AI Intelligence, MEV/MAV/MRV Volume, Routine Evolution & Q&A */}
          <AiCoachIntelligencePanel />

          {/* Searchable Tracked Exercises + Expandable Chart & Session Table */}
          {overview.trackedExercises.length === 0 ? (
            <div className="lab-card-accent p-6 text-center">
              <h3 className="lab-heading text-xl">
                {t("progress.emptyTitle")}
              </h3>
              <p className="mx-auto mt-1.5 max-w-md text-xs text-ink-secondary">
                {t("progress.emptyBody")}
              </p>
              <div className="mt-4">
                <Link href="/today" className="btn-primary text-xs">
                  <Dumbbell className="h-4 w-4" strokeWidth={2} />
                  <span>{t("progress.goToday")}</span>
                </Link>
              </div>
            </div>
          ) : (
            <div className="editorial-card space-y-3 p-4">
              <div className="flex items-center justify-between gap-2">
                <h3 className="lab-eyebrow text-accent">
                  {t("progress.trackedTitle", {
                    count: overview.trackedExercises.length,
                  })}
                </h3>
              </div>

              <div className="relative">
                <Search
                  className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-ink-muted"
                  strokeWidth={1.75}
                />
                <input
                  type="text"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder={t("progress.searchPlaceholder")}
                  aria-label={t("progress.searchPlaceholder")}
                  className="editorial-input pl-8"
                />
              </div>

              <ul className="space-y-2">
                {filteredExercises.map((ex) => {
                  const isExpanded = expandedExerciseId === ex.exerciseId;
                  return (
                    <li
                      key={ex.exerciseId}
                      className={`rounded-xl border transition-colors ${
                        isExpanded
                          ? "border-accent bg-canvas"
                          : "border-hairline bg-canvas/50"
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => toggleExercise(ex.exerciseId)}
                        className="flex w-full items-center gap-3 p-3 text-left"
                      >
                        <ExerciseMedia
                          src={ex.mediaUrl}
                          alt={ex.namePt}
                          size="sm"
                        />
                        <div className="min-w-0 flex-1">
                          <p className="truncate text-xs font-bold text-ink">
                            {ex.namePt}
                          </p>
                          <p className="truncate text-[11px] text-ink-muted">
                            {formatTargetMuscle(ex.targetMuscle, language)} ·{" "}
                            {formatEquipment(ex.equipment, language)}
                          </p>
                          <div className="mt-0.5 flex items-center gap-2 font-mono text-[10px] tabular-nums">
                            <span className="font-bold text-ink">
                              PR {ex.bestWeight ?? "—"}
                              {unitLabel}
                            </span>
                            <span className="text-ink-muted">
                              {ex.totalSets} {t("common.sets").toLowerCase()}
                            </span>
                            {ex.weightProgressionPct != null && (
                              <span
                                className={
                                  ex.weightProgressionPct >= 0
                                    ? "font-bold text-[#22C55E]"
                                    : "font-bold text-[#F87171]"
                                }
                              >
                                {ex.weightProgressionPct >= 0 ? "+" : ""}
                                {ex.weightProgressionPct.toFixed(1)}%
                              </span>
                            )}
                          </div>
                        </div>
                        {isExpanded ? (
                          <ChevronUp className="h-4 w-4 shrink-0 text-accent" />
                        ) : (
                          <ChevronDown className="h-4 w-4 shrink-0 text-ink-muted" />
                        )}
                      </button>

                      {/* Expanded Progression Chart + Chronological Table */}
                      {isExpanded && (
                        <div className="space-y-4 border-t border-hairline p-3.5">
                          <ErrorBanner error={detailError} />
                          {loadingDetail ? (
                            <div className="h-40 animate-pulse rounded-xl bg-surface" />
                          ) : exerciseDetail ? (
                            <>
                              {exerciseDetail.coachRecommendation && (
                                <ExerciseCoachCard
                                  recommendation={
                                    exerciseDetail.coachRecommendation
                                  }
                                />
                              )}
                              <div className="grid grid-cols-2 gap-2 font-mono sm:grid-cols-4 tabular-nums">
                                <div className="rounded-xl border border-hairline bg-surface p-2.5">
                                  <p className="lab-eyebrow inline-flex items-center gap-1 text-[#22C55E]">
                                    <Trophy className="h-3 w-3" />{" "}
                                    {t("progress.prWeight")}
                                  </p>
                                  <p className="mt-0.5 text-sm font-bold text-ink">
                                    {exerciseDetail.personalRecordWeight != null
                                      ? `${exerciseDetail.personalRecordWeight}${unitLabel}`
                                      : "—"}
                                  </p>
                                </div>
                                <div className="rounded-xl border border-hairline bg-surface p-2.5">
                                  <p className="lab-eyebrow text-accent">
                                    {t("progress.bestE1rm")}
                                  </p>
                                  <p className="mt-0.5 text-sm font-bold text-ink">
                                    {exerciseDetail.bestEstimated1Rm != null
                                      ? `${exerciseDetail.bestEstimated1Rm.toFixed(1)}${unitLabel}`
                                      : "—"}
                                  </p>
                                </div>
                                <div className="rounded-xl border border-hairline bg-surface p-2.5">
                                  <p className="lab-eyebrow">
                                    {t("progress.lastWeight")}
                                  </p>
                                  <p className="mt-0.5 text-sm font-bold text-ink">
                                    {exerciseDetail.lastWeight != null
                                      ? `${exerciseDetail.lastWeight}${unitLabel}`
                                      : "—"}
                                  </p>
                                </div>
                                <div className="rounded-xl border border-hairline bg-surface p-2.5">
                                  <p className="lab-eyebrow">
                                    {t("progress.progression")}
                                  </p>
                                  <p
                                    className={`mt-0.5 text-sm font-bold ${
                                      (exerciseDetail.weightProgressionDelta ??
                                        0) >= 0
                                        ? "text-[#22C55E]"
                                        : "text-[#F87171]"
                                    }`}
                                  >
                                    {exerciseDetail.weightProgressionDelta !=
                                    null
                                      ? `${exerciseDetail.weightProgressionDelta >= 0 ? "+" : ""}${exerciseDetail.weightProgressionDelta}${unitLabel}`
                                      : "—"}
                                  </p>
                                </div>
                              </div>

                              <ExerciseProgressionChart
                                trend={exerciseDetail.sessionTrend}
                                unit={weightUnit}
                                title={t("progress.chartTitle")}
                                emptyText={t("progress.chartEmpty")}
                                ariaLabel={t("progress.chartAria")}
                                maxWeightLabel={t("progress.chartMaxWeight", {
                                  unit: unitLabel,
                                })}
                              />

                              {/* Chronological Session Table */}
                              <div className="overflow-hidden rounded-xl border border-hairline bg-surface">
                                <div className="flex items-center justify-between border-b border-hairline px-3 py-2">
                                  <span className="lab-eyebrow">
                                    {t("progress.historyTableTitle")}
                                  </span>
                                  <span className="font-mono text-[10px] text-ink-muted">
                                    {t("progress.sessionsSets", {
                                      sessions: exerciseDetail.sessionsCount,
                                      sets: exerciseDetail.totalSets,
                                    })}
                                  </span>
                                </div>
                                <div className="overflow-x-auto">
                                  <table className="w-full text-left text-[11px]">
                                    <thead className="border-b border-hairline bg-canvas font-mono text-[9px] uppercase tracking-wider text-ink-muted">
                                      <tr>
                                        <th className="px-2.5 py-2">
                                          {t("progress.colDate")}
                                        </th>
                                        <th className="px-2 py-2">
                                          {t("progress.colWeight")}
                                        </th>
                                        <th className="px-2 py-2">
                                          {t("progress.colReps")}
                                        </th>
                                        <th className="px-2 py-2">
                                          {t("progress.colToEnd")}
                                        </th>
                                        <th className="px-2 py-2">
                                          {t("progress.colRpe")}
                                        </th>
                                        <th className="px-2 py-2">
                                          {t("progress.colTechnique")}
                                        </th>
                                        <th className="px-2.5 py-2 text-right">
                                          {t("progress.colE1rm")}
                                        </th>
                                      </tr>
                                    </thead>
                                    <tbody className="divide-y divide-hairline font-mono tabular-nums">
                                      {exerciseDetail.history.map((row) => (
                                        <tr
                                          key={row.setLogId}
                                          className="hover:bg-canvas/60"
                                        >
                                          <td className="whitespace-nowrap px-2.5 py-2 text-ink-secondary">
                                            {formatShortDate(row.date, language)}
                                          </td>
                                          <td className="whitespace-nowrap px-2 py-2 font-bold text-ink">
                                            {row.weightUsed != null
                                              ? `${row.weightUsed}${unitLabel}`
                                              : "—"}
                                          </td>
                                          <td className="px-2 py-2 text-ink">
                                            {row.repsCompleted ?? "—"}
                                          </td>
                                          <td className="px-2 py-2">
                                            {row.completedToEnd ? (
                                              <Check
                                                className="h-3.5 w-3.5 text-[#22C55E]"
                                                strokeWidth={2.5}
                                              />
                                            ) : (
                                              <X
                                                className="h-3.5 w-3.5 text-[#F87171]"
                                                strokeWidth={2.5}
                                              />
                                            )}
                                          </td>
                                          <td className="px-2 py-2 text-accent">
                                            {row.rpe ?? "—"}
                                          </td>
                                          <td className="px-2 py-2">
                                            <TechniqueBadge
                                              technique={row.trainingTechnique}
                                              fallbackMode={row.setMode}
                                            />
                                          </td>
                                          <td className="whitespace-nowrap px-2.5 py-2 text-right font-bold text-ink">
                                            {row.estimated1Rm != null
                                              ? `${row.estimated1Rm.toFixed(1)}`
                                              : "—"}
                                          </td>
                                        </tr>
                                      ))}
                                    </tbody>
                                  </table>
                                </div>
                              </div>
                            </>
                          ) : null}
                        </div>
                      )}
                    </li>
                  );
                })}
              </ul>
            </div>
          )}
        </>
      )}
    </section>
  );
}
