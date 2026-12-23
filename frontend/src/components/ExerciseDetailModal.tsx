"use client";

import React, { useEffect, useState } from "react";
import { Check, ClipboardList, History, Play, Trophy, X } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { progressApi } from "@/lib/api/endpoints";
import type {
  ExerciseProgressDetailResponse,
  WeightUnit,
  WorkoutItemView,
  WorkoutSetLogView,
} from "@/lib/api/types";
import {
  decodeCadence,
  formatBodyPart,
  formatEquipment,
  formatSeconds,
  formatTargetMuscle,
  formatTechnique,
  pickExerciseExplanation,
  pickExerciseInstructions,
  pickExerciseName,
  pickExercisePurpose,
  WEIGHT_UNIT_LABELS,
} from "@/lib/format";
import { ExerciseMedia } from "./ExerciseMedia";
import { ModalPortal } from "./ModalPortal";
import { ExerciseCoachCard } from "./ProgressionCoachBanner";
import { QuickSetLoggerPanel } from "./QuickSetLoggerPanel";
import { TechniqueBadge } from "./StatusBadge";

interface ExerciseDetailModalProps {
  open: boolean;
  logId: string | null;
  canLog?: boolean;
  item: WorkoutItemView | null;
  loggedSets: WorkoutSetLogView[];
  weightUnit: WeightUnit;
  onClose: () => void;
  onStartTimer?: (item: WorkoutItemView) => void;
  onSetRecorded: (setLog: WorkoutSetLogView) => void;
  onSetDeleted: (setLogId: string) => void;
}

export function ExerciseDetailModal({
  open,
  logId,
  canLog = true,
  item,
  loggedSets,
  weightUnit,
  onClose,
  onStartTimer,
  onSetRecorded,
  onSetDeleted,
}: ExerciseDetailModalProps) {
  const { language, t } = useLanguage();
  const [executionMode, setExecutionMode] = useState(false);
  const [history, setHistory] =
    useState<ExerciseProgressDetailResponse | null>(null);

  useBodyScrollLock(open);

  useEffect(() => {
    setExecutionMode(false);
  }, [item?.id, open]);

  useEffect(() => {
    if (!open || !item) return;
    let active = true;
    setHistory(null);
    progressApi
      .getExerciseProgress(item.exerciseId)
      .then((res) => {
        if (active) setHistory(res);
      })
      .catch(() => {
        // Non-blocking
      });
    return () => {
      active = false;
    };
  }, [open, item]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  if (!open || !item) return null;

  const ex = item.exercise;
  const exerciseName = pickExerciseName(ex, language);
  const explanation = pickExerciseExplanation(ex, language);
  const purpose = pickExercisePurpose(ex, language);
  const instructions = pickExerciseInstructions(ex, language);
  const unitLabel = WEIGHT_UNIT_LABELS[weightUnit];
  const sortedSets = [...loggedSets].sort((a, b) => a.setNumber - b.setNumber);
  const cadenceGuide = decodeCadence(item.cadence, language);

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={exerciseName || t("detail.titleFallback")}
        onClick={onClose}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-lg flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
            <div className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>
        {/* Mobile Sheet Handle */}
        <div className="flex justify-center pt-2 sm:hidden">
          <span className="h-1 w-10 rounded-full bg-hairline-strong" />
        </div>

        {/* Header */}
        <div className="flex items-start justify-between gap-3 border-b border-hairline px-4 py-3.5 sm:px-5">
          <div className="min-w-0">
            <h2 className="lab-heading text-xl sm:text-2xl">{exerciseName}</h2>
            <p className="mt-0.5 text-xs text-ink-muted">
              {formatBodyPart(ex?.bodyPart, language)} ·{" "}
              {formatTargetMuscle(ex?.targetMuscle, language)}
              {ex?.equipment ? ` · ${formatEquipment(ex.equipment, language)}` : ""}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label={t("common.close")}
            className="rounded-xl p-1.5 text-ink-muted transition-colors hover:bg-elevated hover:text-ink"
          >
            <X className="h-5 w-5" strokeWidth={1.75} />
          </button>
        </div>

        {/* Scrollable Body */}
        <div className="flex-1 overflow-y-auto px-4 py-4 sm:px-5">
          {executionMode && logId ? (
            <QuickSetLoggerPanel
              logId={logId}
              item={item}
              loggedSets={loggedSets}
              weightUnit={weightUnit}
              lastHistoryWeight={history?.lastWeight ?? null}
              bestHistoryWeight={history?.personalRecordWeight ?? null}
              lastHistoryReps={history?.lastReps ?? null}
              loadSafety={history?.loadSafety ?? null}
              coachRecommendation={history?.coachRecommendation ?? null}
              onSetRecorded={onSetRecorded}
              onSetDeleted={onSetDeleted}
              onBack={() => setExecutionMode(false)}
            />
          ) : (
            <div className="space-y-5">
              <ExerciseMedia
                src={ex?.mediaUrl}
                alt={exerciseName}
                size="lg"
              />

              {/* Previous Performance Telemetry Strip */}
              {history && history.totalSets > 0 && (
                <section className="rounded-xl border border-hairline-strong border-l-[3px] border-l-accent bg-canvas p-3.5">
                  <div className="flex items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1.5 lab-eyebrow text-accent">
                      <History className="h-3.5 w-3.5" strokeWidth={2} />
                      <span>{t("detail.historyTitle")}</span>
                    </span>
                    <span className="inline-flex items-center gap-1 font-mono text-xs font-bold text-[#22C55E]">
                      <Trophy className="h-3.5 w-3.5" />
                      PR:{" "}
                      {history.personalRecordWeight != null
                        ? `${history.personalRecordWeight} ${unitLabel}`
                        : "—"}
                    </span>
                  </div>
                  <div className="mt-2.5 grid grid-cols-2 gap-2 font-mono sm:grid-cols-4 tabular-nums">
                    <div className="rounded-xl border border-hairline bg-surface px-2.5 py-2">
                      <p className="text-[10px] uppercase text-ink-muted">
                        {t("detail.lastWeight")}
                      </p>
                      <p className="mt-0.5 text-sm font-bold text-ink">
                        {history.lastWeight != null
                          ? `${history.lastWeight} ${unitLabel}`
                          : "—"}
                      </p>
                    </div>
                    <div className="rounded-xl border border-hairline bg-surface px-2.5 py-2">
                      <p className="text-[10px] uppercase text-ink-muted">
                        {t("detail.lastReps")}
                      </p>
                      <p className="mt-0.5 text-sm font-bold text-ink">
                        {history.lastReps ?? "—"}
                      </p>
                    </div>
                    <div className="rounded-xl border border-hairline bg-surface px-2.5 py-2">
                      <p className="text-[10px] uppercase text-ink-muted">
                        {t("detail.bestE1rm")}
                      </p>
                      <p className="mt-0.5 text-sm font-bold text-ink">
                        {history.bestEstimated1Rm != null
                          ? `${history.bestEstimated1Rm.toFixed(1)} ${unitLabel}`
                          : "—"}
                      </p>
                    </div>
                    <div className="rounded-xl border border-hairline bg-surface px-2.5 py-2">
                      <p className="text-[10px] uppercase text-ink-muted">
                        {t("detail.toEnd")}
                      </p>
                      <p className="mt-0.5 text-sm font-bold text-[#22C55E]">
                        {history.completionToEndRatePct != null
                          ? `${Math.round(history.completionToEndRatePct)}%`
                          : "—"}
                      </p>
                    </div>
                  </div>
                </section>
              )}

              {/* Smart Progression Coach Insight */}
              {history?.coachRecommendation && (
                <ExerciseCoachCard recommendation={history.coachRecommendation} />
              )}

              {/* Metadata chips */}
              <div className="flex flex-wrap items-center gap-1.5 text-xs">
                <TechniqueBadge
                  technique={item.trainingTechnique}
                  fallbackMode={item.setMode}
                />
                {item.supersetGroup && (
                  <span className="rounded-xl border border-accent-border bg-accent-tint px-2 py-0.5 font-mono text-[10px] font-bold text-accent">
                    {t("detail.group", { group: item.supersetGroup })}
                  </span>
                )}
                {ex?.secondaryMuscles?.slice(0, 3).map((m) => (
                  <span
                    key={m}
                    className="rounded-xl border border-hairline bg-elevated px-2 py-0.5 text-[11px] text-ink-secondary"
                  >
                    {formatTargetMuscle(m, language)}
                  </span>
                ))}
              </div>

              {/* Prescribed Parameters */}
              <section className="rounded-xl border border-hairline bg-canvas p-3.5">
                <div className="flex items-center justify-between gap-2">
                  <h3 className="lab-eyebrow">{t("detail.prescribedTitle")}</h3>
                  <span className="text-xs font-bold text-accent">
                    {formatTechnique(
                      item.trainingTechnique ?? "STRAIGHT_SETS",
                      language
                    )}
                  </span>
                </div>

                {cadenceGuide && (
                  <p className="mt-2 rounded-xl border border-hairline bg-surface px-2.5 py-1.5 font-mono text-[11px] text-ink">
                    {t("detail.cadencePrefix", { cadence: item.cadence ?? "" })}
                    : {cadenceGuide}
                  </p>
                )}

                <dl className="mt-3 grid grid-cols-2 gap-2.5 font-mono sm:grid-cols-4 tabular-nums">
                  <div className="rounded-xl border border-hairline bg-surface px-3 py-2">
                    <dt className="text-[10px] uppercase text-ink-muted">
                      {t("common.sets")}
                    </dt>
                    <dd className="mt-0.5 text-sm font-bold text-ink">
                      {item.setsCount}
                    </dd>
                  </div>
                  <div className="rounded-xl border border-hairline bg-surface px-3 py-2">
                    <dt className="text-[10px] uppercase text-ink-muted">
                      {t("common.reps")}
                    </dt>
                    <dd className="mt-0.5 text-sm font-bold text-ink">
                      {item.repsTarget}
                    </dd>
                  </div>
                  <div className="rounded-xl border border-hairline bg-surface px-3 py-2">
                    <dt className="text-[10px] uppercase text-ink-muted">
                      {t("common.rest")}
                    </dt>
                    <dd className="mt-0.5 text-sm font-bold text-ink">
                      {formatSeconds(item.restSeconds)}
                    </dd>
                  </div>
                  <div className="rounded-xl border border-hairline bg-surface px-3 py-2">
                    <dt className="text-[10px] uppercase text-ink-muted">
                      {t("detail.targetWeight")}
                    </dt>
                    <dd className="mt-0.5 text-sm font-bold text-ink">
                      {item.targetWeight != null
                        ? `${item.targetWeight} ${unitLabel}`
                        : t("common.free")}
                    </dd>
                  </div>
                </dl>

                {item.notes && (
                  <p className="mt-3 border-t border-hairline pt-2.5 text-xs text-ink-secondary">
                    <span className="font-bold text-ink">
                      {t("detail.techNote")}
                    </span>{" "}
                    {item.notes}
                  </p>
                )}
              </section>

              {/* Explanation & Purpose */}
              <div className="grid gap-4 sm:grid-cols-2">
                <section className="space-y-1">
                  <h3 className="lab-eyebrow">{t("detail.whatIs")}</h3>
                  <p className="text-sm leading-relaxed text-ink-secondary">
                    {explanation || t("detail.whatIsEmpty")}
                  </p>
                </section>

                <section className="space-y-1">
                  <h3 className="lab-eyebrow">{t("detail.purpose")}</h3>
                  <p className="text-sm leading-relaxed text-ink-secondary">
                    {purpose || t("detail.purposeEmpty")}
                  </p>
                </section>
              </div>

              {/* Step-by-step instructions */}
              {instructions.length > 0 && (
                <section className="space-y-2.5">
                  <h3 className="lab-eyebrow">{t("detail.instructions")}</h3>
                  <ol className="space-y-2">
                    {instructions.map((step, index) => (
                      <li
                        key={index}
                        className="flex items-start gap-3 text-sm leading-relaxed text-ink-secondary"
                      >
                        <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-xl border border-hairline-strong bg-elevated font-mono text-[10px] font-bold text-ink">
                          {index + 1}
                        </span>
                        <span>{step}</span>
                      </li>
                    ))}
                  </ol>
                </section>
              )}

              {/* Logged Sets Summary */}
              <section className="space-y-2">
                <div className="flex items-center justify-between">
                  <h3 className="lab-eyebrow">{t("detail.loggedToday")}</h3>
                  <span className="font-mono text-xs font-bold text-ink-secondary tabular-nums">
                    {sortedSets.length}/{item.setsCount}
                  </span>
                </div>

                {sortedSets.length === 0 ? (
                  <p className="text-xs text-ink-muted">
                    {t("detail.noSetsToday")}
                  </p>
                ) : (
                  <div className="flex flex-wrap gap-2">
                    {sortedSets.map((setLog) => (
                      <span
                        key={setLog.id}
                        className={`inline-flex items-center gap-1.5 rounded-xl border px-2.5 py-1 font-mono text-xs font-semibold tabular-nums ${
                          setLog.completedToEnd
                            ? "border-[#1B432C] bg-[#0E2417] text-[#22C55E]"
                            : "border-[#591D23] bg-[#2A1215] text-[#F87171]"
                        }`}
                      >
                        <Check className="h-3 w-3" strokeWidth={2.5} />
                        <span>
                          {t("common.set")} {setLog.setNumber}
                          {setLog.repsCompleted != null
                            ? `: ${setLog.repsCompleted} ${t("common.reps").toLowerCase()}`
                            : ""}
                          {setLog.weightUsed != null
                            ? ` · ${setLog.weightUsed} ${unitLabel}`
                            : ""}
                          {setLog.rpe != null
                            ? ` · ${t("quickLog.effortShort")} ${setLog.rpe}`
                            : ""}
                        </span>
                      </span>
                    ))}
                  </div>
                )}
              </section>
            </div>
          )}
        </div>

        {/* Footer Action */}
        {!executionMode && (
          <div className="flex items-center gap-2 border-t border-hairline bg-canvas px-4 py-3 pb-[calc(0.75rem+env(safe-area-inset-bottom))] sm:px-5 sm:pb-3">
            {logId && canLog ? (
              <>
                <button
                  type="button"
                  onClick={() => setExecutionMode(true)}
                  className="btn-secondary min-h-[46px] flex-1 text-xs"
                >
                  <ClipboardList className="h-4 w-4" strokeWidth={1.75} />
                  <span>{t("detail.quickLog")}</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    if (onStartTimer) {
                      onStartTimer(item);
                    } else {
                      setExecutionMode(true);
                    }
                  }}
                  className="btn-primary min-h-[46px] flex-[1.5] text-sm"
                >
                  <Play className="h-4 w-4 fill-current" />
                  <span>{t("detail.startTimer")}</span>
                </button>
              </>
            ) : (
              <button
                type="button"
                onClick={onClose}
                className="btn-secondary min-h-[44px] w-full"
              >
                {t("common.close")}
              </button>
            )}
          </div>
        )}
      </div>
    </div>
    </ModalPortal>
  );
}
