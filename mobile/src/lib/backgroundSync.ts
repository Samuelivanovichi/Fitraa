import { InteractionManager } from "react-native";
import {
  calendarApi,
  progressApi,
  socialApi,
  splitsApi,
  workoutsApi,
} from "./endpoints";
import { getTodayIsoDate, shiftIsoDate } from "./format";
import { syncLocalCatalogIfNeeded } from "./localCatalog";
import { isCacheFresh, setCached } from "./sqliteCache";

let lastSyncOwner: string | null = null;
let lastSyncAt = 0;
let running = false;

/**
 * Pré-carrega em segundo plano as telas principais e o catálogo completo de
 * 1.324 exercícios no SQLite em disco (armazenamento não-volátil),
 * aguardando a interface ficar livre para nunca travar o celular.
 */
export function scheduleBackgroundPreload(userId: string | null) {
  if (!userId) return;
  const now = Date.now();
  if (running) return;
  if (lastSyncOwner === userId && now - lastSyncAt < 180000) return;

  running = true;
  lastSyncOwner = userId;
  lastSyncAt = now;

  InteractionManager.runAfterInteractions(() => {
    setTimeout(() => {
      void runPreloadSteps().finally(() => {
        running = false;
      });
    }, 900);
  });
}

async function runPreloadSteps() {
  const today = getTodayIsoDate();
  const now = new Date();
  const year = now.getFullYear();
  const month = now.getMonth() + 1;

  // Passo 1: Catálogo local de 1.324 exercícios + amanhã e ontem
  const tomorrow = shiftIsoDate(today, 1);
  const yesterday = shiftIsoDate(today, -1);

  await Promise.allSettled([
    syncLocalCatalogIfNeeded(false),
    !isCacheFresh(`workout_day_${tomorrow}`, 300000)
      ? workoutsApi
          .getByDate(tomorrow)
          .then((d) => setCached(`workout_day_${tomorrow}`, d))
      : Promise.resolve(),
    !isCacheFresh(`workout_day_${yesterday}`, 300000)
      ? workoutsApi
          .getByDate(yesterday)
          .then((d) => setCached(`workout_day_${yesterday}`, d))
      : Promise.resolve(),
  ]);

  // Passo 2: Calendário do ano + Rotinas + Detalhe da rotina ativa
  const calKey = `calendar_${year}`;
  const spKey = "splits_list";

  await Promise.allSettled([
    !isCacheFresh(calKey, 180000)
      ? calendarApi.getYear(year).then((c) => setCached(calKey, c))
      : Promise.resolve(),
    !isCacheFresh(spKey, 180000)
      ? splitsApi.list().then(async (list) => {
          await setCached(spKey, list);
          const active = list.find((s) => s.active);
          if (active && !isCacheFresh(`split_detail_${active.id}`, 300000)) {
            const detail = await splitsApi.getById(active.id);
            await setCached(`split_detail_${active.id}`, detail);
          }
        })
      : Promise.resolve(),
  ]);

  // Passo 3: Evolução do perfil + Amigos
  const progKey = `progress_${year}_${month}`;
  const socialKey = "social_overview";

  await Promise.allSettled([
    !isCacheFresh(progKey, 180000)
      ? progressApi
          .getOverview({ year, month })
          .then((p) => setCached(progKey, p))
      : Promise.resolve(),
    !isCacheFresh(socialKey, 120000)
      ? socialApi.getOverview().then((s) => setCached(socialKey, s))
      : Promise.resolve(),
  ]);
}
