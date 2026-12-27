import { InteractionManager } from "react-native";
import { progressApi, socialApi } from "./endpoints";
import { syncLocalCatalogIfNeeded } from "./localCatalog";
import { syncFourMonthBundle } from "./localWorkoutStore";
import { isCacheFresh, setCached } from "./sqliteCache";

let lastSyncOwner: string | null = null;
let lastSyncAt = 0;
let running = false;

/**
 * Sincroniza em segundo plano de forma leve (sem sobrecarregar o servidor nem a RAM):
 *  1) 1 única chamada `/api/v1/sync/bootstrap` baixa TODAS as rotinas, calendário anual,
 *     coach e os treinos dos últimos 2 meses + próximos 2 meses (~125 dias) no SQLite em disco.
 *  2) Sincroniza o catálogo local de 1.324 exercícios (apenas 1x por semana).
 *  3) Atualiza Evolução e Amigos de forma escalonada somente se vencidos.
 */
export function scheduleBackgroundPreload(userId: string | null) {
  if (!userId) return;
  const now = Date.now();
  if (running) return;
  if (lastSyncOwner === userId && now - lastSyncAt < 120_000) return;

  running = true;
  lastSyncOwner = userId;
  lastSyncAt = now;

  InteractionManager.runAfterInteractions(() => {
    setTimeout(() => {
      void runPreloadSteps().finally(() => {
        running = false;
      });
    }, 350);
  });
}

async function runPreloadSteps() {
  // Passo 1 (prioridade máxima): 1 única chamada baixa ±2 meses de treinos + todas rotinas + calendário
  await syncFourMonthBundle(false);

  // Passo 2: Catálogo local de 1.324 exercícios (só baixa se ainda não estiver em disco ou > 7 dias)
  await syncLocalCatalogIfNeeded(false);

  // Passo 3 (escalonado): Evolução e Amigos somente se cache antigo (> 3 min)
  const now = new Date();
  const year = now.getFullYear();
  const month = now.getMonth() + 1;
  const progKey = `progress_${year}_${month}`;
  const socialKey = "social_overview";

  await Promise.allSettled([
    !isCacheFresh(progKey, 180_000)
      ? progressApi
          .getOverview({ year, month })
          .then((p) => setCached(progKey, p))
      : Promise.resolve(),
    !isCacheFresh(socialKey, 180_000)
      ? socialApi.getOverview().then((s) => setCached(socialKey, s))
      : Promise.resolve(),
  ]);
}
