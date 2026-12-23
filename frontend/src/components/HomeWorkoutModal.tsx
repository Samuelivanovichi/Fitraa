"use client";

import React, { useEffect, useState } from "react";
import { ArrowRight, CheckCircle2, Home, Info, Loader2, Sparkles, X } from "lucide-react";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ModalPortal } from "@/components/ModalPortal";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { workoutsApi } from "@/lib/api/endpoints";
import type { DailyWorkoutView, HomeSwapPreview } from "@/lib/api/types";
import { formatTargetMuscle } from "@/lib/format";

interface HomeWorkoutModalProps {
  open: boolean;
  logId: string | null;
  onClose: () => void;
  onActivated: (updated: DailyWorkoutView) => void;
}

export function HomeWorkoutModal({
  open,
  logId,
  onClose,
  onActivated,
}: HomeWorkoutModalProps) {
  const { language } = useLanguage();
  useBodyScrollLock(open);

  const [preview, setPreview] = useState<HomeSwapPreview | null>(null);
  const [loading, setLoading] = useState(false);
  const [activating, setActivating] = useState(false);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => {
    if (!open || !logId) return;
    let active = true;
    setLoading(true);
    setError(null);
    setPreview(null);
    workoutsApi
      .previewHomeMode(logId)
      .then((res) => {
        if (active) setPreview(res);
      })
      .catch((err) => {
        if (active) setError(err);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [open, logId]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onClose]);

  if (!open) return null;

  const handleActivate = async () => {
    if (!logId) return;
    setActivating(true);
    setError(null);
    try {
      const updated = await workoutsApi.activateHomeMode(logId);
      onActivated(updated);
      onClose();
    } catch (err) {
      setError(err);
    } finally {
      setActivating(false);
    }
  };

  const labels = {
    eyebrow:
      language === "en"
        ? "BODYWEIGHT ONLY"
        : language === "es"
          ? "PESO CORPORAL"
          : "PESO CORPORAL",
    title:
      language === "en"
        ? "Home Workout"
        : language === "es"
          ? "Entreno en Casa"
          : "Treino em Casa",
    whyTitle:
      language === "en"
        ? "Why use this"
        : language === "es"
          ? "Por qué usarlo"
          : "Por que usar",
    howTitle:
      language === "en"
        ? "How it works today"
        : language === "es"
          ? "Cómo funciona hoy"
          : "Como funciona hoje",
    swapsTitle:
      language === "en"
        ? "Today's swaps"
        : language === "es"
          ? "Cambios de hoy"
          : "Trocas para hoje",
    confirm:
      language === "en"
        ? "Switch to Home Workout"
        : language === "es"
          ? "Activar en Casa"
          : "Ativar Treino em Casa",
    activating:
      language === "en"
        ? "Activating..."
        : language === "es"
          ? "Activando..."
          : "Ativando...",
    cancel:
      language === "en" ? "Cancel" : language === "es" ? "Cancelar" : "Cancelar",
  };

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={labels.title}
        onClick={onClose}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-lg flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
            <div className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>
          <header className="flex items-start justify-between gap-3 border-b border-hairline px-5 py-4">
            <div className="flex items-start gap-3">
              <span className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-accent-border bg-accent-soft text-accent">
                <Home className="h-4 w-4" strokeWidth={2.2} />
              </span>
              <div>
                <p className="lab-eyebrow text-accent">{labels.eyebrow}</p>
                <h2 className="lab-heading mt-0.5 text-xl">{labels.title}</h2>
              </div>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label={labels.cancel}
              className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink"
            >
              <X className="h-5 w-5" />
            </button>
          </header>

          <div className="flex-1 space-y-4 overflow-y-auto px-5 py-4">
            <ErrorBanner error={error} />

            {loading ? (
              <div className="flex flex-col items-center justify-center gap-3 py-10 text-center">
                <Loader2 className="h-6 w-6 animate-spin text-accent" />
                <p className="text-xs text-ink-secondary">
                  {language === "en"
                    ? "Finding biomechanically equivalent bodyweight exercises..."
                    : "Buscando equivalentes calistênicos para sua ficha de hoje..."}
                </p>
              </div>
            ) : preview ? (
              <>
                {/* Why it exists + How it works */}
                <div className="space-y-2.5">
                  <div className="rounded-xl border border-accent-border bg-accent-soft/60 p-3.5 space-y-1">
                    <p className="inline-flex items-center gap-1.5 font-mono text-[10px] font-bold uppercase tracking-wider text-accent">
                      <Info className="h-3.5 w-3.5" />
                      <span>{labels.whyTitle}</span>
                    </p>
                    <p className="text-xs leading-relaxed text-ink">
                      {preview.whyItExists}
                    </p>
                  </div>

                  <div className="rounded-xl border border-hairline bg-canvas p-3.5 space-y-1">
                    <p className="inline-flex items-center gap-1.5 font-mono text-[10px] font-bold uppercase tracking-wider text-ink-muted">
                      <Sparkles className="h-3.5 w-3.5 text-accent" />
                      <span>{labels.howTitle}</span>
                    </p>
                    <p className="text-xs leading-relaxed text-ink-secondary">
                      {preview.howItWorks}
                    </p>
                  </div>
                </div>

                {/* Exercise Swap Preview */}
                <div className="space-y-2">
                  <h3 className="lab-eyebrow">{labels.swapsTitle}</h3>
                  <ul className="space-y-2">
                    {preview.swaps.map((sw, idx) => (
                      <li
                        key={`${sw.originalExerciseId}-${idx}`}
                        className="rounded-xl border border-hairline bg-canvas p-3 space-y-1.5"
                      >
                        <div className="flex flex-wrap items-center gap-1.5 text-xs">
                          <span className="text-ink-muted line-through">
                            {sw.originalExerciseName}
                          </span>
                          <ArrowRight className="h-3.5 w-3.5 shrink-0 text-accent" />
                          <span className="font-bold text-ink">
                            {sw.homeExerciseName}
                          </span>
                        </div>
                        <div className="flex flex-wrap items-center gap-2 font-mono text-[10px] text-ink-secondary tabular-nums">
                          <span className="rounded-lg border border-hairline bg-surface px-2 py-0.5 font-bold text-accent">
                            {sw.setsCount} × {sw.repsTarget}
                          </span>
                          <span>{sw.cadence}</span>
                          <span>· {formatTargetMuscle(sw.targetMuscle, language)}</span>
                        </div>
                      </li>
                    ))}
                  </ul>
                </div>
              </>
            ) : null}
          </div>

          <footer className="grid grid-cols-2 gap-2 border-t border-hairline bg-canvas px-5 py-3.5">
            <button
              type="button"
              onClick={onClose}
              disabled={activating}
              className="btn-secondary min-h-[44px] text-xs"
            >
              {labels.cancel}
            </button>
            <button
              type="button"
              onClick={() => void handleActivate()}
              disabled={loading || activating || !preview}
              className="btn-primary min-h-[44px] text-xs"
            >
              {activating ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <CheckCircle2 className="h-4 w-4" />
              )}
              <span>{activating ? labels.activating : labels.confirm}</span>
            </button>
          </footer>
        </div>
      </div>
    </ModalPortal>
  );
}
