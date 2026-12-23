"use client";

import React, { useCallback, useEffect, useState } from "react";
import {
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Loader2,
  RefreshCw,
  TrendingUp,
} from "lucide-react";
import { ErrorBanner } from "@/components/ErrorBanner";
import { useLanguage } from "@/contexts/LanguageContext";
import { aiLocalApi } from "@/lib/api/endpoints";
import type { AthleteIntelligenceReport } from "@/lib/api/types";

export function AiCoachIntelligencePanel({
  compact = false,
  onRoutineChanged,
}: {
  compact?: boolean;
  onRoutineChanged?: () => void;
}) {
  const { language } = useLanguage();
  const [report, setReport] = useState<AthleteIntelligenceReport | null>(null);
  const [loading, setLoading] = useState(true);
  const [expanded, setExpanded] = useState(!compact);
  const [error, setError] = useState<unknown>(null);

  const [swappingId, setSwappingId] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const loadIntelligence = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await aiLocalApi.getIntelligence(language);
      setReport(data);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, [language]);

  useEffect(() => {
    void loadIntelligence();
  }, [loadIntelligence]);

  const handleApplySwap = async (workoutItemId: string, newExerciseId: string) => {
    setSwappingId(workoutItemId);
    setError(null);
    setSuccessMsg(null);
    try {
      await aiLocalApi.applySwap(workoutItemId, newExerciseId);
      setSuccessMsg(
        language === "en"
          ? "Exercise swapped inside your active routine!"
          : "Exercício trocado com sucesso na sua rotina ativa!"
      );
      await loadIntelligence();
      onRoutineChanged?.();
    } catch (err) {
      setError(err);
    } finally {
      setSwappingId(null);
    }
  };

  if (loading && !report) {
    return (
      <div className="h-24 animate-pulse rounded-2xl border border-hairline bg-surface" />
    );
  }
  if (!report) return null;

  const muscleFrequencies = report.muscleVolumes.filter(
    (mv) => (mv.weeklyWorkoutsCount ?? 0) > 0
  );
  const maxWorkoutsPerWeek = Math.max(
    2,
    ...muscleFrequencies.map((mv) => mv.weeklyWorkoutsCount ?? 0)
  );
  const actionableAlerts = report.assistanceAlerts.filter(
    (al) => al.code !== "UNDER_MEV_VOLUME" && al.code !== "OVER_MRV_VOLUME"
  );

  return (
    <section className="lab-card-accent p-4 space-y-3">
      <button
        type="button"
        onClick={() => setExpanded((v) => !v)}
        className="flex w-full items-start justify-between gap-3 text-left"
      >
        <div className="flex min-w-0 items-start gap-2.5">
          <span className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-accent-border bg-accent-soft text-accent">
            <TrendingUp className="h-4 w-4" strokeWidth={2.2} />
          </span>
          <div className="min-w-0">
            <p className="lab-eyebrow text-accent">
              {language === "en"
                ? "TRAINING INSIGHTS"
                : "ACOMPANHAMENTO DO TREINO"}
            </p>
            <h3 className="mt-0.5 text-sm font-bold text-ink leading-snug">
              {report.phaseLabel}
            </h3>
            <p className="mt-0.5 font-mono text-[11px] text-ink-muted tabular-nums">
              {language === "en"
                ? `Week ${Math.max(1, report.weeksOnCurrentRoutine)} · ${report.adherencePctLast28Days}% adherence · ${report.avgSessionsPerWeek}x/wk`
                : `Semana ${Math.max(1, report.weeksOnCurrentRoutine)} da rotina · ${report.adherencePctLast28Days}% aderência · ${report.avgSessionsPerWeek} treinos/sem`}
            </p>
          </div>
        </div>
        <span className="mt-1 shrink-0 text-ink-muted">
          {expanded ? <ChevronUp className="h-4 w-4" /> : <ChevronDown className="h-4 w-4" />}
        </span>
      </button>

      {expanded && (
        <div className="space-y-4 border-t border-hairline pt-3">
          <ErrorBanner error={error} />

          {successMsg && (
            <div className="flex items-center gap-2 rounded-xl border border-[#1B432C] bg-[#0E2417] px-3 py-2 text-xs font-semibold text-[#22C55E]">
              <CheckCircle2 className="h-4 w-4 shrink-0" />
              <span>{successMsg}</span>
            </div>
          )}

          {/* Smart Exercise Swaps (Specific Exercises Inside the Active Routine ONLY) */}
          <div className="space-y-2">
            <p className="lab-eyebrow text-accent">
              {language === "en"
                ? "Smart Exercise Swaps in Your Routine"
                : "Trocas Inteligentes na Rotina Atual"}
            </p>
            {report.swapSuggestions.length > 0 ? (
              <ul className="space-y-2">
                {report.swapSuggestions.map((sw) => (
                  <li
                    key={sw.workoutItemId}
                    className="rounded-xl border border-hairline bg-canvas p-3 space-y-2"
                  >
                    <div className="flex flex-wrap items-center gap-1.5 text-xs">
                      <span className="font-mono text-[10px] uppercase text-ink-muted">
                        {sw.splitDayName}:
                      </span>
                      <span className="text-ink-secondary line-through">
                        {sw.currentExerciseName}
                      </span>
                      <ArrowRight className="h-3.5 w-3.5 text-accent" />
                      <span className="font-bold text-ink">
                        {sw.suggestedExerciseName}
                      </span>
                    </div>
                    <p className="text-[11px] leading-relaxed text-ink-secondary">
                      {sw.reasonText}
                    </p>
                    <button
                      type="button"
                      disabled={swappingId === sw.workoutItemId}
                      onClick={() =>
                        void handleApplySwap(sw.workoutItemId, sw.suggestedExerciseId)
                      }
                      className="btn-secondary min-h-[34px] px-3 py-1 text-[11px]"
                    >
                      {swappingId === sw.workoutItemId ? (
                        <Loader2 className="h-3.5 w-3.5 animate-spin" />
                      ) : (
                        <RefreshCw className="h-3.5 w-3.5 text-accent" />
                      )}
                      <span>
                        {language === "en" ? "Swap This Exercise" : "Trocar Este Exercício"}
                      </span>
                    </button>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="rounded-xl border border-hairline bg-canvas px-3.5 py-2.5 text-xs text-ink-secondary">
                {language === "en"
                  ? "All exercises in your active routine are progressing well — no substitutions needed right now."
                  : "Todos os exercícios da sua rotina atual estão evoluindo bem — nenhuma troca pontual necessária no momento."}
              </p>
            )}
          </div>

          {/* Routine Insights */}
          {actionableAlerts.length > 0 && (
            <div className="space-y-2">
              <p className="lab-eyebrow">
                {language === "en" ? "Routine Insights" : "Diagnóstico da Rotina"}
              </p>
              <ul className="space-y-2">
                {actionableAlerts.map((al) => (
                  <li
                    key={al.code}
                    className="rounded-xl border border-hairline bg-canvas p-3 space-y-1"
                  >
                    <p className="flex items-center gap-1.5 text-xs font-bold text-ink">
                      <AlertTriangle className="h-3.5 w-3.5 shrink-0 text-[#F59E0B]" />
                      <span>{al.title}</span>
                    </p>
                    <p className="text-[11px] text-ink-secondary">{al.detail}</p>
                    <p className="text-[11px] font-semibold text-accent">
                      → {al.actionHint}
                    </p>
                  </li>
                ))}
              </ul>
            </div>
          )}

          {/* Weekly Training Frequency per Muscle Group */}
          {muscleFrequencies.length > 0 && (
            <div className="space-y-2">
              <p className="lab-eyebrow">
                {language === "en"
                  ? "Weekly Workouts per Muscle Group"
                  : "Treinos na Semana por Grupo Muscular"}
              </p>
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                {muscleFrequencies.map((mv) => {
                  const count = mv.weeklyWorkoutsCount ?? 0;
                  const pct = Math.min(100, Math.round((count / maxWorkoutsPerWeek) * 100));
                  return (
                    <div
                      key={mv.muscleKey}
                      className="rounded-xl border border-hairline bg-canvas px-3 py-2 space-y-1.5"
                    >
                      <div className="flex items-center justify-between gap-2 text-[11px]">
                        <span className="font-bold text-ink">{mv.muscleLabel}</span>
                        <span className="font-mono text-[10px] font-bold tabular-nums text-accent">
                          {count}{" "}
                          {language === "en"
                            ? count === 1
                              ? "workout/wk"
                              : "workouts/wk"
                            : count === 1
                              ? "treino/sem"
                              : "treinos/sem"}
                        </span>
                      </div>
                      <div className="h-1.5 w-full overflow-hidden rounded-full bg-hairline">
                        <div
                          className="h-full rounded-full bg-accent transition-all"
                          style={{ width: `${Math.max(12, pct)}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
