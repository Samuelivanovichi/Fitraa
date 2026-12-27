import * as SQLite from "expo-sqlite";

const DB_NAME = "fitraa_cache_v3.db";
// Mantém no máximo 24 objetos quentes em RAM (LRU) para rodar liso em celulares com pouca memória,
// enquanto toda a janela de 4 meses (±2 meses), rotinas e 1.324 exercícios ficam em disco (SQLite WAL).
const MAX_MEM_ENTRIES = 24;

let dbInstance: SQLite.SQLiteDatabase | null = null;
let dbOpeningPromise: Promise<SQLite.SQLiteDatabase | null> | null = null;
let initialized = false;
let currentOwner = "anon";
const memCache = new Map<string, { data: unknown; updatedAt: number }>();
const fetchedAtMap = new Map<string, number>();

function touchMemCache(key: string, value: { data: unknown; updatedAt: number }) {
  if (memCache.has(key)) {
    memCache.delete(key);
  }
  memCache.set(key, value);
  while (memCache.size > MAX_MEM_ENTRIES) {
    const oldestKey = memCache.keys().next().value;
    if (oldestKey !== undefined) {
      memCache.delete(oldestKey);
    } else {
      break;
    }
  }
}

export async function getSharedDb(): Promise<SQLite.SQLiteDatabase | null> {
  if (dbInstance && initialized) return dbInstance;
  if (dbOpeningPromise) return dbOpeningPromise;

  dbOpeningPromise = (async () => {
    try {
      if (!dbInstance) {
        dbInstance = await SQLite.openDatabaseAsync(DB_NAME);
      }
      if (!initialized) {
        await dbInstance.execAsync(`
          PRAGMA journal_mode = WAL;
          PRAGMA synchronous = NORMAL;
          PRAGMA temp_store = MEMORY;
          PRAGMA cache_size = -2000;

          CREATE TABLE IF NOT EXISTS kv_cache (
            cache_key TEXT PRIMARY KEY NOT NULL,
            owner_id TEXT NOT NULL,
            payload TEXT NOT NULL,
            updated_at INTEGER NOT NULL
          );
          CREATE INDEX IF NOT EXISTS idx_kv_owner ON kv_cache(owner_id);

          CREATE TABLE IF NOT EXISTS local_daily_logs (
            owner_id TEXT NOT NULL,
            scheduled_date TEXT NOT NULL,
            payload TEXT NOT NULL,
            updated_at INTEGER NOT NULL,
            PRIMARY KEY (owner_id, scheduled_date)
          );
          CREATE INDEX IF NOT EXISTS idx_daily_owner_date ON local_daily_logs(owner_id, scheduled_date);

          CREATE TABLE IF NOT EXISTS local_split_details (
            owner_id TEXT NOT NULL,
            split_id TEXT NOT NULL,
            payload TEXT NOT NULL,
            updated_at INTEGER NOT NULL,
            PRIMARY KEY (owner_id, split_id)
          );

          CREATE TABLE IF NOT EXISTS local_sync_meta (
            owner_id TEXT NOT NULL,
            meta_key TEXT NOT NULL,
            meta_value TEXT NOT NULL,
            PRIMARY KEY (owner_id, meta_key)
          );

          CREATE TABLE IF NOT EXISTS exercises_catalog (
            id TEXT PRIMARY KEY NOT NULL,
            name_pt TEXT NOT NULL,
            name_en TEXT NOT NULL,
            body_part TEXT NOT NULL,
            target_muscle TEXT NOT NULL,
            equipment TEXT NOT NULL,
            media_url TEXT,
            search_text TEXT NOT NULL
          );
          CREATE INDEX IF NOT EXISTS idx_ex_bp ON exercises_catalog(body_part);
          CREATE INDEX IF NOT EXISTS idx_ex_eq ON exercises_catalog(equipment);
          CREATE INDEX IF NOT EXISTS idx_ex_name ON exercises_catalog(name_pt);

          CREATE TABLE IF NOT EXISTS catalog_meta (
            meta_key TEXT PRIMARY KEY NOT NULL,
            meta_value TEXT NOT NULL
          );
        `);
        initialized = true;
      }
      return dbInstance;
    } catch {
      return null;
    } finally {
      dbOpeningPromise = null;
    }
  })();

  return dbOpeningPromise;
}

export function getCacheOwner(): string {
  return currentOwner;
}

export function setCacheOwner(userId: string | null) {
  const next = userId || "anon";
  if (next !== currentOwner) {
    currentOwner = next;
    memCache.clear();
    fetchedAtMap.clear();
  }
}

export async function clearAllCache() {
  memCache.clear();
  fetchedAtMap.clear();
  const db = await getSharedDb();
  if (!db) return;
  try {
    await db.execAsync(`
      DELETE FROM kv_cache;
      DELETE FROM local_daily_logs;
      DELETE FROM local_split_details;
      DELETE FROM local_sync_meta;
    `);
  } catch {
    /* ignore */
  }
}

function scopedKey(key: string): string {
  return `${currentOwner}::${key}`;
}

export function getCachedSync<T>(key: string): T | null {
  const sk = scopedKey(key);
  const hit = memCache.get(sk);
  if (!hit) return null;
  memCache.delete(sk);
  memCache.set(sk, hit);
  return hit.data as T;
}

export function isCacheFresh(key: string, maxAgeMs = 90000): boolean {
  const ts = fetchedAtMap.get(scopedKey(key));
  return ts != null && Date.now() - ts < maxAgeMs;
}

export function markCacheFresh(key: string) {
  fetchedAtMap.set(scopedKey(key), Date.now());
}

export async function getCached<T>(
  key: string,
  maxAgeMs = 1000 * 60 * 60 * 24 * 30
): Promise<T | null> {
  const sk = scopedKey(key);
  const mem = memCache.get(sk);
  if (mem && Date.now() - mem.updatedAt <= maxAgeMs) {
    memCache.delete(sk);
    memCache.set(sk, mem);
    return mem.data as T;
  }

  const db = await getSharedDb();
  if (!db) return null;
  try {
    const row = await db.getFirstAsync<{ payload: string; updated_at: number }>(
      "SELECT payload, updated_at FROM kv_cache WHERE cache_key = ? AND owner_id = ?",
      [sk, currentOwner]
    );
    if (!row) return null;
    if (Date.now() - row.updated_at > maxAgeMs) return null;
    const parsed = JSON.parse(row.payload) as T;
    touchMemCache(sk, { data: parsed, updatedAt: row.updated_at });
    return parsed;
  } catch {
    return null;
  }
}

export async function setCached<T>(key: string, data: T): Promise<void> {
  const sk = scopedKey(key);
  const now = Date.now();
  touchMemCache(sk, { data, updatedAt: now });
  fetchedAtMap.set(sk, now);

  const db = await getSharedDb();
  if (!db) return;
  try {
    await db.runAsync(
      "INSERT OR REPLACE INTO kv_cache (cache_key, owner_id, payload, updated_at) VALUES (?, ?, ?, ?)",
      [sk, currentOwner, JSON.stringify(data), now]
    );
  } catch {
    /* ignore */
  }
}

export async function invalidateCachePrefix(prefix: string): Promise<void> {
  const fullPrefix = `${currentOwner}::${prefix}`;
  for (const k of Array.from(memCache.keys())) {
    if (k.startsWith(fullPrefix)) {
      memCache.delete(k);
    }
  }
  for (const k of Array.from(fetchedAtMap.keys())) {
    if (k.startsWith(fullPrefix)) {
      fetchedAtMap.delete(k);
    }
  }
  const db = await getSharedDb();
  if (!db) return;
  try {
    await db.runAsync(
      "DELETE FROM kv_cache WHERE owner_id = ? AND cache_key LIKE ?",
      [currentOwner, `${fullPrefix}%`]
    );
  } catch {
    /* ignore */
  }
}
