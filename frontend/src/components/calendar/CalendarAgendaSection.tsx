"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import Link from "next/link";
import {
  CalendarDays,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  ExternalLink,
  Layers,
  RefreshCw,
  SkipForward,
  SlidersHorizontal,
  X,
} from "lucide-react";
import { AppSelect } from "@/components/AppSelect";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ModalPortal } from "@/components/ModalPortal";
import { StatusBadge, TechniqueBadge } from "@/components/StatusBadge";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { calendarApi, splitsApi, workoutsApi } from "@/lib/api/endpoints";
import { getCached, setCached } from "@/lib/api/swrCache";
import type {
  AnnualCalendarView,
  CalendarDayView,
  DailyWorkoutView,
  TrainingLogStatus,
  WorkoutSplitSummaryView,
} from "@/lib/api/types";
import {
  formatDateLong,
  formatMonthName,
  formatSeconds,
  formatStatus,
  formatWeekdayLong,
  formatWeekdayShort,
  getTodayIsoDate,
  pickExerciseName,
} from "@/lib/format";

const WEEKDAY_COLUMNS = [1, 2, 3, 4, 5, 6, 7];

function cellStyleForStatus(status: TrainingLogStatus | null): string {
  switch (status) {
    case "COMPLETED":
      return "bg-[#ECFDF3] text-[#15803D] border-[#86EFAC] hover:border-[#15803D] dark:bg-[#0E2417] dark:text-[#22C55E] dark:border-[#1B432C] dark:hover:border-[#22C55E]";
    case "PLANNED":
      return "bg-[#E4E4E7] text-[#09090B] border-[#D4D4D8] hover:border-[#71717A] dark:bg-[#1C1C22] dark:text-[#F5F5F7] dark:border-[#32323D] dark:hover:border-[#71717A]";
    case "SKIPPED":
      return "bg-[#FEF2F2] text-[#B91C1C] border-[#FCA5A5] hover:border-[#B91C1C] dark:bg-[#2A1215] dark:text-[#F87171] dark:border-[#591D23] dark:hover:border-[#F87171]";
    case "REST":
      return "bg-transparent text-[#71717A] border-[#D4D4D8] hover:border-[#71717A] dark:bg-transparent dark:text-[#71717A] dark:border-[#232329] dark:hover:border-[#52525B]";
    case null:
      return "bg-canvas/40 text-ink-muted border-dashed border-hairline hover:border-ink-muted";
  }
}

interface CalendarAgendaSectionProps {
  onSwitchTab: (tab: "agenda" | "routines" | "ai") => void;
}

export function CalendarAgendaSection({
  onSwitchTab,
}: CalendarAgendaSectionProps) {
  const { language, t } = useLanguage();
  const todayIso = getTodayIsoDate();

  const [year, setYear] = useState<number>(new Date().getFullYear());
  const [calendar, setCalendar] = useState<AnnualCalendarView | null>(() =>
    getCached<AnnualCalendarView>(`calendar:${new Date().getFullYear()}`)
  );
  const [splits, setSplits] = useState<WorkoutSplitSummaryView[]>(() =>
    getCached<WorkoutSplitSummaryView[]>("splits:list") ?? []
  );
  const [splitsLoaded, setSplitsLoaded] = useState(
    () => Boolean(getCached<WorkoutSplitSummaryView[]>("splits:list"))
  );
  const [selectedSplitId, setSelectedSplitId] = useState<string>("");

  const [loading, setLoading] = useState(
    () => !getCached<AnnualCalendarView>(`calendar:${new Date().getFullYear()}`)
  );
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState<unknown>(null);

  // Mobile Bottom-Sheet Day Drawer
  const [selectedDate, setSelectedDate] = useState<string | null>(null);
  const [drawerWorkout, setDrawerWorkout] = useState<DailyWorkoutView | null>(
    null
  );
  const [drawerLoading, setDrawerLoading] = useState(false);
  const [drawerActionLoading, setDrawerActionLoading] = useState<
    "complete" | "skip" | null
  >(null);
  const [drawerError, setDrawerError] = useState<unknown>(null);

  const calendarSeqRef = useRef(0);
  const drawerSeqRef = useRef(0);

  useBodyScrollLock(Boolean(selectedDate));

  useEffect(() => {
    if (!selectedDate) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") setSelectedDate(null);
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [selectedDate]);

  const loadCalendar = useCallback(
    async (targetYear: number, options?: { silent?: boolean }) => {
      const seq = ++calendarSeqRef.current;
      const cacheKey = `calendar:${targetYear}`;
      const cached = getCached<AnnualCalendarView>(cacheKey);
      const silent = options?.silent ?? Boolean(cached);
      if (cached) {
        setCalendar(cached);
        setLoading(false);
      } else if (!silent) {
        setLoading(true);
        setError(null);
      }
      try {
        const data = await calendarApi.getYear(targetYear);
        if (seq !== calendarSeqRef.current) return;
        setCached(cacheKey, data);
        setCalendar(data);
      } catch (err) {
        if (seq !== calendarSeqRef.current) return;
        if (!silent) {
          setError(err);
        }
      } finally {
        if (seq === calendarSeqRef.current) {
          setLoading(false);
        }
      }
    },
    []
  );

  useEffect(() => {
    void loadCalendar(year);
  }, [year, loadCalendar]);

  useEffect(() => {
    let active = true;
    const loadSplits = async () => {
      try {
        const list = await splitsApi.list();
        if (!active) return;
        setCached("splits:list", list);
        setSplits(list);
        const activeSplit = list.find((s) => s.active);
        if (activeSplit) {
          setSelectedSplitId(activeSplit.id);
        } else if (list[0]) {
          setSelectedSplitId(list[0].id);
        }
      } catch {
        // Non-blocking
      } finally {
        if (active) setSplitsLoaded(true);
      }
    };
    void loadSplits();
    return () => {
      active = false;
    };
  }, []);

  const handleGenerateCalendar = async () => {
    setGenerating(true);
    setError(null);
    const seq = ++calendarSeqRef.current;
    try {
      const data = await calendarApi.generate(
        year,
        selectedSplitId || undefined
      );
      if (seq !== calendarSeqRef.current) return;
      setCalendar(data);
    } catch (err) {
      if (seq !== calendarSeqRef.current) return;
      setError(err);
    } finally {
      setGenerating(false);
    }
  };

  const openDayDrawer = async (day: CalendarDayView) => {
    const seq = ++drawerSeqRef.current;
    setSelectedDate(day.date);
    setDrawerWorkout(null);
    setDrawerError(null);
    setDrawerLoading(true);
    try {
      const detail = await workoutsApi.getByDate(day.date);
      if (seq !== drawerSeqRef.current) return;
      setDrawerWorkout(detail);
      if (day.logId === null && detail.logId !== null) {
        void loadCalendar(year, { silent: true });
      }
    } catch (err) {
      if (seq !== drawerSeqRef.current) return;
      setDrawerError(err);
    } finally {
      if (seq === drawerSeqRef.current) {
        setDrawerLoading(false);
      }
    }
  };

  const handleDrawerAction = async (action: "complete" | "skip") => {
    if (!drawerWorkout?.logId) return;
    setDrawerActionLoading(action);
    setDrawerError(null);
    try {
      const updated =
        action === "complete"
          ? await workoutsApi.complete(drawerWorkout.logId)
          : await workoutsApi.skip(drawerWorkout.logId);
      setDrawerWorkout(updated);
      await loadCalendar(year, { silent: true });
    } catch (err) {
      setDrawerError(err);
    } finally {
      setDrawerActionLoading(null);
    }
  };

  const totalCompleted = calendar?.totalCompleted ?? 0;
  const totalSkipped = calendar?.totalSkipped ?? 0;
  const totalPlanned = calendar?.totalPlanned ?? 0;
  const totalRest = calendar?.totalRest ?? 0;
  const totalProjected =
    totalPlanned + totalCompleted + totalSkipped + totalRest;
  const totalActionable = totalPlanned + totalCompleted + totalSkipped;
  const decidedSessions = totalCompleted + totalSkipped;
  const adherencePct =
    decidedSessions > 0
      ? Math.round((totalCompleted / decidedSessions) * 100)
      : null;
  const annualProgressPct =
    totalActionable > 0
      ? Math.round((totalCompleted / totalActionable) * 100)
      : 0;

  return (
    <div className="space-y-4">
      {/* Year & Split Projection Controls */}
      <section className="editorial-card p-3.5 space-y-3">
        <p className="text-xs text-ink-secondary">
          {calendar?.activeSplitName
            ? t("agenda.activeSplit", { name: calendar.activeSplitName })
            : t("agenda.noActiveSubtitle")}
        </p>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex items-center rounded-xl border border-hairline-strong bg-elevated">
            <button
              type="button"
              onClick={() => setYear((y) => Math.max(2020, y - 1))}
              aria-label={t("agenda.prevYear")}
              className="flex h-10 w-9 items-center justify-center text-ink-secondary hover:bg-surface hover:text-ink"
            >
              <ChevronLeft className="h-4 w-4" strokeWidth={2} />
            </button>
            <span className="px-3 font-mono text-sm font-bold text-ink tabular-nums">
              {year}
            </span>
            <button
              type="button"
              onClick={() => setYear((y) => Math.min(2100, y + 1))}
              aria-label={t("agenda.nextYear")}
              className="flex h-10 w-9 items-center justify-center text-ink-secondary hover:bg-surface hover:text-ink"
            >
              <ChevronRight className="h-4 w-4" strokeWidth={2} />
            </button>
          </div>

          <div className="min-w-[160px] flex-1">
            <AppSelect
              title="Selecionar rotina"
              ariaLabel={t("agenda.useActiveSplit")}
              value={selectedSplitId}
              onChange={setSelectedSplitId}
              disabled={splits.length === 0}
              triggerSize="sm"
              className="h-10"
              options={[
                { value: "", label: t("agenda.useActiveSplit") },
                ...splits.map((s) => ({
                  value: s.id,
                  label: s.name,
                  badge: s.active ? t("common.active") : undefined,
                })),
              ]}
            />
          </div>

          <button
            type="button"
            onClick={handleGenerateCalendar}
            disabled={generating || (splitsLoaded && splits.length === 0)}
            className="btn-primary h-10 w-full text-xs sm:w-auto"
          >
            <RefreshCw
              className={`h-3.5 w-3.5 ${generating ? "animate-spin" : ""}`}
              strokeWidth={2}
            />
            <span>
              {generating
                ? t("agenda.projectingBtn")
                : t("agenda.projectBtn", { year })}
            </span>
          </button>
        </div>
      </section>

      <ErrorBanner error={error} />

      {/* Empty State: No Splits Created */}
      {splitsLoaded && splits.length === 0 && (
        <section className="lab-card-accent p-5 space-y-3">
          <h2 className="lab-heading text-xl">
            {t("agenda.emptySplitTitle", { year })}
          </h2>
          <p className="text-xs text-ink-secondary">
            {t("agenda.emptySplitBody")}
          </p>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => onSwitchTab("ai")}
              className="btn-primary text-xs"
            >
              <SlidersHorizontal className="h-3.5 w-3.5" strokeWidth={2} />
              <span>{t("today.ctaAi")}</span>
            </button>
            <button
              type="button"
              onClick={() => onSwitchTab("routines")}
              className="btn-secondary text-xs"
            >
              <Layers className="h-3.5 w-3.5" strokeWidth={1.75} />
              <span>{t("today.ctaManual")}</span>
            </button>
          </div>
        </section>
      )}

      {/* Unprojected Year Callout */}
      {!loading && calendar && totalProjected === 0 && splits.length > 0 && (
        <section className="editorial-card flex flex-col gap-3 border-dashed p-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-start gap-2.5">
            <CalendarDays
              className="mt-0.5 h-5 w-5 shrink-0 text-accent"
              strokeWidth={2}
            />
            <div className="space-y-0.5">
              <h2 className="text-sm font-bold text-ink">
                {t("agenda.unprojectedTitle", { year })}
              </h2>
              <p className="text-xs text-ink-secondary">
                {t("agenda.unprojectedBody", { year })}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={handleGenerateCalendar}
            disabled={generating}
            className="btn-primary shrink-0 text-xs"
          >
            <RefreshCw
              className={`h-3.5 w-3.5 ${generating ? "animate-spin" : ""}`}
              strokeWidth={2}
            />
            <span>
              {generating
                ? t("agenda.projectingBtn")
                : t("agenda.projectBtn", { year })}
            </span>
          </button>
        </section>
      )}

      {/* Compact Adherence Strip */}
      <section className="grid grid-cols-2 gap-2 sm:grid-cols-5">
        <div className="editorial-card p-3">
          <p className="lab-eyebrow">{t("agenda.kpiPlanned")}</p>
          <p className="mt-1 font-mono text-xl font-bold text-ink tabular-nums">
            {totalPlanned}
          </p>
        </div>
        <div className="editorial-card border-t-2 border-t-[#22C55E] p-3">
          <p className="lab-eyebrow text-[#22C55E]">
            {t("agenda.kpiCompleted")}
          </p>
          <p className="mt-1 font-mono text-xl font-bold text-[#22C55E] tabular-nums">
            {totalCompleted}
          </p>
        </div>
        <div className="editorial-card p-3">
          <p className="lab-eyebrow text-[#F87171]">{t("agenda.kpiSkipped")}</p>
          <p className="mt-1 font-mono text-xl font-bold text-[#F87171] tabular-nums">
            {totalSkipped}
          </p>
        </div>
        <div className="editorial-card p-3">
          <p className="lab-eyebrow">{t("agenda.kpiRest")}</p>
          <p className="mt-1 font-mono text-xl font-bold text-ink-secondary tabular-nums">
            {totalRest}
          </p>
        </div>
        <div className="lab-card-accent col-span-2 p-3 sm:col-span-1">
          <p className="lab-eyebrow text-accent">{t("agenda.kpiAdherence")}</p>
          <p className="mt-1 font-mono text-xl font-bold text-ink tabular-nums">
            {adherencePct != null ? `${adherencePct}%` : "—"}
          </p>
          <p className="font-mono text-[10px] text-ink-muted tabular-nums">
            {t("agenda.yearPct", { pct: annualProgressPct })}
          </p>
        </div>
      </section>

      {/* Compact Legend */}
      <div className="flex flex-wrap items-center gap-3 text-[11px] text-ink-secondary">
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xl border border-[#1B432C] bg-[#0E2417]" />
          {formatStatus("COMPLETED", language)}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xl border border-[#32323D] bg-[#1C1C22]" />
          {formatStatus("PLANNED", language)}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xl border border-[#591D23] bg-[#2A1215]" />
          {formatStatus("SKIPPED", language)}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xl border border-[#232329] bg-transparent" />
          {formatStatus("REST", language)}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xl border border-dashed border-hairline bg-canvas/40" />
          {t("agenda.notProjected")}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-full bg-[#F59E0B]" />
          {language === "en" ? "Holiday" : "Feriado"}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-full bg-accent" />
          {language === "en" ? "Adapted" : "Remanejado"}
        </span>
      </div>

      {/* 12-Month Grid */}
      {loading ? (
        <div className="grid gap-3 sm:grid-cols-2">
          {Array.from({ length: 4 }).map((_, idx) => (
            <div
              key={idx}
              className="h-56 animate-pulse rounded-xl border border-hairline bg-surface"
            />
          ))}
        </div>
      ) : !calendar ? (
        <div className="editorial-card p-6 text-center text-sm text-ink-muted">
          {t("agenda.loadError", { year })}
        </div>
      ) : (
        <div className="grid gap-3 sm:grid-cols-2">
          {calendar.months.map((monthView) => {
            const firstDay = monthView.days[0];
            const leadingBlanks = firstDay ? firstDay.dayOfWeek - 1 : 0;

            return (
              <article key={monthView.month} className="editorial-card p-3.5">
                <div className="mb-2.5 flex items-baseline justify-between gap-2 border-b border-hairline pb-2">
                  <h2 className="font-display text-base font-extrabold uppercase tracking-wider text-ink">
                    {formatMonthName(monthView.month, language)}
                  </h2>
                  <span className="font-mono text-[10px] text-ink-muted tabular-nums">
                    {t("agenda.monthSummary", {
                      done: monthView.completedCount,
                      planned: monthView.plannedCount,
                    })}
                  </span>
                </div>

                <div className="mb-1 grid grid-cols-7 gap-1 text-center font-mono text-[10px] font-bold uppercase text-ink-muted">
                  {WEEKDAY_COLUMNS.map((dow) => (
                    <abbr
                      key={dow}
                      title={formatWeekdayLong(dow, language)}
                      aria-label={formatWeekdayLong(dow, language)}
                      className="no-underline"
                    >
                      {formatWeekdayShort(dow, language).slice(0, 1)}
                    </abbr>
                  ))}
                </div>

                <div className="grid grid-cols-7 gap-1">
                  {Array.from({ length: leadingBlanks }).map((_, idx) => (
                    <div key={`blank-${idx}`} className="min-h-[34px]" />
                  ))}
                  {monthView.days.map((day) => {
                    const dayNum = Number.parseInt(day.date.slice(8, 10), 10);
                    const isToday = day.date === todayIso;
                    const tooltipStatus = [
                      day.holidayName ? `Feriado - ${day.holidayName}` : null,
                      day.splitDayName ??
                        (day.status
                          ? formatStatus(day.status, language)
                          : t("agenda.noRecord")),
                      day.rescheduledNote ? day.rescheduledNote : null,
                    ]
                      .filter(Boolean)
                      .join(" · ");
                    return (
                      <button
                        key={day.date}
                        type="button"
                        onClick={() => openDayDrawer(day)}
                        title={`${day.date} — ${tooltipStatus}`}
                        aria-label={`${day.date} — ${tooltipStatus}`}
                        className={`relative flex min-h-[34px] items-center justify-center rounded-xl border font-mono text-xs font-semibold tabular-nums transition-colors ${cellStyleForStatus(
                          day.status
                        )} ${isToday ? "ring-2 ring-accent ring-offset-1 ring-offset-surface" : ""} ${
                          day.holiday ? "border-[#F59E0B]/70" : ""
                        }`}
                      >
                        {dayNum}
                        {day.holiday && (
                          <span
                            className="absolute right-0.5 top-0.5 h-1.5 w-1.5 rounded-full bg-[#F59E0B]"
                            aria-hidden="true"
                          />
                        )}
                        {!day.holiday && (day.rescheduled || day.sessionMode === "CUSTOM_AI_DAY" || day.sessionMode === "HOME_CALISTHENICS") && (
                          <span
                            className="absolute right-0.5 top-0.5 h-1.5 w-1.5 rounded-full bg-accent"
                            aria-hidden="true"
                          />
                        )}
                      </button>
                    );
                  })}
                </div>
              </article>
            );
          })}
        </div>
      )}

      {/* Centered Day Drawer Modal via Portal */}
      {selectedDate && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
            role="dialog"
            aria-modal="true"
            aria-label={selectedDate}
            onClick={() => setSelectedDate(null)}
          >
            <div
              className="animate-sheet-up sm:animate-modal-in flex max-h-[88dvh] w-full max-w-md flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
              onClick={(e) => e.stopPropagation()}
            >
              <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
                <div className="h-1 w-10 rounded-full bg-hairline-strong" />
              </div>

            <div className="flex items-start justify-between gap-3 border-b border-hairline px-5 py-3.5">
              <div className="min-w-0">
                <p className="font-mono text-xs font-bold text-accent tabular-nums">
                  {selectedDate}
                </p>
                <h2 className="lab-heading mt-0.5 truncate text-lg capitalize">
                  {formatDateLong(selectedDate, language)}
                </h2>
              </div>
              <button
                type="button"
                onClick={() => setSelectedDate(null)}
                aria-label={t("agenda.drawerClose")}
                className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink"
              >
                <X className="h-5 w-5" strokeWidth={1.75} />
              </button>
            </div>

            <div className="flex-1 space-y-4 overflow-y-auto px-5 py-4">
              <ErrorBanner error={drawerError} />

              {drawerLoading ? (
                <div className="space-y-3">
                  <div className="h-16 animate-pulse rounded-xl bg-elevated" />
                  <div className="h-24 animate-pulse rounded-xl bg-elevated" />
                </div>
              ) : !drawerWorkout ? (
                <p className="text-sm text-ink-muted">
                  {t("agenda.drawerNoData")}
                </p>
              ) : (
                <>
                  <div className="space-y-1.5 rounded-xl border border-hairline border-l-[3px] border-l-accent bg-canvas p-3.5">
                    {drawerWorkout.holiday && drawerWorkout.holidayName && (
                      <p className="inline-flex items-center gap-1 rounded-full border border-[#F59E0B]/50 bg-[#F59E0B]/15 px-2 py-0.5 font-mono text-[10px] font-bold text-[#B45309] dark:text-[#FBBF24]">
                        Feriado - {drawerWorkout.holidayName}
                      </p>
                    )}
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-1.5">
                        <StatusBadge status={drawerWorkout.status} />
                        {drawerWorkout.sessionMode === "CUSTOM_AI_DAY" && (
                          <span className="rounded-full border border-accent-border bg-accent-soft px-2 py-0.5 text-[10px] font-semibold text-accent">
                            Treino do dia
                          </span>
                        )}
                        {drawerWorkout.sessionMode === "HOME_CALISTHENICS" && (
                          <span className="rounded-full border border-accent-border bg-accent-soft px-2 py-0.5 text-[10px] font-semibold text-accent">
                            Modo Casa
                          </span>
                        )}
                      </div>
                      {drawerWorkout.splitName && (
                        <span className="truncate font-mono text-[11px] text-ink-muted">
                          {drawerWorkout.splitName}
                        </span>
                      )}
                    </div>
                    <h3 className="lab-heading text-xl">
                      {drawerWorkout.splitDayName ||
                        (drawerWorkout.restDay
                          ? t("today.restDayTitle")
                          : t("today.sessionDefault"))}
                    </h3>
                    {drawerWorkout.rescheduledNote && (
                      <p className="text-[11px] text-accent">
                        {drawerWorkout.rescheduledNote}
                      </p>
                    )}
                    {!drawerWorkout.restDay && (
                      <p className="font-mono text-xs text-ink-secondary tabular-nums">
                        {t("agenda.drawerSummary", {
                          exercises: drawerWorkout.items.length,
                          sets: drawerWorkout.completedSets.length,
                        })}
                      </p>
                    )}
                  </div>

                  {selectedDate === todayIso && drawerWorkout.logId && !drawerWorkout.restDay && (
                    <div className="grid grid-cols-2 gap-2">
                      <button
                        type="button"
                        onClick={() => handleDrawerAction("complete")}
                        disabled={
                          drawerActionLoading !== null ||
                          drawerWorkout.status === "COMPLETED" ||
                          drawerWorkout.canCompleteWorkout === false
                        }
                        title={
                          drawerWorkout.canCompleteWorkout === false
                            ? "Conclua pelo menos 20% dos exercícios na tela de treino antes de finalizar"
                            : undefined
                        }
                        className="btn-primary min-h-[42px] text-xs disabled:opacity-50"
                      >
                        <CheckCircle2 className="h-4 w-4" strokeWidth={2} />
                        <span>
                          {drawerActionLoading === "complete"
                            ? t("common.saving")
                            : t("agenda.drawerComplete")}
                        </span>
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDrawerAction("skip")}
                        disabled={
                          drawerActionLoading !== null ||
                          drawerWorkout.status === "SKIPPED"
                        }
                        className="btn-secondary min-h-[42px] text-xs"
                      >
                        <SkipForward className="h-4 w-4" strokeWidth={2} />
                        <span>
                          {drawerActionLoading === "skip"
                            ? t("common.saving")
                            : t("agenda.drawerSkip")}
                        </span>
                      </button>
                    </div>
                  )}

                  {drawerWorkout.restDay ? (
                    <p className="rounded-xl border border-dashed border-hairline p-5 text-center text-xs text-ink-muted">
                      {t("agenda.drawerRestScheduled")}
                    </p>
                  ) : (
                    <div className="space-y-2">
                      <h4 className="lab-eyebrow">
                        {t("agenda.drawerPlannedExercises")}
                      </h4>
                      {drawerWorkout.items.length === 0 ? (
                        <p className="text-xs text-ink-muted">
                          {t("agenda.drawerNoExercises")}
                        </p>
                      ) : (
                        <ul className="divide-y divide-hairline rounded-xl border border-hairline bg-canvas">
                          {drawerWorkout.items
                            .slice()
                            .sort((a, b) => a.orderIndex - b.orderIndex)
                            .map((item) => {
                              const loggedCount =
                                drawerWorkout.completedSets.filter(
                                  (s) =>
                                    s.workoutItemId === item.id ||
                                    (!s.workoutItemId &&
                                      s.exerciseId === item.exerciseId)
                                ).length;
                              return (
                                <li
                                  key={item.id}
                                  className="flex items-center justify-between gap-2 px-3 py-2 text-sm"
                                >
                                  <div className="min-w-0">
                                    <p className="truncate text-xs font-bold text-ink">
                                      {pickExerciseName(
                                        item.exercise,
                                        language
                                      )}
                                    </p>
                                    <div className="mt-0.5 flex flex-wrap items-center gap-1.5 font-mono text-[10px] text-ink-muted tabular-nums">
                                      <span>
                                        {item.setsCount} × {item.repsTarget}
                                      </span>
                                      <span>
                                        {formatSeconds(item.restSeconds)}
                                      </span>
                                      <TechniqueBadge
                                        technique={item.trainingTechnique}
                                        fallbackMode={item.setMode}
                                      />
                                    </div>
                                  </div>
                                  <span className="shrink-0 font-mono text-xs font-bold text-ink-secondary tabular-nums">
                                    {loggedCount}/{item.setsCount}
                                  </span>
                                </li>
                              );
                            })}
                        </ul>
                      )}
                    </div>
                  )}
                </>
              )}
            </div>

            <div className="border-t border-hairline bg-canvas px-5 py-3 pb-[calc(0.75rem+env(safe-area-inset-bottom))] sm:pb-3">
              <Link
                href={`/today?date=${selectedDate}`}
                className="btn-primary min-h-[44px] w-full"
              >
                <span>{t("agenda.drawerOpenFull")}</span>
                <ExternalLink className="h-4 w-4" strokeWidth={2} />
              </Link>
            </div>
          </div>
          </div>
        </ModalPortal>
      )}
    </div>
  );
}
