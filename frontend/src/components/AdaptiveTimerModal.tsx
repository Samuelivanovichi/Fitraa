"use client";

import React, {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import {
  Check,
  CheckCircle2,
  FastForward,
  History,
  Lock,
  Minus,
  Pause,
  Play,
  Plus,
  RefreshCw,
  RotateCcw,
  SlidersHorizontal,
  Trash2,
  Trophy,
  Volume2,
  VolumeX,
  X,
} from "lucide-react";
import { triggerHaptic, useAppearance } from "@/contexts/AppearanceContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { useWakeLock } from "@/hooks/useWakeLock";
import { ConfirmModal } from "./ConfirmModal";
import { ModalPortal } from "./ModalPortal";
import { progressApi, workoutsApi } from "@/lib/api/endpoints";
import type {
  ExerciseProgressDetailResponse,
  InstantSetFeedback,
  RecordSetLogRequest,
  WeightUnit,
  WorkoutItemView,
  WorkoutSetLogView,
} from "@/lib/api/types";
import {
  formatDurationVerbose,
  formatSeconds,
  formatTechnique,
  pickExerciseName,
  WEIGHT_UNIT_LABELS,
} from "@/lib/format";
import {
  type AdaptiveTimerConfigPatch,
  type AdaptiveTimerState,
  type TimerEvent,
  type TimerPhase,
  adjustCurrentPhaseSeconds,
  advancePhase,
  computeWarmupRampSets,
  createConfigFromWorkoutItem,
  createInitialState,
  formatTimerClock,
  getBlockUnitLabel,
  getTechniquePhaseCue,
  getTimerSnapshot,
  isForcedTimedMode,
  pause,
  reset,
  resume,
  start,
  supportsIntraRestMode,
  tick,
  updateConfig,
} from "@/lib/timer/adaptiveTimerEngine";
import { timerSoundEngine } from "@/lib/timer/soundEngine";
import { ErrorBanner } from "./ErrorBanner";
import { LoadSafetyWarning } from "./LoadSafetyWarning";
import {
  ExerciseCoachCard,
  InstantFeedbackBanner,
} from "./ProgressionCoachBanner";
import { TechniqueBadge } from "./StatusBadge";

interface AdaptiveTimerModalProps {
  open: boolean;
  logId: string | null;
  item: WorkoutItemView | null;
  loggedSets: WorkoutSetLogView[];
  weightUnit: WeightUnit;
  defaultSoundEnabled: boolean;
  splitDayName?: string | null;
  onClose: () => void;
  onSetRecorded: (setLog: WorkoutSetLogView) => void;
  onSetDeleted: (setLogId: string) => void;
}

interface PendingSetCapture {
  id: string;
  setNumber: number;
  event: Extract<TimerEvent, { type: "SET_COMPLETED" }>;
  defaultWeight: string;
  defaultReps: string;
}

interface SetSubmissionValues {
  weightStr: string;
  repsStr: string;
  completedToEnd: boolean;
  rpe: number | null;
}

interface FailedSetSync {
  id: string;
  payload: RecordSetLogRequest;
  error: unknown;
}

const EFFORT_OPTIONS = [6, 7, 8, 9, 10];

function parseDefaultReps(repsTarget: string): string {
  const match = repsTarget.match(/\d+/);
  return match ? match[0] : "";
}

function parseOptionalWeight(raw: string): number | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const n = Number.parseFloat(trimmed.replace(",", "."));
  return Number.isFinite(n) ? n : null;
}

function clampRoundedInt(
  value: number | null | undefined,
  min: number,
  max: number
): number | null {
  if (value == null || !Number.isFinite(value)) return null;
  return Math.max(min, Math.min(max, Math.round(value)));
}

function sanitizeSetLogPayload(raw: RecordSetLogRequest): RecordSetLogRequest {
  const safeSetNumber = Math.max(
    1,
    Math.min(50, Math.round(raw.setNumber || 1))
  );
  const safeReps = clampRoundedInt(raw.repsCompleted, 0, 1000);
  const safeWeight =
    raw.weightUsed != null && Number.isFinite(raw.weightUsed)
      ? Math.round(Math.max(0, Math.min(9999.99, raw.weightUsed)) * 100) / 100
      : null;
  const safeWork = clampRoundedInt(raw.workSecondsActual, 0, 7200);
  const safeRest = clampRoundedInt(raw.restSecondsActual, 0, 7200);
  const safeIntra =
    raw.intraRestSecondsActual != null &&
    Number.isFinite(raw.intraRestSecondsActual) &&
    raw.intraRestSecondsActual > 0
      ? Math.max(0, Math.min(1800, Math.round(raw.intraRestSecondsActual)))
      : null;
  const safeClusters =
    raw.clustersCompleted != null &&
    Number.isFinite(raw.clustersCompleted) &&
    raw.clustersCompleted > 1
      ? Math.max(1, Math.min(50, Math.round(raw.clustersCompleted)))
      : null;
  const safeRpe = clampRoundedInt(raw.rpe, 1, 10);

  return {
    workoutItemId: raw.workoutItemId ?? null,
    exerciseId: raw.exerciseId,
    setNumber: safeSetNumber,
    setMode: raw.setMode ?? null,
    trainingTechnique: raw.trainingTechnique ?? "STRAIGHT_SETS",
    repsCompleted: safeReps,
    weightUsed: safeWeight,
    workSecondsActual: safeWork,
    restSecondsActual: safeRest,
    intraRestSecondsActual: safeIntra,
    clustersCompleted: safeClusters,
    completedToEnd: raw.completedToEnd ?? true,
    rpe: safeRpe,
    notes: raw.notes ? raw.notes.slice(0, 1000) : null,
  };
}

export function AdaptiveTimerModal({
  open,
  logId,
  item,
  loggedSets,
  weightUnit,
  defaultSoundEnabled,
  splitDayName,
  onClose,
  onSetRecorded,
  onSetDeleted,
}: AdaptiveTimerModalProps) {
  const { language, t } = useLanguage();
  const { soundProfile, trainingPrefs } = useAppearance();

  const initialConfig = useMemo(
    () =>
      item
        ? createConfigFromWorkoutItem(item, splitDayName)
        : createConfigFromWorkoutItem({
            setMode: "STANDARD",
            trainingTechnique: "STRAIGHT_SETS",
            setsCount: 3,
            workSeconds: 40,
            restSeconds: 60,
            intraRestSeconds: null,
            clustersPerSet: null,
          }),
    [item, splitDayName]
  );

  const [timerState, setTimerState] = useState<AdaptiveTimerState>(() =>
    createInitialState(initialConfig)
  );
  const [nowMs, setNowMs] = useState<number>(() => Date.now());
  const [muted, setMuted] = useState<boolean>(!defaultSoundEnabled);
  const [showConfig, setShowConfig] = useState<boolean>(false);

  // Previous exercise history & biomechanical load safety profile
  const [history, setHistory] =
    useState<ExerciseProgressDetailResponse | null>(null);
  const [loadingHistory, setLoadingHistory] = useState(false);

  // Live config drafts
  const [setsDraft, setSetsDraft] = useState<string>(
    String(initialConfig.setsCount)
  );
  const [workDraft, setWorkDraft] = useState<string>(
    String(initialConfig.workSeconds)
  );
  const [restDraft, setRestDraft] = useState<string>(
    String(initialConfig.restSeconds)
  );
  const [clustersDraft, setClustersDraft] = useState<string>(
    String(initialConfig.clustersPerSet)
  );
  const [intraRestDraft, setIntraRestDraft] = useState<string>(
    String(initialConfig.intraRestSeconds)
  );

  // Main screen configured working weight
  const [weightInput, setWeightInput] = useState<string>("");

  // Post-Set Pop-Up state (only visible when pendingCapture != null)
  const [pendingCapture, setPendingCapture] =
    useState<PendingSetCapture | null>(null);
  const [popupWeight, setPopupWeight] = useState<string>("");
  const [popupReps, setPopupReps] = useState<string>("");
  const [popupCompletedToEnd, setPopupCompletedToEnd] = useState<boolean>(true);
  const [popupRpe, setPopupRpe] = useState<number | null>(null);

  const [syncingCount, setSyncingCount] = useState<number>(0);
  const [failedSyncs, setFailedSyncs] = useState<FailedSetSync[]>([]);
  const [retryingId, setRetryingId] = useState<string | null>(null);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [deleteError, setDeleteError] = useState<unknown>(null);
  const [instantFeedback, setInstantFeedback] =
    useState<InstantSetFeedback | null>(null);
  const [warmupOpen, setWarmupOpen] = useState(false);
  const [completedWarmups, setCompletedWarmups] = useState<number[]>([]);

  const stateRef = useRef<AdaptiveTimerState>(timerState);
  const weightRef = useRef<string>(weightInput);
  const defaultRepsRef = useRef<string>("");
  const pendingCaptureRef = useRef<PendingSetCapture | null>(pendingCapture);
  const loggedSetsRef = useRef<WorkoutSetLogView[]>(loggedSets);
  const highestAllocatedSetRef = useRef<number>(0);
  const itemRef = useRef<WorkoutItemView | null>(item);
  const logIdRef = useRef<string | null>(logId);
  const defaultSoundEnabledRef = useRef<boolean>(defaultSoundEnabled);
  const lastUiNowUpdateRef = useRef<number>(0);

  stateRef.current = timerState;
  weightRef.current = weightInput;
  pendingCaptureRef.current = pendingCapture;
  loggedSetsRef.current = loggedSets;
  itemRef.current = item;
  logIdRef.current = logId;
  defaultSoundEnabledRef.current = defaultSoundEnabled;

  useBodyScrollLock(open);
  const wakeLock = useWakeLock(
    open && timerState.status === "RUNNING" && trainingPrefs.keepScreenAwake
  );

  useEffect(() => {
    timerSoundEngine.setMuted(muted);
  }, [muted]);

  useEffect(() => {
    timerSoundEngine.setProfile(soundProfile);
  }, [soundProfile]);

  useEffect(() => {
    setSetsDraft(String(timerState.config.setsCount));
    setWorkDraft(String(timerState.config.workSeconds));
    setRestDraft(String(timerState.config.restSeconds));
    setClustersDraft(String(timerState.config.clustersPerSet));
    setIntraRestDraft(String(timerState.config.intraRestSeconds));
  }, [
    timerState.config.setsCount,
    timerState.config.workSeconds,
    timerState.config.restSeconds,
    timerState.config.clustersPerSet,
    timerState.config.intraRestSeconds,
  ]);

  // Fetch exercise previous progress & load safety profile on open
  useEffect(() => {
    if (!open || !item) return;
    let active = true;
    setLoadingHistory(true);
    setHistory(null);

    progressApi
      .getExerciseProgress(item.exerciseId)
      .then((res) => {
        if (!active) return;
        setHistory(res);
        if (!weightRef.current && res.lastWeight != null) {
          setWeightInput(String(res.lastWeight));
        }
        if (!defaultRepsRef.current && res.lastReps != null) {
          defaultRepsRef.current = String(res.lastReps);
        }
      })
      .catch(() => {
        // Non-blocking on first session
      })
      .finally(() => {
        if (active) setLoadingHistory(false);
      });

    return () => {
      active = false;
    };
  }, [open, item]);

  // Reset modal state on open for an item
  useEffect(() => {
    if (!open || !item) return;

    const cfg = createConfigFromWorkoutItem(item, splitDayName);
    const fresh = createInitialState(cfg);
    const now = Date.now();
    stateRef.current = fresh;
    lastUiNowUpdateRef.current = now;
    setTimerState(fresh);
    setNowMs(now);
    setMuted(!defaultSoundEnabledRef.current);
    setShowConfig(false);
    setPendingCapture(null);
    pendingCaptureRef.current = null;
    setPopupCompletedToEnd(true);
    setPopupRpe(null);
    setFailedSyncs([]);
    setDeleteError(null);
    setWarmupOpen(false);
    setCompletedWarmups([]);

    const sorted = [...loggedSetsRef.current].sort(
      (a, b) => a.setNumber - b.setNumber
    );
    const last = sorted[sorted.length - 1];
    highestAllocatedSetRef.current = sorted.reduce(
      (max, s) => Math.max(max, s.setNumber),
      0
    );

    defaultRepsRef.current =
      parseDefaultReps(item.repsTarget) ||
      (last?.repsCompleted != null ? String(last.repsCompleted) : "");

    setWeightInput(
      last?.weightUsed != null
        ? String(last.weightUsed)
        : item.targetWeight != null
          ? String(item.targetWeight)
          : ""
    );
  }, [open, item, splitDayName]);

  const submitSetPayload = useCallback(
    async (
      event: Extract<TimerEvent, { type: "SET_COMPLETED" }>,
      allocatedSetNumber: number,
      values: SetSubmissionValues
    ) => {
      const activeLogId = logIdRef.current;
      const activeItem = itemRef.current;
      if (!activeLogId || !activeItem) return;

      const parsedReps =
        values.repsStr.trim() !== ""
          ? Number.parseInt(values.repsStr, 10)
          : null;
      const parsedWeight = parseOptionalWeight(values.weightStr);

      const payload = sanitizeSetLogPayload({
        workoutItemId: activeItem.id,
        exerciseId: activeItem.exerciseId,
        setNumber: allocatedSetNumber,
        setMode: event.setMode,
        trainingTechnique:
          activeItem.trainingTechnique ?? event.trainingTechnique,
        repsCompleted:
          parsedReps !== null && Number.isFinite(parsedReps)
            ? parsedReps
            : null,
        weightUsed: parsedWeight,
        workSecondsActual: event.workSecondsActual,
        restSecondsActual: event.restSecondsActual,
        intraRestSecondsActual:
          event.intraRestSecondsActual > 0
            ? event.intraRestSecondsActual
            : null,
        clustersCompleted:
          event.clustersCompleted > 1 ? event.clustersCompleted : null,
        completedToEnd: values.completedToEnd,
        rpe: values.rpe,
        notes: null,
      });

      setSyncingCount((c) => c + 1);
      try {
        const recorded = await workoutsApi.recordSetLog(activeLogId, payload);
        onSetRecorded(recorded);
        if (recorded.instantFeedback) {
          setInstantFeedback(recorded.instantFeedback);
        }
      } catch (err) {
        setFailedSyncs((prev) => [
          ...prev,
          {
            id: `${Date.now()}-${allocatedSetNumber}-${Math.random().toString(36).slice(2, 7)}`,
            payload,
            error: err,
          },
        ]);
      } finally {
        setSyncingCount((c) => Math.max(0, c - 1));
      }
    },
    [onSetRecorded]
  );

  // Save pending set with configured defaults when user dismisses pop-up or next set completes
  const commitPendingWithDefaults = useCallback(
    (pending: PendingSetCapture) => {
      void submitSetPayload(pending.event, pending.setNumber, {
        weightStr: pending.defaultWeight,
        repsStr: pending.defaultReps,
        completedToEnd: true,
        rpe: null,
      });
    },
    [submitSetPayload]
  );

  const handleConfirmPopupSet = useCallback(
    async (e?: React.FormEvent) => {
      if (e) e.preventDefault();
      const pending = pendingCaptureRef.current;
      if (!pending) return;

      setPendingCapture(null);
      pendingCaptureRef.current = null;

      // Carry the confirmed weight forward to the main timer weight input
      setWeightInput(popupWeight);
      weightRef.current = popupWeight;

      await submitSetPayload(pending.event, pending.setNumber, {
        weightStr: popupWeight,
        repsStr: popupReps,
        completedToEnd: popupCompletedToEnd,
        rpe: popupRpe,
      });
    },
    [
      popupWeight,
      popupReps,
      popupCompletedToEnd,
      popupRpe,
      submitSetPayload,
    ]
  );

  const handleDismissPopupWithDefaults = useCallback(() => {
    const pending = pendingCaptureRef.current;
    if (!pending) return;
    setPendingCapture(null);
    pendingCaptureRef.current = null;
    commitPendingWithDefaults(pending);
  }, [commitPendingWithDefaults]);

  const handleEvents = useCallback(
    (events: TimerEvent[]) => {
      if (events.length === 0) return;
      timerSoundEngine.playForEvents(events);
      if (trainingPrefs.hapticsEnabled) {
        if (events.some((e) => e.type === "EXERCISE_COMPLETED")) {
          triggerHaptic([60, 40, 60, 40, 100]);
        } else if (
          events.some((e) => e.type === "REST_ENDED" || e.type === "WORK_STARTED")
        ) {
          triggerHaptic([40, 30, 60]);
        } else if (events.some((e) => e.type === "COUNTDOWN_TICK")) {
          triggerHaptic(18);
        }
      }

      for (const evt of events) {
        if (evt.type === "SET_COMPLETED") {
          // Auto-commit any previous unconfirmed pop-up with configured defaults
          const prevPending = pendingCaptureRef.current;
          if (prevPending) {
            setPendingCapture(null);
            pendingCaptureRef.current = null;
            commitPendingWithDefaults(prevPending);
          }

          const existingMax = loggedSetsRef.current.reduce(
            (max, s) => Math.max(max, s.setNumber),
            0
          );
          const nextSetNumber = Math.min(
            50,
            Math.max(existingMax, highestAllocatedSetRef.current) + 1
          );
          highestAllocatedSetRef.current = nextSetNumber;

          const activeItem = itemRef.current;
          const resolvedDefaultWeight = weightRef.current;
          const resolvedDefaultReps =
            (activeItem ? parseDefaultReps(activeItem.repsTarget) : "") ||
            defaultRepsRef.current;

          const nextPending: PendingSetCapture = {
            id: `${Date.now()}-${nextSetNumber}`,
            setNumber: nextSetNumber,
            event: evt,
            defaultWeight: resolvedDefaultWeight,
            defaultReps: resolvedDefaultReps,
          };

          pendingCaptureRef.current = nextPending;
          setPopupWeight(resolvedDefaultWeight);
          setPopupReps(resolvedDefaultReps);
          setPopupCompletedToEnd(true);
          setPopupRpe(null);
          setPendingCapture(nextPending);
        }
      }
    },
    [commitPendingWithDefaults, trainingPrefs.hapticsEnabled]
  );

  // Drift-free wall-clock loop
  useEffect(() => {
    if (!open || timerState.status !== "RUNNING") return;

    let rafId = 0;

    const runTick = () => {
      const currentNow = Date.now();
      const result = tick(stateRef.current, currentNow);
      const stateChanged = result.state !== stateRef.current;

      if (stateChanged) {
        stateRef.current = result.state;
        setTimerState(result.state);
        lastUiNowUpdateRef.current = currentNow;
        setNowMs(currentNow);
      } else {
        const targetEnd = stateRef.current.phaseTargetEndMs;
        const remainingMs =
          targetEnd !== null ? Math.max(0, targetEnd - currentNow) : null;
        const isCritical =
          remainingMs !== null && remainingMs > 0 && remainingMs <= 3200;
        const minIntervalMs = isCritical ? 100 : 250;

        if (currentNow - lastUiNowUpdateRef.current >= minIntervalMs) {
          lastUiNowUpdateRef.current = currentNow;
          setNowMs(currentNow);
        }
      }

      if (result.events.length > 0) {
        handleEvents(result.events);
      }
    };

    const frame = () => {
      runTick();
      if (stateRef.current.status === "RUNNING") {
        rafId = window.requestAnimationFrame(frame);
      }
    };

    rafId = window.requestAnimationFrame(frame);
    const intervalId = window.setInterval(runTick, 200);

    return () => {
      window.cancelAnimationFrame(rafId);
      window.clearInterval(intervalId);
    };
  }, [open, timerState.status, handleEvents]);

  const [closeConfirmMsg, setCloseConfirmMsg] = useState<string | null>(null);

  const handleConfirmClose = useCallback(() => {
    setCloseConfirmMsg(null);
    if (pendingCaptureRef.current) {
      const pending = pendingCaptureRef.current;
      setPendingCapture(null);
      pendingCaptureRef.current = null;
      commitPendingWithDefaults(pending);
    }
    onClose();
  }, [onClose, commitPendingWithDefaults]);

  const handleRequestClose = useCallback(() => {
    const isActive =
      stateRef.current.status === "RUNNING" ||
      stateRef.current.status === "PAUSED";
    if (
      isActive ||
      syncingCount > 0 ||
      failedSyncs.length > 0 ||
      pendingCaptureRef.current !== null
    ) {
      const reasons: string[] = [];
      if (isActive) reasons.push(t("timer.reasonActive"));
      if (pendingCaptureRef.current) reasons.push(t("timer.reasonPending"));
      if (syncingCount > 0) reasons.push(t("timer.reasonSyncing"));
      if (failedSyncs.length > 0) reasons.push(t("timer.reasonFailed"));
      setCloseConfirmMsg(`${t("timer.confirmClosePrefix")} (${reasons.join("; ")}).`);
      return;
    }
    onClose();
  }, [syncingCount, failedSyncs.length, onClose, t]);

  const handleStart = () => {
    timerSoundEngine.unlock();
    const now = Date.now();
    const res = start(stateRef.current, now);
    stateRef.current = res.state;
    lastUiNowUpdateRef.current = now;
    setTimerState(res.state);
    setNowMs(now);
    handleEvents(res.events);
  };

  const handlePause = () => {
    const now = Date.now();
    const res = pause(stateRef.current, now);
    stateRef.current = res.state;
    lastUiNowUpdateRef.current = now;
    setTimerState(res.state);
    setNowMs(now);
    handleEvents(res.events);
  };

  const handleResume = () => {
    timerSoundEngine.unlock();
    const now = Date.now();
    const res = resume(stateRef.current, now);
    stateRef.current = res.state;
    lastUiNowUpdateRef.current = now;
    setTimerState(res.state);
    setNowMs(now);
    handleEvents(res.events);
  };

  const handleAdvance = () => {
    timerSoundEngine.unlock();
    const now = Date.now();
    const res = advancePhase(stateRef.current, now);
    stateRef.current = res.state;
    lastUiNowUpdateRef.current = now;
    setTimerState(res.state);
    setNowMs(now);
    handleEvents(res.events);
  };

  const handleReset = () => {
    if (pendingCaptureRef.current) {
      const pending = pendingCaptureRef.current;
      setPendingCapture(null);
      pendingCaptureRef.current = null;
      commitPendingWithDefaults(pending);
    }
    const fresh = reset(stateRef.current.config);
    const now = Date.now();
    stateRef.current = fresh;
    lastUiNowUpdateRef.current = now;
    setTimerState(fresh);
    setNowMs(now);
  };

  const handleConfigPatch = (patch: AdaptiveTimerConfigPatch) => {
    const now = Date.now();
    const res = updateConfig(stateRef.current, patch, now);
    stateRef.current = res.state;
    lastUiNowUpdateRef.current = now;
    setTimerState(res.state);
    setNowMs(now);
    handleEvents(res.events);
  };

  const commitDraftNumber = (
    raw: string,
    field: keyof AdaptiveTimerConfigPatch,
    fallback: number,
    syncSetter: (v: string) => void
  ) => {
    const parsed = Number.parseInt(raw.trim(), 10);
    if (!Number.isFinite(parsed)) {
      syncSetter(String(fallback));
      return;
    }
    handleConfigPatch({ [field]: parsed } as AdaptiveTimerConfigPatch);
  };

  const stepMainWeight = (delta: number) => {
    const cur = Number.parseFloat(weightInput.replace(",", ".")) || 0;
    const next = Math.max(0, Math.round((cur + delta) * 100) / 100);
    setWeightInput(String(next));
  };

  const stepPopupWeight = (delta: number) => {
    const cur = Number.parseFloat(popupWeight.replace(",", ".")) || 0;
    const next = Math.max(0, Math.round((cur + delta) * 100) / 100);
    setPopupWeight(String(next));
  };

  const handleRetrySync = async (failed: FailedSetSync) => {
    if (!logId) return;
    setRetryingId(failed.id);
    try {
      const sanitizedPayload = sanitizeSetLogPayload(failed.payload);
      const recorded = await workoutsApi.recordSetLog(logId, sanitizedPayload);
      onSetRecorded(recorded);
      setFailedSyncs((prev) => prev.filter((f) => f.id !== failed.id));
    } catch (err) {
      setFailedSyncs((prev) =>
        prev.map((f) => (f.id === failed.id ? { ...f, error: err } : f))
      );
    } finally {
      setRetryingId(null);
    }
  };

  const handleUndoSet = async (setLogId: string) => {
    if (!logId) return;
    setDeletingId(setLogId);
    setDeleteError(null);
    try {
      await workoutsApi.deleteSetLog(logId, setLogId);
      const remaining = loggedSetsRef.current.filter((s) => s.id !== setLogId);
      highestAllocatedSetRef.current = remaining.reduce(
        (max, s) => Math.max(max, s.setNumber),
        0
      );
      onSetDeleted(setLogId);
    } catch (err) {
      setDeleteError(err);
    } finally {
      setDeletingId(null);
    }
  };

  const sortedLoggedSets = useMemo(
    () => [...loggedSets].sort((a, b) => a.setNumber - b.setNumber),
    [loggedSets]
  );

  const mainWeightNumeric = useMemo(
    () => parseOptionalWeight(weightInput),
    [weightInput]
  );
  const popupWeightNumeric = useMemo(
    () => parseOptionalWeight(popupWeight),
    [popupWeight]
  );

  if (!open || !item) return null;

  const exerciseName = pickExerciseName(item.exercise, language);
  const snapshot = getTimerSnapshot(timerState, nowMs, language);
  const cue = getTechniquePhaseCue(timerState, language);
  const unitLabel = WEIGHT_UNIT_LABELS[weightUnit];
  const isForcedTimed = isForcedTimedMode(timerState.config.setMode);
  const showIntraConfig = supportsIntraRestMode(timerState.config.setMode);
  const minSetsAllowed =
    timerState.status === "IDLE" ? 1 : timerState.currentSet;
  const minClustersAllowed = timerState.config.setMode === "CUSTOM" ? 1 : 2;
  const minIntraRestAllowed =
    timerState.config.setMode === "CLUSTER" ||
    timerState.config.setMode === "REST_PAUSE"
      ? 5
      : 0;

  const getAdvanceActionLabel = (phase: TimerPhase): string => {
    if (phase === "PREPARE") return t("timer.skipPrepare");
    if (phase === "INTRA_REST") return t("timer.skipPause");
    if (phase === "REST") return t("timer.skipRest");
    if (phase === "WORK") {
      if (timerState.config.setMode === "EMOM") {
        return t("timer.emomDone");
      }
      if (timerState.currentCluster < timerState.config.clustersPerSet) {
        const unit = getBlockUnitLabel(
          timerState.config.setMode,
          timerState.config.trainingTechnique,
          language
        ).toLowerCase();
        return t("timer.finishBlock", { unit });
      }
      return t("timer.finishSet");
    }
    return t("timer.advance");
  };

  const clockString = formatTimerClock(snapshot.displayMs, {
    isCountdown: !snapshot.isManualWork,
    showTenths: snapshot.isCountdownCritical,
  });

  const ringStrokeColor =
    timerState.phase === "WORK"
      ? "var(--accent)"
      : timerState.phase === "COMPLETED"
        ? "#22C55E"
        : timerState.phase === "INTRA_REST"
          ? "var(--color-ink)"
          : "var(--color-ink-muted)";

  const ringSize = 204;
  const strokeWidth = 6;
  const radius = (ringSize - strokeWidth) / 2;
  const circumference = 2 * Math.PI * radius;
  const dashOffset = circumference * (1 - snapshot.progress);

  const canCloseOnBackdrop =
    (timerState.status === "IDLE" || timerState.status === "COMPLETED") &&
    syncingCount === 0 &&
    failedSyncs.length === 0 &&
    pendingCapture === null;

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/80 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={t("timer.ariaLabel", { name: exerciseName })}
        onClick={() => {
          if (canCloseOnBackdrop) onClose();
        }}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in relative flex max-h-[94dvh] w-full max-w-lg flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
          onClick={(e) => e.stopPropagation()}
        >
        {/* Top Bar */}
        <header className="flex items-start justify-between gap-3 border-b border-hairline px-4 py-3 sm:px-5">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-1.5">
              <TechniqueBadge
                technique={item.trainingTechnique}
                fallbackMode={timerState.config.setMode}
              />
              {item.cadence && (
                <span className="rounded-xl border border-hairline-strong bg-elevated px-1.5 py-0.5 font-mono text-[10px] font-bold text-ink-secondary">
                  {item.cadence}
                </span>
              )}
              {item.supersetGroup && (
                <span className="rounded-xl border border-accent-border bg-accent-soft px-1.5 py-0.5 font-mono text-[10px] font-bold text-accent">
                  {item.supersetGroup}
                </span>
              )}
              {wakeLock.active && (
                <span
                  title={t("timer.wakeTitle")}
                  className="inline-flex items-center gap-1 rounded-xl border border-hairline bg-elevated px-1.5 py-0.5 text-[10px] font-bold uppercase text-ink-secondary"
                >
                  <Lock className="h-3 w-3 text-accent" strokeWidth={2} />
                  <span>{t("timer.wakeActive")}</span>
                </span>
              )}
              {syncingCount > 0 && (
                <span className="inline-flex items-center gap-1 font-mono text-[10px] text-ink-muted">
                  <RefreshCw className="h-3 w-3 animate-spin" />
                  <span>{t("timer.syncing")}</span>
                </span>
              )}
            </div>
            <h2 className="lab-heading mt-1 truncate text-lg sm:text-xl">
              {exerciseName}
            </h2>
          </div>

          <div className="flex shrink-0 items-center gap-1">
            <button
              type="button"
              onClick={() => {
                timerSoundEngine.unlock();
                setMuted((m) => !m);
              }}
              aria-label={muted ? t("timer.unmute") : t("timer.mute")}
              className="rounded-xl p-2 text-ink-secondary hover:bg-elevated hover:text-ink"
            >
              {muted ? (
                <VolumeX className="h-4 w-4" strokeWidth={2} />
              ) : (
                <Volume2 className="h-4 w-4 text-accent" strokeWidth={2} />
              )}
            </button>
            <button
              type="button"
              onClick={() => setShowConfig((v) => !v)}
              aria-label={t("timer.config")}
              aria-expanded={showConfig}
              className={`rounded-xl p-2 transition-colors ${
                showConfig
                  ? "bg-elevated text-accent"
                  : "text-ink-secondary hover:bg-elevated hover:text-ink"
              }`}
            >
              <SlidersHorizontal className="h-4 w-4" strokeWidth={2} />
            </button>
            <button
              type="button"
              onClick={handleRequestClose}
              aria-label={t("timer.close")}
              className="rounded-xl p-2 text-ink-muted hover:bg-elevated hover:text-ink"
            >
              <X className="h-4 w-4" strokeWidth={2} />
            </button>
          </div>
        </header>

        {/* Scrollable Clean Main Timer Content */}
        <div className="flex-1 space-y-4 overflow-y-auto px-4 py-4 sm:px-5">
          {/* Previous Exercise Telemetry Strip */}
          {!loadingHistory && history && history.totalSets > 0 && (
            <div className="rounded-xl border border-hairline bg-canvas px-3 py-2">
              <div className="flex items-center justify-between gap-2">
                <span className="inline-flex items-center gap-1.5 lab-eyebrow text-accent">
                  <History className="h-3 w-3" strokeWidth={2} />
                  <span>{t("detail.historyTitle")}</span>
                </span>
                <span className="inline-flex items-center gap-1 font-mono text-[10px] font-bold text-[#22C55E]">
                  <Trophy className="h-3 w-3" />
                  PR{" "}
                  {history.personalRecordWeight != null
                    ? `${history.personalRecordWeight} ${unitLabel}`
                    : "—"}
                </span>
              </div>
              <div className="mt-1.5 grid grid-cols-4 gap-1.5 text-center font-mono text-[11px] tabular-nums">
                <div className="rounded-xl border border-hairline bg-surface px-1.5 py-1">
                  <p className="text-[9px] uppercase text-ink-muted">
                    {t("progress.lastWeight")}
                  </p>
                  <p className="font-bold text-ink">
                    {history.lastWeight != null
                      ? `${history.lastWeight}${unitLabel}`
                      : "—"}
                  </p>
                </div>
                <div className="rounded-xl border border-hairline bg-surface px-1.5 py-1">
                  <p className="truncate text-[9px] uppercase text-ink-muted">
                    {t("common.reps")}
                  </p>
                  <p className="font-bold text-ink">
                    {history.lastReps ?? "—"}
                  </p>
                </div>
                <div className="rounded-xl border border-hairline bg-surface px-1.5 py-1">
                  <p className="text-[9px] uppercase text-ink-muted">e1RM</p>
                  <p className="font-bold text-ink">
                    {history.bestEstimated1Rm != null
                      ? history.bestEstimated1Rm.toFixed(1)
                      : "—"}
                  </p>
                </div>
                <div className="rounded-xl border border-hairline bg-surface px-1.5 py-1">
                  <p className="truncate text-[9px] uppercase text-ink-muted">
                    {t("detail.toEnd")}
                  </p>
                  <p className="font-bold text-ink">
                    {history.completionToEndRatePct != null
                      ? `${Math.round(history.completionToEndRatePct)}%`
                      : "—"}
                  </p>
                </div>
              </div>
            </div>
          )}

          {/* Real-Time Post-Set Coach Alert or Exercise Progression Coach */}
          <InstantFeedbackBanner
            feedback={instantFeedback}
            onApplyWeight={(w) => {
              setWeightInput(String(w));
              setInstantFeedback(null);
            }}
            onDismiss={() => setInstantFeedback(null)}
          />
          {!instantFeedback &&
            history?.coachRecommendation &&
            history.coachRecommendation.action !== "CALIBRATE_INITIAL" &&
            history.coachRecommendation.action !== "ACCUMULATE_REPS" && (
              <ExerciseCoachCard
                recommendation={history.coachRecommendation}
                onApplyWeight={(w) => setWeightInput(String(w))}
              />
            )}

          {/* Collapsible Live Config Panel */}
          {showConfig && (
            <section className="space-y-3 rounded-xl border border-hairline bg-canvas p-3.5">
              <div className="flex items-center justify-between gap-2">
                <h3 className="lab-eyebrow text-accent">
                  {t("timer.liveConfigTitle")} ·{" "}
                  {formatTechnique(
                    timerState.config.trainingTechnique ?? "STRAIGHT_SETS",
                    language
                  )}
                </h3>
                <span className="font-mono text-[10px] text-ink-muted">
                  {t("timer.liveConfigHint")}
                </span>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block lab-eyebrow">
                    {t("common.sets")}
                  </label>
                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() =>
                        handleConfigPatch({
                          setsCount: Math.max(
                            minSetsAllowed,
                            timerState.config.setsCount - 1
                          ),
                        })
                      }
                      className="btn-secondary px-2 py-1.5"
                    >
                      <Minus className="h-3.5 w-3.5" />
                    </button>
                    <input
                      type="number"
                      inputMode="numeric"
                      min={minSetsAllowed}
                      max={50}
                      value={setsDraft}
                      onChange={(e) => setSetsDraft(e.target.value)}
                      onBlur={() =>
                        commitDraftNumber(
                          setsDraft,
                          "setsCount",
                          timerState.config.setsCount,
                          setSetsDraft
                        )
                      }
                      className="editorial-input py-1.5 text-center font-mono text-xs tabular-nums"
                    />
                    <button
                      type="button"
                      onClick={() =>
                        handleConfigPatch({
                          setsCount: Math.min(50, timerState.config.setsCount + 1),
                        })
                      }
                      className="btn-secondary px-2 py-1.5"
                    >
                      <Plus className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>

                <div>
                  <label className="mb-1 block lab-eyebrow">
                    {t("timer.workSeconds")}
                  </label>
                  <input
                    type="number"
                    inputMode="numeric"
                    min={5}
                    max={3600}
                    value={workDraft}
                    onChange={(e) => setWorkDraft(e.target.value)}
                    onBlur={() =>
                      commitDraftNumber(
                        workDraft,
                        "workSeconds",
                        timerState.config.workSeconds,
                        setWorkDraft
                      )
                    }
                    className="editorial-input py-1.5 font-mono text-xs tabular-nums"
                  />
                </div>

                {timerState.config.setMode !== "EMOM" && (
                  <div>
                    <label className="mb-1 block lab-eyebrow">
                      {t("timer.baseRest")}
                    </label>
                    <input
                      type="number"
                      inputMode="numeric"
                      min={0}
                      max={3600}
                      value={restDraft}
                      onChange={(e) => setRestDraft(e.target.value)}
                      onBlur={() =>
                        commitDraftNumber(
                          restDraft,
                          "restSeconds",
                          timerState.config.restSeconds,
                          setRestDraft
                        )
                      }
                      className="editorial-input py-1.5 font-mono text-xs tabular-nums"
                    />
                  </div>
                )}

                {showIntraConfig && (
                  <>
                    <div>
                      <label className="mb-1 block lab-eyebrow">
                        {t("timer.blocksDrops")}
                      </label>
                      <input
                        type="number"
                        inputMode="numeric"
                        min={minClustersAllowed}
                        max={20}
                        value={clustersDraft}
                        onChange={(e) => setClustersDraft(e.target.value)}
                        onBlur={() =>
                          commitDraftNumber(
                            clustersDraft,
                            "clustersPerSet",
                            timerState.config.clustersPerSet,
                            setClustersDraft
                          )
                        }
                        className="editorial-input py-1.5 font-mono text-xs tabular-nums"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block lab-eyebrow">
                        {t("timer.intraRest")}
                      </label>
                      <input
                        type="number"
                        inputMode="numeric"
                        min={minIntraRestAllowed}
                        max={1800}
                        value={intraRestDraft}
                        onChange={(e) => setIntraRestDraft(e.target.value)}
                        onBlur={() =>
                          commitDraftNumber(
                            intraRestDraft,
                            "intraRestSeconds",
                            timerState.config.intraRestSeconds,
                            setIntraRestDraft
                          )
                        }
                        className="editorial-input py-1.5 font-mono text-xs tabular-nums"
                      />
                    </div>
                  </>
                )}
              </div>

              {!isForcedTimed && (
                <label className="flex cursor-pointer items-center gap-2 text-xs font-semibold text-ink-secondary">
                  <input
                    type="checkbox"
                    checked={timerState.config.timedWork}
                    onChange={(e) =>
                      handleConfigPatch({ timedWork: e.target.checked })
                    }
                    className="h-4 w-4 accent-accent"
                  />
                  <span>{t("timer.timedWorkToggle")}</span>
                </label>
              )}
            </section>
          )}

          {/* Phase Banner & Cadence Guide */}
          <div className="space-y-1.5 text-center">
            <span
              className={`inline-flex items-center rounded-xl border px-3 py-1 text-[11px] font-bold uppercase tracking-[0.14em] ${
                timerState.phase === "WORK"
                  ? "border-accent-border bg-accent-soft text-accent"
                  : timerState.phase === "COMPLETED"
                    ? "border-[#1B432C] bg-[#0E2417] text-[#22C55E]"
                    : "border-hairline-strong bg-elevated text-ink"
              }`}
            >
              {cue.title}
            </span>
            <p className="text-xs text-ink-secondary">{cue.subtitle}</p>
            {cue.cadenceGuide && (
              <p className="inline-block rounded-xl border border-hairline-strong bg-canvas px-3 py-1 font-mono text-[11px] font-bold tracking-wider text-ink">
                {cue.cadenceGuide}
              </p>
            )}
          </div>

          {/* High-Contrast Precision Ring & Clock */}
          <div className="flex flex-col items-center">
            <div className="relative flex items-center justify-center">
              <svg
                width={ringSize}
                height={ringSize}
                className="-rotate-90"
                aria-hidden="true"
              >
                <circle
                  cx={ringSize / 2}
                  cy={ringSize / 2}
                  r={radius}
                  fill="none"
                  stroke="var(--color-hairline)"
                  strokeWidth={strokeWidth}
                />
                <circle
                  cx={ringSize / 2}
                  cy={ringSize / 2}
                  r={radius}
                  fill="none"
                  stroke={ringStrokeColor}
                  strokeWidth={strokeWidth}
                  strokeLinecap="butt"
                  strokeDasharray={circumference}
                  strokeDashoffset={dashOffset}
                  className="transition-[stroke-dashoffset] duration-150 ease-linear"
                />
              </svg>

              <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
                <span
                  className={`font-mono text-4xl font-bold tracking-tight tabular-nums ${
                    snapshot.isCountdownCritical ? "text-accent" : "text-ink"
                  }`}
                >
                  {clockString}
                </span>
                <span className="mt-1 font-mono text-[11px] font-semibold uppercase tracking-wider text-ink-secondary tabular-nums">
                  {t("timer.setCounter", {
                    current: timerState.currentSet,
                    total: timerState.config.setsCount,
                  })}
                  {timerState.config.clustersPerSet > 1 &&
                    ` · ${timerState.currentCluster}/${timerState.config.clustersPerSet}`}
                </span>
                {cue.blockCue && (
                  <span className="mt-1 max-w-[155px] truncate text-[10px] font-bold uppercase tracking-wider text-accent">
                    {cue.blockCue}
                  </span>
                )}
              </div>
            </div>

            <p className="mt-2 font-mono text-[11px] text-ink-muted">
              {t("timer.nextPrefix")}{" "}
              <span className="text-ink-secondary">
                {snapshot.nextPhaseLabel}
              </span>
            </p>

            {/* Quick live rest tuning (-15s / +15s) during REST & INTRA_REST */}
            {(timerState.phase === "REST" ||
              timerState.phase === "INTRA_REST") &&
              (timerState.status === "RUNNING" ||
                timerState.status === "PAUSED") && (
                <div className="mt-2.5 flex items-center justify-center gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      const now = Date.now();
                      const next = adjustCurrentPhaseSeconds(
                        stateRef.current,
                        -15,
                        now
                      );
                      stateRef.current = next;
                      setTimerState(next);
                      setNowMs(now);
                      triggerHaptic(15);
                    }}
                    className="rounded-xl border border-hairline-strong bg-elevated px-3 py-1.5 font-mono text-xs font-bold text-ink-secondary transition-colors hover:border-accent hover:text-ink"
                  >
                    -15s
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      const now = Date.now();
                      const next = adjustCurrentPhaseSeconds(
                        stateRef.current,
                        15,
                        now
                      );
                      stateRef.current = next;
                      setTimerState(next);
                      setNowMs(now);
                      triggerHaptic(15);
                    }}
                    className="rounded-xl border border-hairline-strong bg-elevated px-3 py-1.5 font-mono text-xs font-bold text-ink-secondary transition-colors hover:border-accent hover:text-ink"
                  >
                    +15s
                  </button>
                </div>
              )}
          </div>

          {/* Primary Playback Controls */}
          <div className="flex flex-wrap items-center justify-center gap-2">
            {timerState.status === "IDLE" ||
            timerState.status === "COMPLETED" ? (
              <button
                type="button"
                onClick={handleStart}
                className="btn-primary min-h-[48px] px-10 text-sm"
              >
                <Play className="h-4 w-4 fill-current" />
                <span>
                  {timerState.status === "COMPLETED"
                    ? t("timer.restart")
                    : t("timer.start")}
                </span>
              </button>
            ) : timerState.status === "RUNNING" ? (
              <>
                <button
                  type="button"
                  onClick={handlePause}
                  className="btn-secondary min-h-[46px] px-5"
                >
                  <Pause className="h-4 w-4" strokeWidth={2} />
                  <span>{t("timer.pause")}</span>
                </button>
                <button
                  type="button"
                  onClick={handleAdvance}
                  className="btn-primary min-h-[46px] px-5"
                >
                  <FastForward className="h-4 w-4" strokeWidth={2} />
                  <span>{getAdvanceActionLabel(timerState.phase)}</span>
                </button>
              </>
            ) : (
              <>
                <button
                  type="button"
                  onClick={handleResume}
                  className="btn-primary min-h-[46px] px-6"
                >
                  <Play className="h-4 w-4 fill-current" />
                  <span>{t("timer.resume")}</span>
                </button>
                <button
                  type="button"
                  onClick={handleAdvance}
                  className="btn-secondary min-h-[46px] px-4"
                >
                  <FastForward className="h-4 w-4" strokeWidth={2} />
                  <span>{getAdvanceActionLabel(timerState.phase)}</span>
                </button>
              </>
            )}

            {timerState.status !== "IDLE" && (
              <button
                type="button"
                onClick={handleReset}
                aria-label={t("timer.reset")}
                className="btn-ghost min-h-[46px] px-3"
              >
                <RotateCcw className="h-4 w-4" strokeWidth={2} />
              </button>
            )}
          </div>

          {/* Clean Current Working Weight Control (-2.5, -1, [peso], +1, +2.5) + Safety Check */}
          <section className="rounded-xl border border-hairline bg-canvas p-3.5">
            <div className="mb-1.5 flex items-center justify-between gap-2">
              <label
                htmlFor="timer-weight-used"
                className="lab-eyebrow text-ink-secondary"
              >
                {t("timer.currentWeight", { unit: unitLabel })}
              </label>
              <span className="font-mono text-[10px] text-ink-muted">
                {t("today.targetLabel")}: {item.repsTarget}{" "}
                {t("common.reps").toLowerCase()}
              </span>
            </div>
            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={() => stepMainWeight(-2.5)}
                className="btn-secondary min-h-[42px] shrink-0 px-2 font-mono text-xs"
              >
                -2.5
              </button>
              <button
                type="button"
                onClick={() => stepMainWeight(-1)}
                className="btn-secondary min-h-[42px] shrink-0 px-2.5 font-mono text-xs"
              >
                -1
              </button>
              <input
                id="timer-weight-used"
                type="number"
                inputMode="decimal"
                min={0}
                max={9999.99}
                step="any"
                value={weightInput}
                onChange={(e) => setWeightInput(e.target.value)}
                placeholder={
                  history?.lastWeight != null ? String(history.lastWeight) : "0"
                }
                className="editorial-input min-h-[42px] min-w-0 flex-1 px-2 text-center font-mono text-base font-bold tabular-nums"
              />
              <button
                type="button"
                onClick={() => stepMainWeight(1)}
                className="btn-secondary min-h-[42px] shrink-0 px-2.5 font-mono text-xs"
              >
                +1
              </button>
              <button
                type="button"
                onClick={() => stepMainWeight(2.5)}
                className="btn-secondary min-h-[42px] shrink-0 px-2 font-mono text-xs"
              >
                +2.5
              </button>
            </div>
            <LoadSafetyWarning
              weight={mainWeightNumeric}
              loadSafety={history?.loadSafety}
              lastWeight={history?.lastWeight}
              bestWeight={history?.personalRecordWeight}
              unitLabel={unitLabel}
            />

            {/* Progressive Warm-Up Ramp (auto-calculated from working weight) */}
            {(() => {
              const effectiveWeight =
                mainWeightNumeric ??
                item.targetWeight ??
                history?.lastWeight ??
                null;
              const rampSets = computeWarmupRampSets(
                effectiveWeight,
                weightUnit
              );
              if (rampSets.length === 0) return null;
              return (
                <div className="mt-2.5 border-t border-hairline pt-2.5">
                  <button
                    type="button"
                    onClick={() => setWarmupOpen((v) => !v)}
                    className="flex w-full items-center justify-between text-left text-[11px] font-semibold text-ink-secondary hover:text-ink"
                  >
                    <span>
                      {language === "en"
                        ? `Suggested warm-up (${rampSets.length} sets)`
                        : language === "es"
                          ? `Calentamiento sugerido (${rampSets.length} series)`
                          : `Aquecimento sugerido (${rampSets.length} séries)`}
                    </span>
                    <span className="font-mono text-[10px] text-accent">
                      {warmupOpen
                        ? language === "en"
                          ? "Hide"
                          : "Ocultar"
                        : `${completedWarmups.length}/${rampSets.length}`}
                    </span>
                  </button>
                  {warmupOpen && (
                    <div className="mt-2 grid grid-cols-1 gap-1.5 sm:grid-cols-3">
                      {rampSets.map((ws) => {
                        const checked = completedWarmups.includes(ws.setIndex);
                        return (
                          <button
                            key={ws.setIndex}
                            type="button"
                            onClick={() => {
                              setCompletedWarmups((prev) =>
                                prev.includes(ws.setIndex)
                                  ? prev.filter((x) => x !== ws.setIndex)
                                  : [...prev, ws.setIndex]
                              );
                              triggerHaptic(15);
                            }}
                            className={`flex items-center justify-between gap-2 rounded-xl border px-2.5 py-2 text-left font-mono text-[11px] transition-colors ${
                              checked
                                ? "border-[#1B432C] bg-[#0E2417] text-[#22C55E]"
                                : "border-hairline bg-surface text-ink"
                            }`}
                          >
                            <span className="font-bold tabular-nums">
                              {ws.weight} {unitLabel} × {ws.reps}
                            </span>
                            <span className="text-[10px] opacity-75">
                              {checked ? "✓" : `${ws.pct}%`}
                            </span>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>
              );
            })()}
          </section>

          {/* Failed Sync Retries */}
          {failedSyncs.length > 0 && (
            <div className="space-y-2">
              {failedSyncs.map((f) => (
                <div
                  key={f.id}
                  className="flex items-center justify-between gap-2 rounded-xl border border-[#591D23] bg-[#2A1215] px-3 py-2 text-xs text-[#FCA5A5]"
                >
                  <span>
                    {t("timer.failedSync", { n: f.payload.setNumber })}
                  </span>
                  <button
                    type="button"
                    disabled={retryingId === f.id}
                    onClick={() => handleRetrySync(f)}
                    className="btn-secondary px-2.5 py-1 text-[11px]"
                  >
                    {retryingId === f.id
                      ? t("common.retrying")
                      : t("common.retry")}
                  </button>
                </div>
              ))}
            </div>
          )}

          <ErrorBanner error={deleteError} />

          {/* Logged Sets List */}
          {sortedLoggedSets.length > 0 && (
            <section className="space-y-2">
              <div className="flex items-center justify-between">
                <h3 className="lab-eyebrow">{t("timer.savedToday")}</h3>
                <span className="font-mono text-xs text-ink-muted tabular-nums">
                  {sortedLoggedSets.length}/{item.setsCount}
                </span>
              </div>
              <ul className="divide-y divide-hairline rounded-xl border border-hairline bg-canvas">
                {sortedLoggedSets.map((s) => (
                  <li
                    key={s.id}
                    className="flex items-center justify-between gap-3 px-3 py-2 text-xs"
                  >
                    <div className="flex min-w-0 items-center gap-2.5">
                      <span
                        className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-xl border ${
                          s.completedToEnd
                            ? "border-[#1B432C] bg-[#0E2417] text-[#22C55E]"
                            : "border-[#591D23] bg-[#2A1215] text-[#F87171]"
                        }`}
                      >
                        <Check className="h-3 w-3" strokeWidth={2.5} />
                      </span>
                      <div className="min-w-0 font-mono tabular-nums">
                        <span className="font-bold text-ink">
                          {t("common.set")} {s.setNumber}
                        </span>
                        {s.weightUsed != null && (
                          <span className="ml-2 text-ink">
                            {s.weightUsed} {unitLabel}
                          </span>
                        )}
                        {s.repsCompleted != null && (
                          <span className="ml-2 text-ink-secondary">
                            × {s.repsCompleted} {t("common.reps").toLowerCase()}
                          </span>
                        )}
                        {s.rpe != null && (
                          <span className="ml-2 text-accent">
                            {t("quickLog.effortShort")} {s.rpe}
                          </span>
                        )}
                        {!s.completedToEnd && (
                          <span className="ml-2 uppercase text-[#F87171]">
                            {t("common.partial")}
                          </span>
                        )}
                      </div>
                    </div>
                    <button
                      type="button"
                      disabled={deletingId === s.id}
                      onClick={() => handleUndoSet(s.id)}
                      aria-label={t("quickLog.removeSetAria", {
                        n: s.setNumber,
                      })}
                      className="rounded-xl p-1 text-ink-muted hover:text-accent"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </div>

        {/* Bottom Telemetry Summary */}
        <footer className="flex items-center justify-between border-t border-hairline bg-canvas px-4 py-2.5 pb-[calc(0.625rem+env(safe-area-inset-bottom))] font-mono text-[11px] text-ink-muted sm:px-5 sm:pb-2.5 tabular-nums">
          <span>
            {t("timer.totalWork")}{" "}
            <strong className="text-ink">
              {formatDurationVerbose(Math.round(timerState.totalWorkMs / 1000))}
            </strong>
          </span>
          <span>
            {t("timer.totalRest")}{" "}
            <strong className="text-ink">
              {formatSeconds(Math.round(timerState.totalRestMs / 1000))}
            </strong>
          </span>
        </footer>

        {/* POST-SET POP-UP SHEET (Appears ONLY when a set finishes; rest runs smoothly behind it) */}
        {pendingCapture && logId && (
          <div
            className="fixed inset-0 z-[60] flex items-end justify-center bg-black/75 p-0 sm:items-center sm:p-4"
            role="dialog"
            aria-modal="true"
            aria-label={t("timer.postSetTitle", {
              n: pendingCapture.setNumber,
            })}
            onClick={handleDismissPopupWithDefaults}
          >
            <form
              onSubmit={handleConfirmPopupSet}
              onClick={(e) => e.stopPropagation()}
              className="flex max-h-[90vh] w-full max-w-md flex-col overflow-hidden rounded-t-[6px] border border-hairline-strong border-t-2 border-t-accent bg-surface shadow-2xl sm:rounded-xl"
            >
              {/* Pop-up Header */}
              <div className="flex items-start justify-between gap-3 border-b border-hairline px-4 py-3.5 sm:px-5">
                <div className="min-w-0">
                  <p className="lab-eyebrow text-accent">
                    {t("timer.postSetEyebrow")}
                  </p>
                  <h3 className="lab-heading mt-0.5 text-xl">
                    {t("timer.postSetTitle", { n: pendingCapture.setNumber })}
                  </h3>
                  {timerState.phase === "REST" && (
                    <span className="mt-1 inline-flex items-center rounded-xl border border-accent-border bg-accent-soft px-2 py-0.5 font-mono text-[10px] font-bold text-accent tabular-nums">
                      {t("timer.postSetRestRunning", { clock: clockString })}
                    </span>
                  )}
                </div>
                <button
                  type="button"
                  onClick={handleDismissPopupWithDefaults}
                  aria-label={t("common.close")}
                  className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink"
                >
                  <X className="h-5 w-5" strokeWidth={2} />
                </button>
              </div>

              {/* Pop-up Body */}
              <div className="flex-1 space-y-4 overflow-y-auto px-4 py-4 sm:px-5">
                {/* Weight Used (-2.5, -1, [input], +1, +2.5) + LoadSafetyWarning */}
                <div>
                  <label
                    htmlFor="post-set-weight"
                    className="mb-1.5 block lab-eyebrow text-ink-secondary"
                  >
                    {t("timer.weightUsed", { unit: unitLabel })}
                  </label>
                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() => stepPopupWeight(-2.5)}
                      className="btn-secondary min-h-[42px] shrink-0 px-2 font-mono text-xs"
                    >
                      -2.5
                    </button>
                    <button
                      type="button"
                      onClick={() => stepPopupWeight(-1)}
                      className="btn-secondary min-h-[42px] shrink-0 px-2.5 font-mono text-xs"
                    >
                      -1
                    </button>
                    <input
                      id="post-set-weight"
                      type="number"
                      inputMode="decimal"
                      min={0}
                      max={9999.99}
                      step="any"
                      value={popupWeight}
                      onChange={(e) => setPopupWeight(e.target.value)}
                      placeholder={pendingCapture.defaultWeight || "0"}
                      className="editorial-input min-h-[42px] min-w-0 flex-1 px-2 text-center font-mono text-base font-bold tabular-nums"
                    />
                    <button
                      type="button"
                      onClick={() => stepPopupWeight(1)}
                      className="btn-secondary min-h-[42px] shrink-0 px-2.5 font-mono text-xs"
                    >
                      +1
                    </button>
                    <button
                      type="button"
                      onClick={() => stepPopupWeight(2.5)}
                      className="btn-secondary min-h-[42px] shrink-0 px-2 font-mono text-xs"
                    >
                      +2.5
                    </button>
                  </div>
                  <LoadSafetyWarning
                    weight={popupWeightNumeric}
                    loadSafety={history?.loadSafety}
                    lastWeight={history?.lastWeight}
                    bestWeight={history?.personalRecordWeight}
                    unitLabel={unitLabel}
                  />
                </div>

                {/* Repetitions Completed (Free Numeric Typing Input) */}
                <div>
                  <label
                    htmlFor="post-set-reps"
                    className="mb-1.5 block lab-eyebrow text-ink-secondary"
                  >
                    {t("timer.postSetRepsQuestion")}
                  </label>
                  <input
                    id="post-set-reps"
                    type="number"
                    inputMode="numeric"
                    min={0}
                    max={1000}
                    value={popupReps}
                    onChange={(e) => setPopupReps(e.target.value)}
                    placeholder={pendingCapture.defaultReps || "12"}
                    className="editorial-input min-h-[44px] text-center font-mono text-lg font-bold tabular-nums"
                  />
                </div>

                {/* Completed to end? */}
                <div>
                  <span className="mb-1.5 block lab-eyebrow text-ink-secondary">
                    {t("quickLog.completedToEnd")}
                  </span>
                  <div className="grid grid-cols-2 gap-2">
                    <button
                      type="button"
                      onClick={() => setPopupCompletedToEnd(true)}
                      className={`min-h-[42px] rounded-xl border px-2 py-2 text-xs font-bold uppercase tracking-wider transition-colors ${
                        popupCompletedToEnd
                          ? "border-[#1B432C] bg-[#0E2417] text-[#22C55E]"
                          : "border-hairline-strong bg-elevated text-ink-muted"
                      }`}
                    >
                      {t("common.yes")}
                    </button>
                    <button
                      type="button"
                      onClick={() => setPopupCompletedToEnd(false)}
                      className={`min-h-[42px] rounded-xl border px-2 py-2 text-xs font-bold uppercase tracking-wider transition-colors ${
                        !popupCompletedToEnd
                          ? "border-[#591D23] bg-[#2A1215] text-[#F87171]"
                          : "border-hairline-strong bg-elevated text-ink-muted"
                      }`}
                    >
                      {t("timer.postSetStoppedEarly")}
                    </button>
                  </div>
                </div>

                {/* Optional Effort Level (6 to 10) */}
                <div>
                  <span className="mb-1.5 block lab-eyebrow text-ink-secondary">
                    {t("quickLog.rpeLabel")}
                  </span>
                  <div className="grid grid-cols-5 gap-1.5">
                    {EFFORT_OPTIONS.map((val) => {
                      const active = popupRpe === val;
                      return (
                        <button
                          key={val}
                          type="button"
                          onClick={() => setPopupRpe(active ? null : val)}
                          className={`min-h-[40px] rounded-xl border py-1.5 font-mono text-xs font-bold transition-colors ${
                            active
                              ? "border-accent bg-accent text-accent-fg"
                              : "border-hairline-strong bg-elevated text-ink-secondary hover:text-ink"
                          }`}
                        >
                          {val}
                        </button>
                      );
                    })}
                  </div>
                </div>

                <p className="text-[11px] leading-relaxed text-ink-muted">
                  {t("timer.postSetDefaultHint")}
                </p>
              </div>

              {/* Pop-up Footer */}
              <div className="flex items-center gap-2 border-t border-hairline bg-canvas px-4 py-3 pb-[calc(0.75rem+env(safe-area-inset-bottom))] sm:px-5 sm:pb-3">
                <button
                  type="button"
                  onClick={handleDismissPopupWithDefaults}
                  className="btn-secondary min-h-[44px] flex-1 text-xs"
                >
                  {t("timer.postSetUseDefault")}
                </button>
                <button
                  type="submit"
                  className="btn-primary min-h-[44px] flex-[1.5] text-xs"
                >
                  <CheckCircle2 className="h-4 w-4" strokeWidth={2.25} />
                  <span>{t("timer.postSetConfirm")}</span>
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
    </div>
    <ConfirmModal
      open={Boolean(closeConfirmMsg)}
      title={language === "en" ? "Exit active exercise?" : "Sair do exercício?"}
      message={closeConfirmMsg ?? ""}
      confirmLabel={language === "en" ? "Exit" : "Sair"}
      cancelLabel={t("common.cancel")}
      variant="danger"
      onCancel={() => setCloseConfirmMsg(null)}
      onConfirm={handleConfirmClose}
    />
    </ModalPortal>
  );
}
