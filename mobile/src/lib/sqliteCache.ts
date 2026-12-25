import * as SQLite from "expo-sqlite";

const DB_NAME = "fitraa_cache_v1.db";

let dbInstance: SQLite.SQLiteDatabase | null = null;
let initialized = false;
let currentOwner = "anon";
const memCache = new Map<string, { data: unknown; updatedAt: number }>();
const fetchedAtMap = new Map<string, number>();

async function getDb(): Promise<SQLite.SQLiteDatabase | null> {
  try {
    if (!dbInstance) {
      dbInstance = await SQLite.openDatabaseAsync(DB_NAME);
    }
    if (!initialized) {
      await dbInstance.execAsync(`
        CREATE TABLE IF NOT EXISTS kv_cache (
          cache_key TEXT PRIMARY KEY NOT NULL,
          owner_id TEXT NOT NULL,
          payload TEXT NOT NULL,
          updated_at INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS idx_kv_owner ON kv_cache(owner_id);
      `);
      initialized = true;
    }
    return dbInstance;
  } catch {
    return null;
  }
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
  const db = await getDb();
  if (!db) return;
  try {
    await db.execAsync("DELETE FROM kv_cache;");
  } catch {
    /* ignore */
  }
}

function scopedKey(key: string): string {
  return `${currentOwner}::${key}`;
}

export function getCachedSync<T>(key: string): T | null {
  const hit = memCache.get(scopedKey(key));
  return hit ? (hit.data as T) : null;
}

export function isCacheFresh(key: string, maxAgeMs = 45000): boolean {
  const ts = fetchedAtMap.get(scopedKey(key));
  return ts != null && Date.now() - ts < maxAgeMs;
}

export function markCacheFresh(key: string) {
  fetchedAtMap.set(scopedKey(key), Date.now());
}

export async function getCached<T>(
  key: string,
  maxAgeMs = 1000 * 60 * 60 * 24 * 7
): Promise<T | null> {
  const sk = scopedKey(key);
  const mem = memCache.get(sk);
  if (mem && Date.now() - mem.updatedAt <= maxAgeMs) {
    return mem.data as T;
  }

  const db = await getDb();
  if (!db) return null;
  try {
    const row = await db.getFirstAsync<{ payload: string; updated_at: number }>(
      "SELECT payload, updated_at FROM kv_cache WHERE cache_key = ? AND owner_id = ?",
      [sk, currentOwner]
    );
    if (!row) return null;
    if (Date.now() - row.updated_at > maxAgeMs) return null;
    const parsed = JSON.parse(row.payload) as T;
    memCache.set(sk, { data: parsed, updatedAt: row.updated_at });
    return parsed;
  } catch {
    return null;
  }
}

export async function setCached<T>(key: string, data: T): Promise<void> {
  const sk = scopedKey(key);
  const now = Date.now();
  memCache.set(sk, { data, updatedAt: now });
  fetchedAtMap.set(sk, now);

  const db = await getDb();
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
  const db = await getDb();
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
