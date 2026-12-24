"use client";

import React, { useMemo } from "react";
import { Camera, CheckCircle2, Flame, Share2, Trophy, X } from "lucide-react";
import { ModalPortal } from "@/components/ModalPortal";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import type { DailyWorkoutView, WeightUnit } from "@/lib/api/types";
import { formatDurationVerbose, formatVolume } from "@/lib/format";

interface WorkoutCelebrationModalProps {
  open: boolean;
  workout: DailyWorkoutView | null;
  weightUnit: WeightUnit;
  onClose: () => void;
  onShare: () => void;
  onPostToFriends?: () => void;
}

export function WorkoutCelebrationModal({
  open,
  workout,
  weightUnit,
  onClose,
  onShare,
  onPostToFriends,
}: WorkoutCelebrationModalProps) {
  const { language } = useLanguage();
  useBodyScrollLock(open);

  const stats = useMemo(() => {
    if (!workout) {
      return { totalVolume: 0, totalSets: 0, exercisesDone: 0 };
    }
    let totalVolume = 0;
    const exerciseIds = new Set<string>();
    for (const s of workout.completedSets) {
      exerciseIds.add(s.exerciseId);
      if (s.weightUsed != null && s.repsCompleted != null) {
        totalVolume += s.weightUsed * s.repsCompleted;
      }
    }
    return {
      totalVolume,
      totalSets: workout.completedSets.length,
      exercisesDone: exerciseIds.size,
    };
  }, [workout]);

  if (!open || !workout) return null;

  const isEn = language === "en";
  const isEs = language === "es";

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/70 p-0 backdrop-blur-sm sm:items-center sm:p-4"
        onClick={onClose}
      >
        <div
          role="dialog"
          aria-modal="true"
          className="relative w-full max-w-md overflow-hidden rounded-t-3xl border border-hairline-strong bg-surface p-5 pb-[calc(1.25rem+env(safe-area-inset-bottom))] shadow-2xl sm:rounded-3xl sm:pb-5"
          onClick={(e) => e.stopPropagation()}
        >
          <button
            type="button"
            onClick={onClose}
            aria-label="Fechar"
            className="absolute right-4 top-4 flex h-8 w-8 items-center justify-center rounded-xl border border-hairline bg-elevated text-ink-muted hover:text-ink"
          >
            <X className="h-4 w-4" />
          </button>

          <div className="flex flex-col items-center text-center pt-2">
            <div className="flex h-16 w-16 items-center justify-center rounded-2xl border border-accent-border bg-accent-soft text-accent shadow-inner">
              <Trophy className="h-8 w-8" strokeWidth={2} />
            </div>

            <p className="mt-3 lab-eyebrow text-accent">
              {isEn
                ? "WORKOUT COMPLETED"
                : isEs
                  ? "ENTRENO COMPLETADO"
                  : "TREINO CONCLUÍDO"}
            </p>
            <h2 className="lab-heading mt-1 text-2xl text-ink">
              {isEn
                ? "Great session!"
                : isEs
                  ? "¡Excelente sesión!"
                  : "Excelente treino!"}
            </h2>
            {workout.splitDayName && (
              <p className="mt-0.5 text-xs text-ink-secondary">
                {workout.splitDayName}
              </p>
            )}

            {(workout.currentStreakDays ?? 0) > 0 && (
              <div className="mt-3 inline-flex items-center gap-1.5 rounded-full border border-[#F97316]/45 bg-[#F97316]/15 px-3 py-1 font-mono text-xs font-extrabold text-[#EA580C] dark:text-[#FB923C]">
                <Flame className="h-3.5 w-3.5 fill-current" />
                <span>
                  {workout.currentStreakDays}{" "}
                  {isEn
                    ? "day streak"
                    : isEs
                      ? "días seguidos"
                      : workout.currentStreakDays === 1
                        ? "dia de sequência"
                        : "dias de sequência"}
                </span>
              </div>
            )}
          </div>

          <div className="mt-5 grid grid-cols-3 gap-2">
            <div className="rounded-2xl border border-hairline bg-canvas p-3 text-center">
              <p className="lab-eyebrow">
                {isEn ? "Sets" : isEs ? "Series" : "Séries"}
              </p>
              <p className="mt-1 font-mono text-lg font-bold text-ink tabular-nums">
                {stats.totalSets}
              </p>
            </div>
            <div className="rounded-2xl border border-hairline bg-canvas p-3 text-center">
              <p className="lab-eyebrow">
                {isEn ? "Volume" : isEs ? "Volumen" : "Volume"}
              </p>
              <p className="mt-1 font-mono text-lg font-bold text-accent tabular-nums">
                {stats.totalVolume > 0
                  ? formatVolume(stats.totalVolume, weightUnit, language)
                  : "—"}
              </p>
            </div>
            <div className="rounded-2xl border border-hairline bg-canvas p-3 text-center">
              <p className="lab-eyebrow">
                {isEn ? "Time" : isEs ? "Tiempo" : "Tempo"}
              </p>
              <p className="mt-1 font-mono text-sm font-bold text-ink tabular-nums leading-7">
                {workout.durationSeconds
                  ? formatDurationVerbose(workout.durationSeconds)
                  : `${stats.exercisesDone} ex`}
              </p>
            </div>
          </div>

          <div className="mt-5 flex flex-col gap-2">
            {onPostToFriends && (
              <button
                type="button"
                onClick={() => {
                  onClose();
                  onPostToFriends();
                }}
                className="btn-primary min-h-[46px] w-full text-xs"
              >
                <Camera className="h-4 w-4" strokeWidth={2} />
                <span>
                  {isEn
                    ? "Post photo to Friends"
                    : isEs
                      ? "Publicar foto en Amigos"
                      : "Postar foto nos Amigos"}
                </span>
              </button>
            )}
            <div className="flex flex-col gap-2 sm:flex-row">
              <button
                type="button"
                onClick={() => {
                  onClose();
                  onShare();
                }}
                className={`${onPostToFriends ? "btn-secondary" : "btn-primary"} min-h-[44px] flex-1 text-xs`}
              >
                <Share2 className="h-4 w-4" strokeWidth={2} />
                <span>
                  {isEn
                    ? "Share Summary"
                    : isEs
                      ? "Compartir Resumen"
                      : "Compartilhar Resumo"}
                </span>
              </button>
              <button
                type="button"
                onClick={onClose}
                className="btn-secondary min-h-[44px] px-5 text-xs"
              >
                <CheckCircle2 className="h-4 w-4" strokeWidth={2} />
                <span>{isEn ? "Done" : isEs ? "Listo" : "Fechar"}</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    </ModalPortal>
  );
}
