"use client";

import React, { useEffect, useState } from "react";
import { CheckCircle2, Download, Search, User, X } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { sharesApi } from "@/lib/api/endpoints";
import type {
  SharedWorkoutDetailView,
  WorkoutSplitDetailView,
} from "@/lib/api/types";
import {
  extractShareCode,
  formatSplitType,
  formatWeekdayShort,
  pickExerciseName,
} from "@/lib/format";
import { ErrorBanner } from "./ErrorBanner";
import { ModalPortal } from "./ModalPortal";
import { ExerciseMedia } from "./ExerciseMedia";
import { TechniqueBadge } from "./StatusBadge";

interface ImportRoutineModalProps {
  open: boolean;
  onClose: () => void;
  onImported?: (split: WorkoutSplitDetailView) => void;
}

export function ImportRoutineModal({
  open,
  onClose,
  onImported,
}: ImportRoutineModalProps) {
  const { language, t } = useLanguage();
  const [rawInput, setRawInput] = useState("");
  const [preview, setPreview] = useState<SharedWorkoutDetailView | null>(null);
  const [customName, setCustomName] = useState("");
  const [activate, setActivate] = useState(true);
  const [lookingUp, setLookingUp] = useState(false);
  const [importing, setImporting] = useState(false);
  const [localError, setLocalError] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  useBodyScrollLock(open);

  useEffect(() => {
    if (!open) return;
    setRawInput("");
    setPreview(null);
    setCustomName("");
    setActivate(true);
    setLocalError(null);
    setError(null);
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  const handleLookup = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    setError(null);
    const code = extractShareCode(rawInput);
    if (!code) {
      setLocalError(t("import.invalidCode"));
      return;
    }

    setLookingUp(true);
    try {
      const data = await sharesApi.getByCode(code);
      setPreview(data);
      setCustomName(data.splitName);
    } catch (err) {
      setPreview(null);
      setError(err);
    } finally {
      setLookingUp(false);
    }
  };

  const handleImport = async () => {
    if (!preview) return;
    setImporting(true);
    setError(null);
    try {
      const imported = await sharesApi.importByCode(preview.shareCode, {
        customName: customName.trim() || null,
        activate,
        calendarYear: activate ? new Date().getFullYear() : null,
      });
      onImported?.(imported);
      onClose();
    } catch (err) {
      setError(err);
    } finally {
      setImporting(false);
    }
  };

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={t("import.modalTitle")}
        onClick={onClose}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-lg flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
            <div className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>
        <div className="flex items-center justify-between border-b border-hairline px-5 py-4">
          <div>
            <p className="lab-eyebrow text-accent">{t("import.modalEyebrow")}</p>
            <h2 className="lab-heading mt-0.5 text-xl">
              {t("import.modalTitle")}
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label={t("common.close")}
            className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink"
          >
            <X className="h-5 w-5" strokeWidth={1.75} />
          </button>
        </div>

        <div className="flex-1 space-y-4 overflow-y-auto px-5 py-4">
          <form onSubmit={handleLookup} className="space-y-3">
            <div>
              <label
                htmlFor="import-code-input"
                className="mb-1.5 block lab-eyebrow text-ink-secondary"
              >
                {t("import.inputLabel")}
              </label>
              <div className="flex gap-2">
                <input
                  id="import-code-input"
                  type="text"
                  value={rawInput}
                  onChange={(e) => setRawInput(e.target.value)}
                  placeholder={t("import.inputPlaceholder")}
                  className="editorial-input font-mono text-xs"
                />
                <button
                  type="submit"
                  disabled={lookingUp || !rawInput.trim()}
                  className="btn-secondary shrink-0 px-3.5 text-xs"
                >
                  <Search className="h-4 w-4" strokeWidth={2} />
                  <span>
                    {lookingUp ? t("import.lookingUp") : t("import.lookupBtn")}
                  </span>
                </button>
              </div>
            </div>
          </form>

          {localError && (
            <div
              role="alert"
              className="rounded-xl border border-[#FCA5A5] border-l-[3px] border-l-accent bg-[#FEF2F2] px-3.5 py-2.5 text-xs font-semibold text-[#991B1B] dark:border-[#591D23] dark:border-l-accent dark:bg-[#2A1215] dark:text-[#FCA5A5]"
            >
              {localError}
            </div>
          )}
          <ErrorBanner error={error} />

          {preview && (
            <div className="space-y-4">
              <div className="rounded-xl border border-hairline-strong border-l-[3px] border-l-accent bg-canvas p-4 space-y-2">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="font-mono text-[11px] font-bold text-accent">
                      {preview.shareCode}
                    </p>
                    <h3 className="lab-heading mt-0.5 text-xl">
                      {preview.splitName}
                    </h3>
                  </div>
                  <span className="rounded-xl border border-hairline bg-elevated px-2 py-0.5 font-mono text-[10px] font-bold text-ink-secondary">
                    {preview.daysPerWeek}
                    {t("common.perWeek")}
                  </span>
                </div>
                <div className="flex flex-wrap items-center gap-3 text-xs text-ink-muted">
                  <span className="inline-flex items-center gap-1">
                    <User className="h-3.5 w-3.5" />
                    {t("import.creatorBy", { name: preview.creatorDisplayName })}
                  </span>
                  <span>{formatSplitType(preview.splitType, language)}</span>
                </div>
              </div>

              {/* Compact days preview */}
              <div className="max-h-60 space-y-2 overflow-y-auto pr-0.5">
                {preview.days
                  .slice()
                  .sort((a, b) => a.dayOfWeek - b.dayOfWeek)
                  .map((day) => (
                    <div
                      key={day.dayOfWeek}
                      className="rounded-xl border border-hairline bg-canvas p-3"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-xs font-bold text-ink">
                          <span className="mr-1.5 font-mono text-accent">
                            {formatWeekdayShort(day.dayOfWeek, language)}
                          </span>
                          {day.name}
                        </span>
                        <span className="font-mono text-[10px] text-ink-muted">
                          {day.restDay
                            ? t("sharePage.restDay")
                            : `${day.items.length} ${t("common.exercises").toLowerCase()}`}
                        </span>
                      </div>
                      {!day.restDay && day.items.length > 0 && (
                        <ul className="mt-2 space-y-1.5">
                          {day.items.map((item, i) => (
                            <li
                              key={`${item.exerciseId}-${i}`}
                              className="flex items-center gap-2 text-xs"
                            >
                              <ExerciseMedia
                                src={item.exercise?.mediaUrl}
                                alt={pickExerciseName(item.exercise, language)}
                                size="sm"
                                className="!h-8 !w-8"
                              />
                              <div className="min-w-0 flex-1">
                                <p className="truncate font-semibold text-ink">
                                  {pickExerciseName(item.exercise, language)}
                                </p>
                                <p className="font-mono text-[10px] text-ink-muted">
                                  {item.setsCount} × {item.repsTarget}
                                </p>
                              </div>
                              <TechniqueBadge
                                technique={item.trainingTechnique}
                                fallbackMode={item.setMode}
                              />
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  ))}
              </div>

              <div>
                <label
                  htmlFor="import-custom-name"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("import.customNameLabel")}
                </label>
                <input
                  id="import-custom-name"
                  type="text"
                  maxLength={120}
                  value={customName}
                  onChange={(e) => setCustomName(e.target.value)}
                  className="editorial-input"
                />
              </div>

              <label className="flex cursor-pointer items-center gap-2.5 text-xs font-semibold text-ink">
                <input
                  type="checkbox"
                  checked={activate}
                  onChange={(e) => setActivate(e.target.checked)}
                  className="h-4 w-4 accent-accent"
                />
                <span>{t("import.activateCheckbox")}</span>
              </label>

              <button
                type="button"
                onClick={handleImport}
                disabled={importing}
                className="btn-primary min-h-[46px] w-full"
              >
                {importing ? (
                  <span>{t("import.importingBtn")}</span>
                ) : (
                  <>
                    {activate ? (
                      <CheckCircle2 className="h-4 w-4" strokeWidth={2} />
                    ) : (
                      <Download className="h-4 w-4" strokeWidth={2} />
                    )}
                    <span>{t("import.confirmBtn")}</span>
                  </>
                )}
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
    </ModalPortal>
  );
}
