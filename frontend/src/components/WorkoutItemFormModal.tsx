"use client";

import React, { useEffect, useMemo, useState } from "react";
import { Flame, Gauge, X } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { catalogApi } from "@/lib/api/endpoints";
import type {
  ExerciseSummary,
  SetMode,
  SetTechniqueProfile,
  TrainingTechnique,
  WeightUnit,
  WorkoutItemRequest,
  WorkoutItemView,
} from "@/lib/api/types";
import {
  ALL_TRAINING_TECHNIQUES,
  decodeCadence,
  formatBodyPart,
  formatSetMode,
  formatTargetMuscle,
  formatTechnique,
  formatTechniqueCategory,
  formatTimeEfficiency,
  pickExerciseName,
  TECHNIQUE_CATEGORY_ORDER,
  WEIGHT_UNIT_LABELS,
} from "@/lib/format";
import { AppSelect } from "./AppSelect";
import { ErrorBanner } from "./ErrorBanner";
import { ExerciseMedia } from "./ExerciseMedia";
import { ModalPortal } from "./ModalPortal";

const ALL_SET_MODES: SetMode[] = [
  "STANDARD",
  "CLUSTER",
  "REST_PAUSE",
  "DROPSET",
  "EMOM",
  "AMRAP",
  "CUSTOM",
];

interface WorkoutItemFormModalProps {
  open: boolean;
  mode: "create" | "edit";
  exercise: ExerciseSummary | WorkoutItemView["exercise"] | null;
  initialItem?: WorkoutItemView | null;
  weightUnit: WeightUnit;
  submitting: boolean;
  error: unknown;
  onClose: () => void;
  onChangeExercise?: () => void;
  onSubmit: (payload: WorkoutItemRequest) => Promise<void>;
}

export function WorkoutItemFormModal({
  open,
  mode,
  exercise,
  initialItem,
  weightUnit,
  submitting,
  error,
  onClose,
  onChangeExercise,
  onSubmit,
}: WorkoutItemFormModalProps) {
  const { language, t } = useLanguage();
  const [techniques, setTechniques] = useState<SetTechniqueProfile[]>([]);
  const [trainingTechnique, setTrainingTechnique] =
    useState<TrainingTechnique>("STRAIGHT_SETS");
  const [setMode, setSetMode] = useState<SetMode>("STANDARD");
  const [setsCount, setSetsCount] = useState("4");
  const [repsTarget, setRepsTarget] = useState("8-12");
  const [restSeconds, setRestSeconds] = useState("90");
  const [workSeconds, setWorkSeconds] = useState("");
  const [intraRestSeconds, setIntraRestSeconds] = useState("");
  const [clustersPerSet, setClustersPerSet] = useState("");
  const [cadence, setCadence] = useState("");
  const [supersetGroup, setSupersetGroup] = useState("");
  const [targetWeight, setTargetWeight] = useState("");
  const [notes, setNotes] = useState("");
  const [localError, setLocalError] = useState<string | null>(null);

  useBodyScrollLock(open);

  useEffect(() => {
    if (!open) return;
    let active = true;
    catalogApi
      .getTechniques(language)
      .then((list) => {
        if (active) setTechniques(list);
      })
      .catch(() => {
        // Fallback to static enum labels if catalog temporarily unavailable
      });
    return () => {
      active = false;
    };
  }, [open, language]);

  const techniqueByCode = useMemo(() => {
    const map = new Map<TrainingTechnique, SetTechniqueProfile>();
    for (const tech of techniques) {
      map.set(tech.code, tech);
    }
    return map;
  }, [techniques]);

  const groupedTechniques = useMemo(() => {
    const groups = new Map<string, SetTechniqueProfile[]>();
    for (const cat of TECHNIQUE_CATEGORY_ORDER) {
      groups.set(cat, []);
    }
    for (const tech of techniques) {
      const arr = groups.get(tech.category) ?? [];
      arr.push(tech);
      groups.set(tech.category, arr);
    }
    return groups;
  }, [techniques]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  useEffect(() => {
    if (!open) return;
    setLocalError(null);
    if (mode === "edit" && initialItem) {
      setTrainingTechnique(initialItem.trainingTechnique ?? "STRAIGHT_SETS");
      setSetMode(initialItem.setMode);
      setSetsCount(String(initialItem.setsCount));
      setRepsTarget(initialItem.repsTarget);
      setRestSeconds(String(initialItem.restSeconds));
      setWorkSeconds(
        initialItem.workSeconds != null ? String(initialItem.workSeconds) : ""
      );
      setIntraRestSeconds(
        initialItem.intraRestSeconds != null
          ? String(initialItem.intraRestSeconds)
          : ""
      );
      setClustersPerSet(
        initialItem.clustersPerSet != null
          ? String(initialItem.clustersPerSet)
          : ""
      );
      setCadence(initialItem.cadence ?? "");
      setSupersetGroup(initialItem.supersetGroup ?? "");
      setTargetWeight(
        initialItem.targetWeight != null ? String(initialItem.targetWeight) : ""
      );
      setNotes(initialItem.notes ?? "");
    } else {
      setTrainingTechnique("STRAIGHT_SETS");
      setSetMode("STANDARD");
      setSetsCount("4");
      setRepsTarget("8-12");
      setRestSeconds("90");
      setWorkSeconds("");
      setIntraRestSeconds("");
      setClustersPerSet("");
      setCadence("");
      setSupersetGroup("");
      setTargetWeight("");
      setNotes("");
    }
  }, [open, mode, initialItem]);

  const handleTechniqueChange = (nextCode: TrainingTechnique) => {
    setTrainingTechnique(nextCode);
    setLocalError(null);
    const profile = techniqueByCode.get(nextCode);
    if (!profile) return;

    setSetMode(profile.timerMode);
    setSetsCount(String(profile.defaultSets));
    setRepsTarget(profile.defaultReps);
    setRestSeconds(String(profile.defaultRestSeconds));
    setIntraRestSeconds(
      profile.defaultIntraRestSeconds != null
        ? String(profile.defaultIntraRestSeconds)
        : ""
    );
    setClustersPerSet(
      profile.defaultClustersPerSet != null
        ? String(profile.defaultClustersPerSet)
        : ""
    );
    setWorkSeconds(
      profile.defaultWorkSeconds != null
        ? String(profile.defaultWorkSeconds)
        : ""
    );
    setCadence(profile.defaultCadence ?? "");
  };

  const handleSetModeChange = (nextMode: SetMode) => {
    setSetMode(nextMode);
    setLocalError(null);
    if (nextMode === "CLUSTER") {
      if (!clustersPerSet) setClustersPerSet("3");
      if (!intraRestSeconds) setIntraRestSeconds("15");
    } else if (nextMode === "DROPSET") {
      if (!clustersPerSet) setClustersPerSet("2");
    } else if (nextMode === "REST_PAUSE") {
      if (!intraRestSeconds) setIntraRestSeconds("20");
    } else if (nextMode === "EMOM" || nextMode === "AMRAP") {
      if (!workSeconds) setWorkSeconds("60");
    }
  };

  if (!open || !exercise) return null;

  const activeProfile = techniqueByCode.get(trainingTechnique) ?? null;
  const requiresClusters = setMode === "CLUSTER";
  const requiresIntraRest = setMode === "CLUSTER" || setMode === "REST_PAUSE";
  const requiresWorkSeconds = setMode === "EMOM" || setMode === "AMRAP";
  const showWorkSeconds = requiresWorkSeconds || setMode === "CUSTOM";
  const showIntraRest =
    requiresIntraRest || setMode === "CUSTOM" || setMode === "DROPSET";
  const showClusters =
    requiresClusters || setMode === "CUSTOM" || setMode === "DROPSET";
  const unitLabel = WEIGHT_UNIT_LABELS[weightUnit];
  const cadenceHint = decodeCadence(cadence, language);
  const exerciseName = pickExerciseName(exercise, language);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);

    const parsedSets = Number.parseInt(setsCount, 10);
    const parsedRest = Number.parseInt(restSeconds, 10);
    const parsedWork =
      workSeconds.trim() !== "" ? Number.parseInt(workSeconds, 10) : null;
    const parsedIntra =
      intraRestSeconds.trim() !== ""
        ? Number.parseInt(intraRestSeconds, 10)
        : null;
    const parsedClusters =
      clustersPerSet.trim() !== ""
        ? Number.parseInt(clustersPerSet, 10)
        : null;
    const parsedWeight =
      targetWeight.trim() !== ""
        ? Number.parseFloat(targetWeight.replace(",", "."))
        : null;

    if (!repsTarget.trim()) {
      setLocalError(t("itemForm.errReps"));
      return;
    }

    if (
      requiresClusters &&
      (!parsedClusters || parsedClusters < 2 || parsedClusters > 10)
    ) {
      setLocalError(t("itemForm.errClusters"));
      return;
    }

    if (
      showClusters &&
      parsedClusters !== null &&
      (!Number.isFinite(parsedClusters) ||
        parsedClusters < 2 ||
        parsedClusters > 10)
    ) {
      setLocalError(
        setMode === "DROPSET"
          ? t("itemForm.errDrops")
          : t("itemForm.errClusters")
      );
      return;
    }

    if (
      requiresIntraRest &&
      (!parsedIntra || parsedIntra < 5 || parsedIntra > 300)
    ) {
      setLocalError(t("itemForm.errIntra"));
      return;
    }

    if (
      showIntraRest &&
      parsedIntra !== null &&
      (!Number.isFinite(parsedIntra) || parsedIntra < 5 || parsedIntra > 300)
    ) {
      setLocalError(t("itemForm.errIntra"));
      return;
    }

    if (
      requiresWorkSeconds &&
      (!parsedWork || parsedWork < 5 || parsedWork > 3600)
    ) {
      setLocalError(t("itemForm.errWork"));
      return;
    }

    if (
      showWorkSeconds &&
      parsedWork !== null &&
      (!Number.isFinite(parsedWork) || parsedWork < 5 || parsedWork > 3600)
    ) {
      setLocalError(t("itemForm.errWork"));
      return;
    }

    await onSubmit({
      exerciseId: exercise.id,
      setMode,
      trainingTechnique,
      cadence: cadence.trim() || null,
      supersetGroup: supersetGroup.trim() || null,
      setsCount: Number.isFinite(parsedSets) ? parsedSets : 3,
      repsTarget: repsTarget.trim(),
      workSeconds: showWorkSeconds ? parsedWork : null,
      restSeconds: Number.isFinite(parsedRest) ? parsedRest : 60,
      intraRestSeconds: showIntraRest ? parsedIntra : null,
      clustersPerSet: showClusters ? parsedClusters : null,
      targetWeight: Number.isFinite(parsedWeight) ? parsedWeight : null,
      notes: notes.trim() || null,
    });
  };

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={
          mode === "create" ? t("itemForm.createTitle") : t("itemForm.editTitle")
        }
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
            <p className="lab-eyebrow text-accent">{t("itemForm.eyebrow")}</p>
            <h2 className="lab-heading mt-0.5 text-xl">
              {mode === "create"
                ? t("itemForm.createTitle")
                : t("itemForm.editTitle")}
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

        <form
          onSubmit={handleSubmit}
          className="flex-1 space-y-4 overflow-y-auto px-5 py-4"
        >
          {/* Selected Exercise Header */}
          <div className="flex items-center justify-between gap-3 rounded-xl border border-hairline bg-canvas p-3">
            <div className="flex min-w-0 items-center gap-3">
              <ExerciseMedia
                src={exercise.mediaUrl}
                alt={exerciseName}
                size="sm"
              />
              <div className="min-w-0">
                <p className="truncate text-sm font-bold text-ink">
                  {exerciseName}
                </p>
                <p className="truncate text-xs text-ink-muted">
                  {formatBodyPart(exercise.bodyPart, language)} ·{" "}
                  {formatTargetMuscle(exercise.targetMuscle, language)}
                </p>
              </div>
            </div>
            {onChangeExercise && (
              <button
                type="button"
                onClick={onChangeExercise}
                className="btn-secondary shrink-0 px-2.5 py-1 text-xs"
              >
                {t("common.change")}
              </button>
            )}
          </div>

          {localError && (
            <div
              role="alert"
              className="rounded-xl border border-[#FCA5A5] border-l-[3px] border-l-accent bg-[#FEF2F2] px-3.5 py-2.5 text-xs font-semibold text-[#991B1B] dark:border-[#591D23] dark:border-l-accent dark:bg-[#2A1215] dark:text-[#FCA5A5]"
            >
              {localError}
            </div>
          )}
          <ErrorBanner error={error} />

          {/* Scientific Technique Selector */}
          <div className="space-y-2">
            <label
              htmlFor="item-training-technique"
              className="block lab-eyebrow text-accent"
            >
              {t("itemForm.techniqueLabel")}
            </label>
            <AppSelect
              id="item-training-technique"
              title={t("itemForm.techniqueLabel")}
              value={trainingTechnique}
              onChange={(val) =>
                handleTechniqueChange(val as TrainingTechnique)
              }
              searchable
              groups={
                techniques.length > 0
                  ? TECHNIQUE_CATEGORY_ORDER.map((cat) => ({
                      label: formatTechniqueCategory(cat, language),
                      options: (groupedTechniques.get(cat) ?? []).map((tech) => ({
                        value: tech.code,
                        label: tech.namePt,
                        description: tech.purposePt,
                      })),
                    })).filter((g) => g.options.length > 0)
                  : undefined
              }
              options={
                techniques.length === 0
                  ? ALL_TRAINING_TECHNIQUES.map((code) => ({
                      value: code,
                      label: formatTechnique(code, language),
                    }))
                  : undefined
              }
            />

            {activeProfile && (
              <div className="space-y-2 rounded-xl border border-hairline-strong border-l-2 border-l-accent bg-canvas p-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-[10px] font-bold uppercase tracking-widest text-ink-muted">
                    {formatTechniqueCategory(activeProfile.category, language)}
                  </span>
                  <div className="flex items-center gap-2">
                    <span className="inline-flex items-center gap-1 rounded-xl border border-hairline bg-elevated px-2 py-0.5 font-mono text-[10px] font-bold text-ink">
                      <Flame className="h-3 w-3 text-accent" />
                      {t("itemForm.fatigue", {
                        cost: activeProfile.fatigueCost,
                      })}
                    </span>
                    <span className="inline-flex items-center gap-1 rounded-xl border border-hairline bg-elevated px-2 py-0.5 text-[10px] font-bold uppercase text-ink-secondary">
                      <Gauge className="h-3 w-3 text-ink-muted" />
                      {formatTimeEfficiency(
                        activeProfile.timeEfficiency,
                        language
                      )}
                    </span>
                  </div>
                </div>
                <p className="text-xs leading-relaxed text-ink">
                  <span className="font-bold">{t("itemForm.howItWorks")}</span>{" "}
                  {activeProfile.howItWorksPt}
                </p>
                <p className="text-xs leading-relaxed text-ink-secondary">
                  <span className="font-semibold text-ink">
                    {t("itemForm.purpose")}
                  </span>{" "}
                  {activeProfile.purposePt}
                </p>
              </div>
            )}
          </div>

          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
            <div>
              <label
                htmlFor="item-set-mode"
                className="mb-1 block lab-eyebrow text-ink-secondary"
              >
                {t("itemForm.timerMode")}
              </label>
              <AppSelect
                id="item-set-mode"
                title={t("itemForm.timerMode")}
                value={setMode}
                onChange={(val) => handleSetModeChange(val as SetMode)}
                triggerSize="sm"
                options={ALL_SET_MODES.map((m) => ({
                  value: m,
                  label: formatSetMode(m, language),
                }))}
              />
            </div>

            <div>
              <label
                htmlFor="item-sets-count"
                className="mb-1 block lab-eyebrow text-ink-secondary"
              >
                {t("itemForm.setsRange")}
              </label>
              <input
                id="item-sets-count"
                type="number"
                required
                min={1}
                max={30}
                value={setsCount}
                onChange={(e) => setSetsCount(e.target.value)}
                className="editorial-input font-mono tabular-nums"
              />
            </div>

            <div>
              <label
                htmlFor="item-reps-target"
                className="mb-1 block lab-eyebrow text-ink-secondary"
              >
                {t("itemForm.repsTarget")}
              </label>
              <input
                id="item-reps-target"
                type="text"
                required
                maxLength={30}
                value={repsTarget}
                onChange={(e) => setRepsTarget(e.target.value)}
                placeholder={t("itemForm.repsPlaceholder")}
                className="editorial-input font-mono tabular-nums"
              />
            </div>

            <div>
              <label
                htmlFor="item-rest-seconds"
                className="mb-1 block lab-eyebrow text-ink-secondary"
              >
                {t("itemForm.restSec")}
              </label>
              <input
                id="item-rest-seconds"
                type="number"
                required
                min={0}
                max={1800}
                value={restSeconds}
                onChange={(e) => setRestSeconds(e.target.value)}
                className="editorial-input font-mono tabular-nums"
              />
            </div>

            <div>
              <label
                htmlFor="item-cadence"
                className="mb-1 block lab-eyebrow text-ink-secondary"
              >
                {t("itemForm.cadenceOpt")}
              </label>
              <input
                id="item-cadence"
                type="text"
                maxLength={20}
                value={cadence}
                onChange={(e) => setCadence(e.target.value)}
                placeholder="3-1-1-0"
                className="editorial-input font-mono tabular-nums"
              />
            </div>

            <div>
              <label
                htmlFor="item-superset-group"
                className="mb-1 block lab-eyebrow text-ink-secondary"
              >
                {t("itemForm.supersetGroup")}
              </label>
              <input
                id="item-superset-group"
                type="text"
                maxLength={20}
                value={supersetGroup}
                onChange={(e) => setSupersetGroup(e.target.value)}
                placeholder="A1, A2"
                className="editorial-input font-mono"
              />
            </div>

            <div>
              <label
                htmlFor="item-target-weight"
                className="mb-1 block lab-eyebrow text-ink-secondary"
              >
                {t("itemForm.targetWeight", { unit: unitLabel })}
              </label>
              <input
                id="item-target-weight"
                type="number"
                min={0}
                max={9999.99}
                step="0.01"
                value={targetWeight}
                onChange={(e) => setTargetWeight(e.target.value)}
                placeholder={t("common.free")}
                className="editorial-input font-mono tabular-nums"
              />
            </div>

            {showWorkSeconds && (
              <div>
                <label
                  htmlFor="item-work-seconds"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("itemForm.workSec")}
                  {requiresWorkSeconds ? " *" : ""}
                </label>
                <input
                  id="item-work-seconds"
                  type="number"
                  required={requiresWorkSeconds}
                  min={5}
                  max={3600}
                  value={workSeconds}
                  onChange={(e) => setWorkSeconds(e.target.value)}
                  placeholder="60"
                  className="editorial-input font-mono tabular-nums"
                />
              </div>
            )}

            {showClusters && (
              <div>
                <label
                  htmlFor="item-clusters-per-set"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {setMode === "DROPSET"
                    ? t("itemForm.dropsRange")
                    : t("itemForm.blocksRange")}
                  {requiresClusters ? " *" : ""}
                </label>
                <input
                  id="item-clusters-per-set"
                  type="number"
                  required={requiresClusters}
                  min={2}
                  max={10}
                  value={clustersPerSet}
                  onChange={(e) => setClustersPerSet(e.target.value)}
                  placeholder={setMode === "DROPSET" ? "2" : "3"}
                  className="editorial-input font-mono tabular-nums"
                />
              </div>
            )}

            {showIntraRest && (
              <div>
                <label
                  htmlFor="item-intra-rest"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("itemForm.intraRestSec")}
                  {requiresIntraRest ? " *" : ""}
                </label>
                <input
                  id="item-intra-rest"
                  type="number"
                  required={requiresIntraRest}
                  min={5}
                  max={300}
                  value={intraRestSeconds}
                  onChange={(e) => setIntraRestSeconds(e.target.value)}
                  placeholder="15"
                  className="editorial-input font-mono tabular-nums"
                />
              </div>
            )}
          </div>

          {cadenceHint && (
            <p className="rounded-xl border border-hairline bg-canvas px-3 py-1.5 font-mono text-[11px] text-ink-secondary">
              {t("itemForm.decodedCadence")}{" "}
              <span className="text-ink">{cadenceHint}</span>
            </p>
          )}

          <div>
            <label
              htmlFor="item-notes"
              className="mb-1 block lab-eyebrow text-ink-secondary"
            >
              {t("itemForm.notesLabel")}
            </label>
            <textarea
              id="item-notes"
              rows={2}
              maxLength={1000}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder={t("itemForm.notesPlaceholder")}
              className="editorial-input resize-none"
            />
          </div>

          <div className="flex items-center justify-end gap-2 border-t border-hairline pt-4">
            <button type="button" onClick={onClose} className="btn-secondary">
              {t("common.cancel")}
            </button>
            <button type="submit" disabled={submitting} className="btn-primary">
              {submitting
                ? t("common.saving")
                : mode === "create"
                  ? t("itemForm.addSubmit")
                  : t("itemForm.saveSubmit")}
            </button>
          </div>
        </form>
      </div>
    </div>
    </ModalPortal>
  );
}
