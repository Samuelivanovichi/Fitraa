"use client";

import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { ChevronLeft, ChevronRight, Search, X } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { exercisesApi } from "@/lib/api/endpoints";
import type {
  ExerciseFiltersResponse,
  ExercisePageResponse,
  ExerciseSummary,
} from "@/lib/api/types";
import {
  formatBodyPart,
  formatEquipment,
  formatTargetMuscle,
  pickExerciseName,
} from "@/lib/format";
import { LANGUAGE_META } from "@/lib/i18n/types";
import { AppSelect } from "./AppSelect";
import { ErrorBanner } from "./ErrorBanner";
import { ExerciseMedia } from "./ExerciseMedia";
import { ModalPortal } from "./ModalPortal";

const FALLBACK_FILTERS: ExerciseFiltersResponse = {
  bodyParts: [
    "back",
    "cardio",
    "chest",
    "lower arms",
    "lower legs",
    "neck",
    "shoulders",
    "upper arms",
    "upper legs",
    "waist",
  ],
  targetMuscles: [
    "abductors",
    "abs",
    "adductors",
    "biceps",
    "calves",
    "cardiovascular system",
    "delts",
    "forearms",
    "glutes",
    "hamstrings",
    "lats",
    "levator scapulae",
    "pectorals",
    "quads",
    "serratus anterior",
    "spine",
    "traps",
    "triceps",
    "upper back",
  ],
  equipments: [
    "assisted",
    "band",
    "barbell",
    "body weight",
    "bosu ball",
    "cable",
    "dumbbell",
    "elliptical machine",
    "ez barbell",
    "hammer",
    "kettlebell",
    "leverage machine",
    "medicine ball",
    "olympic barbell",
    "resistance band",
    "roller",
    "rope",
    "skierg machine",
    "sled machine",
    "smith machine",
    "stability ball",
    "stationary bike",
    "stepmill machine",
    "tire",
    "trap bar",
    "upper body ergometer",
    "weighted",
    "wheel roller",
  ],
};

interface ExercisePickerModalProps {
  open: boolean;
  onClose: () => void;
  onSelect: (exercise: ExerciseSummary) => void;
}

export function ExercisePickerModal({
  open,
  onClose,
  onSelect,
}: ExercisePickerModalProps) {
  const { language, t } = useLanguage();
  const locale = LANGUAGE_META[language].locale;

  const [name, setName] = useState("");
  const [bodyPart, setBodyPart] = useState("");
  const [targetMuscle, setTargetMuscle] = useState("");
  const [equipment, setEquipment] = useState("");
  const [page, setPage] = useState(0);
  const [data, setData] = useState<ExercisePageResponse | null>(null);
  const [filters, setFilters] =
    useState<ExerciseFiltersResponse>(FALLBACK_FILTERS);
  const [filtersLoaded, setFiltersLoaded] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const requestSeqRef = useRef(0);

  useBodyScrollLock(open);

  useEffect(() => {
    if (!open || filtersLoaded) return;
    let active = true;
    const loadFilters = async () => {
      try {
        const res = await exercisesApi.getFilters();
        if (!active) return;
        setFilters({
          bodyParts:
            res.bodyParts.length > 0 ? res.bodyParts : FALLBACK_FILTERS.bodyParts,
          targetMuscles:
            res.targetMuscles.length > 0
              ? res.targetMuscles
              : FALLBACK_FILTERS.targetMuscles,
          equipments:
            res.equipments.length > 0
              ? res.equipments
              : FALLBACK_FILTERS.equipments,
        });
        setFiltersLoaded(true);
      } catch {
        // Fallback lists remain active
      }
    };
    void loadFilters();
    return () => {
      active = false;
    };
  }, [open, filtersLoaded]);

  const loadExercises = useCallback(
    async (targetPage: number) => {
      const seq = ++requestSeqRef.current;
      setLoading(true);
      setError(null);
      try {
        const res = await exercisesApi.search({
          name: name.trim() || undefined,
          bodyPart: bodyPart || undefined,
          targetMuscle: targetMuscle || undefined,
          equipment: equipment || undefined,
          page: targetPage,
          size: 12,
        });
        if (seq !== requestSeqRef.current) return;
        setData(res);
      } catch (err) {
        if (seq !== requestSeqRef.current) return;
        setError(err);
      } finally {
        if (seq === requestSeqRef.current) {
          setLoading(false);
        }
      }
    },
    [name, bodyPart, targetMuscle, equipment]
  );

  useEffect(() => {
    if (!open) return;
    const timer = setTimeout(() => {
      void loadExercises(page);
    }, 220);
    return () => clearTimeout(timer);
  }, [open, page, loadExercises]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  const sortedBodyParts = useMemo(
    () =>
      [...filters.bodyParts].sort((a, b) =>
        formatBodyPart(a, language).localeCompare(
          formatBodyPart(b, language),
          locale
        )
      ),
    [filters.bodyParts, language, locale]
  );

  const sortedTargetMuscles = useMemo(
    () =>
      [...filters.targetMuscles].sort((a, b) =>
        formatTargetMuscle(a, language).localeCompare(
          formatTargetMuscle(b, language),
          locale
        )
      ),
    [filters.targetMuscles, language, locale]
  );

  const sortedEquipments = useMemo(
    () =>
      [...filters.equipments].sort((a, b) =>
        formatEquipment(a, language).localeCompare(
          formatEquipment(b, language),
          locale
        )
      ),
    [filters.equipments, language, locale]
  );

  if (!open) return null;

  const handleFilterChange =
    (setter: (value: string) => void) =>
    (e: React.ChangeEvent<HTMLInputElement>) => {
      setter(e.target.value);
      setPage(0);
    };

  const handleSelectFilterChange =
    (setter: (value: string) => void) => (val: string) => {
      setter(val);
      setPage(0);
    };

  const clearFilters = () => {
    setName("");
    setBodyPart("");
    setTargetMuscle("");
    setEquipment("");
    setPage(0);
  };

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={t("picker.title")}
        onClick={onClose}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-lg flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
            <div className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>
        <div className="flex items-center justify-between border-b border-hairline px-4 py-3.5 sm:px-5">
          <div>
            <p className="lab-eyebrow text-accent">{t("picker.eyebrow")}</p>
            <h2 className="lab-heading mt-0.5 text-xl">{t("picker.title")}</h2>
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

        {/* Filters */}
        <div className="border-b border-hairline bg-canvas px-4 py-3 sm:px-5">
          <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
            <div className="relative sm:col-span-2">
              <Search
                className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-ink-muted"
                strokeWidth={1.75}
              />
              <input
                id="picker-search-name"
                type="text"
                aria-label={t("picker.searchPlaceholder")}
                value={name}
                onChange={handleFilterChange(setName)}
                placeholder={t("picker.searchPlaceholder")}
                className="editorial-input pl-8"
              />
            </div>

            <AppSelect
              id="picker-filter-bodypart"
              title={t("picker.allBodyParts")}
              ariaLabel={t("picker.allBodyParts")}
              value={bodyPart}
              onChange={handleSelectFilterChange(setBodyPart)}
              triggerSize="sm"
              options={[
                { value: "", label: t("picker.allBodyParts") },
                ...sortedBodyParts.map((bp) => ({
                  value: bp,
                  label: formatBodyPart(bp, language),
                })),
              ]}
            />

            <AppSelect
              id="picker-filter-muscle"
              title={t("picker.allMuscles")}
              ariaLabel={t("picker.allMuscles")}
              value={targetMuscle}
              onChange={handleSelectFilterChange(setTargetMuscle)}
              triggerSize="sm"
              options={[
                { value: "", label: t("picker.allMuscles") },
                ...sortedTargetMuscles.map((muscle) => ({
                  value: muscle,
                  label: formatTargetMuscle(muscle, language),
                })),
              ]}
            />

            <AppSelect
              id="picker-filter-equipment"
              title={t("picker.allEquipments")}
              ariaLabel={t("picker.allEquipments")}
              value={equipment}
              onChange={handleSelectFilterChange(setEquipment)}
              triggerSize="sm"
              className="sm:col-span-2"
              options={[
                { value: "", label: t("picker.allEquipments") },
                ...sortedEquipments.map((eq) => ({
                  value: eq,
                  label: formatEquipment(eq, language),
                })),
              ]}
            />
          </div>

          {(name || bodyPart || targetMuscle || equipment) && (
            <div className="mt-2 flex justify-end">
              <button
                type="button"
                onClick={clearFilters}
                className="text-[11px] font-bold uppercase tracking-wider text-accent hover:text-accent-hover"
              >
                {t("picker.clearFilters")}
              </button>
            </div>
          )}
        </div>

        {/* Results */}
        <div className="flex-1 overflow-y-auto px-4 py-3 sm:px-5">
          <ErrorBanner error={error} className="mb-3" />

          {loading ? (
            <div className="flex items-center justify-center py-12 font-mono text-xs uppercase tracking-wider text-ink-muted">
              {t("picker.loading")}
            </div>
          ) : !data || data.content.length === 0 ? (
            <div className="rounded-xl border border-dashed border-hairline px-4 py-10 text-center text-sm text-ink-muted">
              {t("picker.empty")}
            </div>
          ) : (
            <ul className="divide-y divide-hairline rounded-xl border border-hairline">
              {data.content.map((exercise) => {
                const displayName = pickExerciseName(exercise, language);
                return (
                  <li
                    key={exercise.id}
                    className="flex items-center justify-between gap-3 px-3 py-2.5 transition-colors hover:bg-canvas"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <ExerciseMedia
                        src={exercise.mediaUrl}
                        alt={displayName}
                        size="sm"
                      />
                      <div className="min-w-0">
                        <p className="truncate text-sm font-bold text-ink">
                          {displayName}
                        </p>
                        <p className="truncate text-xs text-ink-muted">
                          {formatBodyPart(exercise.bodyPart, language)} ·{" "}
                          {formatTargetMuscle(exercise.targetMuscle, language)} ·{" "}
                          {formatEquipment(exercise.equipment, language)}
                        </p>
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => onSelect(exercise)}
                      className="btn-secondary min-h-[38px] shrink-0 px-3 py-1.5 text-xs"
                    >
                      {t("common.select")}
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>

        {/* Pagination Footer */}
        <div className="flex items-center justify-between gap-2 border-t border-hairline bg-canvas px-4 py-3 text-xs text-ink-secondary sm:px-5">
          <span className="truncate font-mono text-[11px] tabular-nums">
            {data
              ? t("picker.pageInfo", {
                  total: data.totalElements.toLocaleString(locale),
                  page: data.totalPages === 0 ? 0 : data.page + 1,
                  pages: data.totalPages,
                })
              : "—"}
          </span>
          <div className="flex shrink-0 items-center gap-1.5">
            <button
              type="button"
              disabled={!data?.hasPrevious || loading}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="btn-secondary px-2.5 py-1.5 text-xs"
            >
              <ChevronLeft className="h-3.5 w-3.5" strokeWidth={2} />
              <span>{t("common.previous")}</span>
            </button>
            <button
              type="button"
              disabled={!data?.hasNext || loading}
              onClick={() => setPage((p) => p + 1)}
              className="btn-secondary px-2.5 py-1.5 text-xs"
            >
              <span>{t("common.next")}</span>
              <ChevronRight className="h-3.5 w-3.5" strokeWidth={2} />
            </button>
          </div>
        </div>
      </div>
    </div>
    </ModalPortal>
  );
}
