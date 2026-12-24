import type {
  SetMode,
  TrainingTechnique,
  WorkoutItemView,
} from "../api/types";
import type { AppLanguage } from "../i18n/types";

export type TimerPhase =
  | "IDLE"
  | "PREPARE"
  | "WORK"
  | "INTRA_REST"
  | "REST"
  | "COMPLETED";

export type TimerStatus = "IDLE" | "RUNNING" | "PAUSED" | "COMPLETED";

export interface AdaptiveTimerConfig {
  setMode: SetMode;
  trainingTechnique?: TrainingTechnique;
  cadence?: string | null;
  splitDayName?: string | null;
  setsCount: number;
  workSeconds: number;
  restSeconds: number;
  intraRestSeconds: number;
  clustersPerSet: number;
  timedWork: boolean;
  prepareSeconds: number;
}

export type AdaptiveTimerConfigPatch = Partial<
  Omit<AdaptiveTimerConfig, "setMode">
>;

export type TimerEvent =
  | {
      type: "COUNTDOWN_TICK";
      secondsLeft: 3 | 2 | 1;
      phase: TimerPhase;
      atMs: number;
    }
  | {
      type: "WORK_STARTED";
      setNumber: number;
      clusterNumber: number;
      atMs: number;
    }
  | {
      type: "INTRA_REST_STARTED";
      setNumber: number;
      clusterNumber: number;
      nextClusterNumber: number;
      atMs: number;
    }
  | {
      type: "REST_STARTED";
      setNumber: number;
      nextSetNumber: number;
      atMs: number;
    }
  | {
      type: "REST_ENDED";
      setNumber: number;
      atMs: number;
    }
  | {
      type: "SET_COMPLETED";
      setNumber: number;
      setMode: SetMode;
      trainingTechnique: TrainingTechnique;
      workSecondsActual: number;
      restSecondsActual: number;
      intraRestSecondsActual: number;
      clustersCompleted: number;
      atMs: number;
    }
  | {
      type: "EXERCISE_COMPLETED";
      totalSetsCompleted: number;
      totalWorkSeconds: number;
      totalRestSeconds: number;
      atMs: number;
    };

export interface AdaptiveTimerState {
  config: AdaptiveTimerConfig;
  status: TimerStatus;
  phase: TimerPhase;
  currentSet: number;
  currentCluster: number;
  completedSetsCount: number;

  phaseStartedAtMs: number | null;
  phaseTargetEndMs: number | null;
  phaseDurationMs: number;

  pausedAtMs: number | null;
  pausedRemainingMs: number | null;
  pausedElapsedMs: number;

  lastCountdownSpoken: number | null;

  // Per-set accumulators (milliseconds)
  currentSetWorkMs: number;
  currentSetIntraRestMs: number;
  currentSetRestMs: number;
  lastRestDurationMs: number;

  // Session totals (milliseconds)
  totalWorkMs: number;
  totalRestMs: number;
}

export interface TimerTransitionResult {
  state: AdaptiveTimerState;
  events: TimerEvent[];
}

export interface TimerSnapshot {
  remainingMs: number | null;
  elapsedMs: number;
  displayMs: number;
  progress: number;
  isManualWork: boolean;
  isCountdownCritical: boolean;
  nextPhaseLabel: string;
}

export interface TechniquePhaseCue {
  title: string;
  subtitle: string;
  blockCue: string | null;
  cadenceGuide: string | null;
}

export const DEFAULT_WORK_SECONDS_BY_MODE: Record<SetMode, number> = {
  STANDARD: 40,
  CLUSTER: 18,
  REST_PAUSE: 35,
  DROPSET: 25,
  EMOM: 60,
  AMRAP: 300,
  CUSTOM: 40,
};

export const DEFAULT_REST_SECONDS_BY_MODE: Record<SetMode, number> = {
  STANDARD: 60,
  CLUSTER: 120,
  REST_PAUSE: 120,
  DROPSET: 90,
  EMOM: 0,
  AMRAP: 60,
  CUSTOM: 60,
};

export const DEFAULT_INTRA_REST_BY_MODE: Record<SetMode, number> = {
  STANDARD: 0,
  CLUSTER: 15,
  REST_PAUSE: 15,
  DROPSET: 10,
  EMOM: 0,
  AMRAP: 0,
  CUSTOM: 0,
};

export const DEFAULT_CLUSTERS_BY_MODE: Record<SetMode, number> = {
  STANDARD: 1,
  CLUSTER: 3,
  REST_PAUSE: 2,
  DROPSET: 2,
  EMOM: 1,
  AMRAP: 1,
  CUSTOM: 1,
};

const MAX_TRANSITION_STEPS = 500;

function clampInt(value: number, min: number, max: number): number {
  if (!Number.isFinite(value)) return min;
  return Math.max(min, Math.min(max, Math.round(value)));
}

function defaultTechniqueForSetMode(setMode: SetMode): TrainingTechnique {
  switch (setMode) {
    case "CLUSTER":
      return "CLUSTER_SET";
    case "REST_PAUSE":
      return "REST_PAUSE";
    case "DROPSET":
      return "DROP_SET";
    case "EMOM":
      return "EMOM";
    case "AMRAP":
      return "AMRAP";
    default:
      return "STRAIGHT_SETS";
  }
}

export function decodeCadenceText(
  cadence: string | null | undefined,
  language: AppLanguage = "pt-BR"
): string | null {
  if (!cadence) return null;
  const parts = cadence
    .trim()
    .split("-")
    .map((p) => p.trim())
    .filter(Boolean);
  if (parts.length < 3) return cadence.trim() || null;
  const [ecc, bot, con, top] = parts;

  if (language === "en") {
    const segments = [`LOWER ${ecc}s`];
    if (bot && bot !== "0") segments.push(`PAUSE ${bot}s`);
    segments.push(
      `LIFT ${con.toUpperCase() === "X" ? "EXPLOSIVE" : `${con}s`}`
    );
    if (top && top !== "0") segments.push(`TOP ${top}s`);
    return segments.join(" · ");
  }

  if (language === "es") {
    const segments = [`BAJADA ${ecc}s`];
    if (bot && bot !== "0") segments.push(`PAUSA ${bot}s`);
    segments.push(
      `SUBIDA ${con.toUpperCase() === "X" ? "EXPLOSIVA" : `${con}s`}`
    );
    if (top && top !== "0") segments.push(`ARRIBA ${top}s`);
    return segments.join(" · ");
  }

  const segments = [`DESCIDA ${ecc}s`];
  if (bot && bot !== "0") {
    segments.push(`PAUSA ${bot}s`);
  }
  segments.push(
    `SUBIDA ${con.toUpperCase() === "X" ? "EXPLOSIVA" : `${con}s`}`
  );
  if (top && top !== "0") {
    segments.push(`TOPO ${top}s`);
  }
  return segments.join(" · ");
}

export function isForcedTimedMode(setMode: SetMode): boolean {
  return setMode === "EMOM" || setMode === "AMRAP";
}

export function supportsIntraRestMode(setMode: SetMode): boolean {
  return (
    setMode === "CLUSTER" ||
    setMode === "REST_PAUSE" ||
    setMode === "DROPSET" ||
    setMode === "CUSTOM"
  );
}

/**
 * Dynamic rest progression driven by scientific technique:
 * - ASCENDING_PYRAMID: scales rest UP (+15s per set, capped at 300s) as load climbs
 * - REVERSE_PYRAMID: scales rest DOWN (-15s per set, floored at 60s) after top heavy set
 * - BFR: enforces short metabolic rest (30s)
 */
export function getRestSecondsForSet(
  config: AdaptiveTimerConfig,
  completedSetNumber: number
): number {
  const baseRest = config.restSeconds;
  if (baseRest <= 0) return 0;

  const technique =
    config.trainingTechnique ?? defaultTechniqueForSetMode(config.setMode);
  const stepIndex = Math.max(0, completedSetNumber - 1);

  if (technique === "ASCENDING_PYRAMID") {
    return Math.min(300, baseRest + stepIndex * 15);
  }
  if (technique === "REVERSE_PYRAMID") {
    return Math.max(60, baseRest - stepIndex * 15);
  }
  if (technique === "BFR") {
    return Math.min(45, Math.max(30, baseRest));
  }
  return baseRest;
}

export function sanitizeConfig(raw: AdaptiveTimerConfig): AdaptiveTimerConfig {
  const mode = raw.setMode;
  const trainingTechnique =
    raw.trainingTechnique ?? defaultTechniqueForSetMode(mode);
  const setsCount = clampInt(raw.setsCount, 1, 50);
  const workSeconds = Number.isFinite(raw.workSeconds)
    ? clampInt(raw.workSeconds, 5, 3600)
    : DEFAULT_WORK_SECONDS_BY_MODE[mode];
  const prepareSeconds = clampInt(raw.prepareSeconds, 0, 15);
  const timedWork = isForcedTimedMode(mode) ? true : Boolean(raw.timedWork);

  let clustersPerSet = 1;
  let intraRestSeconds = 0;
  let restSeconds = clampInt(raw.restSeconds, 0, 3600);

  if (mode === "EMOM") {
    clustersPerSet = 1;
    intraRestSeconds = 0;
    restSeconds = 0;
  } else if (mode === "AMRAP" || mode === "STANDARD") {
    clustersPerSet = 1;
    intraRestSeconds = 0;
  } else if (mode === "CLUSTER" || mode === "REST_PAUSE") {
    const defaultBlocks =
      trainingTechnique === "MYO_REPS" ? 4 : DEFAULT_CLUSTERS_BY_MODE[mode];
    const defaultIntra =
      trainingTechnique === "MYO_REPS" ? 12 : DEFAULT_INTRA_REST_BY_MODE[mode];
    clustersPerSet = clampInt(
      raw.clustersPerSet >= 2 ? raw.clustersPerSet : defaultBlocks,
      2,
      20
    );
    intraRestSeconds = Number.isFinite(raw.intraRestSeconds)
      ? clampInt(raw.intraRestSeconds, 5, 1800)
      : defaultIntra;
  } else if (mode === "DROPSET") {
    clustersPerSet = clampInt(
      raw.clustersPerSet >= 2
        ? raw.clustersPerSet
        : DEFAULT_CLUSTERS_BY_MODE[mode],
      2,
      20
    );
    intraRestSeconds =
      Number.isFinite(raw.intraRestSeconds) && raw.intraRestSeconds >= 0
        ? clampInt(raw.intraRestSeconds, 0, 1800)
        : DEFAULT_INTRA_REST_BY_MODE[mode];
  } else {
    // CUSTOM
    clustersPerSet = clampInt(raw.clustersPerSet, 1, 20);
    intraRestSeconds =
      clustersPerSet >= 2 ? clampInt(raw.intraRestSeconds, 0, 1800) : 0;
  }

  return {
    setMode: mode,
    trainingTechnique,
    cadence: raw.cadence ? raw.cadence.trim() : null,
    splitDayName: raw.splitDayName ?? null,
    setsCount,
    workSeconds,
    restSeconds,
    intraRestSeconds,
    clustersPerSet,
    timedWork,
    prepareSeconds,
  };
}

function parseCadenceSecondsPerRep(cadence: string | null | undefined): number {
  if (!cadence) return 0;
  const parts = cadence
    .trim()
    .split("-")
    .map((p) => p.trim().toUpperCase())
    .filter(Boolean);
  if (parts.length < 3) return 0;
  let sum = 0;
  let parsed = 0;
  for (const token of parts) {
    if (token === "X") {
      sum += 1;
      parsed++;
    } else if (/^\d+$/.test(token)) {
      sum += Math.max(0, Math.min(10, Number.parseInt(token, 10)));
      parsed++;
    }
  }
  return parsed >= 3 ? sum : 0;
}

function extractMaxInt(text: string, fallback: number): number {
  const matches = text.match(/\d+/g);
  if (!matches || matches.length === 0) return fallback;
  let best = 0;
  for (const m of matches) {
    const n = Number.parseInt(m, 10);
    if (Number.isFinite(n) && n > best) best = n;
  }
  return best > 0 ? best : fallback;
}

function roundUpTo5(seconds: number): number {
  return Math.ceil(seconds / 5) * 5;
}

/**
 * Computes comfortable, realistic set work time adapted to the exercise's
 * X-X-X-X cadence, rep range (or isometric seconds), set mode, compound setup,
 * and unilateral execution.
 */
export function computeCadenceWorkSeconds(params: {
  repsTarget?: string | null;
  cadence?: string | null;
  setMode: SetMode;
  exerciseName?: string | null;
  restSeconds?: number | null;
}): number {
  const { repsTarget, cadence, setMode, exerciseName, restSeconds } = params;
  if (setMode === "EMOM") return 60;
  if (setMode === "AMRAP") return 300;

  const reps = (repsTarget ?? "").trim().toLowerCase();
  if (/\d+\s*s\b/.test(reps)) {
    const maxSec = extractMaxInt(reps, 45);
    return clampInt(roundUpTo5(maxSec + 5), 30, 180);
  }

  const nameLower = (exerciseName ?? "").toLowerCase();
  const isCompound =
    (restSeconds != null && restSeconds >= 105) ||
    /(squat|deadlift|bench press|overhead press|military press|row|pull-up|chin-up|pulldown|leg press|hip thrust|agachamento|levantamento terra|supino|desenvolvimento|remada|barra fixa|puxada)/.test(
      nameLower
    );
  const isUnilateral =
    /(single|one arm|one-arm|one leg|one-leg|unilateral|alternat|bulgarian|split squat|lunge|step-up|step up|búlgaro|bulgaro|afundo|avanço|avanco|alternad)/.test(
      nameLower
    );

  const cadenceSeconds = parseCadenceSecondsPerRep(cadence);
  const secPerRep =
    (cadenceSeconds > 0 ? cadenceSeconds : isCompound ? 3.5 : 3.0) + 0.5;

  if (setMode === "CLUSTER") {
    const xIdx = reps.indexOf("x");
    const clusterReps =
      xIdx >= 0
        ? clampInt(extractMaxInt(reps.slice(xIdx + 1), 3), 1, 8)
        : 3;
    return clampInt(roundUpTo5(Math.ceil(clusterReps * secPerRep + 8)), 20, 55);
  }

  if (setMode === "REST_PAUSE" || setMode === "DROPSET") {
    const firstSeg = reps.includes("+") ? reps.split("+")[0] : reps;
    const mainReps = clampInt(extractMaxInt(firstSeg, 10), 4, 20);
    const factor = isUnilateral ? 1.5 : 1.0;
    return clampInt(
      roundUpTo5(Math.ceil(mainReps * secPerRep * factor + 8)),
      25,
      70
    );
  }

  const maxReps = clampInt(extractMaxInt(reps, 10), 1, 30);
  const activeSeconds = maxReps * secPerRep * (isUnilateral ? 1.7 : 1.0);
  const setupBuffer = isCompound ? 12 : 8;
  return clampInt(roundUpTo5(Math.ceil(activeSeconds + setupBuffer)), 40, 180);
}

export function createConfigFromWorkoutItem(
  item: Pick<
    WorkoutItemView,
    | "setMode"
    | "setsCount"
    | "workSeconds"
    | "restSeconds"
    | "intraRestSeconds"
    | "clustersPerSet"
  > & {
    trainingTechnique?: TrainingTechnique | null;
    cadence?: string | null;
    repsTarget?: string | null;
    exerciseName?: string | null;
    exercise?: { nameEn?: string | null; namePt?: string | null } | null;
  },
  splitDayName?: string | null
): AdaptiveTimerConfig {
  const mode = item.setMode;
  const trainingTechnique =
    item.trainingTechnique ?? defaultTechniqueForSetMode(mode);

  const explicitWorkSeconds =
    item.workSeconds != null && item.workSeconds > 0 ? item.workSeconds : null;

  let workSeconds: number;
  if (item.repsTarget && item.repsTarget.trim().length > 0) {
    const exerciseLabel = [
      item.exerciseName,
      item.exercise?.nameEn,
      item.exercise?.namePt,
    ]
      .filter(Boolean)
      .join(" ");
    const adaptedWork = computeCadenceWorkSeconds({
      repsTarget: item.repsTarget,
      cadence: item.cadence ?? null,
      setMode: mode,
      exerciseName: exerciseLabel,
      restSeconds: item.restSeconds,
    });
    workSeconds =
      explicitWorkSeconds != null
        ? Math.max(explicitWorkSeconds, adaptedWork)
        : adaptedWork;
  } else {
    workSeconds = explicitWorkSeconds ?? DEFAULT_WORK_SECONDS_BY_MODE[mode];
  }

  const restSeconds =
    item.restSeconds != null && item.restSeconds >= 0
      ? item.restSeconds
      : DEFAULT_REST_SECONDS_BY_MODE[mode];

  const defaultClusters =
    trainingTechnique === "MYO_REPS" ? 4 : DEFAULT_CLUSTERS_BY_MODE[mode];

  const clustersPerSet =
    item.clustersPerSet != null && item.clustersPerSet >= 1
      ? item.clustersPerSet
      : defaultClusters;

  const intraRestSeconds =
    item.intraRestSeconds != null && item.intraRestSeconds >= 0
      ? item.intraRestSeconds
      : clustersPerSet >= 2
        ? trainingTechnique === "MYO_REPS"
          ? 12
          : DEFAULT_INTRA_REST_BY_MODE[mode] || 15
        : DEFAULT_INTRA_REST_BY_MODE[mode];

  return sanitizeConfig({
    setMode: mode,
    trainingTechnique,
    cadence: item.cadence ?? null,
    splitDayName: splitDayName ?? null,
    setsCount: item.setsCount || 1,
    workSeconds,
    restSeconds,
    intraRestSeconds,
    clustersPerSet,
    timedWork: true,
    prepareSeconds: 3,
  });
}

export function createInitialState(
  config: AdaptiveTimerConfig
): AdaptiveTimerState {
  const clean = sanitizeConfig(config);
  return {
    config: clean,
    status: "IDLE",
    phase: "IDLE",
    currentSet: 1,
    currentCluster: 1,
    completedSetsCount: 0,
    phaseStartedAtMs: null,
    phaseTargetEndMs: null,
    phaseDurationMs: clean.timedWork ? clean.workSeconds * 1000 : 0,
    pausedAtMs: null,
    pausedRemainingMs: null,
    pausedElapsedMs: 0,
    lastCountdownSpoken: null,
    currentSetWorkMs: 0,
    currentSetIntraRestMs: 0,
    currentSetRestMs: 0,
    lastRestDurationMs: 0,
    totalWorkMs: 0,
    totalRestMs: 0,
  };
}

export function reset(config: AdaptiveTimerConfig): AdaptiveTimerState {
  return createInitialState(config);
}

function maybeEmitCountdown(
  state: AdaptiveTimerState,
  nowMs: number,
  events: TimerEvent[]
): AdaptiveTimerState {
  if (state.status !== "RUNNING" || state.phaseTargetEndMs === null) {
    return state;
  }
  const remainingMs = state.phaseTargetEndMs - nowMs;
  if (remainingMs <= 0) {
    return state;
  }
  const secondsLeft = Math.ceil(remainingMs / 1000);
  if (secondsLeft !== 3 && secondsLeft !== 2 && secondsLeft !== 1) {
    return state;
  }
  if (
    state.lastCountdownSpoken !== null &&
    secondsLeft >= state.lastCountdownSpoken
  ) {
    return state;
  }
  events.push({
    type: "COUNTDOWN_TICK",
    secondsLeft,
    phase: state.phase,
    atMs: nowMs,
  });
  return {
    ...state,
    lastCountdownSpoken: secondsLeft,
  };
}

function enterWorkPhase(
  state: AdaptiveTimerState,
  setNumber: number,
  clusterNumber: number,
  startMs: number,
  events: TimerEvent[]
): AdaptiveTimerState {
  const { timedWork, workSeconds } = state.config;
  const durationMs = timedWork ? workSeconds * 1000 : 0;

  events.push({
    type: "WORK_STARTED",
    setNumber,
    clusterNumber,
    atMs: startMs,
  });

  return {
    ...state,
    status: "RUNNING",
    phase: "WORK",
    currentSet: setNumber,
    currentCluster: clusterNumber,
    phaseStartedAtMs: startMs,
    phaseTargetEndMs: timedWork ? startMs + durationMs : null,
    phaseDurationMs: durationMs,
    pausedAtMs: null,
    pausedRemainingMs: null,
    pausedElapsedMs: 0,
    lastCountdownSpoken: null,
  };
}

function enterIntraRestPhase(
  state: AdaptiveTimerState,
  setNumber: number,
  clusterNumber: number,
  startMs: number,
  events: TimerEvent[]
): AdaptiveTimerState {
  const durationMs = state.config.intraRestSeconds * 1000;
  const nextClusterNumber = clusterNumber + 1;

  events.push({
    type: "INTRA_REST_STARTED",
    setNumber,
    clusterNumber,
    nextClusterNumber,
    atMs: startMs,
  });

  return {
    ...state,
    status: "RUNNING",
    phase: "INTRA_REST",
    currentSet: setNumber,
    currentCluster: clusterNumber,
    phaseStartedAtMs: startMs,
    phaseTargetEndMs: startMs + durationMs,
    phaseDurationMs: durationMs,
    pausedAtMs: null,
    pausedRemainingMs: null,
    pausedElapsedMs: 0,
    lastCountdownSpoken: null,
  };
}

function enterRestPhase(
  state: AdaptiveTimerState,
  setNumber: number,
  nextSetNumber: number,
  startMs: number,
  durationMs: number,
  targetEndMs: number,
  events: TimerEvent[]
): AdaptiveTimerState {
  events.push({
    type: "REST_STARTED",
    setNumber,
    nextSetNumber,
    atMs: startMs,
  });

  return {
    ...state,
    status: "RUNNING",
    phase: "REST",
    currentSet: setNumber,
    phaseStartedAtMs: startMs,
    phaseTargetEndMs: targetEndMs,
    phaseDurationMs: durationMs,
    pausedAtMs: null,
    pausedRemainingMs: null,
    pausedElapsedMs: 0,
    lastCountdownSpoken: null,
  };
}

function enterCompletedPhase(
  state: AdaptiveTimerState,
  atMs: number,
  events: TimerEvent[]
): AdaptiveTimerState {
  events.push({
    type: "EXERCISE_COMPLETED",
    totalSetsCompleted: state.completedSetsCount,
    totalWorkSeconds: Math.round(state.totalWorkMs / 1000),
    totalRestSeconds: Math.round(state.totalRestMs / 1000),
    atMs,
  });

  return {
    ...state,
    status: "COMPLETED",
    phase: "COMPLETED",
    phaseStartedAtMs: atMs,
    phaseTargetEndMs: null,
    phaseDurationMs: 0,
    pausedAtMs: null,
    pausedRemainingMs: null,
    pausedElapsedMs: 0,
    lastCountdownSpoken: null,
  };
}

function emitSetCompletedAndContinue(
  state: AdaptiveTimerState,
  atMs: number,
  restSecondsActual: number,
  events: TimerEvent[],
  skipRestBetweenSets: boolean
): AdaptiveTimerState {
  const setNumber = state.currentSet;
  const workSecondsActual = Math.round(state.currentSetWorkMs / 1000);
  const intraRestSecondsActual = Math.round(state.currentSetIntraRestMs / 1000);
  const clustersCompleted = state.config.clustersPerSet;
  const trainingTechnique =
    state.config.trainingTechnique ??
    defaultTechniqueForSetMode(state.config.setMode);

  events.push({
    type: "SET_COMPLETED",
    setNumber,
    setMode: state.config.setMode,
    trainingTechnique,
    workSecondsActual,
    restSecondsActual,
    intraRestSecondsActual,
    clustersCompleted,
    atMs,
  });

  const nextCompleted = state.completedSetsCount + 1;
  const resetSetState: AdaptiveTimerState = {
    ...state,
    completedSetsCount: nextCompleted,
    currentSetWorkMs: 0,
    currentSetIntraRestMs: 0,
    currentSetRestMs: 0,
  };

  if (setNumber >= state.config.setsCount) {
    return enterCompletedPhase(resetSetState, atMs, events);
  }

  const nextSetNumber = setNumber + 1;
  const dynamicRestSec = getRestSecondsForSet(state.config, setNumber);

  if (!skipRestBetweenSets && dynamicRestSec > 0) {
    const restMs = dynamicRestSec * 1000;
    return enterRestPhase(
      resetSetState,
      setNumber,
      nextSetNumber,
      atMs,
      restMs,
      atMs + restMs,
      events
    );
  }

  return enterWorkPhase(
    { ...resetSetState, lastRestDurationMs: 0 },
    nextSetNumber,
    1,
    atMs,
    events
  );
}

function transitionFromCurrentPhase(
  state: AdaptiveTimerState,
  transitionMs: number,
  isManualAdvance: boolean,
  events: TimerEvent[]
): AdaptiveTimerState {
  const { config, phase, currentSet, currentCluster } = state;
  const elapsedMs =
    state.status === "PAUSED"
      ? state.pausedElapsedMs
      : state.phaseStartedAtMs !== null
        ? Math.max(0, transitionMs - state.phaseStartedAtMs)
        : 0;

  if (phase === "PREPARE") {
    return enterWorkPhase(state, 1, 1, transitionMs, events);
  }

  if (phase === "WORK") {
    const updatedWorkMs = state.currentSetWorkMs + elapsedMs;
    const updatedTotalWorkMs = state.totalWorkMs + elapsedMs;
    const afterWork: AdaptiveTimerState = {
      ...state,
      currentSetWorkMs: updatedWorkMs,
      totalWorkMs: updatedTotalWorkMs,
    };

    if (config.setMode === "EMOM") {
      if (isManualAdvance && state.phaseTargetEndMs !== null) {
        const remainingMs = Math.max(
          0,
          state.status === "PAUSED"
            ? (state.pausedRemainingMs ?? 0)
            : state.phaseTargetEndMs - transitionMs
        );
        if (remainingMs > 0) {
          const nextSetNumber =
            currentSet < config.setsCount ? currentSet + 1 : currentSet;
          return enterRestPhase(
            afterWork,
            currentSet,
            nextSetNumber,
            transitionMs,
            remainingMs,
            transitionMs + remainingMs,
            events
          );
        }
      }
      return emitSetCompletedAndContinue(afterWork, transitionMs, 0, events, true);
    }

    if (currentCluster < config.clustersPerSet) {
      if (config.intraRestSeconds > 0) {
        return enterIntraRestPhase(
          afterWork,
          currentSet,
          currentCluster,
          transitionMs,
          events
        );
      }
      return enterWorkPhase(
        afterWork,
        currentSet,
        currentCluster + 1,
        transitionMs,
        events
      );
    }

    const prevRestSec = Math.round(state.lastRestDurationMs / 1000);
    return emitSetCompletedAndContinue(
      afterWork,
      transitionMs,
      prevRestSec,
      events,
      false
    );
  }

  if (phase === "INTRA_REST") {
    const afterIntra: AdaptiveTimerState = {
      ...state,
      currentSetIntraRestMs: state.currentSetIntraRestMs + elapsedMs,
      totalRestMs: state.totalRestMs + elapsedMs,
    };
    return enterWorkPhase(
      afterIntra,
      currentSet,
      currentCluster + 1,
      transitionMs,
      events
    );
  }

  if (phase === "REST") {
    const updatedTotalRestMs = state.totalRestMs + elapsedMs;
    events.push({
      type: "REST_ENDED",
      setNumber: currentSet,
      atMs: transitionMs,
    });

    if (config.setMode === "EMOM") {
      const emomState: AdaptiveTimerState = {
        ...state,
        currentSetRestMs: state.currentSetRestMs + elapsedMs,
        totalRestMs: updatedTotalRestMs,
      };
      const restSec = Math.round(emomState.currentSetRestMs / 1000);
      return emitSetCompletedAndContinue(
        emomState,
        transitionMs,
        restSec,
        events,
        true
      );
    }

    const nextSetState: AdaptiveTimerState = {
      ...state,
      totalRestMs: updatedTotalRestMs,
      lastRestDurationMs: elapsedMs,
    };
    return enterWorkPhase(nextSetState, currentSet + 1, 1, transitionMs, events);
  }

  return state;
}

export function start(
  state: AdaptiveTimerState,
  nowMs: number
): TimerTransitionResult {
  if (state.status !== "IDLE" && state.status !== "COMPLETED") {
    return { state, events: [] };
  }

  const base = createInitialState(state.config);
  const events: TimerEvent[] = [];

  if (base.config.prepareSeconds > 0) {
    const prepMs = base.config.prepareSeconds * 1000;
    let nextState: AdaptiveTimerState = {
      ...base,
      status: "RUNNING",
      phase: "PREPARE",
      phaseStartedAtMs: nowMs,
      phaseTargetEndMs: nowMs + prepMs,
      phaseDurationMs: prepMs,
      lastCountdownSpoken: null,
    };
    nextState = maybeEmitCountdown(nextState, nowMs, events);
    return { state: nextState, events };
  }

  let nextState = enterWorkPhase(base, 1, 1, nowMs, events);
  nextState = maybeEmitCountdown(nextState, nowMs, events);
  return { state: nextState, events };
}

export function pause(
  state: AdaptiveTimerState,
  nowMs: number
): TimerTransitionResult {
  if (state.status !== "RUNNING") {
    return { state, events: [] };
  }

  const flushed = tick(state, nowMs);
  if (flushed.state.status !== "RUNNING") {
    return flushed;
  }

  const s = flushed.state;
  const elapsedMs =
    s.phaseStartedAtMs !== null ? Math.max(0, nowMs - s.phaseStartedAtMs) : 0;
  const remainingMs =
    s.phaseTargetEndMs !== null
      ? Math.max(0, s.phaseTargetEndMs - nowMs)
      : null;

  return {
    state: {
      ...s,
      status: "PAUSED",
      pausedAtMs: nowMs,
      pausedElapsedMs: elapsedMs,
      pausedRemainingMs: remainingMs,
    },
    events: flushed.events,
  };
}

export function resume(
  state: AdaptiveTimerState,
  nowMs: number
): TimerTransitionResult {
  if (state.status !== "PAUSED") {
    return { state, events: [] };
  }

  const phaseStartedAtMs = nowMs - state.pausedElapsedMs;
  const phaseTargetEndMs =
    state.pausedRemainingMs !== null ? nowMs + state.pausedRemainingMs : null;

  const resumed: AdaptiveTimerState = {
    ...state,
    status: "RUNNING",
    phaseStartedAtMs,
    phaseTargetEndMs,
    pausedAtMs: null,
    pausedRemainingMs: null,
    pausedElapsedMs: 0,
  };

  return tick(resumed, nowMs);
}

export function tick(
  state: AdaptiveTimerState,
  nowMs: number
): TimerTransitionResult {
  if (state.status !== "RUNNING") {
    return { state, events: [] };
  }

  let current = state;
  const events: TimerEvent[] = [];
  let steps = 0;

  while (
    current.status === "RUNNING" &&
    current.phaseTargetEndMs !== null &&
    nowMs >= current.phaseTargetEndMs &&
    steps < MAX_TRANSITION_STEPS
  ) {
    const boundaryMs = current.phaseTargetEndMs;
    current = transitionFromCurrentPhase(current, boundaryMs, false, events);
    steps += 1;
  }

  if (current.status === "RUNNING") {
    current = maybeEmitCountdown(current, nowMs, events);
  }

  return { state: current, events };
}

export interface WarmupRampSet {
  setIndex: number;
  pct: number;
  weight: number;
  reps: number;
}

/**
 * Generates progressive warm-up sets (Strong/Hevy style) rounded to real gym
 * increments (2.5 kg or 5 lb). Skips light isolation/bodyweight lifts automatically.
 */
export function computeWarmupRampSets(
  workingWeight: number | null | undefined,
  unit: "KG" | "LB" = "KG"
): WarmupRampSet[] {
  if (workingWeight == null || !Number.isFinite(workingWeight)) return [];
  const minThreshold = unit === "LB" ? 55 : 25;
  if (workingWeight < minThreshold) return [];

  const step = unit === "LB" ? 5 : 2.5;
  const heavyThreshold = unit === "LB" ? 135 : 60;
  const roundToStep = (w: number) => Math.max(step, Math.round(w / step) * step);

  const scheme =
    workingWeight >= heavyThreshold
      ? [
          { pct: 50, reps: 8 },
          { pct: 70, reps: 5 },
          { pct: 85, reps: 2 },
        ]
      : [
          { pct: 55, reps: 8 },
          { pct: 80, reps: 3 },
        ];

  const out: WarmupRampSet[] = [];
  let prevWeight = 0;
  for (let i = 0; i < scheme.length; i++) {
    const w = roundToStep((workingWeight * scheme[i].pct) / 100);
    if (w < workingWeight && w > prevWeight) {
      out.push({
        setIndex: out.length + 1,
        pct: scheme[i].pct,
        weight: w,
        reps: scheme[i].reps,
      });
      prevWeight = w;
    }
  }
  return out;
}

/**
 * Live +/- seconds adjuster for the currently active countdown phase (e.g. -15s / +15s during REST).
 */
export function adjustCurrentPhaseSeconds(
  state: AdaptiveTimerState,
  deltaSeconds: number,
  nowMs: number
): AdaptiveTimerState {
  if (
    (state.status !== "RUNNING" && state.status !== "PAUSED") ||
    (state.phase !== "REST" && state.phase !== "INTRA_REST" && state.phase !== "WORK")
  ) {
    return state;
  }

  const deltaMs = Math.round(deltaSeconds * 1000);
  if (deltaMs === 0) return state;

  if (state.status === "PAUSED") {
    if (state.pausedRemainingMs === null) return state;
    const nextRemaining = clampInt(state.pausedRemainingMs + deltaMs, 5_000, 1_800_000);
    return {
      ...state,
      pausedRemainingMs: nextRemaining,
      phaseDurationMs: Math.max(state.phaseDurationMs, nextRemaining + state.pausedElapsedMs),
      lastCountdownSpoken: nextRemaining > 3_500 ? null : state.lastCountdownSpoken,
    };
  }

  if (state.phaseTargetEndMs === null) return state;
  const currentRemaining = Math.max(0, state.phaseTargetEndMs - nowMs);
  const nextRemaining = clampInt(currentRemaining + deltaMs, 5_000, 1_800_000);
  const nextTargetEndMs = nowMs + nextRemaining;
  const elapsedSoFar =
    state.phaseStartedAtMs !== null ? Math.max(0, nowMs - state.phaseStartedAtMs) : 0;

  return {
    ...state,
    phaseTargetEndMs: nextTargetEndMs,
    phaseDurationMs: Math.max(state.phaseDurationMs, elapsedSoFar + nextRemaining),
    lastCountdownSpoken: nextRemaining > 3_500 ? null : state.lastCountdownSpoken,
  };
}

export function advancePhase(
  state: AdaptiveTimerState,
  nowMs: number
): TimerTransitionResult {
  if (state.status !== "RUNNING" && state.status !== "PAUSED") {
    return { state, events: [] };
  }

  const events: TimerEvent[] = [];
  let current = state;

  if (current.status === "RUNNING") {
    const ticked = tick(current, nowMs);
    current = ticked.state;
    events.push(...ticked.events);
    if (current.status !== "RUNNING") {
      return { state: current, events };
    }
  }

  current = transitionFromCurrentPhase(current, nowMs, true, events);
  if (current.status === "RUNNING") {
    current = maybeEmitCountdown(current, nowMs, events);
  }

  return { state: current, events };
}

export function updateConfig(
  state: AdaptiveTimerState,
  patch: AdaptiveTimerConfigPatch,
  nowMs: number
): TimerTransitionResult {
  const isActive = state.status === "RUNNING" || state.status === "PAUSED";
  const merged = sanitizeConfig({
    ...state.config,
    ...patch,
    setMode: state.config.setMode,
  });

  const nextConfig: AdaptiveTimerConfig = isActive
    ? {
        ...merged,
        setsCount: Math.max(state.currentSet, merged.setsCount),
      }
    : merged;

  if (state.status === "IDLE") {
    return {
      state: {
        ...state,
        config: nextConfig,
        phaseDurationMs: nextConfig.timedWork
          ? nextConfig.workSeconds * 1000
          : 0,
      },
      events: [],
    };
  }

  if (state.status === "COMPLETED") {
    return {
      state: {
        ...state,
        config: nextConfig,
      },
      events: [],
    };
  }

  const currentCluster = Math.min(state.currentCluster, nextConfig.clustersPerSet);
  const elapsedMs =
    state.status === "PAUSED"
      ? state.pausedElapsedMs
      : state.phaseStartedAtMs !== null
        ? Math.max(0, nowMs - state.phaseStartedAtMs)
        : 0;

  let phaseDurationMs = state.phaseDurationMs;
  let nextRemainingMs: number | null =
    state.status === "PAUSED"
      ? state.pausedRemainingMs
      : state.phaseTargetEndMs !== null
        ? Math.max(0, state.phaseTargetEndMs - nowMs)
        : null;

  if (state.phase === "WORK") {
    if (!nextConfig.timedWork) {
      phaseDurationMs = 0;
      nextRemainingMs = null;
    } else {
      phaseDurationMs = nextConfig.workSeconds * 1000;
      nextRemainingMs = Math.max(0, phaseDurationMs - elapsedMs);
    }
  } else if (state.phase === "INTRA_REST") {
    phaseDurationMs = nextConfig.intraRestSeconds * 1000;
    nextRemainingMs = Math.max(0, phaseDurationMs - elapsedMs);
  } else if (state.phase === "REST" && nextConfig.setMode !== "EMOM") {
    phaseDurationMs =
      getRestSecondsForSet(nextConfig, state.currentSet) * 1000;
    nextRemainingMs = Math.max(0, phaseDurationMs - elapsedMs);
  } else if (state.phase === "PREPARE") {
    phaseDurationMs = nextConfig.prepareSeconds * 1000;
    nextRemainingMs = Math.max(0, phaseDurationMs - elapsedMs);
  }

  const resetCountdown =
    nextRemainingMs === null || nextRemainingMs > 3000
      ? null
      : state.lastCountdownSpoken;

  if (state.status === "PAUSED") {
    return {
      state: {
        ...state,
        config: nextConfig,
        currentCluster,
        phaseDurationMs,
        pausedRemainingMs: nextRemainingMs,
        lastCountdownSpoken: resetCountdown,
      },
      events: [],
    };
  }

  const updatedRunning: AdaptiveTimerState = {
    ...state,
    config: nextConfig,
    currentCluster,
    phaseDurationMs,
    phaseTargetEndMs:
      nextRemainingMs !== null ? nowMs + nextRemainingMs : null,
    lastCountdownSpoken: resetCountdown,
  };

  return tick(updatedRunning, nowMs);
}

export function getBlockUnitLabel(
  setMode: SetMode,
  trainingTechnique?: TrainingTechnique,
  language: AppLanguage = "pt-BR"
): string {
  if (trainingTechnique === "MYO_REPS") {
    if (language === "en") return "Myo Mini-Set";
    if (language === "es") return "Myo Mini-Serie";
    return "Myo Mini-Série";
  }
  if (
    trainingTechnique === "DROP_SET" ||
    trainingTechnique === "STRIP_SET" ||
    trainingTechnique === "MECHANICAL_DROP_SET"
  ) {
    return "Drop";
  }
  switch (setMode) {
    case "CLUSTER":
      return "Cluster";
    case "REST_PAUSE":
      return language === "en"
        ? "Block"
        : language === "es"
          ? "Bloque"
          : "Bloco";
    case "DROPSET":
      return "Drop";
    default:
      return language === "en"
        ? "Block"
        : language === "es"
          ? "Bloque"
          : "Bloco";
  }
}

function pickLang(
  language: AppLanguage,
  pt: string,
  en: string,
  es: string
): string {
  if (language === "en") return en;
  if (language === "es") return es;
  return pt;
}

export function getTechniquePhaseCue(
  state: AdaptiveTimerState,
  language: AppLanguage = "pt-BR"
): TechniquePhaseCue {
  const { config, phase, currentSet, currentCluster } = state;
  const technique =
    config.trainingTechnique ?? defaultTechniqueForSetMode(config.setMode);
  const cadenceGuide = decodeCadenceText(config.cadence, language);

  if (phase === "PREPARE") {
    return {
      title: pickLang(language, "Preparação", "Get Ready", "Preparación"),
      subtitle: pickLang(
        language,
        "Ajuste postura, pegada e respiração antes de iniciar",
        "Set your posture, grip, and breathing before starting",
        "Ajusta postura, agarre y respiración antes de empezar"
      ),
      blockCue: null,
      cadenceGuide,
    };
  }

  if (phase === "COMPLETED") {
    return {
      title: pickLang(
        language,
        "Exercício concluído",
        "Exercise Complete",
        "Ejercicio completado"
      ),
      subtitle: pickLang(
        language,
        "Todas as séries programadas foram finalizadas",
        "All scheduled sets have been completed",
        "Todas las series programadas fueron completadas"
      ),
      blockCue: null,
      cadenceGuide,
    };
  }

  if (phase === "IDLE") {
    return {
      title: pickLang(
        language,
        "Pronto para iniciar",
        "Ready to Start",
        "Listo para iniciar"
      ),
      subtitle: pickLang(
        language,
        "Confira o histórico anterior ou inicie o cronômetro adaptativo",
        "Review your previous session or start the adaptive timer",
        "Revisa tu historial anterior o inicia el cronómetro adaptativo"
      ),
      blockCue: getTechniqueSetHint(technique, 1, config.setsCount, language),
      cadenceGuide,
    };
  }

  if (phase === "INTRA_REST") {
    if (technique === "MYO_REPS") {
      const totalMinis = Math.max(1, config.clustersPerSet - 1);
      return {
        title: pickLang(
          language,
          `Micro-pausa (${config.intraRestSeconds}s)`,
          `Micro-Pause (${config.intraRestSeconds}s)`,
          `Micro-pausa (${config.intraRestSeconds}s)`
        ),
        subtitle: pickLang(
          language,
          `Respire 3–5 vezes antes da Myo Mini-Série ${currentCluster}/${totalMinis}`,
          `Take 3–5 breaths before Myo Mini-Set ${currentCluster}/${totalMinis}`,
          `Respira 3–5 veces antes de la Myo Mini-Serie ${currentCluster}/${totalMinis}`
        ),
        blockCue: pickLang(
          language,
          "Mantenha a carga — 3 a 5 reps no próximo bloco",
          "Keep the same load — 3 to 5 reps next block",
          "Mantén la carga — 3 a 5 reps en el próximo bloque"
        ),
        cadenceGuide,
      };
    }
    if (technique === "STRIP_SET") {
      return {
        title: pickLang(language, "Tirar anilha", "Strip Plate", "Quitar disco"),
        subtitle: pickLang(
          language,
          "Remova uma anilha de cada lado rapidamente para o próximo drop",
          "Quickly strip a plate from each side for the next drop",
          "Retira un disco de cada lado rápido para el siguiente drop"
        ),
        blockCue: pickLang(
          language,
          `Drop ${currentCluster + 1}/${config.clustersPerSet} a seguir`,
          `Drop ${currentCluster + 1}/${config.clustersPerSet} up next`,
          `Drop ${currentCluster + 1}/${config.clustersPerSet} a continuación`
        ),
        cadenceGuide,
      };
    }
    if (technique === "MECHANICAL_DROP_SET") {
      return {
        title: pickLang(
          language,
          "Mudar ângulo / pegada",
          "Change Angle / Grip",
          "Cambiar ángulo / agarre"
        ),
        subtitle: pickLang(
          language,
          "Troque para variação mecanicamente mais favorável sem reduzir peso",
          "Switch to a mechanically easier variation without dropping load",
          "Cambia a una variación mecánicamente más fácil sin bajar peso"
        ),
        blockCue: pickLang(
          language,
          `Variação ${currentCluster + 1}/${config.clustersPerSet} a seguir`,
          `Variation ${currentCluster + 1}/${config.clustersPerSet} up next`,
          `Variación ${currentCluster + 1}/${config.clustersPerSet} a continuación`
        ),
        cadenceGuide,
      };
    }
    if (technique === "DROP_SET" || config.setMode === "DROPSET") {
      return {
        title: pickLang(language, "Reduzir carga", "Drop Weight", "Bajar carga"),
        subtitle: pickLang(
          language,
          "Diminua 20–30% da carga imediatamente para estender a série",
          "Drop load by 20–30% immediately to extend the set",
          "Reduce 20–30% de la carga al instante para extender la serie"
        ),
        blockCue: pickLang(
          language,
          `Drop ${currentCluster + 1}/${config.clustersPerSet} a seguir`,
          `Drop ${currentCluster + 1}/${config.clustersPerSet} up next`,
          `Drop ${currentCluster + 1}/${config.clustersPerSet} a continuación`
        ),
        cadenceGuide,
      };
    }
    if (technique === "REST_PAUSE" || config.setMode === "REST_PAUSE") {
      const totalExt = Math.max(1, config.clustersPerSet - 1);
      return {
        title: pickLang(
          language,
          "Pausa Rest-Pause",
          "Rest-Pause Break",
          "Pausa Rest-Pause"
        ),
        subtitle: pickLang(
          language,
          "Recupere rapidamente o ATP antes da extensão Rest-Pause",
          "Briefly recover ATP before your Rest-Pause extension",
          "Recupera ATP rápido antes de la extensión Rest-Pause"
        ),
        blockCue: pickLang(
          language,
          `Extensão ${currentCluster}/${totalExt} a seguir`,
          `Extension ${currentCluster}/${totalExt} up next`,
          `Extensión ${currentCluster}/${totalExt} a continuación`
        ),
        cadenceGuide,
      };
    }
    return {
      title: pickLang(
        language,
        `Microdescanso (${config.intraRestSeconds}s)`,
        `Micro-Rest (${config.intraRestSeconds}s)`,
        `Microdescanso (${config.intraRestSeconds}s)`
      ),
      subtitle: pickLang(
        language,
        `Recuperação intra-série antes do Cluster ${currentCluster + 1}/${config.clustersPerSet}`,
        `Intra-set recovery before Cluster ${currentCluster + 1}/${config.clustersPerSet}`,
        `Recuperación intra-serie antes del Cluster ${currentCluster + 1}/${config.clustersPerSet}`
      ),
      blockCue: `Cluster ${currentCluster + 1}/${config.clustersPerSet}`,
      cadenceGuide,
    };
  }

  if (phase === "REST") {
    const plannedRest = getRestSecondsForSet(config, currentSet);
    if (config.setMode === "EMOM") {
      return {
        title: pickLang(language, "Descanso EMOM", "EMOM Rest", "Descanso EMOM"),
        subtitle: pickLang(
          language,
          "Aguarde a virada do próximo minuto para o round seguinte",
          "Wait for the top of the next minute for the next round",
          "Espera al inicio del próximo minuto para la siguiente ronda"
        ),
        blockCue: pickLang(
          language,
          `Round ${Math.min(config.setsCount, currentSet + 1)}/${config.setsCount} em breve`,
          `Round ${Math.min(config.setsCount, currentSet + 1)}/${config.setsCount} coming up`,
          `Ronda ${Math.min(config.setsCount, currentSet + 1)}/${config.setsCount} pronto`
        ),
        cadenceGuide,
      };
    }
    if (technique === "ASCENDING_PYRAMID") {
      return {
        title: pickLang(
          language,
          `Descanso Pirâmide (${plannedRest}s)`,
          `Pyramid Rest (${plannedRest}s)`,
          `Descanso Pirámide (${plannedRest}s)`
        ),
        subtitle: pickLang(
          language,
          "Aumente a carga para a próxima série — descanso escalado para carga maior",
          "Increase weight for the next set — rest scaled for heavier load",
          "Aumenta la carga para la próxima serie — descanso escalado"
        ),
        blockCue: pickLang(
          language,
          `Próxima: Série ${currentSet + 1}/${config.setsCount} (+carga)`,
          `Next: Set ${currentSet + 1}/${config.setsCount} (+load)`,
          `Siguiente: Serie ${currentSet + 1}/${config.setsCount} (+carga)`
        ),
        cadenceGuide,
      };
    }
    if (technique === "REVERSE_PYRAMID") {
      return {
        title: pickLang(
          language,
          `Descanso RPT (${plannedRest}s)`,
          `RPT Rest (${plannedRest}s)`,
          `Descanso RPT (${plannedRest}s)`
        ),
        subtitle: pickLang(
          language,
          "Reduza 10–15% da carga e busque +1–2 reps na próxima série",
          "Reduce weight by 10–15% and aim for +1–2 reps next set",
          "Reduce 10–15% de la carga y busca +1–2 reps en la próxima serie"
        ),
        blockCue: pickLang(
          language,
          `Próxima: Série ${currentSet + 1}/${config.setsCount} (-10% carga)`,
          `Next: Set ${currentSet + 1}/${config.setsCount} (-10% load)`,
          `Siguiente: Serie ${currentSet + 1}/${config.setsCount} (-10% carga)`
        ),
        cadenceGuide,
      };
    }
    if (technique === "BFR") {
      return {
        title: pickLang(
          language,
          "Descanso BFR (30s)",
          "BFR Rest (30s)",
          "Descanso BFR (30s)"
        ),
        subtitle: pickLang(
          language,
          "Mantenha o manguito — descanso estrito para estresse metabólico",
          "Keep cuffs on — strict rest for metabolic stress",
          "Mantén el manguito — descanso estricto para estrés metabólico"
        ),
        blockCue: pickLang(
          language,
          `Próxima: Série ${currentSet + 1}/${config.setsCount} · 15 reps`,
          `Next: Set ${currentSet + 1}/${config.setsCount} · 15 reps`,
          `Siguiente: Serie ${currentSet + 1}/${config.setsCount} · 15 reps`
        ),
        cadenceGuide,
      };
    }
    if (technique === "FST_7") {
      return {
        title: pickLang(
          language,
          `Descanso FST-7 (${plannedRest}s)`,
          `FST-7 Rest (${plannedRest}s)`,
          `Descanso FST-7 (${plannedRest}s)`
        ),
        subtitle: pickLang(
          language,
          "Hidrate-se ou faça alongamento leve do músculo alvo",
          "Hydrate or perform a light stretch of the target muscle",
          "Hidrátate o realiza un estiramiento suave del músculo objetivo"
        ),
        blockCue: pickLang(
          language,
          `Série ${currentSet + 1}/${config.setsCount} · FST-7`,
          `Set ${currentSet + 1}/${config.setsCount} · FST-7`,
          `Serie ${currentSet + 1}/${config.setsCount} · FST-7`
        ),
        cadenceGuide,
      };
    }
    return {
      title: pickLang(language, "Descanso", "Rest", "Descanso"),
      subtitle: pickLang(
        language,
        "Registre a telemetria da série concluída e prepare a próxima",
        "Log your completed set telemetry and prepare for the next set",
        "Registra la telemetría de la serie y prepara la siguiente"
      ),
      blockCue: getTechniqueSetHint(
        technique,
        currentSet + 1,
        config.setsCount,
        language
      ),
      cadenceGuide,
    };
  }

  // WORK phase
  if (technique === "MYO_REPS") {
    if (currentCluster === 1) {
      return {
        title: pickLang(
          language,
          "Série de Ativação (12–20 reps)",
          "Activation Set (12–20 reps)",
          "Serie de Activación (12–20 reps)"
        ),
        subtitle: pickLang(
          language,
          "Chegue próximo à falha técnica (RIR 1) para ativar as fibras",
          "Push close to technical failure (1 RIR) to activate fibers",
          "Acércate al fallo técnico (RIR 1) para activar las fibras"
        ),
        blockCue: pickLang(
          language,
          `Bloco de Ativação · Série ${currentSet}`,
          `Activation Block · Set ${currentSet}`,
          `Bloque de Activación · Serie ${currentSet}`
        ),
        cadenceGuide,
      };
    }
    return {
      title: pickLang(
        language,
        `Myo Mini-Série ${currentCluster - 1} (3–5 reps)`,
        `Myo Mini-Set ${currentCluster - 1} (3–5 reps)`,
        `Myo Mini-Serie ${currentCluster - 1} (3–5 reps)`
      ),
      subtitle: pickLang(
        language,
        "Execute 3 a 5 repetições controladas com a mesma carga",
        "Perform 3 to 5 controlled reps using the same load",
        "Realiza 3 a 5 repeticiones controladas con la misma carga"
      ),
      blockCue: `Myo ${currentCluster - 1}/${Math.max(1, config.clustersPerSet - 1)}`,
      cadenceGuide,
    };
  }

  if (technique === "CLUSTER_SET") {
    return {
      title: `Cluster ${currentCluster}/${config.clustersPerSet}`,
      subtitle: pickLang(
        language,
        "Execute o mini-bloco explosivo com técnica impecável",
        "Perform the mini-cluster explosively with crisp form",
        "Ejecuta el mini-bloque explosivo con técnica impecable"
      ),
      blockCue: pickLang(
        language,
        `Série ${currentSet}/${config.setsCount} · Microdescanso ${config.intraRestSeconds}s`,
        `Set ${currentSet}/${config.setsCount} · Micro-rest ${config.intraRestSeconds}s`,
        `Serie ${currentSet}/${config.setsCount} · Microdescanso ${config.intraRestSeconds}s`
      ),
      cadenceGuide,
    };
  }

  if (technique === "REST_PAUSE") {
    return {
      title:
        currentCluster === 1
          ? pickLang(language, "Bloco Principal", "Main Block", "Bloque Principal")
          : pickLang(
              language,
              `Extensão Rest-Pause ${currentCluster - 1}`,
              `Rest-Pause Extension ${currentCluster - 1}`,
              `Extensión Rest-Pause ${currentCluster - 1}`
            ),
      subtitle:
        currentCluster === 1
          ? pickLang(
              language,
              "Execute até 0–1 rep na reserva antes da micro-pausa",
              "Push to 0–1 reps in reserve before the micro-pause",
              "Ejecuta hasta 0–1 rep en reserva antes de la micro-pausa"
            )
          : pickLang(
              language,
              "Extraia o máximo de repetições limpas com a mesma carga",
              "Get as many clean reps as possible with the same weight",
              "Extrae el máximo de repeticiones limpias con la misma carga"
            ),
      blockCue: pickLang(
        language,
        `Bloco ${currentCluster}/${config.clustersPerSet}`,
        `Block ${currentCluster}/${config.clustersPerSet}`,
        `Bloque ${currentCluster}/${config.clustersPerSet}`
      ),
      cadenceGuide,
    };
  }

  if (
    technique === "DROP_SET" ||
    technique === "STRIP_SET" ||
    technique === "MECHANICAL_DROP_SET"
  ) {
    return {
      title:
        currentCluster === 1
          ? pickLang(language, "Carga Principal", "Top Weight", "Carga Principal")
          : `Drop ${currentCluster - 1}`,
      subtitle:
        currentCluster === 1
          ? pickLang(
              language,
              "Execute até fadiga técnica com a carga inicial",
              "Work to technical fatigue with your starting load",
              "Trabaja hasta la fatiga técnica con la carga inicial"
            )
          : technique === "MECHANICAL_DROP_SET"
            ? pickLang(
                language,
                "Continue na variação mecanicamente mais fácil até o limite",
                "Continue in the mechanically easier variation to the limit",
                "Continúa en la variación mecánicamente más fácil al límite"
              )
            : pickLang(
                language,
                "Continue com carga reduzida mantendo amplitude total",
                "Continue with reduced load maintaining full range of motion",
                "Continúa con carga reducida manteniendo rango completo"
              ),
      blockCue: pickLang(
        language,
        `Bloco ${currentCluster}/${config.clustersPerSet}`,
        `Block ${currentCluster}/${config.clustersPerSet}`,
        `Bloque ${currentCluster}/${config.clustersPerSet}`
      ),
      cadenceGuide,
    };
  }

  const hint = getTechniqueSetHint(
    technique,
    currentSet,
    config.setsCount,
    language
  );
  if (technique === "WAVE_LOADING") {
    return {
      title: hint ?? "Wave Loading",
      subtitle: pickLang(
        language,
        "Cada onda eleva a carga via potencialização pós-ativação",
        "Each wave increases load via post-activation potentiation",
        "Cada onda eleva la carga por potenciación post-activación"
      ),
      blockCue: hint,
      cadenceGuide,
    };
  }
  if (technique === "BFR") {
    const reps = currentSet === 1 ? "30 reps" : "15 reps";
    return {
      title: pickLang(
        language,
        `BFR · Série ${currentSet} (${reps})`,
        `BFR · Set ${currentSet} (${reps})`,
        `BFR · Serie ${currentSet} (${reps})`
      ),
      subtitle: pickLang(
        language,
        "Carga leve (20–30% 1RM) com tensão contínua e descanso de 30s",
        "Light load (20–30% 1RM) with continuous tension and 30s rest",
        "Carga ligera (20–30% 1RM) con tensión continua y 30s descanso"
      ),
      blockCue: pickLang(
        language,
        "Protocolo 30 → 15 → 15 → 15",
        "30 → 15 → 15 → 15 Protocol",
        "Protocolo 30 → 15 → 15 → 15"
      ),
      cadenceGuide,
    };
  }
  if (technique === "METHOD_21") {
    return {
      title: pickLang(language, "Método 21", "21s Method", "Método 21"),
      subtitle: pickLang(
        language,
        "7 parciais inferiores + 7 parciais superiores + 7 completas",
        "7 bottom partials + 7 top partials + 7 full-range reps",
        "7 parciales bajas + 7 parciales altas + 7 completas"
      ),
      blockCue: pickLang(
        language,
        `Série ${currentSet}/${config.setsCount}`,
        `Set ${currentSet}/${config.setsCount}`,
        `Serie ${currentSet}/${config.setsCount}`
      ),
      cadenceGuide,
    };
  }
  if (technique === "LENGTHENED_PARTIALS") {
    return {
      title: pickLang(
        language,
        "Parciais Alongadas",
        "Lengthened Partials",
        "Parciales en Estiramiento"
      ),
      subtitle: pickLang(
        language,
        "Após a falha completa, execute 3–5 parciais na porção alongada",
        "After full-ROM failure, perform 3–5 partials in the stretched range",
        "Tras el fallo completo, realiza 3–5 parciales en el tramo estirado"
      ),
      blockCue: pickLang(
        language,
        `Série ${currentSet}/${config.setsCount}`,
        `Set ${currentSet}/${config.setsCount}`,
        `Serie ${currentSet}/${config.setsCount}`
      ),
      cadenceGuide,
    };
  }
  if (
    technique === "TEMPO_TRAINING" ||
    technique === "PAUSED_REPS" ||
    technique === "ECCENTRICS" ||
    technique === "PEAK_CONTRACTION"
  ) {
    return {
      title: !config.timedWork
        ? pickLang(
            language,
            "Execução Cadenciada",
            "Tempo Execution",
            "Ejecución Cadenciada"
          )
        : pickLang(
            language,
            "Tempo / Cadência",
            "Tempo / Cadence",
            "Tempo / Cadencia"
          ),
      subtitle:
        cadenceGuide ??
        pickLang(
          language,
          "Controle absoluto da fase excêntrica e isometria",
          "Strict control of the eccentric phase and isometric pause",
          "Control absoluto de la fase excéntrica y la pausa isométrica"
        ),
      blockCue: hint,
      cadenceGuide,
    };
  }

  return {
    title: !config.timedWork
      ? pickLang(language, "Execução Livre", "Open Set", "Ejecución Libre")
      : pickLang(language, "Execução", "Work", "Trabajo"),
    subtitle:
      config.setMode === "EMOM"
        ? pickLang(
            language,
            "Complete as repetições dentro do minuto",
            "Complete your target reps within the minute",
            "Completa las repeticiones dentro del minuto"
          )
        : config.setMode === "AMRAP"
          ? pickLang(
              language,
              "Máximo de repetições válidas no bloco",
              "Maximum clean reps within the time cap",
              "Máximo de repeticiones limpias en el bloque"
            )
          : hint ??
            pickLang(
              language,
              "Mantenha ritmo controlado e amplitude completa",
              "Maintain controlled tempo and full range of motion",
              "Mantén ritmo controlado y rango completo"
            ),
    blockCue: hint,
    cadenceGuide,
  };
}

function getTechniqueSetHint(
  technique: TrainingTechnique,
  setNumber: number,
  totalSets: number,
  language: AppLanguage = "pt-BR"
): string | null {
  switch (technique) {
    case "WAVE_LOADING": {
      const wave = Math.ceil(setNumber / 3);
      const reps = [5, 3, 1][(setNumber - 1) % 3];
      return pickLang(
        language,
        `Onda ${wave} · Alvo ${reps} reps${wave > 1 ? " (+carga)" : ""}`,
        `Wave ${wave} · Target ${reps} reps${wave > 1 ? " (+load)" : ""}`,
        `Onda ${wave} · Meta ${reps} reps${wave > 1 ? " (+carga)" : ""}`
      );
    }
    case "ASCENDING_PYRAMID":
      return pickLang(
        language,
        `Pirâmide Crescente · Série ${setNumber}/${totalSets} (suba a carga)`,
        `Ascending Pyramid · Set ${setNumber}/${totalSets} (add weight)`,
        `Pirámide Ascendente · Serie ${setNumber}/${totalSets} (sube carga)`
      );
    case "REVERSE_PYRAMID":
      return setNumber === 1
        ? pickLang(
            language,
            "Top Set Pesado · Maior carga da sessão",
            "Heavy Top Set · Heaviest load of the session",
            "Top Set Pesado · Mayor carga de la sesión"
          )
        : pickLang(
            language,
            `Back-Off ${setNumber}/${totalSets} · Reduza ~10% da carga`,
            `Back-Off ${setNumber}/${totalSets} · Drop load ~10%`,
            `Back-Off ${setNumber}/${totalSets} · Reduce ~10% de carga`
          );
    case "GVT":
      return pickLang(
        language,
        `GVT · Série ${setNumber} de ${totalSets} (10×10 mesma carga)`,
        `GVT · Set ${setNumber} of ${totalSets} (10×10 same load)`,
        `GVT · Serie ${setNumber} de ${totalSets} (10×10 misma carga)`
      );
    case "FST_7":
      return pickLang(
        language,
        `FST-7 · Série ${setNumber} de ${totalSets} (30–45s descanso)`,
        `FST-7 · Set ${setNumber} of ${totalSets} (30–45s rest)`,
        `FST-7 · Serie ${setNumber} de ${totalSets} (30–45s descanso)`
      );
    case "BFR":
      return setNumber === 1
        ? pickLang(
            language,
            "BFR · 30 reps (ativação)",
            "BFR · 30 reps (activation)",
            "BFR · 30 reps (activación)"
          )
        : pickLang(
            language,
            "BFR · 15 reps (descanso 30s)",
            "BFR · 15 reps (30s rest)",
            "BFR · 15 reps (30s descanso)"
          );
    case "EDT":
      return pickLang(
        language,
        "EDT · Acumule máximo de reps limpas no bloco",
        "EDT · Accumulate max clean reps in the block",
        "EDT · Acumula el máximo de reps limpias en el bloque"
      );
    case "BI_SET":
      return pickLang(
        language,
        "Bi-Set · Siga imediatamente para o exercício pareado",
        "Bi-Set · Move straight into the paired exercise",
        "Bi-Serie · Pasa de inmediato al ejercicio emparejado"
      );
    case "SUPER_SET":
      return pickLang(
        language,
        "Super-Set · Alterne com o antagonista sem pausa",
        "Superset · Alternate with antagonist without rest",
        "Súper-Serie · Alterna con el antagonista sin pausa"
      );
    case "TRI_SET":
      return pickLang(
        language,
        "Tri-Set · Sequência de 3 exercícios antes do descanso",
        "Tri-Set · 3-exercise sequence before resting",
        "Tri-Serie · Secuencia de 3 ejercicios antes del descanso"
      );
    case "GIANT_SET":
      return pickLang(
        language,
        "Giant Set · Circuito de 4+ exercícios no mesmo grupo",
        "Giant Set · 4+ exercise circuit for the same muscle",
        "Serie Gigante · Circuito de 4+ ejercicios en el mismo grupo"
      );
    case "PRE_EXHAUSTION":
      return pickLang(
        language,
        "Pré-Exaustão · Isolador seguido do composto",
        "Pre-Exhaustion · Isolation followed by compound",
        "Pre-Agotamiento · Aislamiento seguido de compuesto"
      );
    case "POST_EXHAUSTION":
      return pickLang(
        language,
        "Pós-Exaustão · Composto seguido do isolador",
        "Post-Exhaustion · Compound followed by isolation",
        "Post-Agotamiento · Compuesto seguido de aislamiento"
      );
    default:
      return null;
  }
}

export function getNextPhaseLabel(
  state: AdaptiveTimerState,
  language: AppLanguage = "pt-BR"
): string {
  const { config, phase, currentSet, currentCluster } = state;
  const technique =
    config.trainingTechnique ?? defaultTechniqueForSetMode(config.setMode);

  if (phase === "COMPLETED") {
    return pickLang(
      language,
      "Exercício finalizado",
      "Exercise finished",
      "Ejercicio finalizado"
    );
  }

  if (phase === "IDLE" || phase === "PREPARE") {
    if (technique === "MYO_REPS") {
      return pickLang(
        language,
        "Ativação (12–20 reps) · Série 1",
        "Activation (12–20 reps) · Set 1",
        "Activación (12–20 reps) · Serie 1"
      );
    }
    if (config.clustersPerSet > 1) {
      const unit = getBlockUnitLabel(config.setMode, technique, language);
      return pickLang(
        language,
        `Execução · Série 1 · ${unit} 1/${config.clustersPerSet}`,
        `Work · Set 1 · ${unit} 1/${config.clustersPerSet}`,
        `Trabajo · Serie 1 · ${unit} 1/${config.clustersPerSet}`
      );
    }
    return config.setMode === "EMOM"
      ? pickLang(
          language,
          `Round 1 de ${config.setsCount}`,
          `Round 1 of ${config.setsCount}`,
          `Ronda 1 de ${config.setsCount}`
        )
      : pickLang(
          language,
          `Execução · Série 1 de ${config.setsCount}`,
          `Work · Set 1 of ${config.setsCount}`,
          `Trabajo · Serie 1 de ${config.setsCount}`
        );
  }

  if (phase === "WORK") {
    if (config.setMode === "EMOM") {
      return currentSet < config.setsCount
        ? pickLang(
            language,
            `Round ${currentSet + 1} de ${config.setsCount}`,
            `Round ${currentSet + 1} of ${config.setsCount}`,
            `Ronda ${currentSet + 1} de ${config.setsCount}`
          )
        : pickLang(
            language,
            "Conclusão do exercício",
            "Finish exercise",
            "Fin del ejercicio"
          );
    }
    if (currentCluster < config.clustersPerSet) {
      if (config.intraRestSeconds > 0) {
        const label =
          technique === "MYO_REPS"
            ? pickLang(language, "Micro-pausa Myo", "Myo Micro-Pause", "Micro-pausa Myo")
            : config.setMode === "DROPSET"
              ? pickLang(language, "Troca rápida", "Quick drop", "Cambio rápido")
              : config.setMode === "REST_PAUSE"
                ? pickLang(language, "Pausa Rest-Pause", "Rest-Pause", "Pausa Rest-Pause")
                : pickLang(language, "Microdescanso", "Micro-rest", "Microdescanso");
        return `${label} · ${config.intraRestSeconds}s`;
      }
      return `${getBlockUnitLabel(config.setMode, technique, language)} ${currentCluster + 1}/${config.clustersPerSet}`;
    }
    if (currentSet < config.setsCount) {
      const nextRest = getRestSecondsForSet(config, currentSet);
      return nextRest > 0
        ? pickLang(
            language,
            `Descanso · ${nextRest}s`,
            `Rest · ${nextRest}s`,
            `Descanso · ${nextRest}s`
          )
        : pickLang(
            language,
            `Série ${currentSet + 1} de ${config.setsCount}`,
            `Set ${currentSet + 1} of ${config.setsCount}`,
            `Serie ${currentSet + 1} de ${config.setsCount}`
          );
    }
    return pickLang(
      language,
      "Conclusão do exercício",
      "Finish exercise",
      "Fin del ejercicio"
    );
  }

  if (phase === "INTRA_REST") {
    if (technique === "MYO_REPS") {
      const totalMinis = Math.max(1, config.clustersPerSet - 1);
      return pickLang(
        language,
        `Myo Mini-Série ${currentCluster}/${totalMinis}`,
        `Myo Mini-Set ${currentCluster}/${totalMinis}`,
        `Myo Mini-Serie ${currentCluster}/${totalMinis}`
      );
    }
    const unit = getBlockUnitLabel(config.setMode, technique, language);
    return pickLang(
      language,
      `${unit} ${currentCluster + 1}/${config.clustersPerSet} · Série ${currentSet}`,
      `${unit} ${currentCluster + 1}/${config.clustersPerSet} · Set ${currentSet}`,
      `${unit} ${currentCluster + 1}/${config.clustersPerSet} · Serie ${currentSet}`
    );
  }

  if (phase === "REST") {
    if (config.setMode === "EMOM") {
      return currentSet < config.setsCount
        ? pickLang(
            language,
            `Round ${currentSet + 1} de ${config.setsCount}`,
            `Round ${currentSet + 1} of ${config.setsCount}`,
            `Ronda ${currentSet + 1} de ${config.setsCount}`
          )
        : pickLang(
            language,
            "Conclusão do exercício",
            "Finish exercise",
            "Fin del ejercicio"
          );
    }
    return pickLang(
      language,
      `Execução · Série ${currentSet + 1} de ${config.setsCount}`,
      `Work · Set ${currentSet + 1} of ${config.setsCount}`,
      `Trabajo · Serie ${currentSet + 1} de ${config.setsCount}`
    );
  }

  return "";
}

export function getTimerSnapshot(
  state: AdaptiveTimerState,
  nowMs: number,
  language: AppLanguage = "pt-BR"
): TimerSnapshot {
  const isManualWork = state.phase === "WORK" && !state.config.timedWork;

  if (state.status === "IDLE") {
    const initialMs = state.config.timedWork
      ? state.config.workSeconds * 1000
      : 0;
    return {
      remainingMs: state.config.timedWork ? initialMs : null,
      elapsedMs: 0,
      displayMs: initialMs,
      progress: 0,
      isManualWork: !state.config.timedWork,
      isCountdownCritical: false,
      nextPhaseLabel: getNextPhaseLabel(state, language),
    };
  }

  if (state.status === "COMPLETED") {
    return {
      remainingMs: 0,
      elapsedMs: state.totalWorkMs,
      displayMs: 0,
      progress: 1,
      isManualWork: false,
      isCountdownCritical: false,
      nextPhaseLabel: getNextPhaseLabel(state, language),
    };
  }

  const elapsedMs =
    state.status === "PAUSED"
      ? state.pausedElapsedMs
      : state.phaseStartedAtMs !== null
        ? Math.max(0, nowMs - state.phaseStartedAtMs)
        : 0;

  const remainingMs =
    state.status === "PAUSED"
      ? state.pausedRemainingMs
      : state.phaseTargetEndMs !== null
        ? Math.max(0, state.phaseTargetEndMs - nowMs)
        : null;

  const displayMs = remainingMs !== null ? remainingMs : elapsedMs;

  let progress = 0;
  if (remainingMs !== null && state.phaseDurationMs > 0) {
    progress = Math.max(
      0,
      Math.min(1, 1 - remainingMs / state.phaseDurationMs)
    );
  } else if (isManualWork) {
    const refMs = Math.max(1000, state.config.workSeconds * 1000);
    progress = Math.min(1, elapsedMs / refMs);
  }

  const isCountdownCritical =
    remainingMs !== null && remainingMs > 0 && remainingMs <= 3000;

  return {
    remainingMs,
    elapsedMs,
    displayMs,
    progress,
    isManualWork,
    isCountdownCritical,
    nextPhaseLabel: getNextPhaseLabel(state, language),
  };
}

export function formatTimerClock(
  ms: number,
  options?: { isCountdown?: boolean; showTenths?: boolean }
): string {
  const safeMs = Math.max(0, ms);
  const isCountdown = options?.isCountdown ?? true;
  const showTenths = options?.showTenths ?? false;

  if (showTenths && safeMs > 0 && safeMs <= 3000) {
    const tenthsTotal = Math.ceil(safeMs / 100);
    const wholeSeconds = Math.floor(tenthsTotal / 10);
    const tenths = tenthsTotal % 10;
    const mins = Math.floor(wholeSeconds / 60);
    const secs = wholeSeconds % 60;
    return `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}.${tenths}`;
  }

  const totalSeconds = isCountdown
    ? Math.ceil(safeMs / 1000)
    : Math.floor(safeMs / 1000);
  const mins = Math.floor(totalSeconds / 60);
  const secs = totalSeconds % 60;
  return `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
}
