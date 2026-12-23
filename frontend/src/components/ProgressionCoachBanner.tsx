"use client";

import React, { useState } from "react";
import {
  AlertTriangle,
  ArrowDownRight,
  ArrowUpRight,
  ChevronDown,
  ChevronUp,
  Flame,
  RefreshCw,
  ShieldAlert,
  Sparkles,
  Target,
  Trophy,
} from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import type {
  CoachSeverity,
  ExerciseCoachRecommendation,
  InstantSetFeedback,
  SystemicCoachOverview,
} from "@/lib/api/types";

function severityStyles(severity: CoachSeverity): {
  border: string;
  bg: string;
  text: string;
  pill: string;
} {
  switch (severity) {
    case "POSITIVE":
      return {
        border: "border-[#1B432C]",
        bg: "bg-[#0E2417]/80 dark:bg-[#0E2417]/80",
        text: "text-[#15803D] dark:text-[#22C55E]",
        pill: "border-[#16A34A]/40 bg-[#16A34A]/15 text-[#15803D] dark:text-[#4ADE80]",
      };
    case "ALERT":
      return {
        border: "border-[#7F1D1D]/50",
        bg: "bg-[#EF4444]/10",
        text: "text-[#B91C1C] dark:text-[#F87171]",
        pill: "border-[#EF4444]/40 bg-[#EF4444]/15 text-[#B91C1C] dark:text-[#F87171]",
      };
    case "WARNING":
      return {
        border: "border-[#B45309]/45",
        bg: "bg-[#F59E0B]/10",
        text: "text-[#B45309] dark:text-[#FBBF24]",
        pill: "border-[#F59E0B]/40 bg-[#F59E0B]/15 text-[#B45309] dark:text-[#FBBF24]",
      };
    default:
      return {
        border: "border-accent-border",
        bg: "bg-accent-tint",
        text: "text-accent",
        pill: "border-accent-border bg-accent-tint text-accent",
      };
  }
}

function ActionIcon({
  action,
  className = "h-3.5 w-3.5",
}: {
  action: ExerciseCoachRecommendation["action"];
  className?: string;
}) {
  switch (action) {
    case "INCREASE_LOAD":
      return <ArrowUpRight className={className} strokeWidth={2.5} />;
    case "REDUCE_LOAD_TOO_HEAVY":
      return <ArrowDownRight className={className} strokeWidth={2.5} />;
    case "DELOAD_FATIGUE":
      return <ShieldAlert className={className} strokeWidth={2.2} />;
    case "RAMP_UP_RETURN":
      return <RefreshCw className={className} strokeWidth={2.2} />;
    case "PLATEAU_BREAK":
      return <AlertTriangle className={className} strokeWidth={2.2} />;
    default:
      return <Target className={className} strokeWidth={2.2} />;
  }
}

export function ExerciseCoachPill({
  recommendation,
}: {
  recommendation?: ExerciseCoachRecommendation | null;
}) {
  if (!recommendation) return null;
  // On exercise cards, only highlight actionable states (keep steady/calibrate subtle or hidden to avoid visual clutter)
  if (
    recommendation.action === "CALIBRATE_INITIAL" ||
    recommendation.action === "ACCUMULATE_REPS"
  ) {
    return null;
  }
  const st = severityStyles(recommendation.severity);
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border px-2 py-0.5 font-mono text-[10px] font-bold tracking-tight ${st.pill}`}
    >
      <ActionIcon action={recommendation.action} className="h-3 w-3 shrink-0" />
      <span className="truncate">{recommendation.badgeText}</span>
    </span>
  );
}

export function ExerciseCoachCard({
  recommendation,
  onApplyWeight,
}: {
  recommendation?: ExerciseCoachRecommendation | null;
  onApplyWeight?: (weight: number) => void;
}) {
  const { language } = useLanguage();
  if (!recommendation) return null;

  const st = severityStyles(recommendation.severity);
  const applyLabel =
    language === "en"
      ? `Apply ${recommendation.recommendedWeight} ${recommendation.unit}`
      : language === "es"
        ? `Aplicar ${recommendation.recommendedWeight} ${recommendation.unit}`
        : `Aplicar ${recommendation.recommendedWeight} ${recommendation.unit}`;
  const eyebrow =
    language === "en"
      ? "PROGRESSION COACH"
      : language === "es"
        ? "COACH DE PROGRESIÓN"
        : "COACH DE PROGRESSÃO";

  const showApply =
    onApplyWeight &&
    recommendation.recommendedWeight != null &&
    recommendation.recommendedWeight > 0 &&
    recommendation.action !== "ACCUMULATE_REPS";

  return (
    <section
      className={`animate-fade-up rounded-2xl border p-3.5 ${st.border} ${st.bg}`}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="flex min-w-0 items-center gap-2">
          <span
            className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-xl border ${st.pill}`}
          >
            <ActionIcon action={recommendation.action} className="h-4 w-4" />
          </span>
          <div className="min-w-0">
            <p className={`font-mono text-[10px] font-bold uppercase tracking-widest ${st.text}`}>
              {eyebrow} · {recommendation.targetRepRange} reps
            </p>
            <h4 className="text-sm font-bold text-ink leading-snug">
              {recommendation.headline}
            </h4>
          </div>
        </div>
        <span
          className={`shrink-0 rounded-full border px-2.5 py-0.5 font-mono text-[10px] font-bold ${st.pill}`}
        >
          {recommendation.badgeText}
        </span>
      </div>

      <p className="mt-2 text-xs leading-relaxed text-ink-secondary">
        {recommendation.rationale}
      </p>

      <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2 border-t border-hairline/60 pt-2.5">
        <p className="min-w-0 flex-1 text-[11px] font-medium text-ink">
          {recommendation.nextStep}
        </p>
        {showApply && recommendation.recommendedWeight != null && (
          <button
            type="button"
            onClick={() => onApplyWeight(recommendation.recommendedWeight!)}
            className="btn-primary min-h-[34px] shrink-0 px-3 py-1 text-[11px]"
          >
            {applyLabel}
          </button>
        )}
      </div>
    </section>
  );
}

export function InstantFeedbackBanner({
  feedback,
  onApplyWeight,
  onDismiss,
}: {
  feedback: InstantSetFeedback | null;
  onApplyWeight?: (weight: number) => void;
  onDismiss?: () => void;
}) {
  const { language } = useLanguage();
  if (!feedback) return null;

  const st = severityStyles(feedback.severity);
  const isPr = feedback.type === "NEW_PR";
  const applyText =
    language === "en"
      ? `Use ${feedback.suggestedNextWeight} ${feedback.unit}`
      : language === "es"
        ? `Usar ${feedback.suggestedNextWeight} ${feedback.unit}`
        : `Usar ${feedback.suggestedNextWeight} ${feedback.unit}`;

  return (
    <div
      className={`animate-fade-up rounded-2xl border p-3 ${st.border} ${st.bg}`}
      role="status"
    >
      <div className="flex items-start justify-between gap-2">
        <div className="flex items-start gap-2.5">
          <span
            className={`mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-xl border ${st.pill}`}
          >
            {isPr ? (
              <Trophy className="h-4 w-4" strokeWidth={2.2} />
            ) : feedback.severity === "ALERT" ? (
              <ArrowDownRight className="h-4 w-4" strokeWidth={2.4} />
            ) : (
              <Sparkles className="h-4 w-4" strokeWidth={2.2} />
            )}
          </span>
          <div className="min-w-0 space-y-0.5">
            <p className={`text-xs font-bold ${st.text}`}>{feedback.title}</p>
            <p className="text-xs leading-relaxed text-ink-secondary">
              {feedback.message}
            </p>
          </div>
        </div>
        {onDismiss && (
          <button
            type="button"
            onClick={onDismiss}
            className="shrink-0 rounded-lg px-1.5 py-0.5 text-xs text-ink-muted hover:text-ink"
            aria-label="Fechar"
          >
            ✕
          </button>
        )}
      </div>

      {onApplyWeight &&
        feedback.suggestedNextWeight != null &&
        feedback.suggestedNextWeight > 0 &&
        (feedback.type === "REDUCE_LOAD_NOW" ||
          feedback.type === "EXTEND_REST_OR_BACKOFF" ||
          feedback.type === "WATCH_FORM_OR_REDUCE") && (
          <div className="mt-2.5 flex justify-end">
            <button
              type="button"
              onClick={() => onApplyWeight(feedback.suggestedNextWeight!)}
              className="btn-secondary min-h-[34px] px-3 py-1 text-[11px] font-bold"
            >
              {applyText}
            </button>
          </div>
        )}
    </div>
  );
}

export function SystemicCoachCard({
  summary,
  compact = false,
}: {
  summary?: SystemicCoachOverview | null;
  compact?: boolean;
}) {
  const { language } = useLanguage();
  const [expanded, setExpanded] = useState(!compact);

  if (!summary) return null;

  const st = severityStyles(summary.severity);
  const actionable = summary.recommendations.filter(
    (r) =>
      r.action !== "CALIBRATE_INITIAL" && r.action !== "ACCUMULATE_REPS"
  );

  // On compact /today banner, skip only if baseline building with zero actionable recommendations
  if (compact && summary.readiness === "BUILDING_BASELINE" && actionable.length === 0) {
    return null;
  }

  const label =
    language === "en"
      ? "TRAINING COACH"
      : language === "es"
        ? "COACH DE ENTRENO"
        : "ACOMPANHAMENTO INTELIGENTE";

  const labels = {
    progress:
      language === "en" ? "Ready ↑" : language === "es" ? "Subir ↑" : "Subir ↑",
    reduce:
      language === "en" ? "Reduce ↓" : language === "es" ? "Bajar ↓" : "Reduzir ↓",
    deload:
      language === "en" ? "Fatigue" : language === "es" ? "Fatiga" : "Fadiga",
    plateau:
      language === "en" ? "Plateau" : language === "es" ? "Meseta" : "Platô",
    weeks:
      language === "en" ? "Hard wks" : language === "es" ? "Sem. seguidas" : "Sem. seguidas",
  };

  return (
    <section
      className={`animate-fade-up rounded-2xl border p-3.5 transition-all ${st.border} ${st.bg}`}
    >
      <button
        type="button"
        onClick={() => setExpanded((v) => !v)}
        className="flex w-full items-start justify-between gap-3 text-left"
      >
        <div className="flex min-w-0 items-start gap-2.5">
          <span
            className={`mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-xl border ${st.pill}`}
          >
            {summary.readiness === "DELOAD_RECOMMENDED" ? (
              <ShieldAlert className="h-4 w-4" strokeWidth={2.2} />
            ) : summary.readiness === "PROGRESSING" ? (
              <ArrowUpRight className="h-4 w-4" strokeWidth={2.4} />
            ) : summary.readiness === "WATCH_FATIGUE" ? (
              <AlertTriangle className="h-4 w-4" strokeWidth={2.2} />
            ) : (
              <Flame className="h-4 w-4" strokeWidth={2.2} />
            )}
          </span>
          <div className="min-w-0">
            <p className={`font-mono text-[10px] font-bold uppercase tracking-widest ${st.text}`}>
              {label}
            </p>
            <h3 className="mt-0.5 text-sm font-bold text-ink leading-snug">
              {summary.headline}
            </h3>
          </div>
        </div>
        <span className="mt-1 shrink-0 text-ink-muted">
          {expanded ? (
            <ChevronUp className="h-4 w-4" />
          ) : (
            <ChevronDown className="h-4 w-4" />
          )}
        </span>
      </button>

      {expanded && (
        <div className="mt-3 space-y-3 border-t border-hairline/60 pt-3">
          <p className="text-xs leading-relaxed text-ink-secondary">
            {summary.advice}
          </p>

          {/* Compact Telemetry Counters */}
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-4 font-mono tabular-nums">
            <div className="rounded-xl border border-hairline bg-surface/80 px-2.5 py-2">
              <p className="text-[10px] uppercase text-ink-muted">{labels.progress}</p>
              <p className="mt-0.5 text-sm font-bold text-[#15803D] dark:text-[#22C55E]">
                {summary.exercisesReadyToProgressCount}
              </p>
            </div>
            <div className="rounded-xl border border-hairline bg-surface/80 px-2.5 py-2">
              <p className="text-[10px] uppercase text-ink-muted">{labels.reduce}</p>
              <p className="mt-0.5 text-sm font-bold text-[#B91C1C] dark:text-[#F87171]">
                {summary.exercisesToReduceLoadCount}
              </p>
            </div>
            <div className="rounded-xl border border-hairline bg-surface/80 px-2.5 py-2">
              <p className="text-[10px] uppercase text-ink-muted">{labels.plateau}</p>
              <p className="mt-0.5 text-sm font-bold text-[#B45309] dark:text-[#FBBF24]">
                {summary.exercisesPlateauedCount}
              </p>
            </div>
            <div className="rounded-xl border border-hairline bg-surface/80 px-2.5 py-2">
              <p className="text-[10px] uppercase text-ink-muted">{labels.weeks}</p>
              <p className="mt-0.5 text-sm font-bold text-ink">
                {summary.consecutiveHardWeeks}
              </p>
            </div>
          </div>

          {/* Top Actionable Recommendations */}
          {actionable.length > 0 && (
            <ul className="space-y-1.5">
              {actionable.slice(0, compact ? 3 : 6).map((rec) => {
                const itemSt = severityStyles(rec.severity);
                return (
                  <li
                    key={rec.exerciseId}
                    className="flex items-center justify-between gap-2 rounded-xl border border-hairline bg-surface/90 px-3 py-2"
                  >
                    <div className="min-w-0">
                      <p className="truncate text-xs font-bold text-ink">
                        {rec.exerciseName}
                      </p>
                      <p className="truncate text-[11px] text-ink-secondary">
                        {rec.nextStep}
                      </p>
                    </div>
                    <span
                      className={`shrink-0 rounded-full border px-2 py-0.5 font-mono text-[10px] font-bold ${itemSt.pill}`}
                    >
                      {rec.badgeText}
                    </span>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      )}
    </section>
  );
}
