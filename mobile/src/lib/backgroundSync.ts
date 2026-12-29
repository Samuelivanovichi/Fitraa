import { socialApi } from "./endpoints";
import { syncLocalCatalogIfNeeded } from "./localCatalog";
import { syncFourMonthBundle } from "./localWorkoutStore";
import { isCacheFresh, setCached } from "./sqliteCache";

let lastSyncOwner: string | null = null;
let lastSyncAt = 0;
let running = false;

/**
 * Sincroniza em segundo plano sem travar a UI (sem InteractionManager):
 *  1) 1 única chamada `/api/v1/sync/bootstrap` abastece Treino (±2 meses), Calendário, Rotinas e Perfil!
 *  2) Atualiza Amigos se estiver vencido (> 3 min).
 *  3) Sincroniza o catálogo de 1.324 exercícios em banco SQLite separado (apenas 1x por semana).
 */
export function scheduleBackgroundPreload(userId: string | null) {
  if (!userId) return;
  const now = Date.now();
  if (running) return;
  if (lastSyncOwner === userId && now - lastSyncAt < 120_000) return;

  running = true;
  lastSyncOwner = userId;
  lastSyncAt = now;

  setTimeout(() => {
    void runPreloadSteps().finally(() => {
      running = false;
    });
  }, 150);
}

async function runPreloadSteps() {
  // Catálogo roda em banco SQLite próprio (fitraa_catalog_v5.db), sem lock com o cache de treinos —
  // baixar em paralelo garante que "Escolher exercício" abra instantaneamente (< 4ms) desde o 1º uso!
  const catalogTask = syncLocalCatalogIfNeeded(false).catch(() => 0);

  // Passo 1: 1 chamada só atualiza Treino (±2 meses) + Calendário + Rotinas + Perfil + Coach
  await syncFourMonthBundle(false);

  // Passo 2: Amigos (somente se vencido > 3 min)
  if (!isCacheFresh("social_overview", 180_000)) {
    try {
      const social = await socialApi.getOverview();
      await setCached("social_overview", social);
    } catch {
      /* ignore */
    }
  }

  await catalogTask;
}
