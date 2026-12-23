"use client";

import React, { useMemo, useState } from "react";
import { ArrowLeft, Check, Plus, Trash2 } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { workoutsApi } from "@/lib/api/endpoints";
import type {
  ExerciseCoachRecommendation,
  InstantSetFeedback,
  LoadSafetyProfile,
  WeightUnit,
  WorkoutItemView,
  WorkoutSetLogView,
} from "@/lib/api/types";
import {
  formatSeconds,
  formatTechnique,
  pickExerciseName,
  WEIGHT_UNIT_LABELS,
} from "@/lib/format";
import { ErrorBanner } from "./ErrorBanner";
import { LoadSafetyWarning } from "./LoadSafetyWarning";
import {
  ExerciseCoachCard,
  InstantFeedbackBanner,
} from "./ProgressionCoachBanner";
import { TechniqueBadge } from "./StatusBadge";

interface QuickSetLoggerPanelProps {
  logId: string;
  item: WorkoutItemView;
  loggedSets: WorkoutSetLogView[];
  weightUnit: WeightUnit;
  lastHistoryWeight?: number | null;
  bestHistoryWeight?: number | null;
  lastHistoryReps?: number | null;
  loadSafety?: LoadSafetyProfile | null;
  coachRecommendation?: ExerciseCoachRecommendation | null;
  onSetRecorded: (setLog: WorkoutSetLogView) => void;
  onSetDeleted: (setLogId: string) => void;
  onBack: () => void;
}

const EFFORT_PILLS = [6, 7, 8, 9, 10];

function parseDefaultReps(repsTarget: string): string {
  const match = repsTarget.match(/\d+/);
  return match ? match[0] : "";
}

export function QuickSetLoggerPanel({
  logId,
  item,
  loggedSets,
  weightUnit,
  lastHistoryWeight,
  bestHistoryWeight,
  lastHistoryReps,
  loadSafety,
  coachRecommendation,
  onSetRecorded,
  onSetDeleted,
  onBack,
}: QuickSetLoggerPanelProps) {
  const { language, t } = useLanguage();

  const sortedLogs = useMemo(
    () => [...loggedSets].sort((a, b) => a.setNumber - b.setNumber),
    [loggedSets]
  );

  const nextSetNumber = useMemo(() => {
    if (sortedLogs.length === 0) return 1;
    const maxSet = Math.max(...sortedLogs.map((s) => s.setNumber));
    return Math.min(50, maxSet + 1);
  }, [sortedLogs]);

  const lastLog = sortedLogs[sortedLogs.length - 1];

  const [reps, setReps] = useState<string>(
    lastLog?.repsCompleted != null
      ? String(lastLog.repsCompleted)
      : lastHistoryReps != null
        ? String(lastHistoryReps)
        : parseDefaultReps(item.repsTarget)
  );
  const [weight, setWeight] = useState<string>(
    lastLog?.weightUsed != null
      ? String(lastLog.weightUsed)
      : lastHistoryWeight != null
        ? String(lastHistoryWeight)
        : item.targetWeight != null
          ? String(item.targetWeight)
          : ""
  );
  const [completedToEnd, setCompletedToEnd] = useState<boolean>(true);
  const [rpe, setRpe] = useState<number | null>(null);
  const [restSecondsActual, setRestSecondsActual] = useState<string>(
    String(item.restSeconds)
  );
  const [notes, setNotes] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [instantFeedback, setInstantFeedback] =
    useState<InstantSetFeedback | null>(null);

  const stepWeight = (delta: number) => {
    const cur = Number.parseFloat(weight.replace(",", ".")) || 0;
    const next = Math.max(0, Math.round((cur + delta) * 100) / 100);
    setWeight(String(next));
  };

  const parsedWeightPreview = useMemo(() => {
    if (!weight.trim()) return null;
    const n = Number.parseFloat(weight.replace(",", "."));
    return Number.isFinite(n) ? n : null;
  }, [weight]);

  const handleRecordSet = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);

    try {
      const parsedReps = reps.trim() !== "" ? Number.parseInt(reps, 10) : null;
      const parsedWeight =
        weight.trim() !== ""
          ? Number.parseFloat(weight.replace(",", "."))
          : null;
      const parsedRest =
        restSecondsActual.trim() !== ""
          ? Number.parseInt(restSecondsActual, 10)
          : null;

      const recorded = await workoutsApi.recordSetLog(logId, {
        workoutItemId: item.id,
        exerciseId: item.exerciseId,
        setNumber: nextSetNumber,
        setMode: item.setMode,
        trainingTechnique: item.trainingTechnique ?? "STRAIGHT_SETS",
        repsCompleted: Number.isFinite(parsedReps) ? parsedReps : null,
        weightUsed: Number.isFinite(parsedWeight) ? parsedWeight : null,
        workSecondsActual: null,
        restSecondsActual: Number.isFinite(parsedRest) ? parsedRest : null,
        intraRestSecondsActual: null,
        clustersCompleted: null,
        completedToEnd,
        rpe,
        notes: notes.trim() || null,
      });

      onSetRecorded(recorded);
      if (recorded.instantFeedback) {
        setInstantFeedback(recorded.instantFeedback);
      }
      setNotes("");
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  };

  const handleUndoSet = async (setLogId: string) => {
    setError(null);
    setDeletingId(setLogId);
    try {
      await workoutsApi.deleteSetLog(logId, setLogId);
      onSetDeleted(setLogId);
    } catch (err) {
      setError(err);
    } finally {
      setDeletingId(null);
    }
  };

  const progressRatio = Math.min(
    100,
    Math.round((sortedLogs.length / Math.max(1, item.setsCount)) * 100)
  );
  const unitLabel = WEIGHT_UNIT_LABELS[weightUnit];
  const exerciseName = pickExerciseName(item.exercise, language);

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between gap-3 border-b border-hairline pb-3">
        <button type="button" onClick={onBack} className="btn-ghost -ml-2">
          <ArrowLeft className="h-4 w-4" strokeWidth={2} />
          <span>{t("quickLog.back")}</span>
        </button>
        <TechniqueBadge
          technique={item.trainingTechnique}
          fallbackMode={item.setMode}
        />
      </div>

      {/* Execution Summary Bar */}
      <div className="rounded-xl border border-hairline bg-canvas p-3.5">
        <div className="flex items-baseline justify-between gap-2">
          <div className="min-w-0">
            <p className="lab-eyebrow text-accent">{t("quickLog.eyebrow")}</p>
            <h3 className="mt-0.5 truncate text-base font-bold text-ink">
              {exerciseName}
            </h3>
          </div>
          <div className="shrink-0 text-right font-mono tabular-nums">
            <span className="text-lg font-bold text-ink">
              {sortedLogs.length}/{item.setsCount}
            </span>
            <span className="ml-1 text-xs text-ink-muted">
              {t("quickLog.seriesLower")}
            </span>
          </div>
        </div>

        <div className="mt-2.5 h-1.5 w-full bg-hairline">
          <div
            className="h-full bg-accent transition-all duration-200"
            style={{ width: `${progressRatio}%` }}
          />
        </div>

        <div className="mt-2.5 flex flex-wrap gap-x-4 gap-y-1 font-mono text-xs text-ink-secondary tabular-nums">
          <span>
            {t("quickLog.target", {
              sets: item.setsCount,
              reps: item.repsTarget,
            })}
          </span>
          <span>
            {t("common.rest")}: {formatSeconds(item.restSeconds)}
          </span>
        </div>
      </div>

      <ErrorBanner error={error} />

      <InstantFeedbackBanner
        feedback={instantFeedback}
        onApplyWeight={(w) => {
          setWeight(String(w));
          setInstantFeedback(null);
        }}
        onDismiss={() => setInstantFeedback(null)}
      />

      {!instantFeedback && coachRecommendation && (
        <ExerciseCoachCard
          recommendation={coachRecommendation}
          onApplyWeight={(w) => setWeight(String(w))}
        />
      )}

      {/* Record Next Set Form */}
      <form
        onSubmit={handleRecordSet}
        className="space-y-4 rounded-xl border border-hairline bg-surface p-4"
      >
        <div className="flex items-center justify-between gap-2">
          <h4 className="font-mono text-sm font-bold text-ink tabular-nums">
            {t("quickLog.recordSetTitle", { n: nextSetNumber })}
          </h4>
          <span className="truncate text-xs text-ink-muted">
            {formatTechnique(
              item.trainingTechnique ?? "STRAIGHT_SETS",
              language
            )}
          </span>
        </div>

        {/* Weight Control (-2.5, -1, [input], +1, +2.5) + Load Safety Alert */}
        <div>
          <div className="mb-1 flex items-center justify-between">
            <label
              htmlFor="quick-set-weight"
              className="lab-eyebrow text-ink-secondary"
            >
              {t("quickLog.weightLabel", { unit: unitLabel })}
            </label>
            {lastHistoryWeight != null && (
              <span className="font-mono text-[10px] text-ink-muted">
                {t("quickLog.prevGhost", {
                  value: `${lastHistoryWeight} ${unitLabel}`,
                })}
              </span>
            )}
          </div>
          <div className="flex items-center gap-1">
            <button
              type="button"
              onClick={() => stepWeight(-2.5)}
              className="btn-secondary min-h-[42px] shrink-0 px-2 font-mono text-xs"
            >
              -2.5
            </button>
            <button
              type="button"
              onClick={() => stepWeight(-1)}
              className="btn-secondary min-h-[42px] shrink-0 px-2.5 font-mono text-xs"
            >
              -1
            </button>
            <input
              id="quick-set-weight"
              type="number"
              inputMode="decimal"
              min={0}
              max={9999.99}
              step="any"
              value={weight}
              onChange={(e) => setWeight(e.target.value)}
              placeholder={
                lastHistoryWeight != null ? String(lastHistoryWeight) : "0"
              }
              className="editorial-input min-h-[42px] min-w-0 flex-1 px-2 text-center font-mono text-base font-bold tabular-nums"
            />
            <button
              type="button"
              onClick={() => stepWeight(1)}
              className="btn-secondary min-h-[42px] shrink-0 px-2.5 font-mono text-xs"
            >
              +1
            </button>
            <button
              type="button"
              onClick={() => stepWeight(2.5)}
              className="btn-secondary min-h-[42px] shrink-0 px-2 font-mono text-xs"
            >
              +2.5
            </button>
          </div>
          <LoadSafetyWarning
            weight={parsedWeightPreview}
            loadSafety={loadSafety}
            lastWeight={lastHistoryWeight}
            bestWeight={bestHistoryWeight}
            unitLabel={unitLabel}
          />
        </div>

        {/* Direct Free-Typed Repetitions + Rest */}
        <div className="grid grid-cols-2 gap-2.5">
          <div>
            <div className="mb-1 flex items-center justify-between">
              <label
                htmlFor="quick-set-reps"
                className="lab-eyebrow text-ink-secondary"
              >
                {t("quickLog.repsLabel")}
              </label>
              {lastHistoryReps != null && (
                <span className="font-mono text-[10px] text-ink-muted">
                  {t("quickLog.prevGhost", { value: lastHistoryReps })}
                </span>
              )}
            </div>
            <input
              id="quick-set-reps"
              type="number"
              inputMode="numeric"
              min={0}
              max={1000}
              value={reps}
              onChange={(e) => setReps(e.target.value)}
              placeholder={
                lastHistoryReps != null
                  ? String(lastHistoryReps)
                  : parseDefaultReps(item.repsTarget) || "12"
              }
              className="editorial-input min-h-[42px] text-center font-mono text-base font-bold tabular-nums"
            />
          </div>

          <div>
            <label
              htmlFor="quick-set-rest"
              className="mb-1 block lab-eyebrow text-ink-secondary"
            >
              {t("quickLog.restLabel")}
            </label>
            <input
              id="quick-set-rest"
              type="number"
              inputMode="numeric"
              min={0}
              max={7200}
              value={restSecondsActual}
              onChange={(e) => setRestSecondsActual(e.target.value)}
              className="editorial-input min-h-[42px] text-center font-mono tabular-nums"
            />
          </div>
        </div>

        <div className="grid gap-3 sm:grid-cols-2">
          <div>
            <span className="mb-1 block lab-eyebrow text-ink-secondary">
              {t("quickLog.completedToEnd")}
            </span>
            <div className="grid grid-cols-2 gap-1.5">
              <button
                type="button"
                onClick={() => setCompletedToEnd(true)}
                className={`min-h-[40px] rounded-xl border py-2 text-xs font-bold uppercase tracking-wider ${
                  completedToEnd
                    ? "border-[#1B432C] bg-[#0E2417] text-[#22C55E]"
                    : "border-hairline-strong bg-elevated text-ink-muted"
                }`}
              >
                {t("common.yes")}
              </button>
              <button
                type="button"
                onClick={() => setCompletedToEnd(false)}
                className={`min-h-[40px] rounded-xl border py-2 text-xs font-bold uppercase tracking-wider ${
                  !completedToEnd
                    ? "border-[#591D23] bg-[#2A1215] text-[#F87171]"
                    : "border-hairline-strong bg-elevated text-ink-muted"
                }`}
              >
                {t("timer.postSetStoppedEarly")}
              </button>
            </div>
          </div>

          <div>
            <span className="mb-1 block lab-eyebrow text-ink-secondary">
              {t("quickLog.rpeLabel")}
            </span>
            <div className="grid grid-cols-5 gap-1">
              {EFFORT_PILLS.map((val) => {
                const active = rpe === val;
                return (
                  <button
                    key={val}
                    type="button"
                    onClick={() => setRpe(active ? null : val)}
                    className={`min-h-[40px] rounded-xl border py-2 font-mono text-xs font-bold ${
                      active
                        ? "border-accent bg-accent text-accent-fg"
                        : "border-hairline-strong bg-elevated text-ink-secondary"
                    }`}
                  >
                    {val}
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        <div>
          <label
            htmlFor="quick-set-notes"
            className="mb-1 block lab-eyebrow text-ink-secondary"
          >
            {t("quickLog.notesLabel")}
          </label>
          <input
            id="quick-set-notes"
            type="text"
            maxLength={1000}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder={t("quickLog.notesPlaceholder")}
            className="editorial-input"
          />
        </div>

        <button
          type="submit"
          disabled={submitting}
          className="btn-primary min-h-[46px] w-full"
        >
          <Plus className="h-4 w-4" strokeWidth={2.25} />
          <span className="tabular-nums">
            {submitting
              ? t("quickLog.savingSet")
              : t("quickLog.saveSet", { n: nextSetNumber })}
          </span>
        </button>
      </form>

      {/* Logged Sets History */}
      <div className="space-y-2">
        <div className="flex items-center justify-between">
          <h4 className="lab-eyebrow">{t("quickLog.sessionSets")}</h4>
          <span className="font-mono text-xs text-ink-muted tabular-nums">
            {t("common.records", { count: sortedLogs.length })}
          </span>
        </div>

        {sortedLogs.length === 0 ? (
          <p className="rounded-xl border border-dashed border-hairline px-4 py-5 text-center text-xs text-ink-muted">
            {t("quickLog.noSetsYet")}
          </p>
        ) : (
          <ul className="divide-y divide-hairline rounded-xl border border-hairline bg-canvas">
            {sortedLogs.map((setLog) => (
              <li
                key={setLog.id}
                className="flex items-center justify-between gap-3 px-3.5 py-2.5 text-sm"
              >
                <div className="flex min-w-0 items-center gap-3">
                  <span
                    className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-xl border ${
                      setLog.completedToEnd
                        ? "border-[#1B432C] bg-[#0E2417] text-[#22C55E]"
                        : "border-[#591D23] bg-[#2A1215] text-[#F87171]"
                    }`}
                  >
                    <Check className="h-3.5 w-3.5" strokeWidth={2.5} />
                  </span>
                  <div className="min-w-0 font-mono text-xs tabular-nums">
                    <p className="font-bold text-ink">
                      {t("common.set")} {setLog.setNumber}
                      {setLog.weightUsed != null &&
                        ` · ${setLog.weightUsed} ${unitLabel}`}
                      {setLog.repsCompleted != null &&
                        ` × ${setLog.repsCompleted} ${t("common.reps").toLowerCase()}`}
                      {setLog.rpe != null &&
                        ` · ${t("quickLog.effortShort")} ${setLog.rpe}`}
                    </p>
                    <p className="truncate text-[11px] text-ink-muted">
                      {setLog.completedToEnd
                        ? t("detail.toEnd")
                        : t("common.partial")}
                      {setLog.restSecondsActual != null &&
                        ` · ${t("common.rest")} ${formatSeconds(setLog.restSecondsActual)}`}
                      {setLog.notes ? ` · ${setLog.notes}` : ""}
                    </p>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={() => handleUndoSet(setLog.id)}
                  disabled={deletingId === setLog.id}
                  aria-label={t("quickLog.removeSetAria", {
                    n: setLog.setNumber,
                  })}
                  className="rounded-xl p-1.5 text-ink-muted hover:bg-accent-soft hover:text-accent disabled:opacity-50"
                >
                  <Trash2 className="h-4 w-4" strokeWidth={1.75} />
                </button>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}
