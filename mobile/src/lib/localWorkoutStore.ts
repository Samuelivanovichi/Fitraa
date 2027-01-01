import { syncApi } from "./endpoints";
import { getTodayIsoDate } from "./format";
import { getCacheOwner, getSharedDb, setCached } from "./sqliteCache";
import type {
  CompactDailyLogSync,
  DailyWorkoutView,
  ExerciseCoachRecommendation,
  MobileBootstrapSyncView,
  SplitDayView,
  SystemicCoachOverview,
  WorkoutItemView,
  WorkoutSplitDetailView,
} from "./types";

const SYNC_COOLDOWN_MS = 180_000; // 3 min entre syncs completos em segundo plano
const MAX_DAY_RAM = 10; // Apenas 10 dias quentes em RAM (os 125 ficam em disco!)
const DAY_BATCH_SIZE = 45;

interface WindowBounds {
  ownerId: string;
  windowStart: string;
  windowEnd: string;
  syncedAt: number;
  currentStreakDays: number;
  streakAtRisk: boolean;
  coachSummary: SystemicCoachOverview | null;
  coachByExId: Map<string, ExerciseCoachRecommendation>;
}

let boundsMem: WindowBounds | null = null;
const dayRamCache = new Map<string, DailyWorkoutView>();
const splitDayRamMap = new Map<string, SplitDayView>();
let splitDayRamOwner: string | null = null;
let syncInFlight: Promise<boolean> | null = null;
let mutationEpoch = 0;
const syncListeners = new Set<() => void>();

export function subscribeLocalSync(listener: () => void): () => void {
  syncListeners.add(listener);
  return () => {
    syncListeners.delete(listener);
  };
}

function notifySyncListeners() {
  syncListeners.forEach((fn) => {
    try {
      fn();
    } catch {
      /* ignore */
    }
  });
}

function resetMemoryIfOwnerChanged(owner: string) {
  if (boundsMem && boundsMem.ownerId !== owner) {
    boundsMem = null;
    dayRamCache.clear();
  }
  if (splitDayRamOwner !== owner) {
    splitDayRamMap.clear();
    splitDayRamOwner = owner;
  }
}

function putDayRam(owner: string, dateIso: string, view: DailyWorkoutView) {
  const key = `${owner}::${dateIso}`;
  if (dayRamCache.has(key)) dayRamCache.delete(key);
  dayRamCache.set(key, view);
  while (dayRamCache.size > MAX_DAY_RAM) {
    const oldest = dayRamCache.keys().next().value;
    if (oldest !== undefined) dayRamCache.delete(oldest);
    else break;
  }
}

export function clearLocalWorkoutMemory() {
  boundsMem = null;
  dayRamCache.clear();
  splitDayRamMap.clear();
  splitDayRamOwner = null;
}

export function markLocalWindowDirty() {
  mutationEpoch += 1;
  dayRamCache.clear();
  if (boundsMem) {
    boundsMem = { ...boundsMem, syncedAt: 0 };
  }
  const owner = getCacheOwner();
  if (owner && owner !== "anon") {
    void getSharedDb().then((db) =>
      db?.runAsync("DELETE FROM local_daily_logs WHERE owner_id = ?", [owner]).catch(() => undefined)
    );
  }
}

export async function upsertLocalSplitDetail(
  detail: WorkoutSplitDetailView
): Promise<void> {
  const owner = getCacheOwner();
  if (!owner || owner === "anon") return;
  mutationEpoch += 1;
  resetMemoryIfOwnerChanged(owner);
  for (const day of detail.days ?? []) {
    splitDayRamMap.set(day.id, day);
  }
  await setCached(`split_detail_${detail.id}`, detail);
  const db = await getSharedDb();
  if (!db) return;
  try {
    await db.runAsync(
      "INSERT OR REPLACE INTO local_split_details (owner_id, split_id, payload, updated_at) VALUES (?, ?, ?, ?)",
      [owner, detail.id, JSON.stringify(detail), Date.now()]
    );
  } catch {
    /* ignore */
  }
}

export async function removeLocalSplit(splitId: string): Promise<void> {
  const owner = getCacheOwner();
  if (!owner || owner === "anon") return;
  mutationEpoch += 1;
  dayRamCache.clear();
  const db = await getSharedDb();
  if (!db) return;
  try {
    await db.runAsync(
      "DELETE FROM local_split_details WHERE owner_id = ? AND split_id = ?",
      [owner, splitId]
    );
  } catch {
    /* ignore */
  }
}

async function ensureMetaLoaded(): Promise<WindowBounds | null> {
  const owner = getCacheOwner();
  resetMemoryIfOwnerChanged(owner);
  if (boundsMem && boundsMem.ownerId === owner) {
    return boundsMem;
  }

  const db = await getSharedDb();
  if (!db) return null;
  try {
    const rows = await db.getAllAsync<{ meta_key: string; meta_value: string }>(
      "SELECT meta_key, meta_value FROM local_sync_meta WHERE owner_id = ?",
      [owner]
    );
    if (!rows || rows.length === 0) return null;
    const map = new Map(rows.map((r) => [r.meta_key, r.meta_value]));
    const windowStart = map.get("window_start");
    const windowEnd = map.get("window_end");
    if (!windowStart || !windowEnd) return null;

    const syncedAt = Number(map.get("synced_at") || "0");
    const streakRaw = map.get("streak");
    const streak = streakRaw
      ? (JSON.parse(streakRaw) as {
          currentStreakDays: number;
          streakAtRisk: boolean;
        })
      : { currentStreakDays: 0, streakAtRisk: false };
    const coachSummaryRaw = map.get("coach_summary");
    const coachSummary = coachSummaryRaw
      ? (JSON.parse(coachSummaryRaw) as SystemicCoachOverview | null)
      : null;
    const coachRecsRaw = map.get("coach_recs");
    const coachRecs = coachRecsRaw
      ? (JSON.parse(coachRecsRaw) as ExerciseCoachRecommendation[])
      : [];
    const coachByExId = new Map<string, ExerciseCoachRecommendation>();
    for (const r of coachRecs) {
      coachByExId.set(r.exerciseId, r);
    }

    boundsMem = {
      ownerId: owner,
      windowStart,
      windowEnd,
      syncedAt,
      currentStreakDays: streak.currentStreakDays,
      streakAtRisk: streak.streakAtRisk,
      coachSummary,
      coachByExId,
    };
    return boundsMem;
  } catch {
    return null;
  }
}

async function ensureSplitDayIndexLoaded(
  owner: string,
  targetSplitDayId: string
): Promise<SplitDayView | null> {
  resetMemoryIfOwnerChanged(owner);
  const hit = splitDayRamMap.get(targetSplitDayId);
  if (hit) return hit;

  const db = await getSharedDb();
  if (!db) return null;
  try {
    const rows = await db.getAllAsync<{ payload: string }>(
      "SELECT payload FROM local_split_details WHERE owner_id = ?",
      [owner]
    );
    for (const row of rows) {
      const detail = JSON.parse(row.payload) as WorkoutSplitDetailView;
      for (const day of detail.days ?? []) {
        splitDayRamMap.set(day.id, day);
      }
    }
    return splitDayRamMap.get(targetSplitDayId) ?? null;
  } catch {
    return null;
  }
}

function assembleFullDailyWorkout(
  compact: CompactDailyLogSync,
  items: WorkoutItemView[],
  meta: WindowBounds | null
): DailyWorkoutView {
  const completedSets = compact.completedSets ?? [];
  const totalExercises = items.length;
  const totalPlannedSets = items.reduce((acc, it) => acc + it.setsCount, 0);
  const minExercisesRequired =
    totalExercises > 0 ? Math.max(1, Math.round(totalExercises * 0.2)) : 0;

  let completedExercises = 0;
  for (const it of items) {
    const matched = completedSets.filter(
      (s) =>
        (s.workoutItemId != null && s.workoutItemId === it.id) ||
        (s.workoutItemId == null && s.exerciseId === it.exerciseId)
    ).length;
    if (matched >= it.setsCount) completedExercises++;
  }

  const setsPct =
    totalPlannedSets > 0 ? (completedSets.length * 100) / totalPlannedSets : 0;
  const canComplete =
    totalExercises === 0
      ? true
      : completedSets.length > 0 &&
        (completedExercises >= minExercisesRequired || setsPct >= 20);

  let totalVolume = 0;
  for (const s of completedSets) {
    if (s.weightUsed != null && s.repsCompleted != null && s.repsCompleted > 0) {
      totalVolume += s.weightUsed * s.repsCompleted;
    }
  }

  const dayCoachRecs: ExerciseCoachRecommendation[] = [];
  if (meta && items.length > 0) {
    const seen = new Set<string>();
    for (const it of items) {
      if (seen.has(it.exerciseId)) continue;
      seen.add(it.exerciseId);
      const rec = meta.coachByExId.get(it.exerciseId);
      if (rec) dayCoachRecs.push(rec);
    }
  }

  return {
    logId: compact.logId,
    date: compact.date,
    dayOfWeek: compact.dayOfWeek,
    status: compact.status,
    workoutSplitId: compact.workoutSplitId,
    splitName: compact.splitName,
    splitDayId: compact.splitDayId,
    splitDayName: compact.splitDayName,
    restDay: compact.restDay,
    startedAt: compact.startedAt,
    completedAt: compact.completedAt,
    durationSeconds: compact.durationSeconds,
    durationMinutes: compact.durationMinutes,
    currentStreakDays: meta?.currentStreakDays ?? 0,
    streakAtRisk: meta?.streakAtRisk ?? false,
    notes: compact.notes,
    sessionMode: compact.sessionMode,
    holiday: compact.holiday,
    holidayName: compact.holidayName,
    rescheduled: compact.rescheduled,
    rescheduledNote: compact.rescheduledNote,
    completedExercisesCount: completedExercises,
    minExercisesToComplete: minExercisesRequired,
    canCompleteWorkout: canComplete,
    totalVolumeLifted: Math.round(totalVolume * 10) / 10,
    items,
    completedSets,
    itemSummaries: [],
    coachSummary: meta?.coachSummary ?? null,
    coachRecommendations: dayCoachRecs,
  };
}

/**
 * Pré-aquece o treino de hoje direto do SQLite antes da tela principal abrir (~4ms).
 */
export async function prewarmTodayFromLocalDisk(): Promise<void> {
  try {
    await ensureMetaLoaded();
    await getLocalDailyWorkout(getTodayIsoDate());
  } catch {
    /* ignore */
  }
}

/**
 * Baixa em UMA única requisição todas as rotinas, calendário anual, evolução, coach e
 * os treinos dos últimos 2 meses + próximos 2 meses (~125 dias) e grava no SQLite em lotes
 * sem bloquear leituras das outras abas!
 */
export async function syncFourMonthBundle(force = false): Promise<boolean> {
  const owner = getCacheOwner();
  if (!owner || owner === "anon") return false;
  if (syncInFlight && !force) return syncInFlight;

  const startEpoch = mutationEpoch;
  let runPromise: Promise<boolean> | null = null;
  runPromise = (async () => {
    try {
      const existingMeta = await ensureMetaLoaded();
      if (
        !force &&
        existingMeta &&
        Date.now() - existingMeta.syncedAt < SYNC_COOLDOWN_MS
      ) {
        return true;
      }

      const now = new Date();
      const year = now.getFullYear();
      const month = now.getMonth() + 1;
      const bundle: MobileBootstrapSyncView = await syncApi.bootstrap({
        year,
        pastDays: 62,
        futureDays: 62,
        zone: "America/Sao_Paulo",
      });

      // If another mutation happened while this bootstrap was in-flight, discard stale response!
      if (mutationEpoch !== startEpoch) {
        return false;
      }

      const db = await getSharedDb();
      const nowMs = Date.now();

      resetMemoryIfOwnerChanged(owner);
      dayRamCache.clear();
      splitDayRamMap.clear();
      for (const sp of bundle.splitDetails ?? []) {
        for (const d of sp.days ?? []) {
          splitDayRamMap.set(d.id, d);
        }
      }

      const coachByExId = new Map<string, ExerciseCoachRecommendation>();
      for (const r of bundle.coachRecommendations ?? []) {
        coachByExId.set(r.exerciseId, r);
      }

      boundsMem = {
        ownerId: owner,
        windowStart: bundle.windowStart,
        windowEnd: bundle.windowEnd,
        syncedAt: nowMs,
        currentStreakDays: bundle.currentStreakDays,
        streakAtRisk: bundle.streakAtRisk,
        coachSummary: bundle.coachSummary,
        coachByExId,
      };

      // Atualiza primeiro o cache das abas em RAM (0ms!) para a interface refletir na hora
      const validSwappableSplits = (bundle.splitDetails ?? []).filter((d) =>
        d.days.some((day) => !day.restDay && day.items.length > 0)
      );
      await Promise.all([
        setCached("splits_list", bundle.splits ?? []),
        setCached("splits_details_all", validSwappableSplits),
        bundle.calendar
          ? setCached(`calendar_${bundle.calendar.year}`, bundle.calendar)
          : Promise.resolve(),
        bundle.coachSummary
          ? setCached("progress_coach", bundle.coachSummary)
          : Promise.resolve(),
        bundle.progressOverview
          ? setCached(`progress_${year}_${month}`, bundle.progressOverview)
          : Promise.resolve(),
      ]);

      // Pré-popula o dia de hoje na RAM imediatamente
      const todayCompact = (bundle.dailyLogs ?? []).find(
        (d) => d.date === bundle.today
      );
      if (todayCompact) {
        let todayItems: WorkoutItemView[] = [];
        if (
          todayCompact.sessionMode !== "STANDARD" &&
          todayCompact.customItems &&
          todayCompact.customItems.length > 0
        ) {
          todayItems = todayCompact.customItems;
        } else if (todayCompact.splitDayId && !todayCompact.restDay) {
          todayItems = splitDayRamMap.get(todayCompact.splitDayId)?.items ?? [];
        }
        const todayFull = assembleFullDailyWorkout(todayCompact, todayItems, boundsMem);
        putDayRam(owner, bundle.today, todayFull);
        void setCached(`workout_day_${bundle.today}`, todayFull);
      }

      // Notifica abas ANTES de gravar o histórico completo de 125 dias em disco!
      notifySyncListeners();

      // Grava os ~125 dias e rotinas em lotes multi-row (~15ms total, sem withTransactionAsync!)
      if (db) {
        const logs = bundle.dailyLogs ?? [];
        await db.runAsync(
          "DELETE FROM local_daily_logs WHERE owner_id = ? AND (scheduled_date < ? OR scheduled_date > ?)",
          [owner, bundle.windowStart, bundle.windowEnd]
        );
        for (let i = 0; i < logs.length; i += DAY_BATCH_SIZE) {
          const chunk = logs.slice(i, i + DAY_BATCH_SIZE);
          const placeholders = chunk.map(() => "(?, ?, ?, ?)").join(",");
          const params: (string | number)[] = [];
          for (const dayLog of chunk) {
            params.push(owner, dayLog.date, JSON.stringify(dayLog), nowMs);
          }
          await db.runAsync(
            `INSERT OR REPLACE INTO local_daily_logs (owner_id, scheduled_date, payload, updated_at) VALUES ${placeholders}`,
            params
          );
        }

        const details = bundle.splitDetails ?? [];
        if (details.length > 0) {
          const placeholders = details.map(() => "(?, ?, ?, ?)").join(",");
          const params: (string | number)[] = [];
          for (const detail of details) {
            params.push(owner, detail.id, JSON.stringify(detail), nowMs);
          }
          await db.runAsync(
            "DELETE FROM local_split_details WHERE owner_id = ?",
            [owner]
          );
          await db.runAsync(
            `INSERT OR REPLACE INTO local_split_details (owner_id, split_id, payload, updated_at) VALUES ${placeholders}`,
            params
          );
        } else {
          await db.runAsync(
            "DELETE FROM local_split_details WHERE owner_id = ?",
            [owner]
          );
        }

        const metaEntries: [string, string][] = [
          ["window_start", bundle.windowStart],
          ["window_end", bundle.windowEnd],
          ["synced_at", String(nowMs)],
          [
            "streak",
            JSON.stringify({
              currentStreakDays: bundle.currentStreakDays,
              streakAtRisk: bundle.streakAtRisk,
            }),
          ],
          ["coach_summary", JSON.stringify(bundle.coachSummary ?? null)],
          ["coach_recs", JSON.stringify(bundle.coachRecommendations ?? [])],
        ];
        const metaPlaceholders = metaEntries.map(() => "(?, ?, ?)").join(",");
        const metaParams: string[] = [];
        for (const [k, v] of metaEntries) {
          metaParams.push(owner, k, v);
        }
        await db.runAsync(
          `INSERT OR REPLACE INTO local_sync_meta (owner_id, meta_key, meta_value) VALUES ${metaPlaceholders}`,
          metaParams
        );
      }

      return true;
    } catch {
      return false;
    } finally {
      if (syncInFlight === runPromise) {
        syncInFlight = null;
      }
    }
  })();

  syncInFlight = runPromise;
  return runPromise;
}

export async function isDateInSyncedWindow(dateIso: string): Promise<boolean> {
  const meta = await ensureMetaLoaded();
  if (!meta) return false;
  return dateIso >= meta.windowStart && dateIso <= meta.windowEnd;
}

export function getLocalDailyWorkoutSync(dateIso: string): DailyWorkoutView | null {
  const owner = getCacheOwner();
  resetMemoryIfOwnerChanged(owner);
  const hit = dayRamCache.get(`${owner}::${dateIso}`);
  if (!hit) return null;
  dayRamCache.delete(`${owner}::${dateIso}`);
  dayRamCache.set(`${owner}::${dateIso}`, hit);
  return hit;
}

export async function getLocalDailyWorkout(
  dateIso: string
): Promise<DailyWorkoutView | null> {
  const owner = getCacheOwner();
  resetMemoryIfOwnerChanged(owner);

  const ramHit = getLocalDailyWorkoutSync(dateIso);
  if (ramHit) return ramHit;

  const db = await getSharedDb();
  if (!db) return null;
  try {
    const row = await db.getFirstAsync<{ payload: string }>(
      "SELECT payload FROM local_daily_logs WHERE owner_id = ? AND scheduled_date = ?",
      [owner, dateIso]
    );
    if (!row) return null;

    const compact = JSON.parse(row.payload) as CompactDailyLogSync;
    const meta = await ensureMetaLoaded();

    let items: WorkoutItemView[] = [];
    if (
      compact.sessionMode !== "STANDARD" &&
      compact.customItems &&
      compact.customItems.length > 0
    ) {
      items = compact.customItems;
    } else if (compact.splitDayId && !compact.restDay) {
      const splitDay = await ensureSplitDayIndexLoaded(owner, compact.splitDayId);
      items = splitDay?.items ?? [];
    }

    const full = assembleFullDailyWorkout(compact, items, meta);
    putDayRam(owner, dateIso, full);
    return full;
  } catch {
    return null;
  }
}

export async function saveLocalDailyWorkout(
  workout: DailyWorkoutView
): Promise<void> {
  const owner = getCacheOwner();
  resetMemoryIfOwnerChanged(owner);
  putDayRam(owner, workout.date, workout);

  const compact: CompactDailyLogSync = {
    logId: workout.logId,
    date: workout.date,
    dayOfWeek: workout.dayOfWeek,
    status: workout.status,
    workoutSplitId: workout.workoutSplitId,
    splitName: workout.splitName,
    splitDayId: workout.splitDayId,
    splitDayName: workout.splitDayName ?? "Treino",
    restDay: workout.restDay,
    startedAt: workout.startedAt,
    completedAt: workout.completedAt,
    durationSeconds: workout.durationSeconds,
    durationMinutes: workout.durationMinutes ?? null,
    notes: workout.notes,
    sessionMode: workout.sessionMode ?? "STANDARD",
    holiday: workout.holiday ?? false,
    holidayName: workout.holidayName ?? null,
    rescheduled: workout.rescheduled ?? false,
    rescheduledNote: workout.rescheduledNote ?? null,
    customItems: (workout.sessionMode ?? "STANDARD") !== "STANDARD" ? workout.items : [],
    completedSets: workout.completedSets ?? [],
  };

  const db = await getSharedDb();
  if (!db) return;
  try {
    await db.runAsync(
      "INSERT OR REPLACE INTO local_daily_logs (owner_id, scheduled_date, payload, updated_at) VALUES (?, ?, ?, ?)",
      [owner, workout.date, JSON.stringify(compact), Date.now()]
    );
  } catch {
    /* ignore */
  }
}

export async function getLocalSplitDetail(
  splitId: string
): Promise<WorkoutSplitDetailView | null> {
  const owner = getCacheOwner();
  const db = await getSharedDb();
  if (!db) return null;
  try {
    const row = await db.getFirstAsync<{ payload: string }>(
      "SELECT payload FROM local_split_details WHERE owner_id = ? AND split_id = ?",
      [owner, splitId]
    );
    return row ? (JSON.parse(row.payload) as WorkoutSplitDetailView) : null;
  } catch {
    return null;
  }
}

export async function getAllLocalSplitDetails(): Promise<WorkoutSplitDetailView[]> {
  const owner = getCacheOwner();
  const db = await getSharedDb();
  if (!db) return [];
  try {
    const rows = await db.getAllAsync<{ payload: string }>(
      "SELECT payload FROM local_split_details WHERE owner_id = ?",
      [owner]
    );
    return rows.map((r) => JSON.parse(r.payload) as WorkoutSplitDetailView);
  } catch {
    return [];
  }
}
