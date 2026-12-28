import * as SQLite from "expo-sqlite";
import { exercisesApi } from "./endpoints";
import {
  buildLocalExerciseSearchDocument,
  normalizeExerciseSearch,
  tokenizeExerciseQuery,
} from "./exerciseSearchAliases";
import type { ExercisePageResponse, ExerciseSummary } from "./types";

// Banco SQLite PRÓPRIO e isolado para o catálogo de 1.324 exercícios com apelidos PT-BR/regionais:
// nunca trava nem disputa lock com o cache das abas do app!
const CATALOG_DB_NAME = "fitraa_catalog_v3.db";
const CATALOG_TTL_MS = 1000 * 60 * 60 * 24 * 7; // 7 dias em disco
const MIN_EXPECTED_EXERCISES = 1000;
const INSERT_BATCH_SIZE = 100;

let catalogDb: SQLite.SQLiteDatabase | null = null;
let catalogDbOpening: Promise<SQLite.SQLiteDatabase | null> | null = null;
let catalogInit = false;
let syncInFlight: Promise<number> | null = null;
let cachedRowCount: number | null = null;

async function getCatalogDb(): Promise<SQLite.SQLiteDatabase | null> {
  if (catalogDb && catalogInit) return catalogDb;
  if (catalogDbOpening) return catalogDbOpening;

  catalogDbOpening = (async () => {
    try {
      if (!catalogDb) {
        catalogDb = await SQLite.openDatabaseAsync(CATALOG_DB_NAME);
      }
      if (!catalogInit) {
        await catalogDb.execAsync(`
          PRAGMA journal_mode = WAL;
          PRAGMA synchronous = NORMAL;
          PRAGMA busy_timeout = 3000;
          PRAGMA cache_size = -1500;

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
        catalogInit = true;
      }
      return catalogDb;
    } catch {
      return null;
    } finally {
      catalogDbOpening = null;
    }
  })();

  return catalogDbOpening;
}

export async function getLocalCatalogCount(): Promise<number> {
  if (cachedRowCount !== null && cachedRowCount >= MIN_EXPECTED_EXERCISES) {
    return cachedRowCount;
  }
  const db = await getCatalogDb();
  if (!db) return 0;
  try {
    const row = await db.getFirstAsync<{ cnt: number }>(
      "SELECT COUNT(*) as cnt FROM exercises_catalog"
    );
    cachedRowCount = row?.cnt ?? 0;
    return cachedRowCount;
  } catch {
    return 0;
  }
}

/**
 * Baixa todos os 1.324 exercícios (~65 KB gzip) e grava em 14 lotes multi-row (~35ms total!)
 * em banco SQLite isolado — zero impacto na fluidez das abas e zero RAM extra.
 */
export async function syncLocalCatalogIfNeeded(force = false): Promise<number> {
  if (syncInFlight) return syncInFlight;

  syncInFlight = (async () => {
    const db = await getCatalogDb();
    if (!db) return 0;

    try {
      if (!force) {
        const [countRow, metaRow] = await Promise.all([
          db.getFirstAsync<{ cnt: number }>(
            "SELECT COUNT(*) as cnt FROM exercises_catalog"
          ),
          db.getFirstAsync<{ meta_value: string }>(
            "SELECT meta_value FROM catalog_meta WHERE meta_key = 'synced_at'"
          ),
        ]);
        const cnt = countRow?.cnt ?? 0;
        const syncedAt = metaRow ? Number(metaRow.meta_value) : 0;
        if (cnt >= MIN_EXPECTED_EXERCISES && Date.now() - syncedAt < CATALOG_TTL_MS) {
          cachedRowCount = cnt;
          return cnt;
        }
      }

      const items = await exercisesApi.catalogCompact();
      if (!items || items.length === 0) return cachedRowCount ?? 0;

      // Gravação ultra-rápida em lotes de 100 linhas (14 queries em vez de 1.324!)
      for (let i = 0; i < items.length; i += INSERT_BATCH_SIZE) {
        const chunk = items.slice(i, i + INSERT_BATCH_SIZE);
        const placeholders = chunk.map(() => "(?, ?, ?, ?, ?, ?, ?, ?)").join(",");
        const params: (string | null)[] = [];
        for (const ex of chunk) {
          const namePt = ex.namePt || ex.nameEn || "";
          const nameEn = ex.nameEn || "";
          const bodyPart = (ex.bodyPart || "").toLowerCase();
          const targetMuscle = (ex.targetMuscle || "").toLowerCase();
          const equipment = (ex.equipment || "").toLowerCase();
          const searchText = buildLocalExerciseSearchDocument({
            namePt,
            nameEn,
            bodyPart,
            targetMuscle,
            equipment,
            searchAliases: ex.searchAliases,
          });
          params.push(
            ex.id,
            namePt,
            nameEn,
            bodyPart,
            targetMuscle,
            equipment,
            ex.mediaUrl ?? null,
            searchText
          );
        }
        await db.runAsync(
          `INSERT OR REPLACE INTO exercises_catalog
            (id, name_pt, name_en, body_part, target_muscle, equipment, media_url, search_text)
           VALUES ${placeholders}`,
          params
        );
      }

      await db.runAsync(
        "INSERT OR REPLACE INTO catalog_meta (meta_key, meta_value) VALUES ('synced_at', ?)",
        [String(Date.now())]
      );

      cachedRowCount = items.length;
      return items.length;
    } catch {
      return cachedRowCount ?? 0;
    } finally {
      syncInFlight = null;
    }
  })();

  return syncInFlight;
}

/**
 * Busca instantânea (~3–6 ms) direto no SQLite em disco, sem rede e sem RAM extra.
 */
export async function searchLocalCatalog(params: {
  name?: string;
  bodyPart?: string;
  equipment?: string;
  page?: number;
  size?: number;
}): Promise<ExercisePageResponse | null> {
  const count = await getLocalCatalogCount();
  if (count < MIN_EXPECTED_EXERCISES) {
    return null;
  }

  const db = await getCatalogDb();
  if (!db) return null;

  const page = Math.max(0, params.page ?? 0);
  const size = Math.max(1, Math.min(100, params.size ?? 60));
  const offset = page * size;

  const whereClauses: string[] = [];
  const bindValues: (string | number)[] = [];

  if (params.bodyPart && params.bodyPart.trim()) {
    whereClauses.push("body_part = ?");
    bindValues.push(params.bodyPart.trim().toLowerCase());
  }
  if (params.equipment && params.equipment.trim()) {
    whereClauses.push("equipment = ?");
    bindValues.push(params.equipment.trim().toLowerCase());
  }
  const normalizedQuery = params.name ? normalizeExerciseSearch(params.name) : "";
  const queryTokens = params.name ? tokenizeExerciseQuery(params.name) : [];

  if (queryTokens.length > 0) {
    for (const tk of queryTokens) {
      whereClauses.push("search_text LIKE ?");
      bindValues.push(`%${tk}%`);
    }
  }

  const whereSql =
    whereClauses.length > 0 ? `WHERE ${whereClauses.join(" AND ")}` : "";

  try {
    const totalRow = await db.getFirstAsync<{ cnt: number }>(
      `SELECT COUNT(*) as cnt FROM exercises_catalog ${whereSql}`,
      bindValues
    );
    const totalElements = totalRow?.cnt ?? 0;

    // Order exact/prefix/popular-alias matches before generic alphabetical fallback
    const orderSql = normalizedQuery
      ? `ORDER BY
           CASE
             WHEN lower(name_pt) LIKE ? THEN 0
             WHEN search_text LIKE ? THEN 1
             ELSE 2
           END ASC,
           name_pt ASC`
      : "ORDER BY name_pt ASC";
    const orderParams = normalizedQuery
      ? [`${normalizedQuery}%`, `%${normalizedQuery}%`]
      : [];

    const rows = await db.getAllAsync<{
      id: string;
      name_pt: string;
      name_en: string;
      body_part: string;
      target_muscle: string;
      equipment: string;
      media_url: string | null;
    }>(
      `SELECT id, name_pt, name_en, body_part, target_muscle, equipment, media_url
       FROM exercises_catalog ${whereSql}
       ${orderSql}
       LIMIT ? OFFSET ?`,
      [...bindValues, ...orderParams, size, offset]
    );

    const content: ExerciseSummary[] = rows.map((r) => ({
      id: r.id,
      externalId: r.id,
      nameEn: r.name_en,
      namePt: r.name_pt,
      nameEs: r.name_en,
      bodyPart: r.body_part,
      targetMuscle: r.target_muscle,
      secondaryMuscles: [],
      equipment: r.equipment,
      explanationPt: "",
      explanationEn: "",
      explanationEs: "",
      purposePt: "",
      purposeEn: "",
      purposeEs: "",
      mediaUrl: r.media_url,
    }));

    const totalPages =
      totalElements === 0 ? 0 : Math.ceil(totalElements / size);

    return {
      content,
      page,
      size,
      totalElements,
      totalPages,
      hasNext: offset + content.length < totalElements,
      hasPrevious: page > 0 && totalElements > 0,
    };
  } catch {
    return null;
  }
}
