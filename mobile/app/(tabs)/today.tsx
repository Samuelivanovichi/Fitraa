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
import { useRouter } from "expo-router";
import { activateKeepAwakeAsync, deactivateKeepAwake } from "expo-keep-awake";
import {
  ArrowLeftRight,
  Calendar,
  Check,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Disc,
  Flame,
  Home,
  Pause,
  Play,
  Plus,
  RotateCcw,
  Settings,
  Share2,
  Sparkles,
  Trash2,
} from "lucide-react-native";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { FitraaMark } from "../../src/components/FitraaMark";
import { ExerciseGif } from "../../src/components/ExerciseGif";
import { AppSheetModal } from "../../src/components/AppModal";
import { WorkoutShareCardModal } from "../../src/components/WorkoutShareCardModal";
import { splitsApi, workoutsApi } from "../../src/lib/endpoints";
import {
  calculatePlatesPerSide,
  estimateSetDurationSeconds,
  formatBodyPart,
  formatDateHeader,
  formatEquipment,
  formatHolidayTitle,
  formatSeconds,
  formatTargetMuscle,
  formatTechniqueShort,
  getTodayIsoDate,
  MAX_BARBELL_TOTAL_KG,
  shiftIsoDate,
} from "../../src/lib/format";
import { fitraaNative } from "../../src/lib/nativeBridge";
import {
  getCached,
  invalidateCachePrefix,
  setCached,
} from "../../src/lib/sqliteCache";
import type {
  DailyWorkoutView,
  HomeSwapPreview,
  WorkoutItemView,
  WorkoutSplitDetailView,
} from "../../src/lib/types";

type TimerPhase = "IDLE" | "WORK" | "REST";

export default function TodayScreen() {
  const router = useRouter();
  const { user } = useAuth();
  const { colors, soundEnabled, hapticsEnabled, barbellWeightKg } = useTheme();

  const todayIso = useMemo(() => getTodayIsoDate(), []);
  const [selectedDate, setSelectedDate] = useState(todayIso);
  const isToday = selectedDate === todayIso;

  const [workout, setWorkout] = useState<DailyWorkoutView | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Selected exercise detail + set logger + guided timer
  const [selectedItem, setSelectedItem] = useState<WorkoutItemView | null>(null);
  const [weightInput, setWeightInput] = useState("");
  const [repsInput, setRepsInput] = useState("10");
  const [rpeInput, setRpeInput] = useState("8");
  const [savingSet, setSavingSet] = useState(false);
  const [showPlates, setShowPlates] = useState(false);

  // Guided Timer
  const [timerPhase, setTimerPhase] = useState<TimerPhase>("IDLE");
  const [timerSeconds, setTimerSeconds] = useState(0);
  const [timerRunning, setTimerRunning] = useState(false);
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  // Home Calisthenics Modal
  const [homeModalOpen, setHomeModalOpen] = useState(false);
  const [homePreview, setHomePreview] = useState<HomeSwapPreview | null>(null);
  const [homeBusy, setHomeBusy] = useState(false);

  // Swap / Build Today Workout Modal
  const [swapModalOpen, setSwapModalOpen] = useState(false);
  const [allSplits, setAllSplits] = useState<WorkoutSplitDetailView[]>([]);
  const [swapBusy, setSwapBusy] = useState(false);

  // Complete & Share
  const [completing, setCompleting] = useState(false);
  const [shareOpen, setShareOpen] = useState(false);

  const cacheKey = `workout_day_${selectedDate}`;

  const loadDay = useCallback(
    async (opts?: { silent?: boolean }) => {
      if (!opts?.silent) setError(null);
      const cached = await getCached<DailyWorkoutView>(cacheKey);
      if (cached) {
        setWorkout(cached);
        setLoading(false);
      } else if (!opts?.silent) {
        setLoading(true);
      }
      try {
        const fresh =
          selectedDate === todayIso
            ? await workoutsApi.getToday()
            : await workoutsApi.getByDate(selectedDate);
        setWorkout(fresh);
        await setCached(cacheKey, fresh);
      } catch (err) {
        if (!cached) {
          setError(
            err instanceof Error ? err.message : "Erro ao carregar treino."
          );
        }
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [cacheKey, selectedDate, todayIso]
  );

  useEffect(() => {
    void loadDay();
  }, [loadDay]);

  // Keep screen awake during active timer
  useEffect(() => {
    if (timerRunning && timerPhase !== "IDLE") {
      void activateKeepAwakeAsync("fitraa-timer");
    } else {
      void deactivateKeepAwake("fitraa-timer");
    }
    return () => {
      void deactivateKeepAwake("fitraa-timer");
    };
  }, [timerRunning, timerPhase]);

  useEffect(() => {
    if (!timerRunning || timerPhase === "IDLE") {
      if (timerRef.current) clearInterval(timerRef.current);
      return;
    }
    timerRef.current = setInterval(() => {
      setTimerSeconds((prev) => {
        if (prev <= 1) {
          if (hapticsEnabled) fitraaNative.vibrate("rest_end");
          fitraaNative.playCue("rest_end", soundEnabled);
          setTimerRunning(false);
          if (timerPhase === "WORK" && selectedItem) {
            setTimerPhase("REST");
            setTimerRunning(true);
            return Math.max(20, selectedItem.restSeconds || 60);
          }
          setTimerPhase("IDLE");
          return 0;
        }
        if (prev <= 4 && prev > 1) {
          fitraaNative.playCue("countdown", soundEnabled);
        }
        return prev - 1;
      });
    }, 1000);
    return () => {
      if (timerRef.current) clearInterval(timerRef.current);
    };
  }, [timerRunning, timerPhase, selectedItem, hapticsEnabled, soundEnabled]);

  const openExerciseModal = (item: WorkoutItemView) => {
    setSelectedItem(item);
    setShowPlates(false);
    setTimerPhase("IDLE");
    setTimerRunning(false);
    setTimerSeconds(0);

    const existingLogs = (workout?.completedSets ?? []).filter(
      (s) => s.workoutItemId === item.id || s.exerciseId === item.exerciseId
    );
    const lastLog = existingLogs[existingLogs.length - 1];
    const rec = (workout?.coachRecommendations ?? []).find(
      (r) => r.exerciseId === item.exerciseId
    );
    const defaultWeight =
      lastLog?.weightUsed ?? rec?.recommendedWeight ?? item.targetWeight ?? null;
    setWeightInput(defaultWeight != null ? String(defaultWeight) : "");
    const firstRep = item.repsTarget?.match(/\d+/)?.[0] ?? "10";
    setRepsInput(lastLog?.repsCompleted ? String(lastLog.repsCompleted) : firstRep);
    setRpeInput("8");
  };

  const setsForItem = useCallback(
    (item: WorkoutItemView) =>
      (workout?.completedSets ?? []).filter(
        (s) => s.workoutItemId === item.id || s.exerciseId === item.exerciseId
      ),
    [workout]
  );

  const handleRecordSet = async () => {
    if (!workout?.logId || !selectedItem || !isToday) return;
    const rawWeight = weightInput.trim()
      ? Math.min(MAX_BARBELL_TOTAL_KG, Math.max(0, Number(weightInput.replace(",", "."))))
      : null;
    const reps = Math.max(1, Math.min(200, Number(repsInput) || 10));
    const rpe = Math.max(5, Math.min(10, Number(rpeInput) || 8));
    const currentLogs = setsForItem(selectedItem);

    setSavingSet(true);
    try {
      await workoutsApi.recordSetLog(workout.logId, {
        workoutItemId: selectedItem.id,
        exerciseId: selectedItem.exerciseId,
        setNumber: currentLogs.length + 1,
        setMode: selectedItem.setMode,
        trainingTechnique: selectedItem.trainingTechnique,
        repsCompleted: reps,
        weightUsed: Number.isFinite(rawWeight) ? rawWeight : null,
        completedToEnd: true,
        rpe,
      });
      if (hapticsEnabled) fitraaNative.vibrate("tap");
      // Start rest countdown automatically
      const restSec = Math.max(20, selectedItem.restSeconds || 60);
      setTimerPhase("REST");
      setTimerSeconds(restSec);
      setTimerRunning(true);
      await invalidateCachePrefix("workout_day_");
      await loadDay({ silent: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao registrar serie.");
    } finally {
      setSavingSet(false);
    }
  };

  const handleDeleteSet = async (setLogId: string) => {
    if (!workout?.logId || !isToday) return;
    try {
      await workoutsApi.deleteSetLog(workout.logId, setLogId);
      await invalidateCachePrefix("workout_day_");
      await loadDay({ silent: true });
    } catch {
      /* ignore */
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
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao ativar treino em casa.");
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
      setError(err instanceof Error ? err.message : "Erro ao gerar treino de hoje.");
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
      setShareOpen(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao concluir treino.");
    } finally {
      setCompleting(false);
    }
  };

  const totalSetsTarget = useMemo(
    () => (workout?.items ?? []).reduce((acc, it) => acc + it.setsCount, 0),
    [workout]
  );
  const completedSetsCount = workout?.completedSets?.length ?? 0;
  const completedExercisesCount = workout?.completedExercisesCount ?? 0;
  const minExercisesRequired =
    workout?.minExercisesToComplete ??
    Math.max(1, Math.ceil((workout?.items?.length ?? 1) * 0.2));
  const canComplete =
    isToday &&
    workout?.status !== "COMPLETED" &&
    Boolean(workout?.logId) &&
    (workout?.canCompleteWorkout ?? completedExercisesCount >= minExercisesRequired);

  const selectedRec = selectedItem
    ? (workout?.coachRecommendations ?? []).find(
        (r) => r.exerciseId === selectedItem.exerciseId
      )
    : null;

  const platesResult = useMemo(() => {
    const num = Number(weightInput.replace(",", "."));
    return calculatePlatesPerSide(
      Number.isFinite(num) ? num : barbellWeightKg,
      barbellWeightKg
    );
  }, [weightInput, barbellWeightKg]);

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* Top App Bar */}
      <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
        <FitraaMark size={30} showWordmark />
        <View style={styles.topRight}>
          {workout?.currentStreakDays != null && workout.currentStreakDays > 0 ? (
            <View
              style={[
                styles.streakChip,
                { backgroundColor: colors.accentSoft },
              ]}
            >
              <Flame size={14} color={colors.accent} />
              <Text style={[styles.streakChipText, { color: colors.accent }]}>
                {workout.currentStreakDays}d
              </Text>
            </View>
          ) : null}
          <Pressable
            onPress={() => router.push("/settings")}
            style={[
              styles.iconCircle,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <Settings size={18} color={colors.ink} />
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
        {/* Date Switcher */}
        <View style={styles.dateRow}>
          <View style={[styles.dateLeft, { borderLeftColor: colors.accent }]}>
            <Text style={[styles.eyebrow, { color: colors.accent }]}>
              {isToday ? "TREINO DE HOJE" : "VISUALIZACAO"}
            </Text>
            <Text style={[styles.dateTitle, { color: colors.ink }]}>
              {formatDateHeader(selectedDate)}
            </Text>
          </View>
          <View style={styles.dateArrows}>
            <Pressable
              onPress={() => setSelectedDate((d) => shiftIsoDate(d, -1))}
              style={[
                styles.arrowBtn,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <ChevronLeft size={18} color={colors.ink} />
            </Pressable>
            {!isToday ? (
              <Pressable
                onPress={() => setSelectedDate(todayIso)}
                style={[
                  styles.todayPill,
                  { backgroundColor: colors.accentSoft, borderColor: colors.accent },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                  HOJE
                </Text>
              </Pressable>
            ) : null}
            <Pressable
              onPress={() => setSelectedDate((d) => shiftIsoDate(d, 1))}
              style={[
                styles.arrowBtn,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <ChevronRight size={18} color={colors.ink} />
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
            <Calendar size={16} color={colors.inkMuted} />
            <Text style={[styles.bannerText, { color: colors.inkSecondary }]}>
              Execucao disponivel apenas no dia atual. Volte para hoje para registrar series.
            </Text>
          </View>
        ) : null}

        {workout?.holiday ? (
          <View
            style={[
              styles.banner,
              {
                backgroundColor: `${colors.warning}16`,
                borderColor: `${colors.warning}55`,
              },
            ]}
          >
            <Calendar size={16} color={colors.warning} />
            <Text style={[styles.bannerText, { color: colors.warning, fontWeight: "700" }]}>
              {formatHolidayTitle(workout.holidayName)}
            </Text>
          </View>
        ) : null}

        {error ? (
          <View
            style={[
              styles.banner,
              {
                backgroundColor: `${colors.danger}16`,
                borderColor: `${colors.danger}55`,
              },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "600", flex: 1 }}>
              {error}
            </Text>
          </View>
        ) : null}

        {loading && !workout ? (
          <View style={styles.loadingWrap}>
            <ActivityIndicator size="large" color={colors.accent} />
          </View>
        ) : !workout || (workout.restDay && workout.items.length === 0) ? (
          <View
            style={[
              styles.emptyCard,
              { backgroundColor: colors.card, borderColor: colors.border },
            ]}
          >
            <Text style={[styles.emptyTitle, { color: colors.ink }]}>
              {workout?.restDay ? "Dia de descanso" : "Nenhum treino planejado"}
            </Text>
            <Text style={[styles.emptySub, { color: colors.inkSecondary }]}>
              {workout?.restDay
                ? "Sua sequencia de dias e preservada nos descansos do calendario."
                : "Crie ou ative uma rotina na aba Calendario, ou monte um treino avulso para hoje."}
            </Text>
            {isToday ? (
              <View style={{ gap: 10, width: "100%", marginTop: 8 }}>
                <Pressable
                  onPress={handleOpenSwapModal}
                  style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
                >
                  <Plus size={18} color={colors.onAccent} />
                  <Text style={[styles.primaryText, { color: colors.onAccent }]}>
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
                  <Sparkles size={16} color={colors.ink} />
                  <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}>
                    Montar rotina semanal
                  </Text>
                </Pressable>
              </View>
            ) : null}
          </View>
        ) : (
          <>
            {/* Summary Header Card */}
            <View
              style={[
                styles.summaryCard,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={styles.summaryTop}>
                <View style={{ flex: 1 }}>
                  <Text style={[styles.splitTag, { color: colors.inkMuted }]}>
                    {workout.splitName || "Treino do dia"}
                    {workout.sessionMode === "HOME_CALISTHENICS"
                      ? " · Em casa"
                      : workout.sessionMode === "CUSTOM_AI_DAY"
                        ? " · Personalizado"
                        : ""}
                  </Text>
                  <Text style={[styles.workoutTitle, { color: colors.ink }]}>
                    {workout.splitDayName || "Treino"}
                  </Text>
                </View>
                {workout.status === "COMPLETED" ? (
                  <Pressable
                    onPress={() => setShareOpen(true)}
                    style={[
                      styles.shareMiniBtn,
                      { backgroundColor: colors.accentSoft, borderColor: colors.accent },
                    ]}
                  >
                    <Share2 size={15} color={colors.accent} />
                    <Text style={{ color: colors.accent, fontWeight: "800", fontSize: 12 }}>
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
                      <Text style={[styles.actionChipText, { color: colors.ink }]}>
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
                      <Text style={[styles.actionChipText, { color: colors.ink }]}>
                        Treino em casa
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
                    <Text style={[styles.actionChipText, { color: colors.ink }]}>
                      Trocar treino
                    </Text>
                  </Pressable>
                </View>
              ) : null}

              <View style={styles.progressMeta}>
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
                    {
                      backgroundColor: colors.accent,
                      width: `${Math.min(
                        100,
                        totalSetsTarget > 0
                          ? Math.round((completedSetsCount / totalSetsTarget) * 100)
                          : 0
                      )}%`,
                    },
                  ]}
                />
              </View>
            </View>

            {/* Exercise Cards */}
            <View style={{ gap: 10 }}>
              {workout.items.map((item) => {
                const logs = setsForItem(item);
                const done = logs.length >= item.setsCount;
                const ex = item.exercise;
                return (
                  <Pressable
                    key={item.id}
                    onPress={() => openExerciseModal(item)}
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
                        style={[styles.exName, { color: colors.ink }]}
                        numberOfLines={2}
                      >
                        {ex?.namePt || "Exercicio"}
                      </Text>
                      <Text
                        style={{ color: colors.inkMuted, fontSize: 12 }}
                        numberOfLines={1}
                      >
                        {formatTargetMuscle(ex?.targetMuscle)} · {formatEquipment(ex?.equipment)}
                      </Text>
                      <View style={styles.exMetaRow}>
                        <Text
                          style={{
                            color: colors.inkSecondary,
                            fontSize: 12,
                            fontWeight: "700",
                          }}
                        >
                          {item.setsCount} x {item.repsTarget} · {formatSeconds(item.restSeconds)}
                        </Text>
                        {item.trainingTechnique !== "STRAIGHT_SETS" ? (
                          <View
                            style={[
                              styles.techBadge,
                              { backgroundColor: colors.accentSoft },
                            ]}
                          >
                            <Text
                              style={{
                                color: colors.accent,
                                fontSize: 10,
                                fontWeight: "800",
                              }}
                            >
                              {formatTechniqueShort(item.trainingTechnique)}
                            </Text>
                          </View>
                        ) : null}
                      </View>
                    </View>
                    <View style={styles.exRight}>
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
                        {done ? (
                          <Check size={14} color={colors.success} />
                        ) : (
                          <Text
                            style={{
                              color: colors.inkSecondary,
                              fontSize: 11,
                              fontWeight: "800",
                            }}
                          >
                            {logs.length}/{item.setsCount}
                          </Text>
                        )}
                      </View>
                    </View>
                  </Pressable>
                );
              })}
            </View>

            {/* Complete Workout CTA */}
            {isToday && workout.status !== "COMPLETED" ? (
              <View style={{ marginTop: 14, gap: 6 }}>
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
                        size={18}
                        color={canComplete ? colors.onAccent : colors.inkMuted}
                      />
                      <Text
                        style={[
                          styles.primaryText,
                          { color: canComplete ? colors.onAccent : colors.inkMuted },
                        ]}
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
                      fontSize: 12,
                      textAlign: "center",
                    }}
                  >
                    Registre pelo menos {minExercisesRequired} exercicio(s) para concluir o treino.
                  </Text>
                ) : null}
              </View>
            ) : null}
          </>
        )}
      </ScrollView>

      {/* Centered Exercise Detail + Set Logger + Timer Modal */}
      <AppSheetModal
        visible={Boolean(selectedItem)}
        onClose={() => {
          setSelectedItem(null);
          setTimerRunning(false);
          setTimerPhase("IDLE");
        }}
        title={selectedItem?.exercise?.namePt || "Exercicio"}
        subtitle={
          selectedItem?.exercise
            ? `${formatBodyPart(selectedItem.exercise.bodyPart)} · ${formatTargetMuscle(selectedItem.exercise.targetMuscle)} · ${formatEquipment(selectedItem.exercise.equipment)}`
            : undefined
        }
        centered
      >
        {selectedItem ? (
          <View style={{ gap: 14 }}>
            <View style={{ alignItems: "center" }}>
              <ExerciseGif
                externalId={selectedItem.exercise?.externalId}
                mediaUrl={selectedItem.exercise?.mediaUrl}
                size={210}
              />
            </View>

            {/* Coach Progression Hint */}
            {selectedRec ? (
              <View
                style={[
                  styles.coachBox,
                  {
                    backgroundColor: colors.accentSoft,
                    borderColor: `${colors.accent}44`,
                  },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                  PROGRESSAO · {selectedRec.targetRepRange} REPS
                </Text>
                <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800", marginTop: 2 }}>
                  {selectedRec.headline}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 3 }}>
                  {selectedRec.nextStep}
                </Text>
              </View>
            ) : null}

            {/* Live Guided Timer */}
            <View
              style={[
                styles.timerCard,
                { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
              ]}
            >
              <View style={styles.timerRow}>
                <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
                  <Clock size={18} color={colors.accent} />
                  <View>
                    <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "700" }}>
                      {timerPhase === "WORK"
                        ? "EXECUTANDO SERIE"
                        : timerPhase === "REST"
                          ? "DESCANSO"
                          : "CRONOMETRO GUIADO"}
                    </Text>
                    <Text style={{ color: colors.ink, fontSize: 24, fontWeight: "900" }}>
                      {timerPhase === "IDLE"
                        ? formatSeconds(
                            estimateSetDurationSeconds(
                              selectedItem.repsTarget,
                              selectedItem.cadence,
                              selectedItem.workSeconds
                            )
                          )
                        : formatSeconds(timerSeconds)}
                    </Text>
                  </View>
                </View>

                <View style={{ flexDirection: "row", gap: 8 }}>
                  <Pressable
                    onPress={() => {
                      if (timerPhase === "IDLE") {
                        setTimerPhase("WORK");
                        setTimerSeconds(
                          estimateSetDurationSeconds(
                            selectedItem.repsTarget,
                            selectedItem.cadence,
                            selectedItem.workSeconds
                          )
                        );
                        setTimerRunning(true);
                      } else {
                        setTimerRunning((r) => !r);
                      }
                    }}
                    style={[styles.timerBtn, { backgroundColor: colors.accent }]}
                  >
                    {timerRunning ? (
                      <Pause size={16} color={colors.onAccent} />
                    ) : (
                      <Play size={16} color={colors.onAccent} />
                    )}
                  </Pressable>
                  {timerPhase !== "IDLE" ? (
                    <Pressable
                      onPress={() => {
                        setTimerRunning(false);
                        setTimerPhase("IDLE");
                        setTimerSeconds(0);
                      }}
                      style={[
                        styles.timerBtn,
                        { backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.border },
                      ]}
                    >
                      <RotateCcw size={16} color={colors.ink} />
                    </Pressable>
                  ) : null}
                </View>
              </View>
            </View>

            {/* Quick Set Logger (Today Only) */}
            {isToday && workout?.status !== "COMPLETED" ? (
              <View style={{ gap: 10 }}>
                <View style={styles.setInputRow}>
                  <View style={{ flex: 1, gap: 4 }}>
                    <Text style={[styles.microLabel, { color: colors.inkMuted }]}>
                      CARGA ({user?.weightUnit || "KG"})
                    </Text>
                    <TextInput
                      value={weightInput}
                      onChangeText={(txt) => {
                        const clean = txt.replace(/[^0-9.,]/g, "");
                        const num = Number(clean.replace(",", "."));
                        if (clean === "" || (Number.isFinite(num) && num <= MAX_BARBELL_TOTAL_KG)) {
                          setWeightInput(clean);
                        }
                      }}
                      placeholder="0"
                      placeholderTextColor={colors.inkMuted}
                      keyboardType="decimal-pad"
                      style={[
                        styles.setInput,
                        {
                          backgroundColor: colors.canvas,
                          borderColor: colors.border,
                          color: colors.ink,
                        },
                      ]}
                    />
                  </View>
                  <View style={{ flex: 1, gap: 4 }}>
                    <Text style={[styles.microLabel, { color: colors.inkMuted }]}>
                      REPS
                    </Text>
                    <TextInput
                      value={repsInput}
                      onChangeText={setRepsInput}
                      keyboardType="number-pad"
                      style={[
                        styles.setInput,
                        {
                          backgroundColor: colors.canvas,
                          borderColor: colors.border,
                          color: colors.ink,
                        },
                      ]}
                    />
                  </View>
                  <View style={{ width: 68, gap: 4 }}>
                    <Text style={[styles.microLabel, { color: colors.inkMuted }]}>
                      RPE
                    </Text>
                    <TextInput
                      value={rpeInput}
                      onChangeText={setRpeInput}
                      keyboardType="number-pad"
                      style={[
                        styles.setInput,
                        {
                          backgroundColor: colors.canvas,
                          borderColor: colors.border,
                          color: colors.ink,
                        },
                      ]}
                    />
                  </View>
                </View>

                <View style={{ flexDirection: "row", gap: 8 }}>
                  <Pressable
                    onPress={() => setShowPlates((v) => !v)}
                    style={[
                      styles.platesToggle,
                      { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                    ]}
                  >
                    <Disc size={15} color={colors.inkSecondary} />
                    <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                      Anilhas
                    </Text>
                  </Pressable>
                  <Pressable
                    onPress={handleRecordSet}
                    disabled={savingSet}
                    style={[
                      styles.logSetBtn,
                      { backgroundColor: colors.accent, opacity: savingSet ? 0.6 : 1 },
                    ]}
                  >
                    {savingSet ? (
                      <ActivityIndicator size="small" color={colors.onAccent} />
                    ) : (
                      <>
                        <Check size={16} color={colors.onAccent} />
                        <Text
                          style={{
                            color: colors.onAccent,
                            fontSize: 14,
                            fontWeight: "800",
                          }}
                        >
                          Registrar serie {setsForItem(selectedItem).length + 1}
                        </Text>
                      </>
                    )}
                  </Pressable>
                </View>

                {showPlates ? (
                  <View
                    style={[
                      styles.platesCard,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "700" }}>
                      POR LADO (BARRA {barbellWeightKg} KG · LIMITE {MAX_BARBELL_TOTAL_KG} KG)
                    </Text>
                    {platesResult.plates.length === 0 ? (
                      <Text style={{ color: colors.inkSecondary, fontSize: 13, marginTop: 4 }}>
                        Apenas a barra ({barbellWeightKg} kg).
                      </Text>
                    ) : (
                      <View style={styles.plateChips}>
                        {platesResult.plates.map((p) => (
                          <View
                            key={p.kg}
                            style={[
                              styles.platePill,
                              { backgroundColor: colors.accentSoft },
                            ]}
                          >
                            <Text style={{ color: colors.accent, fontWeight: "800", fontSize: 12 }}>
                              {p.count}x {p.kg}kg
                            </Text>
                          </View>
                        ))}
                      </View>
                    )}
                  </View>
                ) : null}
              </View>
            ) : null}

            {/* Logged sets */}
            {setsForItem(selectedItem).length > 0 ? (
              <View style={{ gap: 6 }}>
                <Text style={[styles.microLabel, { color: colors.inkMuted }]}>
                  SERIES REGISTRADAS
                </Text>
                {setsForItem(selectedItem).map((s) => (
                  <View
                    key={s.id}
                    style={[
                      styles.loggedRow,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "700" }}>
                      Serie {s.setNumber}: {s.weightUsed ?? 0} kg x {s.repsCompleted ?? 0}
                      {s.rpe ? ` · RPE ${s.rpe}` : ""}
                    </Text>
                    {isToday && workout?.status !== "COMPLETED" ? (
                      <Pressable
                        onPress={() => handleDeleteSet(s.id)}
                        hitSlop={10}
                      >
                        <Trash2 size={15} color={colors.danger} />
                      </Pressable>
                    ) : null}
                  </View>
                ))}
              </View>
            ) : null}

            {/* Execution steps */}
            {(selectedItem.exercise?.instructionsPt?.length ?? 0) > 0 ? (
              <View style={{ gap: 6 }}>
                <Text style={[styles.microLabel, { color: colors.inkMuted }]}>
                  EXECUCAO
                </Text>
                {selectedItem.exercise!.instructionsPt.map((step, i) => (
                  <Text
                    key={i}
                    style={{
                      color: colors.inkSecondary,
                      fontSize: 13,
                      lineHeight: 19,
                    }}
                  >
                    {i + 1}. {step}
                  </Text>
                ))}
              </View>
            ) : null}
          </View>
        ) : null}
      </AppSheetModal>

      {/* Home Calisthenics Explanation Modal */}
      <AppSheetModal
        visible={homeModalOpen}
        onClose={() => setHomeModalOpen(false)}
        title="Treino em casa (Peso corporal)"
        subtitle="Apenas calistenia, sem equipamentos de academia"
      >
        {homeBusy && !homePreview ? (
          <ActivityIndicator size="small" color={colors.accent} style={{ padding: 20 }} />
        ) : homePreview ? (
          <View style={{ gap: 14 }}>
            <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 20 }}>
              {homePreview.whyItExists}
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 20 }}>
              {homePreview.howItWorks}
            </Text>
            <View style={{ gap: 8 }}>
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
            </View>
            <Pressable
              onPress={handleConfirmHomeMode}
              disabled={homeBusy}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              <Text style={[styles.primaryText, { color: colors.onAccent }]}>
                Ativar treino em casa hoje
              </Text>
            </Pressable>
          </View>
        ) : null}
      </AppSheetModal>

      {/* Swap / Build Today Workout Modal */}
      <AppSheetModal
        visible={swapModalOpen}
        onClose={() => setSwapModalOpen(false)}
        title="Escolher treino para hoje"
        subtitle="Use um treino das suas rotinas ou gere um treino personalizado"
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
                Treino personalizado para hoje
              </Text>
              <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                Analisa sua semana, recuperacao e grupos pendentes.
              </Text>
            </View>
          </Pressable>

          <Text style={[styles.microLabel, { color: colors.inkMuted, marginTop: 6 }]}>
            TREINOS EXISTENTES NAS SUAS ROTINAS
          </Text>

          {swapBusy && allSplits.length === 0 ? (
            <ActivityIndicator size="small" color={colors.accent} />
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

      {/* Workout Share Card Modal */}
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
          unit={user?.weightUnit ?? "KG"}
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
    paddingHorizontal: 18,
    paddingVertical: 12,
    borderBottomWidth: 1,
  },
  topRight: { flexDirection: "row", alignItems: "center", gap: 10 },
  streakChip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 999,
  },
  streakChipText: { fontSize: 12, fontWeight: "800" },
  iconCircle: {
    width: 38,
    height: 38,
    borderRadius: 19,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: { padding: 16, paddingBottom: 32, gap: 14 },
  dateRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 10,
  },
  dateLeft: { borderLeftWidth: 3, paddingLeft: 12, flex: 1 },
  eyebrow: { fontSize: 10, fontWeight: "800", letterSpacing: 1.4 },
  dateTitle: { fontSize: 19, fontWeight: "900", marginTop: 2 },
  dateArrows: { flexDirection: "row", alignItems: "center", gap: 6 },
  arrowBtn: {
    width: 36,
    height: 36,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  todayPill: {
    paddingHorizontal: 10,
    height: 36,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  banner: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    padding: 12,
    borderRadius: 14,
    borderWidth: 1,
  },
  bannerText: { fontSize: 12, flex: 1, lineHeight: 17 },
  loadingWrap: { paddingVertical: 60, alignItems: "center" },
  emptyCard: {
    borderRadius: 20,
    borderWidth: 1,
    padding: 24,
    alignItems: "center",
    gap: 10,
  },
  emptyTitle: { fontSize: 19, fontWeight: "800" },
  emptySub: { fontSize: 13, textAlign: "center", lineHeight: 19 },
  summaryCard: {
    borderRadius: 20,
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
  splitTag: { fontSize: 11, fontWeight: "700", textTransform: "uppercase" },
  workoutTitle: { fontSize: 21, fontWeight: "900", marginTop: 2 },
  shareMiniBtn: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 12,
    borderWidth: 1,
  },
  quickActionRow: { flexDirection: "row", gap: 8 },
  actionChip: {
    flex: 1,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  actionChipText: { fontSize: 12, fontWeight: "700" },
  progressMeta: { flexDirection: "row", justifyContent: "space-between" },
  progressTrack: { height: 7, borderRadius: 4, overflow: "hidden" },
  progressFill: { height: "100%", borderRadius: 4 },
  exCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    padding: 12,
    borderRadius: 18,
    borderWidth: 1,
  },
  exName: { fontSize: 15, fontWeight: "800" },
  exMetaRow: { flexDirection: "row", alignItems: "center", gap: 8, marginTop: 2 },
  techBadge: { paddingHorizontal: 7, paddingVertical: 2, borderRadius: 6 },
  exRight: { alignItems: "flex-end" },
  countBadge: {
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 10,
    minWidth: 42,
    alignItems: "center",
  },
  primaryBtn: {
    height: 52,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    width: "100%",
  },
  primaryText: { fontSize: 15, fontWeight: "800" },
  secondaryBtn: {
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    width: "100%",
  },
  coachBox: { borderRadius: 14, borderWidth: 1, padding: 12 },
  timerCard: { borderRadius: 16, borderWidth: 1, padding: 14 },
  timerRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
  },
  timerBtn: {
    width: 42,
    height: 42,
    borderRadius: 12,
    alignItems: "center",
    justifyContent: "center",
  },
  microLabel: { fontSize: 10, fontWeight: "800", letterSpacing: 1 },
  setInputRow: { flexDirection: "row", gap: 8 },
  setInput: {
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 16,
    fontWeight: "800",
    textAlign: "center",
  },
  platesToggle: {
    height: 46,
    paddingHorizontal: 14,
    borderRadius: 12,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
  },
  logSetBtn: {
    flex: 1,
    height: 46,
    borderRadius: 12,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  platesCard: { borderRadius: 14, borderWidth: 1, padding: 12 },
  plateChips: { flexDirection: "row", flexWrap: "wrap", gap: 6, marginTop: 8 },
  platePill: { paddingHorizontal: 10, paddingVertical: 5, borderRadius: 8 },
  loggedRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 10,
    borderRadius: 12,
    borderWidth: 1,
  },
  swapRow: { borderRadius: 14, borderWidth: 1, padding: 12, gap: 2 },
  optionCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    padding: 14,
    borderRadius: 16,
    borderWidth: 1,
  },
  existingDayRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 12,
    borderRadius: 14,
    borderWidth: 1,
  },
});
