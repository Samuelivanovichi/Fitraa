"use client";

import React, { useEffect, useState } from "react";
import {
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Clock,
  Dumbbell,
  Flame,
  Home,
  Layers,
  Loader2,
  ShieldCheck,
  Sparkles,
  X,
} from "lucide-react";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ModalPortal } from "@/components/ModalPortal";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { splitsApi, workoutsApi } from "@/lib/api/endpoints";
import type {
  CustomDailyWorkoutPreviewView,
  DailyWorkoutView,
  WorkoutSplitDetailView,
} from "@/lib/api/types";
import {
  formatSeconds,
  formatWeekdayShort,
  pickExerciseName,
} from "@/lib/format";

type BuilderMode = "EXISTING" | "CUSTOM";

interface CustomDailyWorkoutModalProps {
  open: boolean;
  date: string;
  isReplacing?: boolean;
  onClose: () => void;
  onCreated: (workout: DailyWorkoutView) => void;
}

export function CustomDailyWorkoutModal({
  open,
  date,
  isReplacing = false,
  onClose,
  onCreated,
}: CustomDailyWorkoutModalProps) {
  const { language } = useLanguage();
  useBodyScrollLock(open);

  const [mode, setMode] = useState<BuilderMode>("EXISTING");

  // Existing routine days state
  const [splits, setSplits] = useState<WorkoutSplitDetailView[]>([]);
  const [loadingSplits, setLoadingSplits] = useState(false);
  const [expandedDayId, setExpandedDayId] = useState<string | null>(null);
  const [applyingDayId, setApplyingDayId] = useState<string | null>(null);

  // Custom AI state
  const [homeOnly, setHomeOnly] = useState(false);
  const [preview, setPreview] = useState<CustomDailyWorkoutPreviewView | null>(
    null
  );
  const [loadingAi, setLoadingAi] = useState(false);
  const [creatingAi, setCreatingAi] = useState(false);

  const [error, setError] = useState<unknown>(null);

  // Load ALL user routines & their days when modal opens in EXISTING mode
  useEffect(() => {
    if (!open) return;
    let active = true;
    setLoadingSplits(true);
    setError(null);
    splitsApi
      .list()
      .then(async (summaries) => {
        const ordered = [...summaries].sort((a, b) =>
          a.active === b.active ? 0 : a.active ? -1 : 1
        );
        const details = await Promise.all(
          ordered.map((s) => splitsApi.getById(s.id).catch(() => null))
        );
        if (!active) return;
        const valid = details.filter(
          (d): d is WorkoutSplitDetailView =>
            d !== null &&
            d.days.some((day) => !day.restDay && day.items.length > 0)
        );
        setSplits(valid);
        if (valid.length === 0) {
          setMode("CUSTOM");
        }
      })
      .catch((err) => {
        if (active) setError(err);
      })
      .finally(() => {
        if (active) setLoadingSplits(false);
      });
    return () => {
      active = false;
    };
  }, [open]);

  // Load AI preview only when CUSTOM mode is active
  useEffect(() => {
    if (!open || mode !== "CUSTOM") return;
    let active = true;
    setLoadingAi(true);
    setError(null);
    workoutsApi
      .previewCustomDaily(date, homeOnly)
      .then((res) => {
        if (active) setPreview(res);
      })
      .catch((err) => {
        if (active) setError(err);
      })
      .finally(() => {
        if (active) setLoadingAi(false);
      });
    return () => {
      active = false;
    };
  }, [open, mode, date, homeOnly]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onClose]);

  if (!open) return null;

  const handleApplyExisting = async (splitDayId: string) => {
    setApplyingDayId(splitDayId);
    setError(null);
    try {
      const created = await workoutsApi.applyExistingDay(date, splitDayId);
      onCreated(created);
      onClose();
    } catch (err) {
      setError(err);
    } finally {
      setApplyingDayId(null);
    }
  };

  const handleCreateCustom = async () => {
    setCreatingAi(true);
    setError(null);
    try {
      const created = await workoutsApi.createCustomDaily(date, homeOnly);
      onCreated(created);
      onClose();
    } catch (err) {
      setError(err);
    } finally {
      setCreatingAi(false);
    }
  };

  const title = isReplacing
    ? language === "en"
      ? "Change Today's Workout"
      : language === "es"
        ? "Cambiar entreno de hoy"
        : "Trocar treino de hoje"
    : language === "en"
      ? "Workout for Today"
      : language === "es"
        ? "Entreno para Hoy"
        : "Montar treino para hoje";

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 sm:items-center sm:p-4 backdrop-blur-sm"
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onClick={onClose}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-lg flex-col overflow-hidden rounded-t-3xl sm:rounded-3xl border border-hairline bg-surface shadow-2xl"
          onClick={(e) => e.stopPropagation()}
        >
          {/* Mobile Drag Handle */}
          <div className="flex justify-center pt-2.5 sm:hidden">
            <span className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>

          <header className="flex items-center justify-between gap-3 border-b border-hairline px-5 py-4">
            <div className="flex items-center gap-3">
              <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-2xl bg-accent-soft text-accent">
                <Dumbbell className="h-4 w-4" strokeWidth={2.2} />
              </span>
              <div>
                <h2 className="text-base font-bold text-ink">{title}</h2>
                <p className="text-xs text-ink-muted">
                  {language === "en"
                    ? "Pick an existing workout or generate a custom session"
                    : "Use um treino das suas rotinas ou gere um sob medida"}
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label="Fechar"
              className="flex h-9 w-9 items-center justify-center rounded-full border border-hairline text-ink-muted hover:bg-elevated hover:text-ink"
            >
              <X className="h-4 w-4" />
            </button>
          </header>

          {/* Primary 2-Way Mode Selector: Treino já existente vs Treino personalizado */}
          <div className="px-5 pt-4 space-y-3">
            <div className="grid grid-cols-2 gap-1.5 rounded-2xl bg-canvas p-1">
              <button
                type="button"
                onClick={() => {
                  setError(null);
                  setMode("EXISTING");
                }}
                className={`flex min-h-[40px] items-center justify-center gap-1.5 rounded-xl text-xs font-semibold transition-all ${
                  mode === "EXISTING"
                    ? "bg-accent text-accent-fg shadow-sm"
                    : "text-ink-secondary hover:text-ink"
                }`}
              >
                <Layers className="h-3.5 w-3.5" />
                <span>
                  {language === "en" ? "Existing workout" : "Treino já existente"}
                </span>
              </button>
              <button
                type="button"
                onClick={() => {
                  setError(null);
                  setMode("CUSTOM");
                }}
                className={`flex min-h-[40px] items-center justify-center gap-1.5 rounded-xl text-xs font-semibold transition-all ${
                  mode === "CUSTOM"
                    ? "bg-accent text-accent-fg shadow-sm"
                    : "text-ink-secondary hover:text-ink"
                }`}
              >
                <Sparkles className="h-3.5 w-3.5" />
                <span>
                  {language === "en" ? "Custom workout" : "Treino personalizado"}
                </span>
              </button>
            </div>
            <ErrorBanner error={error} />
          </div>

          <div className="flex-1 space-y-4 overflow-y-auto px-5 py-4">

            {mode === "EXISTING" ? (
              loadingSplits ? (
                <div className="space-y-2.5">
                  <div className="h-20 animate-pulse rounded-2xl bg-elevated" />
                  <div className="h-20 animate-pulse rounded-2xl bg-elevated" />
                </div>
              ) : splits.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-hairline p-6 text-center space-y-3">
                  <p className="text-sm font-semibold text-ink">
                    {language === "en"
                      ? "No saved routines with workouts yet"
                      : "Nenhuma rotina com treinos cadastrados"}
                  </p>
                  <p className="text-xs text-ink-muted">
                    {language === "en"
                      ? "Switch to Custom workout to generate a session tailored for today."
                      : "Use a aba Treino personalizado para montar um treino sob medida para hoje."}
                  </p>
                  <button
                    type="button"
                    onClick={() => setMode("CUSTOM")}
                    className="btn-primary text-xs"
                  >
                    {language === "en"
                      ? "Open custom workout"
                      : "Gerar treino personalizado"}
                  </button>
                </div>
              ) : (
                <div className="space-y-4">
                  {splits.map((split) => {
                    const trainingDays = split.days.filter(
                      (d) => !d.restDay && d.items.length > 0
                    );
                    if (trainingDays.length === 0) return null;
                    return (
                      <div key={split.id} className="space-y-2">
                        <div className="flex items-center justify-between gap-2 px-1">
                          <p className="truncate text-xs font-bold text-ink">
                            {split.name}
                          </p>
                          {split.active && (
                            <span className="shrink-0 rounded-full bg-accent-soft px-2 py-0.5 text-[10px] font-semibold text-accent">
                              Ativa
                            </span>
                          )}
                        </div>
                        <ul className="space-y-2">
                          {trainingDays.map((day) => {
                            const isExpanded = expandedDayId === day.id;
                            const isBusy = applyingDayId === day.id;
                            return (
                              <li
                                key={day.id}
                                className="overflow-hidden rounded-2xl border border-hairline bg-canvas"
                              >
                                <div className="flex items-center justify-between gap-2 p-3">
                                  <button
                                    type="button"
                                    onClick={() =>
                                      setExpandedDayId(isExpanded ? null : day.id)
                                    }
                                    className="flex min-w-0 flex-1 items-center gap-2.5 text-left"
                                  >
                                    <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-elevated font-mono text-[11px] font-bold uppercase text-ink-secondary">
                                      {formatWeekdayShort(day.dayOfWeek, language)}
                                    </span>
                                    <div className="min-w-0">
                                      <p className="truncate text-sm font-bold text-ink">
                                        {day.name}
                                      </p>
                                      <p className="text-xs text-ink-muted">
                                        {day.items.length}{" "}
                                        {day.items.length === 1
                                          ? "exercício"
                                          : "exercícios"}
                                      </p>
                                    </div>
                                    <span className="ml-auto text-ink-muted">
                                      {isExpanded ? (
                                        <ChevronUp className="h-4 w-4" />
                                      ) : (
                                        <ChevronDown className="h-4 w-4" />
                                      )}
                                    </span>
                                  </button>

                                  <button
                                    type="button"
                                    disabled={applyingDayId !== null}
                                    onClick={() => void handleApplyExisting(day.id)}
                                    className="btn-primary min-h-[36px] shrink-0 rounded-xl px-3 py-1.5 text-xs"
                                  >
                                    {isBusy ? (
                                      <Loader2 className="h-3.5 w-3.5 animate-spin" />
                                    ) : (
                                      <span>Usar hoje</span>
                                    )}
                                  </button>
                                </div>

                                {isExpanded && (
                                  <ul className="divide-y divide-hairline border-t border-hairline bg-surface/60 px-3.5 py-1.5">
                                    {day.items
                                      .slice()
                                      .sort((a, b) => a.orderIndex - b.orderIndex)
                                      .map((item, idx) => (
                                        <li
                                          key={item.id}
                                          className="flex items-center justify-between gap-2 py-2 text-xs"
                                        >
                                          <span className="truncate text-ink">
                                            {idx + 1}.{" "}
                                            {pickExerciseName(
                                              item.exercise,
                                              language
                                            )}
                                          </span>
                                          <span className="shrink-0 font-mono text-[11px] text-ink-muted">
                                            {item.setsCount}×{item.repsTarget}
                                          </span>
                                        </li>
                                      ))}
                                  </ul>
                                )}
                              </li>
                            );
                          })}
                        </ul>
                      </div>
                    );
                  })}
                </div>
              )
            ) : (
              /* CUSTOM AI MODE */
              <>
                <div className="grid grid-cols-2 gap-1.5 rounded-2xl border border-hairline bg-canvas p-1">
                  <button
                    type="button"
                    onClick={() => setHomeOnly(false)}
                    className={`flex min-h-[36px] items-center justify-center gap-1.5 rounded-xl text-xs font-semibold transition-colors ${
                      !homeOnly
                        ? "bg-elevated text-ink shadow-sm"
                        : "text-ink-muted hover:text-ink"
                    }`}
                  >
                    <Dumbbell className="h-3.5 w-3.5 text-accent" />
                    <span>
                      {language === "en" ? "At the Gym" : "Na Academia"}
                    </span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setHomeOnly(true)}
                    className={`flex min-h-[36px] items-center justify-center gap-1.5 rounded-xl text-xs font-semibold transition-colors ${
                      homeOnly
                        ? "bg-elevated text-ink shadow-sm"
                        : "text-ink-muted hover:text-ink"
                    }`}
                  >
                    <Home className="h-3.5 w-3.5 text-accent" />
                    <span>
                      {language === "en" ? "At Home" : "Em Casa (Peso Corp.)"}
                    </span>
                  </button>
                </div>

                {loadingAi ? (
                  <div className="space-y-3 py-4">
                    <div className="h-24 animate-pulse rounded-2xl bg-elevated" />
                    <div className="h-36 animate-pulse rounded-2xl bg-elevated" />
                  </div>
                ) : preview ? (
                  <>
                    <div className="rounded-2xl border border-hairline bg-canvas p-4 space-y-2.5">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <h3 className="text-sm font-bold text-ink">
                          {preview.title}
                        </h3>
                        <span className="inline-flex items-center gap-1 rounded-full bg-elevated px-2.5 py-0.5 font-mono text-[11px] text-ink-secondary">
                          <Clock className="h-3 w-3 text-accent" />
                          ~{preview.estimatedMinutes} min
                        </span>
                      </div>
                      <p className="text-xs leading-relaxed text-ink-secondary">
                        {preview.aiRationale}
                      </p>

                      <div className="flex flex-wrap gap-1.5 pt-1">
                        {preview.targetMuscleGroups.map((m) => (
                          <span
                            key={m}
                            className="rounded-full bg-accent-soft px-2.5 py-0.5 text-[11px] font-semibold text-accent"
                          >
                            {m}
                          </span>
                        ))}
                      </div>

                      {preview.protectedMuscleGroups.length > 0 && (
                        <p className="flex items-center gap-1.5 pt-1 text-[11px] text-ink-muted">
                          <ShieldCheck className="h-3.5 w-3.5 shrink-0 text-[#22C55E]" />
                          <span>
                            {language === "en"
                              ? `Resting today: ${preview.protectedMuscleGroups.join(", ")}`
                              : `Poupados para recuperação: ${preview.protectedMuscleGroups.join(", ")}`}
                          </span>
                        </p>
                      )}
                    </div>

                    <div className="flex items-center gap-2 rounded-2xl bg-[#F59E0B]/10 px-3.5 py-2.5 text-xs text-[#B45309] dark:text-[#FBBF24]">
                      <Flame className="h-4 w-4 shrink-0 fill-current" />
                      <span className="font-medium">
                        {language === "en"
                          ? "Completing this workout adds +1 to your day streak and can be shared."
                          : "Concluir este treino soma +1 na sua sequência de dias e pode ser compartilhado."}
                      </span>
                    </div>

                    <div className="space-y-2">
                      <p className="text-xs font-semibold text-ink-muted">
                        {language === "en"
                          ? `Exercises (${preview.items.length})`
                          : `Exercícios (${preview.items.length})`}
                      </p>
                      <ul className="divide-y divide-hairline rounded-2xl border border-hairline bg-canvas">
                        {preview.items.map((item, idx) => (
                          <li
                            key={item.id}
                            className="flex items-center justify-between gap-3 px-3.5 py-2.5"
                          >
                            <div className="min-w-0">
                              <p className="truncate text-xs font-semibold text-ink">
                                {idx + 1}.{" "}
                                {pickExerciseName(item.exercise, language)}
                              </p>
                              <p className="mt-0.5 font-mono text-[11px] text-ink-muted">
                                {item.setsCount} × {item.repsTarget} ·{" "}
                                {formatSeconds(item.restSeconds)}
                              </p>
                            </div>
                          </li>
                        ))}
                      </ul>
                    </div>
                  </>
                ) : null}
              </>
            )}
          </div>

          {mode === "CUSTOM" && (
            <footer className="grid grid-cols-2 gap-2.5 border-t border-hairline p-4 pb-[calc(1rem+env(safe-area-inset-bottom))] sm:pb-4">
              <button
                type="button"
                onClick={onClose}
                className="btn-secondary min-h-[44px] text-xs"
              >
                {language === "en" ? "Cancel" : "Cancelar"}
              </button>
              <button
                type="button"
                disabled={creatingAi || loadingAi || !preview}
                onClick={() => void handleCreateCustom()}
                className="btn-primary min-h-[44px] text-xs"
              >
                {creatingAi ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <CheckCircle2 className="h-4 w-4" />
                )}
                <span>
                  {creatingAi
                    ? language === "en"
                      ? "Creating..."
                      : "Montando..."
                    : language === "en"
                      ? "Start workout"
                      : "Começar treino"}
                </span>
              </button>
            </footer>
          )}
        </div>
      </div>
    </ModalPortal>
  );
}
