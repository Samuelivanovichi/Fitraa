import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  Animated,
  PanResponder,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Switch,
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
  Dumbbell,
  Flame,
  GripVertical,
  HeartPulse,
  Home,
  Play,
  Plus,
  RotateCcw,
  Settings,
  Share2,
  SkipForward,
  SlidersHorizontal,
  Trash2,
  Trophy,
} from "lucide-react-native";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { FitraaMark } from "../../src/components/FitraaMark";
import { ExerciseGif } from "../../src/components/ExerciseGif";
import { AppSheetModal, ConfirmDialog } from "../../src/components/AppModal";
import { TactilePressable } from "../../src/components/MobilePrimitives";
import { WorkoutShareCardModal } from "../../src/components/WorkoutShareCardModal";
import { AdaptiveTimerModal } from "../../src/components/AdaptiveTimerModal";
import { TrainingToolsModal } from "../../src/components/TrainingToolsModal";
import { splitsApi, workoutsApi } from "../../src/lib/endpoints";
import { summarizeHomeGearShort } from "../../src/lib/clinicalCatalogs";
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
  pluralize,
  shiftIsoDate,
  type ThemePalette,
} from "../../src/lib/format";
import {
  getCached,
  getCachedSync,
  invalidateCachePrefix,
  isCacheFresh,
  setCached,
} from "../../src/lib/sqliteCache";
import {
  getAllLocalSplitDetails,
  getLocalDailyWorkout,
  getLocalDailyWorkoutSync,
  isDateInSyncedWindow,
  saveLocalDailyWorkout,
  subscribeLocalSync,
  syncFourMonthBundle,
} from "../../src/lib/localWorkoutStore";
import { fitraaNative } from "../../src/lib/nativeBridge";
import type {
  DailyWorkoutView,
  HomeSwapPreview,
  WorkoutItemView,
  WorkoutSetLogView,
  WorkoutSplitDetailView,
} from "../../src/lib/types";

const SPLITS_DETAILS_CACHE_KEY = "splits_details_all";

function isNonLoadedExercise(item: WorkoutItemView): boolean {
  const notesLow = (item.notes || "").toLowerCase();
  if (notesLow.startsWith("aquecimento")) return true;
  if (/\d+\s*s$/i.test((item.repsTarget || "").trim())) return true;
  const eq = (item.exercise?.equipment || "").toLowerCase();
  const name = (item.exercise?.nameEn || "").toLowerCase();
  return (
    eq === "body weight" ||
    eq === "band" ||
    eq === "resistance band" ||
    eq === "roller" ||
    eq === "stability ball" ||
    eq === "bosu ball" ||
    name.includes("plank") ||
    name.includes("stretch") ||
    name.includes("circles") ||
    name.includes("pose")
  );
}

interface WorkoutExerciseCardProps {
  item: WorkoutItemView;
  index: number;
  loggedCount: number;
  displayWeight: number | null | undefined;
  unitLabel: string;
  canStart: boolean;
  canReorder: boolean;
  isDragging: boolean;
  colors: ThemePalette;
  onOpenDetail: (item: WorkoutItemView) => void;
  onStartTimer: (item: WorkoutItemView) => void;
  onLongPressDrag: (index: number, itemId: string, pageY: number) => void;
  onPressOutDrag: () => void;
}

const WorkoutExerciseCard = React.memo(function WorkoutExerciseCard({
  item,
  index,
  loggedCount,
  displayWeight,
  unitLabel,
  canStart,
  canReorder,
  isDragging,
  colors,
  onOpenDetail,
  onStartTimer,
  onLongPressDrag,
  onPressOutDrag,
}: WorkoutExerciseCardProps) {
  const done = loggedCount >= item.setsCount;
  const ex = item.exercise;
  const notesLow = (item.notes || "").toLowerCase();
  const isJointCareWarmup =
    notesLow.startsWith("aquecimento fisioterap") ||
    notesLow.includes("proteger a articulação") ||
    notesLow.includes("perfil articular");
  const isWarmup = !isJointCareWarmup && notesLow.startsWith("aquecimento");
  const shownWeight = isNonLoadedExercise(item) ? null : displayWeight;

  return (
    <View
      style={[
        styles.exCard,
        {
          backgroundColor: isDragging ? colors.surfaceAlt : colors.card,
          borderColor: isDragging
            ? colors.accent
            : isJointCareWarmup
              ? `${colors.success}55`
              : colors.border,
          borderWidth: isDragging ? 1.8 : 1,
          borderLeftWidth: isDragging ? 3.5 : done || isJointCareWarmup ? 3.5 : 1,
          borderLeftColor: isDragging
            ? colors.accent
            : done
              ? colors.success
              : isJointCareWarmup
                ? colors.success
                : colors.border,
        },
      ]}
    >
      <Pressable
        onPress={() => {
          if (!isDragging) onOpenDetail(item);
        }}
        onLongPress={(e) => {
          if (canReorder) {
            onLongPressDrag(index, item.id, e.nativeEvent.pageY);
          }
        }}
        onPressOut={onPressOutDrag}
        delayLongPress={260}
        style={styles.exLeftPress}
      >
        <ExerciseGif
          externalId={ex?.externalId}
          mediaUrl={ex?.mediaUrl}
          size={62}
        />

        <View style={{ flex: 1, gap: 3 }}>
          {isJointCareWarmup ? (
            <View
              style={[
                styles.physioTag,
                { backgroundColor: `${colors.success}20` },
              ]}
            >
              <HeartPulse size={10} color={colors.success} />
              <Text
                style={{
                  color: colors.success,
                  fontSize: 9.5,
                  fontWeight: "900",
                }}
              >
                MOBILIDADE · CUIDADO ARTICULAR
              </Text>
            </View>
          ) : isWarmup ? (
            <View
              style={[
                styles.physioTag,
                { backgroundColor: colors.accentSoft },
              ]}
            >
              <Flame size={10} color={colors.accent} />
              <Text
                style={{
                  color: colors.accent,
                  fontSize: 9.5,
                  fontWeight: "900",
                }}
              >
                AQUECIMENTO
              </Text>
            </View>
          ) : null}

          <Text
            style={{ color: colors.ink, fontSize: 14.5, fontWeight: "800" }}
            numberOfLines={1}
          >
            {ex?.namePt || "Exercício"}
          </Text>
          <Text
            style={{ color: colors.inkMuted, fontSize: 12 }}
            numberOfLines={1}
          >
            {formatBodyPart(ex?.bodyPart)} · {formatTargetMuscle(ex?.targetMuscle)}
          </Text>
          <Text style={{ color: colors.ink, fontSize: 12.5, fontWeight: "800" }}>
            {item.setsCount} × {item.repsTarget}
            <Text style={{ color: colors.inkMuted, fontWeight: "600" }}>
              {" "}
              · {formatSeconds(item.restSeconds)}
              {shownWeight ? ` · ${shownWeight}${unitLabel}` : ""}
            </Text>
          </Text>
          <View
            style={{
              flexDirection: "row",
              flexWrap: "wrap",
              gap: 5,
              marginTop: 2,
            }}
          >
            <View
              style={[
                styles.techPill,
                {
                  backgroundColor:
                    item.trainingTechnique === "STRAIGHT_SETS"
                      ? colors.surfaceAlt
                      : colors.accentSoft,
                  borderColor:
                    item.trainingTechnique === "STRAIGHT_SETS"
                      ? colors.border
                      : `${colors.accent}44`,
                },
              ]}
            >
              <Text
                style={{
                  color:
                    item.trainingTechnique === "STRAIGHT_SETS"
                      ? colors.inkSecondary
                      : colors.accent,
                  fontSize: 9.5,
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
                  {
                    backgroundColor: colors.surfaceAlt,
                    borderColor: colors.border,
                  },
                ]}
              >
                <Text
                  style={{
                    color: colors.inkSecondary,
                    fontSize: 9.5,
                    fontWeight: "700",
                  }}
                >
                  {item.cadence}
                </Text>
              </View>
            ) : null}
          </View>
        </View>
      </Pressable>

      <View style={styles.exRightCol}>
        <View style={{ flexDirection: "row", alignItems: "center", gap: 5 }}>
          {isDragging ? <GripVertical size={15} color={colors.accent} /> : null}
          <View
            style={[
              styles.countBadge,
              {
                backgroundColor: done ? `${colors.success}22` : colors.surfaceAlt,
                borderColor: done ? `${colors.success}55` : colors.border,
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
              {loggedCount}/{item.setsCount}
            </Text>
          </View>
        </View>

        {canStart ? (
          <TactilePressable
            haptic="tap"
            onPress={() => onStartTimer(item)}
            style={[styles.iniciarBtn, { backgroundColor: colors.accent }]}
          >
            <Play size={11} color={colors.onAccent} fill={colors.onAccent} />
            <Text
              style={{
                color: colors.onAccent,
                fontSize: 12,
                fontWeight: "800",
              }}
            >
              Iniciar
            </Text>
          </TactilePressable>
        ) : null}
      </View>
    </View>
  );
});

export default function TodayScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ date?: string }>();
  const { user } = useAuth();
  const { colors, hapticsEnabled, soundEnabled, weightUnit } = useTheme();
  const unitLabel = weightUnit === "LB" ? "lb" : "kg";

  const todayIso = useMemo(() => getTodayIsoDate(), []);
  const [selectedDate, setSelectedDate] = useState(
    typeof params.date === "string" && /^\d{4}-\d{2}-\d{2}$/.test(params.date)
      ? params.date
      : todayIso
  );
  const isToday = selectedDate === todayIso;
  const cacheKey = `workout_day_${selectedDate}`;

  const [workout, setWorkout] = useState<DailyWorkoutView | null>(
    () =>
      getLocalDailyWorkoutSync(selectedDate) ??
      getCachedSync<DailyWorkoutView>(cacheKey)
  );
  const [loading, setLoading] = useState(
    () =>
      !getLocalDailyWorkoutSync(selectedDate) && !getCachedSync(cacheKey)
  );
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Exercise detail modal
  const [detailItem, setDetailItem] = useState<WorkoutItemView | null>(null);
  const [quickLogOpen, setQuickLogOpen] = useState(false);
  const [quickWeight, setQuickWeight] = useState("");
  const [quickReps, setQuickReps] = useState("10");
  const [quickRpe, setQuickRpe] = useState("8");
  const [savingQuick, setSavingQuick] = useState(false);

  // Full Adaptive Guided Timer Modal
  const [timerItem, setTimerItem] = useState<WorkoutItemView | null>(null);

  // Training Tools Modal (Plate Calc, 1RM, Rest Stopwatch)
  const [toolsOpen, setToolsOpen] = useState(false);

  // Drag-and-drop exercise reorder state (hold card + slide up/down)
  const [orderedItems, setOrderedItems] = useState<WorkoutItemView[]>([]);
  const [draggingId, setDraggingId] = useState<string | null>(null);
  const dragIndexRef = useRef<number | null>(null);
  const dragAnchorYRef = useRef(0);
  const didMoveDuringDragRef = useRef(false);
  const didOrderChangeRef = useRef(false);
  const cardHeightsRef = useRef<Record<string, number>>({});
  const orderedItemsRef = useRef<WorkoutItemView[]>([]);
  orderedItemsRef.current = orderedItems;
  const dragTranslateY = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    if (dragIndexRef.current !== null) return;
    const sorted = (workout?.items ?? [])
      .slice()
      .sort((a, b) => a.orderIndex - b.orderIndex);
    setOrderedItems(sorted);
  }, [workout]);

  // Home Calisthenics modal
  const [homeModalOpen, setHomeModalOpen] = useState(false);
  const [homePreview, setHomePreview] = useState<HomeSwapPreview | null>(null);
  const [homeBusy, setHomeBusy] = useState(false);
  const [homeError, setHomeError] = useState<string | null>(null);

  // Swap / custom daily workout modal
  const [swapModalOpen, setSwapModalOpen] = useState(false);
  const [allSplits, setAllSplits] = useState<WorkoutSplitDetailView[]>(
    () => getCachedSync<WorkoutSplitDetailView[]>(SPLITS_DETAILS_CACHE_KEY) ?? []
  );
  const [loadingSplits, setLoadingSplits] = useState(false);
  const [applyingAction, setApplyingAction] = useState<string | null>(null);
  const [customHomeOnly, setCustomHomeOnly] = useState(false);
  const [swapError, setSwapError] = useState<string | null>(null);

  // Completion, Celebration & Share
  const [completing, setCompleting] = useState(false);
  const [celebrationOpen, setCelebrationOpen] = useState(false);
  const [shareOpen, setShareOpen] = useState(false);
  const [skipConfirmOpen, setSkipConfirmOpen] = useState(false);

  const reqSeq = useRef(0);
  const prefetchedRef = useRef<Set<string>>(new Set());
  const splitsWarmedRef = useRef(false);

  useEffect(() => {
    if (
      typeof params.date === "string" &&
      /^\d{4}-\d{2}-\d{2}$/.test(params.date) &&
      params.date !== selectedDate
    ) {
      setSelectedDate(params.date);
    }
  }, [params.date, selectedDate]);

  // Pre-warm all routine details silently so "Trocar treino" opens instantly
  const warmSplitsDetails = useCallback(async (force = false) => {
    if (splitsWarmedRef.current && !force) return;
    splitsWarmedRef.current = true;
    try {
      const summaries = await splitsApi.list();
      const ordered = [...summaries].sort((a, b) =>
        a.active === b.active ? 0 : a.active ? -1 : 1
      );
      const details = await Promise.all(
        ordered.slice(0, 8).map((s) => splitsApi.getById(s.id).catch(() => null))
      );
      const valid = details.filter(
        (d): d is WorkoutSplitDetailView =>
          d !== null &&
          d.days.some((day) => !day.restDay && day.items.length > 0)
      );
      setAllSplits(valid);
      await setCached(SPLITS_DETAILS_CACHE_KEY, valid);
    } catch {
      splitsWarmedRef.current = false;
    }
  }, []);

  // Prefetch leve e sequencial apenas de ontem e amanhã após 900ms (sem sobrecarregar a rede)
  const prefetchAdjacentDays = useCallback((centerIso: string) => {
    const offsets = [-1, 1];
    setTimeout(() => {
      void (async () => {
        for (const off of offsets) {
          const targetIso = shiftIsoDate(centerIso, off);
          const key = `workout_day_${targetIso}`;
          if (prefetchedRef.current.has(targetIso) || getCachedSync(key)) continue;
          prefetchedRef.current.add(targetIso);
          try {
            const existing = await getCached<DailyWorkoutView>(key);
            if (existing) continue;
            const data = await workoutsApi.getByDate(targetIso);
            await setCached(key, data);
          } catch {
            /* silent prefetch */
          }
        }
      })();
    }, 900);
  }, []);

  const loadDay = useCallback(
    async (opts?: { silent?: boolean; force?: boolean }) => {
      const seq = ++reqSeq.current;
      if (!opts?.silent) setError(null);

      // 1. Instant 0ms RAM hit (da janela de ±2 meses ou kv_cache)
      const ramHit =
        getLocalDailyWorkoutSync(selectedDate) ??
        getCachedSync<DailyWorkoutView>(cacheKey);
      let hasLocal = Boolean(ramHit);
      let resolvedLocal: DailyWorkoutView | null = ramHit;

      if (ramHit) {
        setWorkout(ramHit);
        setLoading(false);
      } else {
        // 2. Leitura direta do SQLite em disco (~2–4ms, zero rede)
        const diskHit =
          (await getLocalDailyWorkout(selectedDate)) ??
          (await getCached<DailyWorkoutView>(cacheKey));
        if (seq !== reqSeq.current) return;
        if (diskHit) {
          hasLocal = true;
          resolvedLocal = diskHit;
          setWorkout(diskHit);
          setLoading(false);
        } else if (!opts?.silent) {
          setWorkout(null);
          setLoading(true);
        }
      }

      // 3. Se a data está dentro da janela local de ±2 meses (~125 dias):
      //    - Dias passados/futuros da janela respondem 100% local sem tocar na rede!
      //    - Hoje só vai à rede se pull-to-refresh, sem logId ou cache > 2 min.
      if (!opts?.force && hasLocal) {
        const inLocalWindow = await isDateInSyncedWindow(selectedDate);
        if (seq !== reqSeq.current) return;
        if (inLocalWindow) {
          if (!isToday) {
            setRefreshing(false);
            return;
          }
          if (resolvedLocal?.logId && isCacheFresh(cacheKey, 120_000)) {
            setRefreshing(false);
            return;
          }
        } else if (isCacheFresh(cacheKey, 120_000)) {
          setRefreshing(false);
          return;
        }
      }

      // 4. Atualização de rede (para hoje vencido, pull-to-refresh ou datas fora dos ±2 meses)
      try {
        const fresh =
          selectedDate === todayIso
            ? await workoutsApi.getToday()
            : await workoutsApi.getByDate(selectedDate);
        if (seq !== reqSeq.current) return;
        setWorkout(fresh);
        await Promise.all([
          setCached(cacheKey, fresh),
          saveLocalDailyWorkout(fresh),
        ]);
        if (selectedDate === todayIso) {
          void syncFourMonthBundle(false);
        }
      } catch (err) {
        if (seq !== reqSeq.current) return;
        if (!hasLocal) {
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
    [cacheKey, selectedDate, todayIso, isToday]
  );

  const switchDate = useCallback(
    (nextIso: string) => {
      if (hapticsEnabled) fitraaNative.vibrate("tick");
      setDetailItem(null);
      setTimerItem(null);
      setError(null);
      setSelectedDate(nextIso);
      const instant =
        getLocalDailyWorkoutSync(nextIso) ??
        getCachedSync<DailyWorkoutView>(`workout_day_${nextIso}`);
      if (instant) {
        setWorkout(instant);
        setLoading(false);
      }
    },
    [hapticsEnabled]
  );

  const selectedDateRef = useRef(selectedDate);
  selectedDateRef.current = selectedDate;
  const switchDateRef = useRef(switchDate);
  switchDateRef.current = switchDate;

  const dateSwipe = useMemo(
    () =>
      PanResponder.create({
        onMoveShouldSetPanResponder: (_, g) =>
          Math.abs(g.dx) > 22 && Math.abs(g.dx) > Math.abs(g.dy) * 1.5,
        onPanResponderRelease: (_, g) => {
          if (g.dx < -40) {
            switchDateRef.current(shiftIsoDate(selectedDateRef.current, 1));
          } else if (g.dx > 40) {
            switchDateRef.current(shiftIsoDate(selectedDateRef.current, -1));
          }
        },
      }),
    []
  );

  useFocusEffect(
    useCallback(() => {
      void loadDay({ silent: true });
    }, [loadDay])
  );

  // Quando o sync em lote de ±2 meses termina em segundo plano, atualiza a tela imediatamente
  useEffect(() => {
    return subscribeLocalSync(() => {
      void getLocalDailyWorkout(selectedDate).then((freshLocal) => {
        if (freshLocal) {
          setWorkout(freshLocal);
          setLoading(false);
        }
      });
    });
  }, [selectedDate]);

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
        void saveLocalDailyWorkout(next);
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
        void saveLocalDailyWorkout(next);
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
      setError(err instanceof Error ? err.message : "Erro ao registrar série.");
    } finally {
      setSavingQuick(false);
    }
  };

  const handleOpenHomeMode = async () => {
    if (!workout?.logId || !isToday) return;
    setHomeError(null);
    setHomePreview(null);
    setHomeBusy(true);
    setHomeModalOpen(true);
    try {
      const preview = await workoutsApi.previewHomeMode(workout.logId);
      setHomePreview(preview);
    } catch (err) {
      setHomeError(
        err instanceof Error ? err.message : "Não foi possível preparar o treino em casa."
      );
    } finally {
      setHomeBusy(false);
    }
  };

  const handleConfirmHomeMode = async () => {
    if (!workout?.logId) return;
    setHomeBusy(true);
    setHomeError(null);
    try {
      const updated = await workoutsApi.activateHomeMode(workout.logId);
      setWorkout(updated);
      await Promise.all([
        setCached(cacheKey, updated),
        saveLocalDailyWorkout(updated),
      ]);
      setHomeModalOpen(false);
      if (hapticsEnabled) fitraaNative.vibrate("tap");
    } catch (err) {
      setHomeError(
        err instanceof Error ? err.message : "Não foi possível ativar o treino em casa."
      );
    } finally {
      setHomeBusy(false);
    }
  };

  const handleRevertHomeMode = async () => {
    if (!workout?.logId) return;
    setError(null);
    setHomeBusy(true);
    try {
      const updated = await workoutsApi.revertHomeMode(workout.logId);
      setWorkout(updated);
      await Promise.all([
        setCached(cacheKey, updated),
        saveLocalDailyWorkout(updated),
      ]);
      await invalidateCachePrefix("calendar_");
      if (hapticsEnabled) fitraaNative.vibrate("tap");
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível voltar para o treino da academia."
      );
    } finally {
      setHomeBusy(false);
    }
  };

  const handleOpenSwapModal = async () => {
    if (!isToday) return;
    setSwapError(null);
    setApplyingAction(null);
    setSwapModalOpen(true);

    // Lê direto das rotinas baixadas no SQLite (~2ms)
    const localDetails = await getAllLocalSplitDetails();
    const validLocal = localDetails.filter((d) =>
      d.days.some((day) => !day.restDay && day.items.length > 0)
    );
    const cachedDisk =
      validLocal.length > 0
        ? validLocal
        : allSplits.length > 0
          ? allSplits
          : await getCached<WorkoutSplitDetailView[]>(SPLITS_DETAILS_CACHE_KEY);

    if (cachedDisk && cachedDisk.length > 0) {
      setAllSplits(cachedDisk);
      setLoadingSplits(false);
      if (validLocal.length > 0 || isCacheFresh(SPLITS_DETAILS_CACHE_KEY, 600000)) {
        return;
      }
    } else {
      setLoadingSplits(true);
    }

    try {
      await warmSplitsDetails(true);
    } catch {
      /* keep cached if offline */
    } finally {
      setLoadingSplits(false);
    }
  };

  const handleApplyExistingDay = async (splitDayId: string) => {
    if (applyingAction) return;
    setApplyingAction(splitDayId);
    setSwapError(null);
    try {
      const updated = await workoutsApi.applyExistingDay(selectedDate, splitDayId);
      setWorkout(updated);
      await Promise.all([
        setCached(cacheKey, updated),
        saveLocalDailyWorkout(updated),
      ]);
      await invalidateCachePrefix("calendar_");
      setSwapModalOpen(false);
      if (hapticsEnabled) fitraaNative.vibrate("tap");
    } catch (err) {
      setSwapError(
        err instanceof Error ? err.message : "Não foi possível aplicar este treino."
      );
    } finally {
      setApplyingAction(null);
    }
  };

  const handleCreateCustomDay = async () => {
    if (applyingAction) return;
    setApplyingAction("CUSTOM");
    setSwapError(null);
    try {
      const updated = await workoutsApi.createCustomDaily(selectedDate, customHomeOnly);
      setWorkout(updated);
      await Promise.all([
        setCached(cacheKey, updated),
        saveLocalDailyWorkout(updated),
      ]);
      await invalidateCachePrefix("calendar_");
      setSwapModalOpen(false);
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
    } catch (err) {
      setSwapError(
        err instanceof Error ? err.message : "Não foi possível gerar o treino personalizado."
      );
    } finally {
      setApplyingAction(null);
    }
  };

  const handleCompleteWorkout = async () => {
    if (!workout?.logId || !isToday) return;
    setCompleting(true);
    setError(null);
    try {
      const updated = await workoutsApi.complete(workout.logId, {
        durationSeconds: Math.max(600, (workout.completedSets.length || 4) * 150),
      });
      setWorkout(updated);
      await Promise.all([
        setCached(cacheKey, updated),
        saveLocalDailyWorkout(updated),
      ]);
      await invalidateCachePrefix("calendar_");
      await invalidateCachePrefix("progress_");
      await invalidateCachePrefix("social_");
      void syncFourMonthBundle(true);
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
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
    setError(null);
    try {
      const updated = await workoutsApi.skip(workout.logId);
      setWorkout(updated);
      await Promise.all([
        setCached(cacheKey, updated),
        saveLocalDailyWorkout(updated),
      ]);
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

  const isCustomOrHomeMode =
    workout?.sessionMode === "HOME_CALISTHENICS" ||
    workout?.sessionMode === "CUSTOM_AI_DAY";

  const handleStartDrag = useCallback(
    (index: number, itemId: string, pageY: number) => {
      if (orderedItemsRef.current.length < 2) return;
      if (hapticsEnabled) fitraaNative.vibrate("tap");
      dragIndexRef.current = index;
      dragAnchorYRef.current = pageY;
      didMoveDuringDragRef.current = false;
      didOrderChangeRef.current = false;
      dragTranslateY.setValue(0);
      setDraggingId(itemId);
    },
    [hapticsEnabled, dragTranslateY]
  );

  const handleDragMove = useCallback(
    (pageY: number) => {
      const curIdx = dragIndexRef.current;
      if (curIdx === null) return;
      didMoveDuringDragRef.current = true;
      const list = orderedItemsRef.current;
      let dy = pageY - dragAnchorYRef.current;
      const gap = 10;

      if (dy > 0 && curIdx < list.length - 1) {
        const nextItem = list[curIdx + 1];
        const threshold = ((cardHeightsRef.current[nextItem.id] ?? 104) + gap) * 0.55;
        if (dy > threshold) {
          const stepH = (cardHeightsRef.current[nextItem.id] ?? 104) + gap;
          const nextList = [...list];
          [nextList[curIdx], nextList[curIdx + 1]] = [nextList[curIdx + 1], nextList[curIdx]];
          orderedItemsRef.current = nextList;
          dragIndexRef.current = curIdx + 1;
          dragAnchorYRef.current += stepH;
          dy -= stepH;
          didOrderChangeRef.current = true;
          setOrderedItems(nextList);
          if (hapticsEnabled) fitraaNative.vibrate("tick");
        }
      } else if (dy < 0 && curIdx > 0) {
        const prevItem = list[curIdx - 1];
        const threshold = ((cardHeightsRef.current[prevItem.id] ?? 104) + gap) * 0.55;
        if (dy < -threshold) {
          const stepH = (cardHeightsRef.current[prevItem.id] ?? 104) + gap;
          const nextList = [...list];
          [nextList[curIdx], nextList[curIdx - 1]] = [nextList[curIdx - 1], nextList[curIdx]];
          orderedItemsRef.current = nextList;
          dragIndexRef.current = curIdx - 1;
          dragAnchorYRef.current -= stepH;
          dy += stepH;
          didOrderChangeRef.current = true;
          setOrderedItems(nextList);
          if (hapticsEnabled) fitraaNative.vibrate("tick");
        }
      }

      dragTranslateY.setValue(dy);
    },
    [hapticsEnabled, dragTranslateY]
  );

  const handleFinishDrag = useCallback(() => {
    if (dragIndexRef.current === null) return;
    const changed = didOrderChangeRef.current;
    const finalItems = orderedItemsRef.current.map((it, idx) => ({
      ...it,
      orderIndex: idx,
    }));
    dragIndexRef.current = null;
    didMoveDuringDragRef.current = false;
    didOrderChangeRef.current = false;
    setDraggingId(null);
    Animated.spring(dragTranslateY, {
      toValue: 0,
      speed: 36,
      bounciness: 2,
      useNativeDriver: true,
    }).start();

    if (!changed || !workout) return;

    const updatedWorkout: DailyWorkoutView = {
      ...workout,
      items: finalItems,
    };
    setWorkout(updatedWorkout);
    void Promise.all([
      setCached(cacheKey, updatedWorkout),
      saveLocalDailyWorkout(updatedWorkout),
    ]);

    if (
      workout.workoutSplitId &&
      workout.splitDayId &&
      !isCustomOrHomeMode
    ) {
      const ids = finalItems.map((i) => i.id);
      void splitsApi
        .reorderItems(workout.workoutSplitId, workout.splitDayId, ids)
        .catch(() => undefined);
    }
  }, [workout, cacheKey, isCustomOrHomeMode, dragTranslateY]);

  const handleCardPressOut = useCallback(() => {
    if (dragIndexRef.current !== null && !didMoveDuringDragRef.current) {
      handleFinishDrag();
    }
  }, [handleFinishDrag]);

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* Barra Superior Mobile */}
      <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
        <FitraaMark size={30} showWordmark />
        <View style={{ flexDirection: "row", alignItems: "center", gap: 7 }}>
          {workout?.currentStreakDays != null && workout.currentStreakDays > 0 ? (
            <View style={[styles.streakChip, { backgroundColor: colors.accentSoft }]}>
              <Flame size={13} color={colors.accent} />
              <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "900" }}>
                {workout.currentStreakDays}d
              </Text>
            </View>
          ) : null}
          <TactilePressable
            haptic="tick"
            onPress={() => setToolsOpen(true)}
            style={[
              styles.iconCircle,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <Calculator size={16} color={colors.ink} />
          </TactilePressable>
          <TactilePressable
            haptic="tick"
            onPress={() => router.push("/settings")}
            style={[
              styles.iconCircle,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <Settings size={16} color={colors.ink} />
          </TactilePressable>
        </View>
      </View>

      <ScrollView
        scrollEnabled={draggingId === null}
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={() => {
              setRefreshing(true);
              void loadDay({ silent: true, force: true });
            }}
            tintColor={colors.accent}
          />
        }
      >
        {/* Navegador de Dias (deslize para os lados para trocar de dia) */}
        <View style={styles.dateRow} {...dateSwipe.panHandlers}>
          <View style={[styles.dateLeft, { borderLeftColor: colors.accent }]}>
            <Text style={[styles.eyebrow, { color: colors.accent }]}>
              {isToday ? "Treino de hoje" : "Outro dia"}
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
                ? "Sua sequência de dias é mantida automaticamente nos descansos."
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
                  <SlidersHorizontal size={15} color={colors.ink} />
                  <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                    Criar rotina personalizada
                  </Text>
                </Pressable>
              </View>
            ) : null}
          </View>
        ) : (
          <>
            {/* Card de Resumo / Detalhes */}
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
                  {isCustomOrHomeMode ? (
                    <Pressable
                      onPress={handleRevertHomeMode}
                      disabled={homeBusy}
                      style={[
                        styles.actionChip,
                        {
                          backgroundColor: colors.surfaceAlt,
                          borderColor: colors.border,
                          opacity: homeBusy ? 0.65 : 1,
                        },
                      ]}
                    >
                      {homeBusy ? (
                        <ActivityIndicator size="small" color={colors.accent} />
                      ) : (
                        <RotateCcw size={14} color={colors.accent} />
                      )}
                      <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {workout.sessionMode === "HOME_CALISTHENICS"
                          ? "Voltar p/ Academia"
                          : workout.splitDayId
                            ? "Voltar ao original"
                            : "Voltar p/ Descanso"}
                      </Text>
                    </Pressable>
                  ) : (
                    <Pressable
                      onPress={handleOpenHomeMode}
                      disabled={homeBusy}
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
                  {pluralize(workout.items.length, "exercício", "exercícios")}
                </Text>
                <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "800" }}>
                  {completedSetsCount}/{totalSetsTarget}{" "}
                  {totalSetsTarget === 1 ? "série" : "séries"}
                </Text>
              </View>
              <View style={[styles.progressTrack, { backgroundColor: colors.surfaceAlt }]}>
                <View
                  style={[
                    styles.progressFill,
                    {
                      backgroundColor: setsPct >= 100 ? colors.success : colors.accent,
                      width: `${setsPct}%`,
                    },
                  ]}
                />
              </View>
            </View>

            {/* Acompanhamento de Carga */}
            {workout.coachSummary ? (
              <View
                style={[
                  styles.coachBanner,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.eyebrow, { color: colors.accent }]}>
                  Acompanhamento de carga
                </Text>
                <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800", marginTop: 2 }}>
                  {workout.coachSummary.headline}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                  {workout.coachSummary.advice}
                </Text>
              </View>
            ) : null}

            {/* Lista de Exercícios */}
            <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
              <Text style={[styles.eyebrow, { color: colors.ink }]}>
                Exercícios
              </Text>
              <Text style={{ color: draggingId ? colors.accent : colors.inkMuted, fontSize: 11, fontWeight: draggingId ? "800" : "500" }}>
                {draggingId
                  ? "Deslize para cima ou para baixo"
                  : "Toque p/ detalhes · Segure p/ reordenar"}
              </Text>
            </View>

            {/* Cards memoizados com toque (detalhes) e segurar+arrastar (reordenar) */}
            <View
              style={{ gap: 10 }}
              onMoveShouldSetResponderCapture={() => dragIndexRef.current !== null}
              onResponderMove={(e) => handleDragMove(e.nativeEvent.pageY)}
              onResponderRelease={handleFinishDrag}
              onResponderTerminate={handleFinishDrag}
            >
              {orderedItems.map((item, idx) => {
                const logs = setsForItem(item);
                const rec = coachByExerciseId.get(item.exerciseId);
                const displayWeight =
                  logs[logs.length - 1]?.weightUsed ??
                  rec?.recommendedWeight ??
                  item.targetWeight;
                const isDragging = draggingId === item.id;

                return (
                  <Animated.View
                    key={item.id}
                    onLayout={(e) => {
                      cardHeightsRef.current[item.id] = e.nativeEvent.layout.height;
                    }}
                    style={
                      isDragging
                        ? {
                            zIndex: 50,
                            elevation: 10,
                            transform: [
                              { translateY: dragTranslateY },
                              { scale: 1.025 },
                            ],
                          }
                        : undefined
                    }
                  >
                    <WorkoutExerciseCard
                      item={item}
                      index={idx}
                      loggedCount={logs.length}
                      displayWeight={displayWeight}
                      unitLabel={unitLabel}
                      canStart={isToday && workout.status !== "COMPLETED"}
                      canReorder={orderedItems.length > 1}
                      isDragging={isDragging}
                      colors={colors}
                      onOpenDetail={openDetailModal}
                      onStartTimer={setTimerItem}
                      onLongPressDrag={handleStartDrag}
                      onPressOutDrag={handleCardPressOut}
                    />
                  </Animated.View>
                );
              })}
            </View>

            {/* Concluir / Pular Treino */}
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
                    Conclua pelo menos 20% do treino (
                    {pluralize(minExercisesRequired, "exercício", "exercícios")})
                    para finalizar.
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

      {/* Modal Centralizado de Detalhe do Exercício */}
      <AppSheetModal
        visible={Boolean(detailItem)}
        onClose={() => setDetailItem(null)}
        title={detailItem?.exercise?.namePt || "Exercício"}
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

            {detailItem.exercise?.purposePt ? (
              <View
                style={[
                  styles.coachDetailCard,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 11.5, fontWeight: "800" }}>
                  PARA QUE SERVE
                </Text>
                <Text style={{ color: colors.ink, fontSize: 13, lineHeight: 19, marginTop: 3 }}>
                  {detailItem.exercise.purposePt}
                </Text>
                {detailItem.exercise.explanationPt &&
                detailItem.exercise.explanationPt !== detailItem.exercise.purposePt ? (
                  <Text
                    style={{
                      color: colors.inkSecondary,
                      fontSize: 12.5,
                      lineHeight: 18.5,
                      marginTop: 6,
                    }}
                  >
                    {detailItem.exercise.explanationPt}
                  </Text>
                ) : null}
              </View>
            ) : detailItem.exercise?.explanationPt ? (
              <View
                style={[
                  styles.coachDetailCard,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 11.5, fontWeight: "800" }}>
                  SOBRE O EXERCÍCIO
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12.5, lineHeight: 18.5, marginTop: 3 }}>
                  {detailItem.exercise.explanationPt}
                </Text>
              </View>
            ) : null}

            {detailItem.notes ? (
              <View
                style={[
                  styles.coachDetailCard,
                  {
                    backgroundColor:
                      detailItem.notes.toLowerCase().startsWith("aquecimento fisioterap") ||
                      detailItem.notes.toLowerCase().includes("proteger a articulação")
                        ? `${colors.success}14`
                        : colors.surfaceAlt,
                    borderColor:
                      detailItem.notes.toLowerCase().startsWith("aquecimento fisioterap") ||
                      detailItem.notes.toLowerCase().includes("proteger a articulação")
                        ? `${colors.success}55`
                        : colors.border,
                  },
                ]}
              >
                <Text
                  style={{
                    color:
                      detailItem.notes.toLowerCase().startsWith("aquecimento fisioterap") ||
                      detailItem.notes.toLowerCase().includes("proteger a articulação")
                        ? colors.success
                        : colors.accent,
                    fontSize: 11.5,
                    fontWeight: "800",
                  }}
                >
                  {detailItem.notes.toLowerCase().startsWith("aquecimento fisioterap") ||
                  detailItem.notes.toLowerCase().includes("proteger a articulação")
                    ? "CUIDADO ARTICULAR E MOBILIDADE"
                    : "ORIENTAÇÃO DO EXERCÍCIO"}
                </Text>
                <Text
                  style={{
                    color: colors.ink,
                    fontSize: 12.5,
                    lineHeight: 18,
                    marginTop: 3,
                  }}
                >
                  {detailItem.notes}
                </Text>
              </View>
            ) : null}

            {detailRec && !isNonLoadedExercise(detailItem) ? (
              <View
                style={[
                  styles.coachDetailCard,
                  {
                    backgroundColor: colors.surfaceAlt,
                    borderColor: colors.border,
                  },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "700" }}>
                  Sugestão de carga · {detailRec.targetRepRange} reps
                </Text>
                <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "800", marginTop: 4 }}>
                  {detailRec.headline}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12.5, marginTop: 3, lineHeight: 18 }}>
                  {detailRec.rationale}
                </Text>
                <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700", marginTop: 6 }}>
                  {detailRec.nextStep}
                </Text>
              </View>
            ) : null}

            {/* Tags de músculos secundários e cadência (100% traduzidos) */}
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              <View style={[styles.techPill, { backgroundColor: colors.surfaceAlt, borderColor: colors.border }]}>
                <Text style={{ color: colors.inkSecondary, fontSize: 11, fontWeight: "700" }}>
                  {formatTechniqueShort(detailItem.trainingTechnique)}
                </Text>
              </View>
              {detailItem.cadence ? (
                <View style={[styles.techPill, { backgroundColor: colors.surfaceAlt, borderColor: colors.border }]}>
                  <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "700" }}>
                    {decodeCadence(
                      detailItem.cadence,
                      detailItem.exercise?.nameEn || detailItem.exercise?.namePt
                    )}
                  </Text>
                </View>
              ) : null}
              {(detailItem.exercise?.secondaryMuscles ?? []).map((m, idx) => (
                <View
                  key={idx}
                  style={[styles.techPill, { backgroundColor: colors.surfaceAlt, borderColor: colors.border }]}
                >
                  <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "600" }}>
                    {formatTargetMuscle(m)}
                  </Text>
                </View>
              ))}
            </View>

            {/* Registro rápido de série */}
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
                        Salvar série {setsForItem(detailItem).length + 1}
                      </Text>
                    </>
                  )}
                </Pressable>
              </View>
            ) : null}

            {/* Séries registradas hoje */}
            {setsForItem(detailItem).length > 0 ? (
              <View style={{ gap: 6 }}>
                <Text style={[styles.micro, { color: colors.inkSecondary }]}>
                  Séries feitas hoje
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
                      Série {s.setNumber}: {s.weightUsed ?? 0} {unitLabel} ×{" "}
                      {s.repsCompleted ?? 0}
                    </Text>
                    {isToday && workout?.status !== "COMPLETED" ? (
                      <Pressable
                        onPress={() => {
                          if (!workout?.logId) return;
                          // Remoção otimista imediata (0ms)
                          handleSetDeleted(s.id);
                          if (hapticsEnabled) fitraaNative.vibrate("tick");
                          void workoutsApi
                            .deleteSetLog(workout.logId, s.id)
                            .catch(() => void loadDay({ silent: true, force: true }));
                        }}
                      >
                        <Trash2 size={15} color={colors.danger} />
                      </Pressable>
                    ) : null}
                  </View>
                ))}
              </View>
            ) : null}

            {/* Passo a passo */}
            {(detailItem.exercise?.instructionsPt?.length ?? 0) > 0 ? (
              <View style={{ gap: 5 }}>
                <Text style={[styles.micro, { color: colors.inkSecondary }]}>
                  Como executar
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

            {/* Barra inferior: Registro rápido + Iniciar */}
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
                    Registro rápido
                  </Text>
                </Pressable>
                <Pressable
                  onPress={() => {
                    const target = detailItem;
                    setDetailItem(null);
                    setTimeout(() => setTimerItem(target), 60);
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

      {/* Cronômetro Adaptativo Guiado (montado sob demanda para zero custo em repouso) */}
      {timerItem ? (
        <AdaptiveTimerModal
          visible={Boolean(timerItem)}
          logId={workout?.logId ?? null}
          item={timerItem}
          loggedSets={setsForItem(timerItem)}
          weightUnit={weightUnit}
          splitDayName={workout?.splitDayName}
          onClose={() => setTimerItem(null)}
          onSetRecorded={handleSetRecorded}
          onSetDeleted={handleSetDeleted}
        />
      ) : null}

      {/* Ferramentas de Treino (montado sob demanda) */}
      {toolsOpen ? (
        <TrainingToolsModal visible={toolsOpen} onClose={() => setToolsOpen(false)} />
      ) : null}

      {/* Modal Treino em Casa (Baseado nos equipamentos de casa configurados) */}
      <AppSheetModal
        visible={homeModalOpen}
        onClose={() => setHomeModalOpen(false)}
        title="Treino em Casa"
        subtitle="Montado com base nos equipamentos que você tem em casa"
      >
        <View
          style={[
            styles.homeGearBanner,
            { backgroundColor: colors.canvas, borderColor: colors.border },
          ]}
        >
          <View style={{ flex: 1, gap: 2 }}>
            <Text style={{ color: colors.inkMuted, fontSize: 10.5, fontWeight: "800" }}>
              SEUS EQUIPAMENTOS EM CASA
            </Text>
            <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
              {summarizeHomeGearShort(user?.homeEquipment)}
            </Text>
          </View>
          <Pressable
            onPress={() => {
              setHomeModalOpen(false);
              setTimeout(() => router.push("/home-equipment"), 60);
            }}
            style={[
              styles.homeGearBtn,
              { backgroundColor: colors.accentSoft, borderColor: `${colors.accent}44` },
            ]}
          >
            <SlidersHorizontal size={12} color={colors.accent} />
            <Text style={{ color: colors.accent, fontSize: 11.5, fontWeight: "800" }}>
              Configurar
            </Text>
          </Pressable>
        </View>

        {homeError ? (
          <View
            style={[
              styles.banner,
              { backgroundColor: `${colors.danger}16`, borderColor: `${colors.danger}55`, marginBottom: 10 },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 12, fontWeight: "700", flex: 1 }}>
              {homeError}
            </Text>
          </View>
        ) : null}

        {homeBusy && !homePreview ? (
          <View style={{ paddingVertical: 28, alignItems: "center", gap: 10 }}>
            <ActivityIndicator color={colors.accent} />
            <Text style={{ color: colors.inkSecondary, fontSize: 12 }}>
              Preparando equivalentes calistênicos para hoje...
            </Text>
          </View>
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
                  {sw.setsCount} × {sw.repsTarget} · {formatSeconds(sw.restSeconds)} ·{" "}
                  {formatTargetMuscle(sw.targetMuscle)}
                </Text>
              </View>
            ))}
            <Pressable
              onPress={handleConfirmHomeMode}
              disabled={homeBusy}
              style={[
                styles.primaryBtn,
                { backgroundColor: colors.accent, opacity: homeBusy ? 0.65 : 1 },
              ]}
            >
              {homeBusy ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                  Ativar treino em casa hoje
                </Text>
              )}
            </Pressable>
          </View>
        ) : null}
      </AppSheetModal>

      {/* Modal Trocar ou Montar Treino de Hoje */}
      <AppSheetModal
        visible={swapModalOpen}
        onClose={() => {
          if (!applyingAction) setSwapModalOpen(false);
        }}
        title="Trocar ou montar treino de hoje"
        subtitle="Escolha um treino das suas rotinas ou gere um sob medida"
      >
        <View style={{ gap: 12 }}>
          {swapError ? (
            <View
              style={[
                styles.banner,
                { backgroundColor: `${colors.danger}16`, borderColor: `${colors.danger}55` },
              ]}
            >
              <Text style={{ color: colors.danger, fontSize: 12, fontWeight: "700", flex: 1 }}>
                {swapError}
              </Text>
            </View>
          ) : null}

          <View
            style={[
              styles.customCard,
              { backgroundColor: colors.accentSoft, borderColor: colors.accent },
            ]}
          >
            <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
              <Dumbbell size={18} color={colors.accent} />
              <View style={{ flex: 1 }}>
                <Text style={{ color: colors.ink, fontWeight: "800", fontSize: 14 }}>
                  Treino personalizado
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                  Montado para hoje conforme sua semana, recuperação e grupos pendentes.
                </Text>
              </View>
            </View>

            <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between", marginTop: 6 }}>
              <View style={{ flex: 1, paddingRight: 8 }}>
                <Text style={{ color: colors.ink, fontSize: 12.5, fontWeight: "700" }}>
                  Treinar em casa
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                  {summarizeHomeGearShort(user?.homeEquipment)}
                </Text>
              </View>
              <Switch
                value={customHomeOnly}
                onValueChange={setCustomHomeOnly}
                trackColor={{ false: colors.border, true: colors.accent }}
                thumbColor="#FFFFFF"
              />
            </View>

            <Pressable
              onPress={handleCreateCustomDay}
              disabled={Boolean(applyingAction)}
              style={[
                styles.primaryBtn,
                {
                  backgroundColor: colors.accent,
                  height: 44,
                  marginTop: 6,
                  opacity: applyingAction ? 0.65 : 1,
                },
              ]}
            >
              {applyingAction === "CUSTOM" ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 13 }}>
                  Gerar e aplicar treino personalizado
                </Text>
              )}
            </Pressable>
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted, marginTop: 4 }]}>
            TREINOS JÁ EXISTENTES NAS SUAS ROTINAS
          </Text>

          {loadingSplits && allSplits.length === 0 ? (
            <View style={{ paddingVertical: 18, alignItems: "center", gap: 8 }}>
              <ActivityIndicator color={colors.accent} />
              <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                Carregando suas rotinas...
              </Text>
            </View>
          ) : allSplits.length === 0 ? (
            <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
              Nenhuma rotina com treinos cadastrados ainda.
            </Text>
          ) : (
            allSplits.map((sp) => (
              <View key={sp.id} style={{ gap: 6 }}>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, fontWeight: "800" }}>
                  {sp.name} {sp.active ? "(Ativa)" : ""}
                </Text>
                {sp.days
                  .filter((d) => !d.restDay && d.items.length > 0)
                  .map((day) => {
                    const isThisBusy = applyingAction === day.id;
                    return (
                      <Pressable
                        key={day.id}
                        onPress={() => handleApplyExistingDay(day.id)}
                        disabled={Boolean(applyingAction)}
                        style={({ pressed }) => [
                          styles.existingDayRow,
                          {
                            backgroundColor: colors.canvas,
                            borderColor: isThisBusy ? colors.accent : colors.border,
                            opacity: pressed ? 0.75 : applyingAction && !isThisBusy ? 0.5 : 1,
                          },
                        ]}
                      >
                        <View style={{ flex: 1 }}>
                          <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                            {day.name}
                          </Text>
                          <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                            {day.items.length} exercícios
                          </Text>
                        </View>
                        {isThisBusy ? (
                          <ActivityIndicator size="small" color={colors.accent} />
                        ) : (
                          <ChevronRight size={16} color={colors.inkMuted} />
                        )}
                      </Pressable>
                    );
                  })}
              </View>
            ))
          )}
        </View>
      </AppSheetModal>

      {/* Celebração de Treino Concluído */}
      <AppSheetModal
        visible={celebrationOpen}
        onClose={() => setCelebrationOpen(false)}
        title="Treino concluído"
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
            {workout?.currentStreakDays ?? 1} dias de sequência
          </Text>
          <Text style={{ color: colors.inkSecondary, fontSize: 13, textAlign: "center" }}>
            {completedSetsCount} séries registradas ·{" "}
            {formatVolume(workout?.totalVolumeLifted ?? 0, weightUnit)} levantados
          </Text>
          <Pressable
            onPress={() => {
              setCelebrationOpen(false);
              setTimeout(() => setShareOpen(true), 80);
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
        message="O treino ficará marcado como pulado no calendário. Você ainda pode treinar outro dia sem perder sua sequência por apenas 1 falta."
        confirmLabel="Pular"
        destructive
        onConfirm={handleSkipWorkout}
        onCancel={() => setSkipConfirmOpen(false)}
      />

      {workout && shareOpen ? (
        <WorkoutShareCardModal
          visible={shareOpen}
          onClose={() => setShareOpen(false)}
          athleteName={user?.fullName || "Atleta Fitraa"}
          avatarUrl={user?.avatarUrl ?? null}
          workoutTitle={workout.splitDayName || "Treino Concluído"}
          dateIso={workout.date}
          streakDays={workout.currentStreakDays ?? 1}
          exercisesCount={workout.items.length}
          setsCompleted={completedSetsCount}
          totalVolume={workout.totalVolumeLifted ?? 0}
          durationMinutes={workout.durationMinutes ?? 45}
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
    paddingVertical: 10,
    borderBottomWidth: StyleSheet.hairlineWidth,
  },
  streakChip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 9,
    paddingVertical: 5,
    borderRadius: 12,
  },
  iconCircle: {
    width: 36,
    height: 36,
    borderRadius: 18,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: {
    paddingHorizontal: 14,
    paddingTop: 14,
    paddingBottom: 34,
    gap: 12,
  },
  dateRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 8,
  },
  dateLeft: {
    flex: 1,
    borderLeftWidth: 3,
    paddingLeft: 10,
  },
  eyebrow: {
    fontSize: 12.5,
    fontWeight: "700",
  },
  dateTitle: {
    fontSize: 17,
    fontWeight: "900",
    marginTop: 2,
  },
  dateArrows: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
  },
  arrowBtn: {
    width: 34,
    height: 34,
    borderRadius: 11,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  todayPill: {
    height: 34,
    paddingHorizontal: 11,
    borderRadius: 11,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  banner: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  emptyCard: {
    borderRadius: 20,
    borderWidth: 1,
    padding: 24,
    alignItems: "center",
    gap: 10,
  },
  summaryCard: {
    borderRadius: 20,
    borderWidth: 1,
    padding: 15,
    gap: 10,
  },
  summaryTop: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 10,
  },
  sharePill: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 11,
    paddingVertical: 7,
  },
  quickActionRow: {
    flexDirection: "row",
    gap: 8,
  },
  actionChip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  progressTrack: {
    height: 6,
    borderRadius: 3,
    overflow: "hidden",
  },
  progressFill: {
    height: "100%",
    borderRadius: 3,
  },
  coachBanner: {
    borderRadius: 16,
    borderWidth: 1,
    padding: 13,
  },
  exCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    borderRadius: 20,
    borderWidth: 1,
    padding: 12,
  },
  physioTag: {
    alignSelf: "flex-start",
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 7,
    paddingVertical: 2.5,
    borderRadius: 999,
    marginBottom: 1,
  },
  homeGearBanner: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    borderRadius: 14,
    borderWidth: 1,
    padding: 11,
    marginBottom: 12,
  },
  homeGearBtn: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    borderRadius: 999,
    borderWidth: 1,
    paddingHorizontal: 10,
    paddingVertical: 6,
  },
  exLeftPress: {
    flex: 1,
    flexDirection: "row",
    alignItems: "center",
    gap: 11,
  },
  techPill: {
    borderRadius: 8,
    borderWidth: 1,
    paddingHorizontal: 7,
    paddingVertical: 2.5,
  },
  exRightCol: {
    alignItems: "flex-end",
    justifyContent: "space-between",
    gap: 8,
  },
  countBadge: {
    paddingHorizontal: 9,
    paddingVertical: 3,
    borderRadius: 10,
    borderWidth: 1,
  },
  iniciarBtn: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 5,
    paddingHorizontal: 13,
    minHeight: 35,
    borderRadius: 11,
  },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingHorizontal: 16,
  },
  secondaryBtn: {
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingHorizontal: 14,
  },
  coachDetailCard: {
    borderRadius: 16,
    borderWidth: 1,
    padding: 13,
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
    paddingHorizontal: 10,
    textAlign: "center",
    fontSize: 15,
    fontWeight: "800",
  },
  micro: {
    fontSize: 11.5,
    fontWeight: "700",
  },
  loggedRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  swapRow: {
    borderRadius: 13,
    borderWidth: 1,
    padding: 12,
    gap: 2,
  },
  customCard: {
    borderRadius: 16,
    borderWidth: 1,
    padding: 14,
    gap: 6,
  },
  existingDayRow: {
    flexDirection: "row",
    alignItems: "center",
    borderRadius: 13,
    borderWidth: 1,
    paddingHorizontal: 13,
    paddingVertical: 12,
  },
  trophyBadge: {
    width: 66,
    height: 66,
    borderRadius: 33,
    borderWidth: 1.5,
    alignItems: "center",
    justifyContent: "center",
  },
});
