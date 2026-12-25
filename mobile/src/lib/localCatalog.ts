import { exercisesApi } from "./endpoints";
import { getSharedDb } from "./sqliteCache";
import type { ExercisePageResponse, ExerciseSummary } from "./types";

const CATALOG_TTL_MS = 1000 * 60 * 60 * 24 * 7; // 7 dias em disco
const MIN_EXPECTED_EXERCISES = 1000;

let syncInFlight: Promise<number> | null = null;
let cachedRowCount: number | null = null;

function normalizeSearch(raw: string): string {
  return raw
    .trim()
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "");
}

export async function getLocalCatalogCount(): Promise<number> {
  if (cachedRowCount !== null && cachedRowCount >= MIN_EXPECTED_EXERCISES) {
    return cachedRowCount;
  }
  const db = await getSharedDb();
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
 * Baixa todos os 1.324 exercícios em uma única chamada compacta (~65 KB gzip)
 * e grava no SQLite em armazenamento interno (não-volátil), mantendo ~0 MB em RAM.
 */
export async function syncLocalCatalogIfNeeded(force = false): Promise<number> {
  if (syncInFlight) return syncInFlight;

  syncInFlight = (async () => {
    const db = await getSharedDb();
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

      await db.withTransactionAsync(async () => {
        await db.execAsync("DELETE FROM exercises_catalog;");
        const stmt = await db.prepareAsync(
          `INSERT OR REPLACE INTO exercises_catalog
            (id, name_pt, name_en, body_part, target_muscle, equipment, media_url, search_text)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
        );
        try {
          for (const ex of items) {
            const namePt = ex.namePt || ex.nameEn || "";
            const nameEn = ex.nameEn || "";
            const bodyPart = (ex.bodyPart || "").toLowerCase();
            const targetMuscle = (ex.targetMuscle || "").toLowerCase();
            const equipment = (ex.equipment || "").toLowerCase();
            const searchText = normalizeSearch(
              `${namePt} ${nameEn} ${targetMuscle} ${bodyPart} ${equipment}`
            );
            await stmt.executeAsync([
              ex.id,
              namePt,
              nameEn,
              bodyPart,
              targetMuscle,
              equipment,
              ex.mediaUrl ?? null,
              searchText,
            ]);
          }
        } finally {
          await stmt.finalizeAsync();
        }
        await db.runAsync(
          "INSERT OR REPLACE INTO catalog_meta (meta_key, meta_value) VALUES ('synced_at', ?)",
          [String(Date.now())]
        );
      });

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
 * Busca instantânea (~3–6 ms) direto no SQLite em disco, sem rede e sem carregar
 * os 1.324 registros na memória RAM.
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

  const db = await getSharedDb();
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
  if (params.name && params.name.trim()) {
    const tokens = normalizeSearch(params.name)
      .split(/\s+/)
      .filter((t) => t.length > 0);
    for (const tk of tokens) {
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
       ORDER BY name_pt ASC
       LIMIT ? OFFSET ?`,
      [...bindValues, size, offset]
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
