import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useFocusEffect, useLocalSearchParams, useRouter } from "expo-router";
import {
  ArrowLeftRight,
  Calculator,
  Calendar,
  Check,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  ClipboardList,
  Flame,
  Home,
  Play,
  Plus,
  RotateCcw,
  Settings,
  Share2,
  SkipForward,
  Sparkles,
  Trash2,
  Trophy,
} from "lucide-react-native";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { FitraaMark } from "../../src/components/FitraaMark";
import { ExerciseGif } from "../../src/components/ExerciseGif";
import { AppSheetModal, ConfirmDialog } from "../../src/components/AppModal";
import { AdaptiveTimerModal } from "../../src/components/AdaptiveTimerModal";
import { TrainingToolsModal } from "../../src/components/TrainingToolsModal";
import { WorkoutShareCardModal } from "../../src/components/WorkoutShareCardModal";
import { splitsApi, workoutsApi } from "../../src/lib/endpoints";
import {
  decodeCadence,
  formatBodyPart,
  formatDateHeader,
  formatEquipment,
  formatHolidayTitle,
  formatSeconds,
  formatTargetMuscle,
  formatTechniqueShort,
  formatVolume,
  getTodayIsoDate,
  MAX_BARBELL_TOTAL_KG,
  shiftIsoDate,
} from "../../src/lib/format";
import { fitraaNative } from "../../src/lib/nativeBridge";
import {
  getCached,
  getCachedSync,
  invalidateCachePrefix,
  setCached,
} from "../../src/lib/sqliteCache";
import type {
  DailyWorkoutView,
  HomeSwapPreview,
  WorkoutItemView,
  WorkoutSetLogView,
  WorkoutSplitDetailView,
} from "../../src/lib/types";

export default function TodayScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ date?: string }>();
  const { user } = useAuth();
  const { colors, soundEnabled, hapticsEnabled, weightUnit } = useTheme();
  const unitLabel = weightUnit.toLowerCase();

  const todayIso = useMemo(() => getTodayIsoDate(), []);
  const [selectedDate, setSelectedDate] = useState(
    params.date && /^\d{4}-\d{2}-\d{2}$/.test(params.date)
      ? params.date
      : todayIso
  );
  const isToday = selectedDate === todayIso;

  useEffect(() => {
    if (params.date && /^\d{4}-\d{2}-\d{2}$/.test(params.date)) {
      setSelectedDate(params.date);
    }
  }, [params.date]);

  const cacheKey = `workout_day_${selectedDate}`;
  const [workout, setWorkout] = useState<DailyWorkoutView | null>(() =>
    getCachedSync<DailyWorkoutView>(cacheKey)
  );
  const [loading, setLoading] = useState(() => !getCachedSync(cacheKey));
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const reqSeq = useRef(0);
  const prefetchedAnchorRef = useRef<string | null>(null);

  // Modals matching web app 1:1
  const [detailItem, setDetailItem] = useState<WorkoutItemView | null>(null);
  const [quickLogOpen, setQuickLogOpen] = useState(false);
  const [quickWeight, setQuickWeight] = useState("");
  const [quickReps, setQuickReps] = useState("10");
  const [quickRpe, setQuickRpe] = useState("8");
  const [savingQuick, setSavingQuick] = useState(false);

  const [timerItem, setTimerItem] = useState<WorkoutItemView | null>(null);
  const [toolsOpen, setToolsOpen] = useState(false);
  const [homeModalOpen, setHomeModalOpen] = useState(false);
  const [homePreview, setHomePreview] = useState<HomeSwapPreview | null>(null);
  const [homeBusy, setHomeBusy] = useState(false);

  const [swapModalOpen, setSwapModalOpen] = useState(false);
  const [allSplits, setAllSplits] = useState<WorkoutSplitDetailView[]>([]);
  const [swapBusy, setSwapBusy] = useState(false);

  const [skipConfirmOpen, setSkipConfirmOpen] = useState(false);
  const [completing, setCompleting] = useState(false);
  const [celebrationOpen, setCelebrationOpen] = useState(false);
  const [shareOpen, setShareOpen] = useState(false);

  // Instant 0ms prefetch of surrounding 6 days (-3..+3) into RAM + SQLite
  const prefetchAdjacentDays = useCallback((anchorIso: string) => {
    if (prefetchedAnchorRef.current === anchorIso) return;
    prefetchedAnchorRef.current = anchorIso;
    const offsets = [-1, 1, -2, 2, -3, 3];
    for (const delta of offsets) {
      const targetIso = shiftIsoDate(anchorIso, delta);
      const key = `workout_day_${targetIso}`;
      if (getCachedSync(key)) continue;
      void (async () => {
        const diskHit = await getCached<DailyWorkoutView>(key);
        if (diskHit) return;
        try {
          const data = await workoutsApi.getByDate(targetIso);
          await setCached(key, data);
        } catch {
          /* silent prefetch */
        }
      })();
    }
  }, []);

  const loadDay = useCallback(
    async (opts?: { silent?: boolean }) => {
      const seq = ++reqSeq.current;
      if (!opts?.silent) setError(null);

      // 1. Instant 0ms synchronous RAM hit
      const syncHit = getCachedSync<DailyWorkoutView>(cacheKey);
      if (syncHit) {
        setWorkout(syncHit);
        setLoading(false);
      } else {
        // 2. Fast local SQLite hit
        const diskHit = await getCached<DailyWorkoutView>(cacheKey);
        if (seq !== reqSeq.current) return;
        if (diskHit) {
          setWorkout(diskHit);
          setLoading(false);
        } else if (!opts?.silent) {
          setWorkout(null);
          setLoading(true);
        }
      }

      // 3. Background network refresh
      try {
        const fresh =
          selectedDate === todayIso
            ? await workoutsApi.getToday()
            : await workoutsApi.getByDate(selectedDate);
        if (seq !== reqSeq.current) return;
        setWorkout(fresh);
        await setCached(cacheKey, fresh);
        prefetchAdjacentDays(selectedDate);
      } catch (err) {
        if (seq !== reqSeq.current) return;
        if (!syncHit) {
          setError(
            err instanceof Error ? err.message : "Erro ao carregar treino."
          );
        }
      } finally {
        if (seq === reqSeq.current) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    },
    [cacheKey, selectedDate, todayIso, prefetchAdjacentDays]
  );

  // Instant switch on date tap (synchronous state swap before async effect)
  const switchDate = (nextIso: string) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    setDetailItem(null);
    setTimerItem(null);
    setSelectedDate(nextIso);
    const instant = getCachedSync<DailyWorkoutView>(`workout_day_${nextIso}`);
    if (instant) {
      setWorkout(instant);
      setLoading(false);
    }
  };

  useFocusEffect(
    useCallback(() => {
      void loadDay({ silent: true });
    }, [loadDay])
  );

  const setsForItem = useCallback(
    (item: WorkoutItemView) =>
      (workout?.completedSets ?? []).filter(
        (s) =>
          s.workoutItemId === item.id ||
          (!s.workoutItemId && s.exerciseId === item.exerciseId)
      ),
    [workout]
  );

  const coachByExerciseId = useMemo(() => {
    const map = new Map<
      string,
      NonNullable<DailyWorkoutView["coachRecommendations"]>[number]
    >();
    for (const r of workout?.coachRecommendations ?? []) {
      map.set(r.exerciseId, r);
    }
    return map;
  }, [workout]);

  const handleSetRecorded = useCallback(
    (setLog: WorkoutSetLogView) => {
      setWorkout((prev) => {
        if (!prev) return prev;
        if (prev.completedSets.some((s) => s.id === setLog.id)) return prev;
        const next = {
          ...prev,
          completedSets: [...prev.completedSets, setLog],
        };
        void setCached(cacheKey, next);
        return next;
      });
    },
    [cacheKey]
  );

  const handleSetDeleted = useCallback(
    (setLogId: string) => {
      setWorkout((prev) => {
        if (!prev) return prev;
        const next = {
          ...prev,
          completedSets: prev.completedSets.filter((s) => s.id !== setLogId),
        };
        void setCached(cacheKey, next);
        return next;
      });
    },
    [cacheKey]
  );

  const openDetailModal = (item: WorkoutItemView) => {
    setDetailItem(item);
    setQuickLogOpen(false);
    const logs = setsForItem(item);
    const last = logs[logs.length - 1];
    const rec = coachByExerciseId.get(item.exerciseId);
    const w = last?.weightUsed ?? rec?.recommendedWeight ?? item.targetWeight;
    setQuickWeight(w != null ? String(w) : "");
    setQuickReps(
      last?.repsCompleted
        ? String(last.repsCompleted)
        : item.repsTarget?.match(/\d+/)?.[0] ?? "10"
    );
    setQuickRpe("8");
  };

  const handleRecordQuickSet = async () => {
    if (!workout?.logId || !detailItem || !isToday) return;
    setSavingQuick(true);
    const parsedW = quickWeight.trim()
      ? Math.min(
          MAX_BARBELL_TOTAL_KG,
          Math.max(0, Number(quickWeight.replace(",", ".")))
        )
      : null;
    const reps = Math.max(1, Math.min(500, parseInt(quickReps, 10) || 10));
    const rpe = Math.max(5, Math.min(10, parseInt(quickRpe, 10) || 8));
    try {
      const recorded = await workoutsApi.recordSetLog(workout.logId, {
        workoutItemId: detailItem.id,
        exerciseId: detailItem.exerciseId,
        setNumber: setsForItem(detailItem).length + 1,
        setMode: detailItem.setMode,
        trainingTechnique: detailItem.trainingTechnique,
        repsCompleted: reps,
        weightUsed: Number.isFinite(parsedW) ? parsedW : null,
        completedToEnd: true,
        rpe,
      });
      handleSetRecorded(recorded);
      if (hapticsEnabled) fitraaNative.vibrate("tap");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao registrar serie.");
    } finally {
      setSavingQuick(false);
    }
  };

  const handleOpenHomeMode = async () => {
    if (!workout?.logId || !isToday) return;
    setHomeBusy(true);
    setHomeModalOpen(true);
    try {
      const preview = await workoutsApi.previewHomeMode(workout.logId);
      setHomePreview(preview);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao preparar treino em casa.");
      setHomeModalOpen(false);
    } finally {
      setHomeBusy(false);
    }
  };

  const handleConfirmHomeMode = async () => {
    if (!workout?.logId) return;
    setHomeBusy(true);
    try {
      const updated = await workoutsApi.activateHomeMode(workout.logId);
      setWorkout(updated);
      await setCached(cacheKey, updated);
      setHomeModalOpen(false);
      fitraaNative.vibrate("tap");
    } finally {
      setHomeBusy(false);
    }
  };

  const handleRevertHomeMode = async () => {
    if (!workout?.logId) return;
    setHomeBusy(true);
    try {
      const updated = await workoutsApi.revertHomeMode(workout.logId);
      setWorkout(updated);
      await setCached(cacheKey, updated);
      fitraaNative.vibrate("tap");
    } finally {
      setHomeBusy(false);
    }
  };

  const handleOpenSwapModal = async () => {
    if (!isToday) return;
    setSwapModalOpen(true);
    setSwapBusy(true);
    try {
      const summaries = await splitsApi.list();
      const details = await Promise.all(
        summaries.slice(0, 6).map((s) => splitsApi.getById(s.id))
      );
      setAllSplits(details);
    } catch {
      setAllSplits([]);
    } finally {
      setSwapBusy(false);
    }
  };

  const handleApplyExistingDay = async (splitDayId: string) => {
    setSwapBusy(true);
    try {
      const updated = await workoutsApi.applyExistingDay(selectedDate, splitDayId);
      setWorkout(updated);
      await setCached(cacheKey, updated);
      await invalidateCachePrefix("calendar_");
      setSwapModalOpen(false);
      fitraaNative.vibrate("tap");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao trocar treino.");
    } finally {
      setSwapBusy(false);
    }
  };

  const handleCreateCustomAiDay = async (homeOnly: boolean) => {
    setSwapBusy(true);
    try {
      const updated = await workoutsApi.createCustomDaily(selectedDate, homeOnly);
      setWorkout(updated);
      await setCached(cacheKey, updated);
      await invalidateCachePrefix("calendar_");
      setSwapModalOpen(false);
      fitraaNative.vibrate("workout_done");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao gerar treino.");
    } finally {
      setSwapBusy(false);
    }
  };

  const handleCompleteWorkout = async () => {
    if (!workout?.logId || !isToday) return;
    setCompleting(true);
    try {
      const updated = await workoutsApi.complete(workout.logId, {
        durationSeconds: Math.max(600, (workout.completedSets.length || 4) * 150),
      });
      setWorkout(updated);
      await setCached(cacheKey, updated);
      await invalidateCachePrefix("calendar_");
      await invalidateCachePrefix("progress_");
      await invalidateCachePrefix("social_");
      fitraaNative.vibrate("workout_done");
      fitraaNative.playCue("workout_done", soundEnabled);
      setCelebrationOpen(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao concluir treino.");
    } finally {
      setCompleting(false);
    }
  };

  const handleSkipWorkout = async () => {
    if (!workout?.logId || !isToday) return;
    setSkipConfirmOpen(false);
    try {
      const updated = await workoutsApi.skip(workout.logId);
      setWorkout(updated);
      await setCached(cacheKey, updated);
      await invalidateCachePrefix("calendar_");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao pular treino.");
    }
  };

  const totalSetsTarget = useMemo(
    () => (workout?.items ?? []).reduce((acc, it) => acc + it.setsCount, 0),
    [workout]
  );
  const completedSetsCount = workout?.completedSets?.length ?? 0;
  const setsPct =
    totalSetsTarget > 0
      ? Math.min(100, Math.round((completedSetsCount / totalSetsTarget) * 100))
      : 0;

  const completedExercisesCount = useMemo(() => {
    if (!workout) return 0;
    return workout.items.filter(
      (it) => setsForItem(it).length >= it.setsCount
    ).length;
  }, [workout, setsForItem]);

  const minExercisesRequired = Math.max(
    1,
    Math.round((workout?.items?.length ?? 1) * 0.2)
  );
  const canComplete =
    isToday &&
    workout?.status !== "COMPLETED" &&
    Boolean(workout?.logId) &&
    completedSetsCount > 0 &&
    (completedExercisesCount >= minExercisesRequired || setsPct >= 20);

  const detailRec = detailItem
    ? coachByExerciseId.get(detailItem.exerciseId) ?? null
    : null;

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* Top Bar */}
      <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
        <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
          <FitraaMark size={30} showWordmark />
          <Text style={{ color: colors.inkMuted, fontSize: 13, fontWeight: "600" }}>
            | Treino
          </Text>
        </View>
        <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
          {workout?.currentStreakDays != null && workout.currentStreakDays > 0 ? (
            <View style={[styles.streakChip, { backgroundColor: colors.accentSoft }]}>
              <Flame size={13} color={colors.accent} />
              <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "900" }}>
                {workout.currentStreakDays}d
              </Text>
            </View>
          ) : null}
          <Pressable
            onPress={() => setToolsOpen(true)}
            style={[
              styles.iconCircle,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <Calculator size={17} color={colors.ink} />
          </Pressable>
          <Pressable
            onPress={() => router.push("/settings")}
            style={[
              styles.iconCircle,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <Settings size={17} color={colors.ink} />
          </Pressable>
        </View>
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={() => {
              setRefreshing(true);
              void loadDay({ silent: true });
            }}
            tintColor={colors.accent}
          />
        }
      >
        {/* Day Stepper Header */}
        <View style={styles.dateRow}>
          <View style={[styles.dateLeft, { borderLeftColor: colors.accent }]}>
            <Text style={[styles.eyebrow, { color: colors.accent }]}>
              {isToday ? "TREINO DE HOJE" : "VISUALIZACAO"}
            </Text>
            <Text style={[styles.dateTitle, { color: colors.ink }]} numberOfLines={1}>
              {formatDateHeader(selectedDate)}
            </Text>
          </View>
          <View style={styles.dateArrows}>
            <Pressable
              onPress={() => switchDate(shiftIsoDate(selectedDate, -1))}
              style={[
                styles.arrowBtn,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <ChevronLeft size={17} color={colors.ink} />
            </Pressable>
            <Pressable
              onPress={() => switchDate(todayIso)}
              style={[
                styles.todayPill,
                {
                  backgroundColor: isToday ? colors.surfaceAlt : colors.accentSoft,
                  borderColor: isToday ? colors.border : colors.accent,
                },
              ]}
            >
              <Text
                style={{
                  color: isToday ? colors.inkSecondary : colors.accent,
                  fontSize: 11,
                  fontWeight: "800",
                }}
              >
                HOJE
              </Text>
            </Pressable>
            <Pressable
              onPress={() => switchDate(shiftIsoDate(selectedDate, 1))}
              style={[
                styles.arrowBtn,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <ChevronRight size={17} color={colors.ink} />
            </Pressable>
          </View>
        </View>

        {!isToday ? (
          <View
            style={[
              styles.banner,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <Calendar size={15} color={colors.inkMuted} />
            <Text style={{ color: colors.inkSecondary, fontSize: 12, flex: 1 }}>
              Modo consulta. Apenas o treino do dia atual pode ser executado.
            </Text>
          </View>
        ) : null}

        {workout?.holiday ? (
          <View
            style={[
              styles.banner,
              { backgroundColor: `${colors.warning}16`, borderColor: `${colors.warning}55` },
            ]}
          >
            <Calendar size={15} color={colors.warning} />
            <Text style={{ color: colors.warning, fontSize: 12, fontWeight: "800", flex: 1 }}>
              {formatHolidayTitle(workout.holidayName)}
            </Text>
          </View>
        ) : null}

        {error ? (
          <View
            style={[
              styles.banner,
              { backgroundColor: `${colors.danger}16`, borderColor: `${colors.danger}55` },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 12, fontWeight: "700", flex: 1 }}>
              {error}
            </Text>
          </View>
        ) : null}

        {loading && !workout ? (
          <View style={{ paddingVertical: 64, alignItems: "center" }}>
            <ActivityIndicator size="large" color={colors.accent} />
          </View>
        ) : !workout || (workout.restDay && workout.items.length === 0) ? (
          <View
            style={[
              styles.emptyCard,
              { backgroundColor: colors.card, borderColor: colors.border },
            ]}
          >
            <Text style={{ color: colors.ink, fontSize: 19, fontWeight: "900" }}>
              {workout?.restDay ? "Dia de descanso" : "Sem treino planejado"}
            </Text>
            <Text
              style={{
                color: colors.inkSecondary,
                fontSize: 13,
                textAlign: "center",
                lineHeight: 19,
              }}
            >
              {workout?.restDay
                ? "Sua sequencia de dias e mantida automaticamente nos descansos."
                : "Ative uma rotina ou monte um treino personalizado para hoje."}
            </Text>
            {isToday ? (
              <View style={{ gap: 10, width: "100%", marginTop: 8 }}>
                <Pressable
                  onPress={handleOpenSwapModal}
                  style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
                >
                  <Plus size={17} color={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontSize: 14, fontWeight: "800" }}>
                    Montar treino para hoje
                  </Text>
                </Pressable>
                <Pressable
                  onPress={() => router.push("/ai-builder")}
                  style={[
                    styles.secondaryBtn,
                    { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                  ]}
                >
                  <Sparkles size={15} color={colors.ink} />
                  <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                    Criar rotina com IA
                  </Text>
                </Pressable>
              </View>
            ) : null}
          </View>
        ) : (
          <>
            {/* Summary / Details Card (Exact Web Layout!) */}
            <View
              style={[
                styles.summaryCard,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={styles.summaryTop}>
                <View style={{ flex: 1 }}>
                  <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "700" }}>
                    {workout.splitName || "Rotina ativa"}
                    {workout.sessionMode === "HOME_CALISTHENICS"
                      ? " · Em casa"
                      : workout.sessionMode === "CUSTOM_AI_DAY"
                        ? " · Personalizado"
                        : ""}
                  </Text>
                  <Text style={{ color: colors.ink, fontSize: 22, fontWeight: "900", marginTop: 2 }}>
                    {workout.splitDayName || "Detalhes"}
                  </Text>
                </View>

                {workout.status === "COMPLETED" ? (
                  <Pressable
                    onPress={() => setShareOpen(true)}
                    style={[
                      styles.sharePill,
                      { backgroundColor: colors.accentSoft, borderColor: colors.accent },
                    ]}
                  >
                    <Share2 size={14} color={colors.accent} />
                    <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "800" }}>
                      Compartilhar
                    </Text>
                  </Pressable>
                ) : null}
              </View>

              {isToday && workout.status !== "COMPLETED" ? (
                <View style={styles.quickActionRow}>
                  {workout.sessionMode === "HOME_CALISTHENICS" ? (
                    <Pressable
                      onPress={handleRevertHomeMode}
                      disabled={homeBusy}
                      style={[
                        styles.actionChip,
                        { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                      ]}
                    >
                      <RotateCcw size={14} color={colors.ink} />
                      <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                        Voltar academia
                      </Text>
                    </Pressable>
                  ) : (
                    <Pressable
                      onPress={handleOpenHomeMode}
                      style={[
                        styles.actionChip,
                        { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                      ]}
                    >
                      <Home size={14} color={colors.accent} />
                      <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                        Treino em Casa
                      </Text>
                    </Pressable>
                  )}
                  <Pressable
                    onPress={handleOpenSwapModal}
                    style={[
                      styles.actionChip,
                      { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                    ]}
                  >
                    <ArrowLeftRight size={14} color={colors.accent} />
                    <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                      Trocar treino
                    </Text>
                  </Pressable>
                </View>
              ) : null}

              <View style={{ flexDirection: "row", justifyContent: "space-between" }}>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, fontWeight: "600" }}>
                  {workout.items.length} exercicios
                </Text>
                <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "800" }}>
                  {completedSetsCount}/{totalSetsTarget} series
                </Text>
              </View>
              <View style={[styles.progressTrack, { backgroundColor: colors.surfaceAlt }]}>
                <View
                  style={[
                    styles.progressFill,
                    { backgroundColor: colors.accent, width: `${setsPct}%` },
                  ]}
                />
              </View>
            </View>

            {/* Systemic Coach Card */}
            {workout.coachSummary ? (
              <View
                style={[
                  styles.coachBanner,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.eyebrow, { color: colors.accent }]}>
                  COACH DE PROGRESSAO
                </Text>
                <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800", marginTop: 2 }}>
                  {workout.coachSummary.headline}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                  {workout.coachSummary.advice}
                </Text>
              </View>
            ) : null}

            {/* Exercises List Header */}
            <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                EXERCICIOS
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                Toque para detalhes ou iniciar
              </Text>
            </View>

            {/* Exercise Cards (EXACT Web App Layout with red Iniciar button!) */}
            <View style={{ gap: 10 }}>
              {workout.items.map((item) => {
                const logs = setsForItem(item);
                const done = logs.length >= item.setsCount;
                const ex = item.exercise;
                const rec = coachByExerciseId.get(item.exerciseId);
                const displayWeight =
                  logs[logs.length - 1]?.weightUsed ??
                  rec?.recommendedWeight ??
                  item.targetWeight;

                return (
                  <Pressable
                    key={item.id}
                    onPress={() => openDetailModal(item)}
                    style={[
                      styles.exCard,
                      {
                        backgroundColor: colors.card,
                        borderColor: done ? colors.success : colors.border,
                      },
                    ]}
                  >
                    <ExerciseGif
                      externalId={ex?.externalId}
                      mediaUrl={ex?.mediaUrl}
                      size={66}
                    />

                    <View style={{ flex: 1, gap: 3 }}>
                      <Text
                        style={{ color: colors.ink, fontSize: 15, fontWeight: "800" }}
                        numberOfLines={1}
                      >
                        {ex?.namePt || "Exercicio"}
                      </Text>
                      <Text
                        style={{ color: colors.inkMuted, fontSize: 12 }}
                        numberOfLines={1}
                      >
                        {formatBodyPart(ex?.bodyPart)} ·{" "}
                        {formatTargetMuscle(ex?.targetMuscle)}
                      </Text>
                      <Text
                        style={{ color: colors.inkSecondary, fontSize: 12, fontWeight: "700" }}
                      >
                        {item.setsCount} x {item.repsTarget} ·{" "}
                        {formatSeconds(item.restSeconds)}
                        {displayWeight ? ` · ${displayWeight}${unitLabel}` : ""}
                      </Text>
                      <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6, marginTop: 2 }}>
                        <View
                          style={[
                            styles.techPill,
                            {
                              backgroundColor:
                                item.trainingTechnique === "STRAIGHT_SETS"
                                  ? colors.surfaceAlt
                                  : colors.accentSoft,
                            },
                          ]}
                        >
                          <Text
                            style={{
                              color:
                                item.trainingTechnique === "STRAIGHT_SETS"
                                  ? colors.inkSecondary
                                  : colors.accent,
                              fontSize: 10,
                              fontWeight: "800",
                            }}
                          >
                            {formatTechniqueShort(item.trainingTechnique).toUpperCase()}
                          </Text>
                        </View>
                        {item.cadence ? (
                          <View
                            style={[
                              styles.techPill,
                              { backgroundColor: colors.surfaceAlt },
                            ]}
                          >
                            <Text
                              style={{
                                color: colors.inkSecondary,
                                fontSize: 10,
                                fontWeight: "800",
                              }}
                            >
                              {item.cadence}
                            </Text>
                          </View>
                        ) : null}
                      </View>
                    </View>

                    {/* Right column: 0/3 counter + red Iniciar button! */}
                    <View style={styles.exRightCol}>
                      <View
                        style={[
                          styles.countBadge,
                          {
                            backgroundColor: done
                              ? `${colors.success}22`
                              : colors.surfaceAlt,
                          },
                        ]}
                      >
                        <Text
                          style={{
                            color: done ? colors.success : colors.inkSecondary,
                            fontSize: 11,
                            fontWeight: "800",
                          }}
                        >
                          {logs.length}/{item.setsCount}
                        </Text>
                      </View>

                      {isToday && workout.status !== "COMPLETED" ? (
                        <Pressable
                          onPress={(e) => {
                            e.stopPropagation();
                            if (hapticsEnabled) fitraaNative.vibrate("tap");
                            setTimerItem(item);
                          }}
                          style={[
                            styles.iniciarBtn,
                            { backgroundColor: colors.accent },
                          ]}
                        >
                          <Play
                            size={12}
                            color={colors.onAccent}
                            fill={colors.onAccent}
                          />
                          <Text
                            style={{
                              color: colors.onAccent,
                              fontSize: 12,
                              fontWeight: "800",
                            }}
                          >
                            Iniciar
                          </Text>
                        </Pressable>
                      ) : null}
                    </View>
                  </Pressable>
                );
              })}
            </View>

            {/* Complete & Skip Workout Controls */}
            {isToday && workout.status !== "COMPLETED" ? (
              <View style={{ gap: 8, marginTop: 8 }}>
                <Pressable
                  onPress={handleCompleteWorkout}
                  disabled={!canComplete || completing}
                  style={[
                    styles.primaryBtn,
                    {
                      backgroundColor: canComplete
                        ? colors.accent
                        : colors.surfaceAlt,
                      opacity: completing ? 0.6 : 1,
                    },
                  ]}
                >
                  {completing ? (
                    <ActivityIndicator size="small" color={colors.onAccent} />
                  ) : (
                    <>
                      <CheckCircle2
                        size={17}
                        color={canComplete ? colors.onAccent : colors.inkMuted}
                      />
                      <Text
                        style={{
                          color: canComplete ? colors.onAccent : colors.inkMuted,
                          fontSize: 15,
                          fontWeight: "800",
                        }}
                      >
                        Concluir treino
                      </Text>
                    </>
                  )}
                </Pressable>
                {!canComplete ? (
                  <Text
                    style={{
                      color: colors.inkMuted,
                      fontSize: 11,
                      textAlign: "center",
                    }}
                  >
                    Conclua pelo menos 20% do treino ({minExercisesRequired}{" "}
                    exercicio(s)) para finalizar.
                  </Text>
                ) : null}

                <Pressable
                  onPress={() => setSkipConfirmOpen(true)}
                  style={[
                    styles.secondaryBtn,
                    { backgroundColor: colors.surface, borderColor: colors.border },
                  ]}
                >
                  <SkipForward size={15} color={colors.inkSecondary} />
                  <Text
                    style={{
                      color: colors.inkSecondary,
                      fontSize: 13,
                      fontWeight: "700",
                    }}
                  >
                    Pular treino hoje
                  </Text>
                </Pressable>
              </View>
            ) : null}
          </>
        )}
      </ScrollView>

      {/* Centered Exercise Detail Modal (EXACT Web Layout: GIF + Coach + Registro Rapido + Iniciar!) */}
      <AppSheetModal
        visible={Boolean(detailItem)}
        onClose={() => setDetailItem(null)}
        title={detailItem?.exercise?.namePt || "Exercicio"}
        subtitle={
          detailItem?.exercise
            ? `${formatBodyPart(detailItem.exercise.bodyPart)} · ${formatTargetMuscle(detailItem.exercise.targetMuscle)} · ${formatEquipment(detailItem.exercise.equipment)}`
            : undefined
        }
        centered
      >
        {detailItem ? (
          <View style={{ gap: 14 }}>
            <View style={{ alignItems: "center" }}>
              <ExerciseGif
                externalId={detailItem.exercise?.externalId}
                mediaUrl={detailItem.exercise?.mediaUrl}
                size={210}
              />
            </View>

            {detailRec ? (
              <View
                style={[
                  styles.coachDetailCard,
                  {
                    backgroundColor: colors.accentSoft,
                    borderColor: `${colors.accent}55`,
                  },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                  COACH DE PROGRESSAO · {detailRec.targetRepRange} REPS
                </Text>
                <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "900", marginTop: 3 }}>
                  {detailRec.headline}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 3, lineHeight: 18 }}>
                  {detailRec.rationale}
                </Text>
                <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700", marginTop: 6 }}>
                  {detailRec.nextStep}
                </Text>
              </View>
            ) : null}

            {/* Muscle tags + Cadence */}
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              <View style={[styles.techPill, { backgroundColor: colors.surfaceAlt }]}>
                <Text style={{ color: colors.inkSecondary, fontSize: 11, fontWeight: "700" }}>
                  {formatTechniqueShort(detailItem.trainingTechnique)}
                </Text>
              </View>
              {detailItem.cadence ? (
                <View style={[styles.techPill, { backgroundColor: colors.surfaceAlt }]}>
                  <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "700" }}>
                    {decodeCadence(detailItem.cadence)}
                  </Text>
                </View>
              ) : null}
              {(detailItem.exercise?.secondaryMuscles ?? []).map((m, idx) => (
                <View
                  key={idx}
                  style={[styles.techPill, { backgroundColor: colors.surfaceAlt }]}
                >
                  <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "600" }}>
                    {formatTargetMuscle(m)}
                  </Text>
                </View>
              ))}
            </View>

            {/* Quick Set Logger Drawer inside Detail Modal */}
            {quickLogOpen && isToday && workout?.status !== "COMPLETED" ? (
              <View
                style={[
                  styles.quickBox,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <View style={{ flexDirection: "row", gap: 8 }}>
                  <View style={{ flex: 1, gap: 4 }}>
                    <Text style={[styles.micro, { color: colors.inkMuted }]}>
                      CARGA ({unitLabel.toUpperCase()})
                    </Text>
                    <TextInput
                      value={quickWeight}
                      onChangeText={setQuickWeight}
                      keyboardType="decimal-pad"
                      placeholder="0"
                      placeholderTextColor={colors.inkMuted}
                      style={[
                        styles.quickInput,
                        { backgroundColor: colors.surface, borderColor: colors.border, color: colors.ink },
                      ]}
                    />
                  </View>
                  <View style={{ flex: 1, gap: 4 }}>
                    <Text style={[styles.micro, { color: colors.inkMuted }]}>REPS</Text>
                    <TextInput
                      value={quickReps}
                      onChangeText={setQuickReps}
                      keyboardType="number-pad"
                      style={[
                        styles.quickInput,
                        { backgroundColor: colors.surface, borderColor: colors.border, color: colors.ink },
                      ]}
                    />
                  </View>
                  <View style={{ width: 64, gap: 4 }}>
                    <Text style={[styles.micro, { color: colors.inkMuted }]}>RPE</Text>
                    <TextInput
                      value={quickRpe}
                      onChangeText={setQuickRpe}
                      keyboardType="number-pad"
                      style={[
                        styles.quickInput,
                        { backgroundColor: colors.surface, borderColor: colors.border, color: colors.ink },
                      ]}
                    />
                  </View>
                </View>
                <Pressable
                  onPress={handleRecordQuickSet}
                  disabled={savingQuick}
                  style={[styles.primaryBtn, { backgroundColor: colors.accent, height: 44 }]}
                >
                  {savingQuick ? (
                    <ActivityIndicator size="small" color={colors.onAccent} />
                  ) : (
                    <>
                      <Check size={16} color={colors.onAccent} />
                      <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 13 }}>
                        Salvar serie {setsForItem(detailItem).length + 1}
                      </Text>
                    </>
                  )}
                </Pressable>
              </View>
            ) : null}

            {/* Logged sets */}
            {setsForItem(detailItem).length > 0 ? (
              <View style={{ gap: 6 }}>
                <Text style={[styles.micro, { color: colors.inkMuted }]}>
                  SERIES FEITAS HOJE
                </Text>
                {setsForItem(detailItem).map((s) => (
                  <View
                    key={s.id}
                    style={[
                      styles.loggedRow,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "700" }}>
                      Serie {s.setNumber}: {s.weightUsed ?? 0} {unitLabel} x{" "}
                      {s.repsCompleted ?? 0}
                    </Text>
                    {isToday && workout?.status !== "COMPLETED" ? (
                      <Pressable
                        onPress={async () => {
                          if (!workout?.logId) return;
                          await workoutsApi.deleteSetLog(workout.logId, s.id);
                          handleSetDeleted(s.id);
                        }}
                      >
                        <Trash2 size={15} color={colors.danger} />
                      </Pressable>
                    ) : null}
                  </View>
                ))}
              </View>
            ) : null}

            {/* Execution steps */}
            {(detailItem.exercise?.instructionsPt?.length ?? 0) > 0 ? (
              <View style={{ gap: 5 }}>
                <Text style={[styles.micro, { color: colors.inkMuted }]}>
                  PASSO A PASSO DA EXECUCAO
                </Text>
                {detailItem.exercise!.instructionsPt.map((step, idx) => (
                  <Text
                    key={idx}
                    style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}
                  >
                    {idx + 1}. {step}
                  </Text>
                ))}
              </View>
            ) : null}

            {/* Bottom Dual Action Bar matching web app: Registro rapido + Iniciar */}
            {isToday && workout?.status !== "COMPLETED" ? (
              <View style={{ flexDirection: "row", gap: 10, marginTop: 4 }}>
                <Pressable
                  onPress={() => setQuickLogOpen((v) => !v)}
                  style={[
                    styles.secondaryBtn,
                    { backgroundColor: colors.surfaceAlt, borderColor: colors.border, flex: 1 },
                  ]}
                >
                  <ClipboardList size={16} color={colors.ink} />
                  <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 13 }}>
                    Registro rapido
                  </Text>
                </Pressable>
                <Pressable
                  onPress={() => {
                    const target = detailItem;
                    setDetailItem(null);
                    setTimerItem(target);
                  }}
                  style={[styles.primaryBtn, { backgroundColor: colors.accent, flex: 1.2 }]}
                >
                  <Play size={16} color={colors.onAccent} fill={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                    Iniciar
                  </Text>
                </Pressable>
              </View>
            ) : null}
          </View>
        ) : null}
      </AppSheetModal>

      {/* FULL Adaptive Guided Timer Modal */}
      <AdaptiveTimerModal
        visible={Boolean(timerItem)}
        logId={workout?.logId ?? null}
        item={timerItem}
        loggedSets={timerItem ? setsForItem(timerItem) : []}
        weightUnit={weightUnit}
        splitDayName={workout?.splitDayName}
        onClose={() => setTimerItem(null)}
        onSetRecorded={handleSetRecorded}
        onSetDeleted={handleSetDeleted}
      />

      {/* Training Tools Modal */}
      <TrainingToolsModal visible={toolsOpen} onClose={() => setToolsOpen(false)} />

      {/* Home Calisthenics Explanation Modal */}
      <AppSheetModal
        visible={homeModalOpen}
        onClose={() => setHomeModalOpen(false)}
        title="Treino em Casa (Peso corporal)"
        subtitle="Apenas exercicios caseiros sem equipamentos de academia"
      >
        {homeBusy && !homePreview ? (
          <ActivityIndicator color={colors.accent} style={{ padding: 20 }} />
        ) : homePreview ? (
          <View style={{ gap: 12 }}>
            <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}>
              {homePreview.whyItExists}
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}>
              {homePreview.howItWorks}
            </Text>
            {homePreview.swaps.map((sw, idx) => (
              <View
                key={idx}
                style={[
                  styles.swapRow,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                  {sw.originalExerciseName}
                </Text>
                <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                  {sw.homeExerciseName}
                </Text>
                <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "700" }}>
                  {sw.setsCount} x {sw.repsTarget} · {formatSeconds(sw.restSeconds)}
                </Text>
              </View>
            ))}
            <Pressable
              onPress={handleConfirmHomeMode}
              disabled={homeBusy}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                Ativar treino em casa hoje
              </Text>
            </Pressable>
          </View>
        ) : null}
      </AppSheetModal>

      {/* Swap / Build Custom Today Workout Modal */}
      <AppSheetModal
        visible={swapModalOpen}
        onClose={() => setSwapModalOpen(false)}
        title="Trocar ou montar treino de hoje"
        subtitle="Use um treino existente das suas rotinas ou gere com a IA"
      >
        <View style={{ gap: 12 }}>
          <Pressable
            onPress={() => handleCreateCustomAiDay(false)}
            disabled={swapBusy}
            style={[
              styles.optionCard,
              { backgroundColor: colors.accentSoft, borderColor: colors.accent },
            ]}
          >
            <Sparkles size={18} color={colors.accent} />
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontWeight: "800", fontSize: 14 }}>
                Treino personalizado (IA)
              </Text>
              <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                Analisa sua semana, recuperacao e grupos pendentes.
              </Text>
            </View>
          </Pressable>

          <Text style={[styles.micro, { color: colors.inkMuted, marginTop: 4 }]}>
            TREINOS JA EXISTENTES NAS SUAS ROTINAS
          </Text>

          {swapBusy && allSplits.length === 0 ? (
            <ActivityIndicator color={colors.accent} />
          ) : (
            allSplits.map((sp) => (
              <View key={sp.id} style={{ gap: 6 }}>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, fontWeight: "800" }}>
                  {sp.name} {sp.active ? "(Ativa)" : ""}
                </Text>
                {sp.days
                  .filter((d) => !d.restDay && d.items.length > 0)
                  .map((day) => (
                    <Pressable
                      key={day.id}
                      onPress={() => handleApplyExistingDay(day.id)}
                      disabled={swapBusy}
                      style={[
                        styles.existingDayRow,
                        { backgroundColor: colors.canvas, borderColor: colors.border },
                      ]}
                    >
                      <View style={{ flex: 1 }}>
                        <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                          {day.name}
                        </Text>
                        <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                          {day.items.length} exercicios
                        </Text>
                      </View>
                      <ChevronRight size={16} color={colors.inkMuted} />
                    </Pressable>
                  ))}
              </View>
            ))
          )}
        </View>
      </AppSheetModal>

      {/* Workout Celebration Modal */}
      <AppSheetModal
        visible={celebrationOpen}
        onClose={() => setCelebrationOpen(false)}
        title="Treino concluido"
        subtitle={workout?.splitDayName || undefined}
        centered
      >
        <View style={{ gap: 14, alignItems: "center" }}>
          <View
            style={[
              styles.trophyBadge,
              { backgroundColor: colors.accentSoft, borderColor: colors.accent },
            ]}
          >
            <Trophy size={30} color={colors.accent} />
          </View>
          <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900", textAlign: "center" }}>
            {workout?.currentStreakDays ?? 1} dias de sequencia
          </Text>
          <Text style={{ color: colors.inkSecondary, fontSize: 13, textAlign: "center" }}>
            {completedSetsCount} series registradas ·{" "}
            {formatVolume(workout?.totalVolumeLifted ?? 0, weightUnit)} levantados
          </Text>
          <Pressable
            onPress={() => {
              setCelebrationOpen(false);
              setShareOpen(true);
            }}
            style={[styles.primaryBtn, { backgroundColor: colors.accent, width: "100%" }]}
          >
            <Share2 size={16} color={colors.onAccent} />
            <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
              Compartilhar card do treino
            </Text>
          </Pressable>
        </View>
      </AppSheetModal>

      <ConfirmDialog
        visible={skipConfirmOpen}
        title="Pular treino de hoje"
        message="O treino ficara marcado como pulado no calendario. Voce ainda pode treinar outro dia sem perder sua sequencia de 1 falta."
        confirmLabel="Pular"
        destructive
        onConfirm={handleSkipWorkout}
        onCancel={() => setSkipConfirmOpen(false)}
      />

      {workout ? (
        <WorkoutShareCardModal
          visible={shareOpen}
          onClose={() => setShareOpen(false)}
          athleteName={user?.fullName || "Atleta"}
          avatarUrl={user?.avatarUrl ?? null}
          workoutTitle={workout.splitDayName || workout.splitName || "Treino"}
          dateIso={workout.date}
          setsCompleted={completedSetsCount}
          exercisesCount={completedExercisesCount || workout.items.length}
          durationMinutes={
            workout.durationMinutes ??
            (workout.durationSeconds ? Math.round(workout.durationSeconds / 60) : 45)
          }
          totalVolume={workout.totalVolumeLifted ?? 0}
          streakDays={workout.currentStreakDays ?? 1}
          unit={weightUnit}
        />
      ) : null}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  topBar: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 16,
    paddingVertical: 11,
    borderBottomWidth: 1,
  },
  streakChip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 999,
  },
  iconCircle: {
    width: 36,
    height: 36,
    borderRadius: 18,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: { padding: 16, paddingBottom: 34, gap: 12 },
  dateRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 10,
  },
  dateLeft: { borderLeftWidth: 3, paddingLeft: 12, flex: 1 },
  eyebrow: { fontSize: 10, fontWeight: "800", letterSpacing: 1.3 },
  micro: { fontSize: 10, fontWeight: "800", letterSpacing: 0.9 },
  dateTitle: { fontSize: 18, fontWeight: "900", marginTop: 2 },
  dateArrows: { flexDirection: "row", alignItems: "center", gap: 6 },
  arrowBtn: {
    width: 34,
    height: 34,
    borderRadius: 11,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  todayPill: {
    paddingHorizontal: 10,
    height: 34,
    borderRadius: 11,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  banner: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    padding: 11,
    borderRadius: 13,
    borderWidth: 1,
  },
  emptyCard: {
    borderRadius: 20,
    borderWidth: 1,
    padding: 24,
    alignItems: "center",
    gap: 10,
  },
  summaryCard: {
    borderRadius: 18,
    borderWidth: 1,
    padding: 16,
    gap: 12,
  },
  summaryTop: {
    flexDirection: "row",
    alignItems: "flex-start",
    justifyContent: "space-between",
    gap: 10,
  },
  sharePill: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 11,
    paddingVertical: 7,
    borderRadius: 11,
    borderWidth: 1,
  },
  quickActionRow: { flexDirection: "row", gap: 8 },
  actionChip: {
    flex: 1,
    height: 38,
    borderRadius: 11,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  progressTrack: { height: 7, borderRadius: 4, overflow: "hidden" },
  progressFill: { height: "100%", borderRadius: 4 },
  coachBanner: {
    borderRadius: 16,
    borderWidth: 1,
    padding: 14,
  },
  exCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    padding: 12,
    borderRadius: 18,
    borderWidth: 1,
  },
  techPill: {
    paddingHorizontal: 7,
    paddingVertical: 3,
    borderRadius: 6,
  },
  exRightCol: {
    alignItems: "flex-end",
    justifyContent: "space-between",
    gap: 10,
  },
  countBadge: {
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 8,
    minWidth: 38,
    alignItems: "center",
  },
  iniciarBtn: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 12,
    height: 34,
    borderRadius: 10,
  },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  secondaryBtn: {
    height: 44,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  coachDetailCard: {
    borderRadius: 14,
    borderWidth: 1,
    padding: 14,
  },
  quickBox: {
    borderRadius: 14,
    borderWidth: 1,
    padding: 12,
    gap: 10,
  },
  quickInput: {
    height: 42,
    borderRadius: 10,
    borderWidth: 1,
    textAlign: "center",
    fontSize: 15,
    fontWeight: "800",
  },
  loggedRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 10,
    borderRadius: 11,
    borderWidth: 1,
  },
  swapRow: { borderRadius: 13, borderWidth: 1, padding: 12, gap: 2 },
  optionCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    padding: 14,
    borderRadius: 15,
    borderWidth: 1,
  },
  existingDayRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 12,
    borderRadius: 13,
    borderWidth: 1,
  },
  trophyBadge: {
    width: 64,
    height: 64,
    borderRadius: 32,
    borderWidth: 1.5,
    alignItems: "center",
    justifyContent: "center",
  },
});
