import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  ActivityIndicator,
  FlatList,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from "react-native";
import { ScrollView } from "react-native-gesture-handler";
import { SafeAreaView } from "react-native-safe-area-context";
import { useLocalSearchParams, useRouter } from "expo-router";
import {
  Activity,
  ArrowLeft,
  Check,
  Dumbbell,
  Edit3,
  Flame,
  GripVertical,
  Lightbulb,
  Plus,
  Search,
  Trash2,
  Trophy,
  X,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { ExerciseGif } from "../src/components/ExerciseGif";
import { ExerciseInfoModal } from "../src/components/ExerciseInfoModal";
import {
  DraggableCardSurface,
  ReorderableExerciseList,
} from "../src/components/ReorderableExerciseList";
import { exercisesApi, splitsApi } from "../src/lib/endpoints";
import {
  analyzeManualDayCoaching,
  classifyExerciseSpec,
  GRANULAR_MUSCLE_FILTERS,
  resolveItemRoleClient,
  SPORTS_BY_CODE,
  type ExerciseRoleTone,
  type GranularMuscleFilterKey,
} from "../src/lib/exerciseIntelligence";
import {
  getLocalSplitDetail,
  markLocalWindowDirty,
  upsertLocalSplitDetail,
} from "../src/lib/localWorkoutStore";
import {
  searchLocalCatalog,
  subscribeCatalogReady,
  syncLocalCatalogIfNeeded,
} from "../src/lib/localCatalog";
import {
  COMMON_TECHNIQUES,
  formatEquipment,
  formatSeconds,
  formatTechniqueShort,
  formatWeekdayLong,
  formatWeekdayShort,
  type ThemePalette,
} from "../src/lib/format";
import {
  getCached,
  getCachedSync,
  invalidateCachePrefix,
  isCacheFresh,
  setCached,
} from "../src/lib/sqliteCache";
import { fitraaNative } from "../src/lib/nativeBridge";
import type {
  ExerciseSummary,
  SplitDayView,
  TrainingTechnique,
  WorkoutItemRole,
  WorkoutItemView,
  WorkoutSplitDetailView,
} from "../src/lib/types";

type EditorScreenMode = "DAYS" | "PICKER" | "ITEM_FORM";

const EQUIPMENT_FILTERS: { key: string; label: string }[] = [
  { key: "", label: "Qualquer equip." },
  { key: "barbell", label: "Barra" },
  { key: "dumbbell", label: "Halteres" },
  { key: "cable", label: "Polia" },
  { key: "leverage machine", label: "Máquina" },
  { key: "smith machine", label: "Smith" },
  { key: "body weight", label: "Peso corporal" },
  { key: "band", label: "Elástico" },
];

const ITEM_ROLE_OPTIONS: {
  key: WorkoutItemRole;
  label: string;
  desc: string;
}[] = [
  {
    key: "MAIN",
    label: "Principal",
    desc: "Série de trabalho do treino",
  },
  {
    key: "WARMUP",
    label: "Aquecimento",
    desc: "Preparo leve antes das cargas",
  },
  {
    key: "MOBILITY",
    label: "Mobilidade",
    desc: "Amplitude e saúde articular",
  },
];

function resolveRoleBadgePalette(tone: ExerciseRoleTone, colors: ThemePalette) {
  switch (tone) {
    case "mobility":
      return { bg: `${colors.success}1C`, border: `${colors.success}55`, fg: colors.success };
    case "athlete":
      return { bg: `${colors.warning}1E`, border: `${colors.warning}55`, fg: colors.warning };
    case "stability":
      return { bg: "#0EA5E91E", border: "#0EA5E955", fg: "#0EA5E9" };
    case "strength":
      return { bg: colors.accentSoft, border: `${colors.accent}55`, fg: colors.accent };
    case "cardio":
      return { bg: "#EC48991E", border: "#EC489955", fg: "#EC4899" };
    default:
      return { bg: colors.surfaceAlt, border: colors.border, fg: colors.inkSecondary };
  }
}

interface PickerExerciseRowProps {
  ex: ExerciseSummary;
  userSportsSet: Set<string>;
  colors: ThemePalette;
  onSelect: (ex: ExerciseSummary) => void;
}

const PickerExerciseRow = React.memo(function PickerExerciseRow({
  ex,
  userSportsSet,
  colors,
  onSelect,
}: PickerExerciseRowProps) {
  const spec = classifyExerciseSpec(ex);
  const pal = resolveRoleBadgePalette(spec.roleTone, colors);
  const matchedUserSportCode =
    userSportsSet.size > 0
      ? spec.sportCodes.find((c) => userSportsSet.has(c))
      : undefined;
  const matchedSportShort = matchedUserSportCode
    ? SPORTS_BY_CODE[matchedUserSportCode]?.shortName
    : null;

  return (
    <Pressable
      onPress={() => onSelect(ex)}
      style={[
        styles.exRow,
        {
          backgroundColor: colors.card,
          borderColor: matchedSportShort
            ? `${colors.accent}55`
            : spec.isRealMobility
              ? `${colors.success}44`
              : colors.border,
        },
      ]}
    >
      <ExerciseGif externalId={ex.externalId} mediaUrl={ex.mediaUrl} size={54} />
      <View style={{ flex: 1, gap: 4 }}>
        <Text
          style={{ color: colors.ink, fontSize: 13.5, fontWeight: "800" }}
          numberOfLines={2}
        >
          {ex.namePt}
        </Text>
        <Text style={{ color: colors.inkMuted, fontSize: 11.5 }} numberOfLines={1}>
          {spec.granularGroupLabel} · {formatEquipment(ex.equipment)}
        </Text>

        {/* Especificações visuais: tipo + para que é bom + esporte */}
        <View style={styles.specPillRow}>
          <View
            style={[
              styles.specPill,
              { backgroundColor: pal.bg, borderColor: pal.border },
            ]}
          >
            <Text style={{ color: pal.fg, fontSize: 10, fontWeight: "800" }}>
              {spec.roleBadgeLabel}
            </Text>
          </View>
          {matchedSportShort ? (
            <View
              style={[
                styles.specPill,
                {
                  backgroundColor: colors.accentSoft,
                  borderColor: `${colors.accent}55`,
                },
              ]}
            >
              <Text
                style={{
                  color: colors.accent,
                  fontSize: 10,
                  fontWeight: "800",
                }}
              >
                ★ {matchedSportShort}
              </Text>
            </View>
          ) : null}
          {spec.benefitHints.slice(0, 2).map((hint, idx) => (
            <View
              key={idx}
              style={[
                styles.specPill,
                {
                  backgroundColor: colors.canvas,
                  borderColor: colors.border,
                },
              ]}
            >
              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 10,
                  fontWeight: "700",
                }}
              >
                {hint}
              </Text>
            </View>
          ))}
        </View>
      </View>
      <Plus size={18} color={colors.accent} />
    </Pressable>
  );
});

export default function RoutineEditorScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ splitId?: string }>();
  const { user } = useAuth();
  const { colors, hapticsEnabled } = useTheme();
  const splitId = typeof params.splitId === "string" ? params.splitId : "";

  const userSports = useMemo(() => user?.practicedSports ?? [], [user?.practicedSports]);
  const userSportsSet = useMemo(
    () => new Set(userSports.map((s) => s.toUpperCase())),
    [userSports]
  );

  const [split, setSplit] = useState<WorkoutSplitDetailView | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [mode, setMode] = useState<EditorScreenMode>("DAYS");
  const [selectedDow, setSelectedDow] = useState<number>(1);
  const [dayNameDraft, setDayNameDraft] = useState("");
  const [dayRestDraft, setDayRestDraft] = useState(false);

  // Catálogo completo (1.342+ exercícios incluindo mobilidades reais) com filtros musculares granulares
  const [exSearch, setExSearch] = useState("");
  const [exMuscleFilter, setExMuscleFilter] = useState<GranularMuscleFilterKey>("");
  const [exEquipment, setExEquipment] = useState("");
  const [exResults, setExResults] = useState<ExerciseSummary[]>([]);
  const [exPage, setExPage] = useState(0);
  const [exTotal, setExTotal] = useState(0);
  const [exHasNext, setExHasNext] = useState(false);
  const [exSearching, setExSearching] = useState(false);
  const [exLoadingMore, setExLoadingMore] = useState(false);
  const [catalogTick, setCatalogTick] = useState(0);

  // Formulário de item (agora com classificação manual Principal / Aquecimento / Mobilidade!)
  const [selectedExercise, setSelectedExercise] = useState<ExerciseSummary | null>(null);
  const [editingItem, setEditingItem] = useState<WorkoutItemView | null>(null);
  const [infoItem, setInfoItem] = useState<WorkoutItemView | null>(null);
  const [isDraggingOrder, setIsDraggingOrder] = useState(false);
  const [itemRoleDraft, setItemRoleDraft] = useState<WorkoutItemRole>("MAIN");
  const [setsDraft, setSetsDraft] = useState("3");
  const [repsDraft, setRepsDraft] = useState("8-12");
  const [restDraft, setRestDraft] = useState("90");
  const [techDraft, setTechDraft] = useState<TrainingTechnique>("STRAIGHT_SETS");
  const [cadenceDraft, setCadenceDraft] = useState("");
  const [notesDraft, setNotesDraft] = useState("");

  const muscleFilterChips = useMemo(() => {
    if (userSports.length === 0) {
      return GRANULAR_MUSCLE_FILTERS;
    }
    const firstSportName =
      SPORTS_BY_CODE[userSports[0].toUpperCase()]?.shortName ?? "Meu Esporte";
    return [
      GRANULAR_MUSCLE_FILTERS[0],
      { key: "MY_SPORT" as GranularMuscleFilterKey, label: `★ ${firstSportName}` },
      ...GRANULAR_MUSCLE_FILTERS.slice(1),
    ];
  }, [userSports]);

  const roleBadgePalette = useCallback(
    (tone: ExerciseRoleTone) => resolveRoleBadgePalette(tone, colors),
    [colors]
  );

  // Pré-aquece o catálogo local assim que o editor abre (antes mesmo de tocar em "Adicionar exercício")
  useEffect(() => {
    void syncLocalCatalogIfNeeded(false);
    return subscribeCatalogReady(() => {
      setCatalogTick((t) => t + 1);
    });
  }, []);

  const syncDraftForDay = useCallback(
    (detail: WorkoutSplitDetailView, dow: number) => {
      const found = detail.days.find((d) => d.dayOfWeek === dow);
      setDayNameDraft(found?.name ?? formatWeekdayLong(dow));
      setDayRestDraft(found ? found.restDay : true);
    },
    []
  );

  const loadSplit = useCallback(async () => {
    if (!splitId) {
      setError("Rotina não informada.");
      setLoading(false);
      return;
    }
    setError(null);
    const cacheKey = `split_detail_${splitId}`;
    const syncHit = getCachedSync<WorkoutSplitDetailView>(cacheKey);
    let hadLocal = Boolean(syncHit);
    if (syncHit) {
      setSplit(syncHit);
      const firstT = syncHit.days.find((d) => !d.restDay) ?? syncHit.days[0];
      const initDow = firstT?.dayOfWeek ?? 1;
      setSelectedDow(initDow);
      syncDraftForDay(syncHit, initDow);
      setLoading(false);
    } else {
      const diskHit =
        (await getLocalSplitDetail(splitId)) ??
        (await getCached<WorkoutSplitDetailView>(cacheKey));
      if (diskHit) {
        hadLocal = true;
        setSplit(diskHit);
        const firstT = diskHit.days.find((d) => !d.restDay) ?? diskHit.days[0];
        const initDow = firstT?.dayOfWeek ?? 1;
        setSelectedDow(initDow);
        syncDraftForDay(diskHit, initDow);
        setLoading(false);
      }
    }
    if (hadLocal && isCacheFresh(cacheKey, 60_000)) {
      return;
    }
    try {
      const detail = await splitsApi.getById(splitId);
      setSplit(detail);
      await setCached(cacheKey, detail);
      if (!hadLocal) {
        const firstTraining = detail.days.find((d) => !d.restDay) ?? detail.days[0];
        const initialDow = firstTraining?.dayOfWeek ?? 1;
        setSelectedDow(initialDow);
        syncDraftForDay(detail, initialDow);
      }
    } catch (err) {
      if (!hadLocal) {
        setError(err instanceof Error ? err.message : "Erro ao carregar rotina.");
      }
    } finally {
      setLoading(false);
    }
  }, [splitId, syncDraftForDay]);

  useEffect(() => {
    void loadSplit();
  }, [loadSplit]);

  // Busca instantânea (~2–4ms) no catálogo local SQLite v5 indexado
  useEffect(() => {
    if (mode !== "PICKER") return;
    let active = true;
    const timer = setTimeout(async () => {
      const localPage = await searchLocalCatalog({
        name: exSearch.trim() || undefined,
        granularGroup: exMuscleFilter || undefined,
        userSports,
        equipment: exEquipment || undefined,
        size: 50,
        page: 0,
      });
      if (localPage && active) {
        setExResults(localPage.content);
        setExPage(0);
        setExTotal(localPage.totalElements);
        setExHasNext(localPage.hasNext);
        setExSearching(false);
        return;
      }

      void syncLocalCatalogIfNeeded(false);
      if (active) setExSearching(true);
      try {
        const remoteTarget =
          exMuscleFilter && exMuscleFilter !== "MY_SPORT"
            ? exMuscleFilter
            : undefined;
        const page = await exercisesApi.search({
          name: exSearch.trim() || undefined,
          targetMuscle: remoteTarget,
          equipment: exEquipment || undefined,
          size: 30,
          page: 0,
        });
        if (active) {
          setExResults(page.content);
          setExPage(0);
          setExTotal(page.totalElements);
          setExHasNext(page.hasNext);
        }
      } catch {
        if (active) {
          setExResults([]);
          setExTotal(0);
          setExHasNext(false);
        }
      } finally {
        if (active) setExSearching(false);
      }
    }, 35);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [mode, exSearch, exMuscleFilter, exEquipment, userSports, catalogTick]);

  const handleLoadMoreExercises = async () => {
    if (exLoadingMore || !exHasNext) return;
    const nextPage = exPage + 1;
    setExLoadingMore(true);
    try {
      const remoteTarget =
        exMuscleFilter && exMuscleFilter !== "MY_SPORT"
          ? exMuscleFilter
          : undefined;
      const page =
        (await searchLocalCatalog({
          name: exSearch.trim() || undefined,
          granularGroup: exMuscleFilter || undefined,
          userSports,
          equipment: exEquipment || undefined,
          size: 50,
          page: nextPage,
        })) ??
        (await exercisesApi.search({
          name: exSearch.trim() || undefined,
          targetMuscle: remoteTarget,
          equipment: exEquipment || undefined,
          size: 30,
          page: nextPage,
        }));
      setExResults((prev) => {
        const seen = new Set(prev.map((e) => e.id));
        return [...prev, ...page.content.filter((e) => !seen.has(e.id))];
      });
      setExPage(nextPage);
      setExTotal(page.totalElements);
      setExHasNext(page.hasNext);
    } finally {
      setExLoadingMore(false);
    }
  };

  const activeDay: SplitDayView | null = useMemo(() => {
    if (!split) return null;
    return split.days.find((d) => d.dayOfWeek === selectedDow) ?? null;
  }, [split, selectedDow]);

  const sortedActiveDayItems = useMemo(() => {
    if (!activeDay?.items?.length) return [];
    return activeDay.items
      .slice()
      .sort((a, b) => a.orderIndex - b.orderIndex);
  }, [activeDay]);

  const dayCoaching = useMemo(
    () => analyzeManualDayCoaching(sortedActiveDayItems, userSports, user?.sportFocus),
    [sortedActiveDayItems, userSports, user?.sportFocus]
  );

  const openEditItem = useCallback((it: WorkoutItemView) => {
    setEditingItem(it);
    setSelectedExercise(null);
    setItemRoleDraft(resolveItemRoleClient(it));
    setSetsDraft(String(it.setsCount));
    setRepsDraft(it.repsTarget);
    setRestDraft(String(it.restSeconds));
    setTechDraft(it.trainingTechnique);
    setCadenceDraft(it.cadence || "");
    setNotesDraft(it.notes || "");
    setMode("ITEM_FORM");
  }, []);

  const handleSelectRoleInForm = (nextRole: WorkoutItemRole) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    setItemRoleDraft(nextRole);
    // Smart presets only when creating a new item (never overwrite existing customized sets unexpectedly)
    if (!editingItem) {
      if (nextRole === "MOBILITY") {
        setSetsDraft("2");
        setRepsDraft("30s");
        setRestDraft("30");
        setTechDraft("STRAIGHT_SETS");
      } else if (nextRole === "WARMUP") {
        setSetsDraft("2");
        setRepsDraft("12-15");
        setRestDraft("30");
        setTechDraft("STRAIGHT_SETS");
      } else {
        setSetsDraft("3");
        setRepsDraft("8-12");
        setRestDraft("90");
      }
    }
  };

  const selectDow = (dow: number) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    setSelectedDow(dow);
    setNotice(null);
    setError(null);
    if (split) syncDraftForDay(split, dow);
  };

  const invalidateWorkoutCaches = async () => {
    markLocalWindowDirty();
    await Promise.all([
      invalidateCachePrefix("workout_day_"),
      invalidateCachePrefix("calendar_"),
      invalidateCachePrefix("splits_"),
      invalidateCachePrefix("athlete_intel"),
    ]);
  };

  const handleSaveDayMeta = async (overrideRest?: boolean) => {
    if (!split) return;
    const nextRest = overrideRest !== undefined ? overrideRest : dayRestDraft;
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      await splitsApi.upsertDay(split.id, selectedDow, {
        name:
          dayNameDraft.trim() ||
          (nextRest ? "Descanso" : `Treino ${formatWeekdayShort(selectedDow)}`),
        restDay: nextRest,
      });
      const updated = await splitsApi.getById(split.id);
      setSplit(updated);
      syncDraftForDay(updated, selectedDow);
      await invalidateWorkoutCaches();
      await upsertLocalSplitDetail(updated);
      await setCached(`split_detail_${split.id}`, updated);
      if (hapticsEnabled) fitraaNative.vibrate("tap");
      setNotice(nextRest ? "Dia marcado como descanso." : "Dia de treino atualizado.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao salvar dia.");
    } finally {
      setBusy(false);
    }
  };

  const handleOpenPicker = async (initialFilter: GranularMuscleFilterKey = "") => {
    if (!split) return;
    setError(null);
    setNotice(null);
    if (!activeDay || activeDay.restDay) {
      setBusy(true);
      try {
        await splitsApi.upsertDay(split.id, selectedDow, {
          name:
            dayNameDraft.trim() && dayNameDraft.trim().toLowerCase() !== "descanso"
              ? dayNameDraft.trim()
              : `Treino ${formatWeekdayShort(selectedDow)}`,
          restDay: false,
        });
        const updated = await splitsApi.getById(split.id);
        setSplit(updated);
        syncDraftForDay(updated, selectedDow);
      } catch (err) {
        setError(err instanceof Error ? err.message : "Erro ao preparar o dia.");
        setBusy(false);
        return;
      } finally {
        setBusy(false);
      }
    }
    setExSearch("");
    setExMuscleFilter(initialFilter);
    setExEquipment("");
    setMode("PICKER");
  };

  const handleSaveItem = async () => {
    if (!split || !activeDay) return;
    const exerciseId = editingItem?.exerciseId ?? selectedExercise?.id;
    if (!exerciseId) return;
    setBusy(true);
    setError(null);
    try {
      const payload = {
        exerciseId,
        setMode: "STANDARD" as const,
        trainingTechnique: techDraft,
        itemRole: itemRoleDraft,
        cadence: cadenceDraft.trim() || null,
        setsCount: Math.max(1, Math.min(20, parseInt(setsDraft, 10) || 3)),
        repsTarget: repsDraft.trim() || "8-12",
        restSeconds: Math.max(15, Math.min(600, parseInt(restDraft, 10) || 90)),
        notes: notesDraft.trim() || null,
      };
      if (editingItem) {
        await splitsApi.updateItem(split.id, activeDay.id, editingItem.id, payload);
      } else {
        await splitsApi.addItem(split.id, activeDay.id, payload);
      }
      const updated = await splitsApi.getById(split.id);
      setSplit(updated);
      setEditingItem(null);
      setSelectedExercise(null);
      setMode("DAYS");
      await invalidateWorkoutCaches();
      await upsertLocalSplitDetail(updated);
      await setCached(`split_detail_${split.id}`, updated);
      if (hapticsEnabled) fitraaNative.vibrate("tap");
      setNotice(
        editingItem
          ? "Exercício atualizado."
          : itemRoleDraft === "MOBILITY"
            ? "Mobilidade adicionada ao treino."
            : itemRoleDraft === "WARMUP"
              ? "Aquecimento adicionado ao treino."
              : "Exercício adicionado ao dia."
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao salvar exercício.");
    } finally {
      setBusy(false);
    }
  };

  const handleDeleteItem = async (itemId: string) => {
    if (!split || !activeDay) return;
    setBusy(true);
    setError(null);
    try {
      await splitsApi.deleteItem(split.id, activeDay.id, itemId);
      const updated = await splitsApi.getById(split.id);
      setSplit(updated);
      await invalidateWorkoutCaches();
      await upsertLocalSplitDetail(updated);
      await setCached(`split_detail_${split.id}`, updated);
      if (hapticsEnabled) fitraaNative.vibrate("tick");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao remover exercício.");
    } finally {
      setBusy(false);
    }
  };

  const handleReorderDayItems = useCallback(
    async (reordered: WorkoutItemView[]) => {
      if (!split || !activeDay) return;
      const prevSplit = split;
      const nextItems = reordered.map((it, idx) => ({ ...it, orderIndex: idx }));
      const optimistic: WorkoutSplitDetailView = {
        ...split,
        days: split.days.map((d) =>
          d.id === activeDay.id ? { ...d, items: nextItems } : d
        ),
      };
      setSplit(optimistic);
      await upsertLocalSplitDetail(optimistic);
      await setCached(`split_detail_${split.id}`, optimistic);
      try {
        await splitsApi.reorderItems(
          split.id,
          activeDay.id,
          nextItems.map((i) => i.id)
        );
        await invalidateWorkoutCaches();
      } catch (err) {
        setSplit(prevSplit);
        await setCached(`split_detail_${split.id}`, prevSplit);
        setError(
          err instanceof Error
            ? err.message
            : "Não foi possível salvar a nova ordem dos exercícios."
        );
      }
    },
    [split, activeDay]
  );

  const handleHeaderBack = () => {
    if (mode === "ITEM_FORM") {
      setMode(editingItem ? "DAYS" : "PICKER");
      return;
    }
    if (mode === "PICKER") {
      setMode("DAYS");
      return;
    }
    router.back();
  };

  const headerTitle =
    mode === "PICKER"
      ? "Escolher exercício"
      : mode === "ITEM_FORM"
        ? editingItem?.exercise?.namePt || selectedExercise?.namePt || "Configurar exercício"
        : split?.name || "Editar rotina";

  const handleSelectPickerExercise = useCallback(
    (ex: ExerciseSummary) => {
      if (hapticsEnabled) fitraaNative.vibrate("tick");
      const spec = classifyExerciseSpec(ex);
      setEditingItem(null);
      setSelectedExercise(ex);
      const autoRole: WorkoutItemRole =
        exMuscleFilter === "MOBILITY" || spec.isRealMobility
          ? "MOBILITY"
          : exMuscleFilter === "WARMUP"
            ? "WARMUP"
            : "MAIN";
      setItemRoleDraft(autoRole);
      setSetsDraft(autoRole === "MAIN" ? "3" : "2");
      setRepsDraft(
        autoRole === "MOBILITY"
          ? "30s"
          : autoRole === "WARMUP"
            ? "12-15"
            : "8-12"
      );
      setRestDraft(autoRole === "MAIN" ? "90" : "30");
      setTechDraft("STRAIGHT_SETS");
      setCadenceDraft("");
      setNotesDraft("");
      setMode("ITEM_FORM");
    },
    [hapticsEnabled, exMuscleFilter]
  );

  const renderPickerItem = useCallback(
    ({ item: ex }: { item: ExerciseSummary }) => (
      <PickerExerciseRow
        ex={ex}
        userSportsSet={userSportsSet}
        colors={colors}
        onSelect={handleSelectPickerExercise}
      />
    ),
    [userSportsSet, colors, handleSelectPickerExercise]
  );

  const formExerciseSpec = useMemo(
    () => classifyExerciseSpec(editingItem?.exercise ?? selectedExercise),
    [editingItem?.exercise, selectedExercise]
  );

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
        <Pressable
          onPress={handleHeaderBack}
          style={[
            styles.iconBtn,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <ArrowLeft size={18} color={colors.ink} />
        </Pressable>
        <Text style={[styles.topTitle, { color: colors.ink }]} numberOfLines={1}>
          {headerTitle}
        </Text>
        <View style={{ width: 40 }} />
      </View>

      {loading ? (
        <View style={{ flex: 1, justifyContent: "center", alignItems: "center" }}>
          <ActivityIndicator size="large" color={colors.accent} />
        </View>
      ) : mode === "PICKER" ? (
        /* Base de 1.340+ exercícios com abas musculares específicas e tags visuais para leigos e atletas */
        <FlatList
          data={exResults}
          keyExtractor={(item) => item.id}
          contentContainerStyle={styles.scroll}
          showsVerticalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
          initialNumToRender={12}
          maxToRenderPerBatch={14}
          windowSize={7}
          removeClippedSubviews
          onEndReached={() => {
            if (exHasNext && !exLoadingMore) void handleLoadMoreExercises();
          }}
          onEndReachedThreshold={0.45}
          ListHeaderComponent={
            <View style={{ gap: 9, marginBottom: 4 }}>
              <View
                style={[
                  styles.searchWrap,
                  { backgroundColor: colors.surface, borderColor: colors.border },
                ]}
              >
                <Search size={17} color={colors.inkMuted} />
                <TextInput
                  value={exSearch}
                  onChangeText={setExSearch}
                  placeholder="Buscar por nome popular (ex: triceps frances, serrote, mobilidade...)"
                  placeholderTextColor={colors.inkMuted}
                  style={{ flex: 1, color: colors.ink, fontSize: 13.5 }}
                />
                {exSearch.length > 0 ? (
                  <Pressable onPress={() => setExSearch("")}>
                    <X size={16} color={colors.inkMuted} />
                  </Pressable>
                ) : null}
              </View>

              {/* Abas musculares específicas (Bíceps, Tríceps, Antebraço, Ombros, Quadríceps, Posterior, Mobilidade...) */}
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={{ gap: 6, paddingVertical: 2 }}
              >
                {muscleFilterChips.map((f) => {
                  const active = exMuscleFilter === f.key;
                  const isMob = f.key === "MOBILITY";
                  const isSport = f.key === "MY_SPORT";
                  return (
                    <Pressable
                      key={f.key || "all"}
                      onPress={() => {
                        if (hapticsEnabled) fitraaNative.vibrate("tick");
                        setExMuscleFilter(f.key);
                      }}
                      style={[
                        styles.filterChip,
                        {
                          backgroundColor: active
                            ? isMob
                              ? colors.success
                              : colors.accent
                            : isMob
                              ? `${colors.success}14`
                              : isSport
                                ? colors.accentSoft
                                : colors.surface,
                          borderColor: active
                            ? isMob
                              ? colors.success
                              : colors.accent
                            : isMob
                              ? `${colors.success}55`
                              : isSport
                                ? `${colors.accent}55`
                                : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active
                            ? isMob
                              ? "#FFFFFF"
                              : colors.onAccent
                            : isMob
                              ? colors.success
                              : isSport
                                ? colors.accent
                                : colors.inkSecondary,
                          fontSize: 12,
                          fontWeight: "800",
                        }}
                      >
                        {f.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </ScrollView>

              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={{ gap: 6, paddingVertical: 1 }}
              >
                {EQUIPMENT_FILTERS.map((f) => {
                  const active = exEquipment === f.key;
                  return (
                    <Pressable
                      key={f.key || "all_eq"}
                      onPress={() => setExEquipment(f.key)}
                      style={[
                        styles.filterChip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.surface,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.inkMuted,
                          fontSize: 11.5,
                          fontWeight: "700",
                        }}
                      >
                        {f.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </ScrollView>

              {!exSearching ? (
                <Text style={{ color: colors.inkMuted, fontSize: 11.5, fontWeight: "700" }}>
                  Mostrando {exResults.length} de {exTotal} exercícios disponíveis
                </Text>
              ) : null}
            </View>
          }
          ListEmptyComponent={
            exSearching ? (
              <ActivityIndicator color={colors.accent} style={{ padding: 28 }} />
            ) : (
              <Text
                style={{
                  color: colors.inkMuted,
                  fontSize: 13,
                  textAlign: "center",
                  padding: 20,
                }}
              >
                Nenhum exercício encontrado para esse filtro.
              </Text>
            )
          }
          ListFooterComponent={
            exHasNext ? (
              <Pressable
                onPress={handleLoadMoreExercises}
                disabled={exLoadingMore}
                style={[
                  styles.primaryBtn,
                  {
                    backgroundColor: colors.surface,
                    borderWidth: 1,
                    borderColor: colors.accent,
                    marginTop: 4,
                  },
                ]}
              >
                {exLoadingMore ? (
                  <ActivityIndicator size="small" color={colors.accent} />
                ) : (
                  <Text style={{ color: colors.accent, fontWeight: "800", fontSize: 13 }}>
                    Carregar mais exercícios ({exTotal - exResults.length} restantes)
                  </Text>
                )}
              </Pressable>
            ) : null
          }
          renderItem={renderPickerItem}
        />
      ) : (
        <KeyboardAvoidingView
          style={{ flex: 1 }}
          behavior={Platform.OS === "ios" ? "padding" : undefined}
        >
        <ScrollView
          scrollEnabled={!isDraggingOrder}
          contentContainerStyle={styles.scroll}
          showsVerticalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
        >
          {error ? (
            <View
              style={[
                styles.banner,
                { backgroundColor: `${colors.danger}18`, borderColor: `${colors.danger}55` },
              ]}
            >
              <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700", flex: 1 }}>
                {error}
              </Text>
            </View>
          ) : null}

          {notice ? (
            <View
              style={[
                styles.banner,
                { backgroundColor: `${colors.success}18`, borderColor: `${colors.success}55` },
              ]}
            >
              <Text style={{ color: colors.success, fontSize: 13, fontWeight: "700", flex: 1 }}>
                {notice}
              </Text>
            </View>
          ) : null}

          {mode === "DAYS" && split ? (
            <>
              {/* Seletor dos 7 dias da semana */}
              <View style={{ flexDirection: "row", gap: 5 }}>
                {[1, 2, 3, 4, 5, 6, 7].map((dow) => {
                  const dayObj = split.days.find((d) => d.dayOfWeek === dow);
                  const isRest = !dayObj || dayObj.restDay;
                  const active = selectedDow === dow;
                  return (
                    <Pressable
                      key={dow}
                      onPress={() => selectDow(dow)}
                      style={[
                        styles.dowBtn,
                        {
                          backgroundColor: active ? colors.accent : colors.card,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.onAccent : colors.ink,
                          fontSize: 11,
                          fontWeight: "800",
                        }}
                      >
                        {formatWeekdayShort(dow)}
                      </Text>
                      <View
                        style={[
                          styles.dowDot,
                          {
                            backgroundColor: isRest
                              ? active
                                ? "rgba(255,255,255,0.35)"
                                : colors.border
                              : active
                                ? colors.onAccent
                                : colors.accent,
                          },
                        ]}
                      />
                    </Pressable>
                  );
                })}
              </View>

              {/* Configuração do dia selecionado */}
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.eyebrow, { color: colors.accent }]}>
                  {formatWeekdayLong(selectedDow).toUpperCase()}
                </Text>

                <View style={{ flexDirection: "row", gap: 8, alignItems: "center" }}>
                  <TextInput
                    value={dayNameDraft}
                    onChangeText={setDayNameDraft}
                    placeholder="Nome do treino (ex: Peito e Tríceps)"
                    placeholderTextColor={colors.inkMuted}
                    style={[
                      styles.input,
                      {
                        flex: 1,
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                      },
                    ]}
                  />
                  <Pressable
                    onPress={() => void handleSaveDayMeta()}
                    disabled={busy}
                    style={[
                      styles.saveMiniBtn,
                      { backgroundColor: colors.accent, opacity: busy ? 0.6 : 1 },
                    ]}
                  >
                    {busy ? (
                      <ActivityIndicator size="small" color={colors.onAccent} />
                    ) : (
                      <Check size={17} color={colors.onAccent} />
                    )}
                  </Pressable>
                </View>

                <View style={styles.switchRow}>
                  <View style={{ flex: 1 }}>
                    <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                      Classificar como descanso
                    </Text>
                    <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 1 }}>
                      Dias de descanso mantêm sua sequência automaticamente
                    </Text>
                  </View>
                  <Switch
                    value={dayRestDraft}
                    disabled={busy}
                    onValueChange={(v) => {
                      setDayRestDraft(v);
                      void handleSaveDayMeta(v);
                    }}
                    trackColor={{ false: colors.border, true: colors.accent }}
                    thumbColor="#FFFFFF"
                  />
                </View>
              </View>

              {/* Exercícios do dia + Dicas vivas de montagem */}
              {!dayRestDraft ? (
                <View style={{ gap: 10 }}>
                  {/* Ações rápidas: Exercício principal OU Mobilidade/Aquecimento */}
                  <View style={{ flexDirection: "row", gap: 8 }}>
                    <Pressable
                      onPress={() => void handleOpenPicker("")}
                      disabled={busy}
                      style={[
                        styles.primaryBtn,
                        {
                          flex: 1.25,
                          backgroundColor: colors.accent,
                          opacity: busy ? 0.65 : 1,
                        },
                      ]}
                    >
                      <Plus size={16} color={colors.onAccent} />
                      <Text
                        style={{
                          color: colors.onAccent,
                          fontWeight: "800",
                          fontSize: 13.5,
                        }}
                      >
                        Adicionar exercício
                      </Text>
                    </Pressable>

                    <Pressable
                      onPress={() => void handleOpenPicker("MOBILITY")}
                      disabled={busy}
                      style={[
                        styles.primaryBtn,
                        {
                          flex: 1,
                          backgroundColor: `${colors.success}18`,
                          borderWidth: 1,
                          borderColor: `${colors.success}66`,
                          opacity: busy ? 0.65 : 1,
                        },
                      ]}
                    >
                      <Activity size={15} color={colors.success} />
                      <Text
                        style={{
                          color: colors.success,
                          fontWeight: "800",
                          fontSize: 12.5,
                        }}
                      >
                        Mobilidade
                      </Text>
                    </Pressable>
                  </View>

                  {/* Dicas práticas e visuais de montagem do dia */}
                  <View
                    style={[
                      styles.coachingCard,
                      {
                        backgroundColor: colors.surface,
                        borderColor: colors.border,
                      },
                    ]}
                  >
                    <View style={{ flexDirection: "row", alignItems: "center", gap: 7 }}>
                      <Lightbulb size={15} color={colors.accent} />
                      <Text
                        style={{
                          color: colors.ink,
                          fontSize: 13,
                          fontWeight: "800",
                          flex: 1,
                        }}
                      >
                        {dayCoaching.headline}
                      </Text>
                    </View>

                    {dayCoaching.traits.length > 0 ? (
                      <View style={styles.specPillRow}>
                        {dayCoaching.traits.map((trait, idx) => (
                          <View
                            key={idx}
                            style={[
                              styles.specPill,
                              {
                                backgroundColor: colors.accentSoft,
                                borderColor: `${colors.accent}44`,
                              },
                            ]}
                          >
                            <Text
                              style={{
                                color: colors.accent,
                                fontSize: 10.5,
                                fontWeight: "800",
                              }}
                            >
                              {trait}
                            </Text>
                          </View>
                        ))}
                      </View>
                    ) : null}

                    {dayCoaching.tips.map((tip, idx) => (
                      <Text
                        key={idx}
                        style={{
                          color: colors.inkSecondary,
                          fontSize: 12,
                          lineHeight: 17.5,
                        }}
                      >
                        • {tip}
                      </Text>
                    ))}
                  </View>

                  <View
                    style={{
                      flexDirection: "row",
                      justifyContent: "space-between",
                      alignItems: "center",
                      gap: 8,
                    }}
                  >
                    <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                      EXERCÍCIOS DO DIA ({sortedActiveDayItems.length})
                    </Text>
                    {sortedActiveDayItems.length > 0 ? (
                      <Text
                        style={{
                          color: isDraggingOrder ? colors.accent : colors.inkMuted,
                          fontSize: 11,
                          fontWeight: isDraggingOrder ? "800" : "500",
                        }}
                      >
                        {isDraggingOrder
                          ? "Deslize para cima ou para baixo"
                          : sortedActiveDayItems.length > 1
                            ? "Toque p/ detalhes · Segure p/ reordenar"
                            : "Toque p/ detalhes"}
                      </Text>
                    ) : null}
                  </View>

                  {sortedActiveDayItems.length === 0 ? (
                    <View
                      style={[
                        styles.card,
                        {
                          backgroundColor: colors.card,
                          borderColor: colors.border,
                          alignItems: "center",
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: colors.inkSecondary,
                          fontSize: 13,
                          textAlign: "center",
                        }}
                      >
                        Nenhum exercício neste dia ainda. Use os botões acima para
                        adicionar exercícios principais ou mobilidades reais.
                      </Text>
                    </View>
                  ) : (
                    <ReorderableExerciseList
                      items={sortedActiveDayItems}
                      keyExtractor={(it) => it.id}
                      enabled={!busy}
                      gap={10}
                      onDragStateChange={setIsDraggingOrder}
                      onTapItem={(it) => {
                        if (hapticsEnabled) fitraaNative.vibrate("tick");
                        setInfoItem(it);
                      }}
                      onReorderCommit={(next) => void handleReorderDayItems(next)}
                      renderRow={({ item: it, isDragging, cardGesture }) => {
                        const role = resolveItemRoleClient(it);
                        const spec = classifyExerciseSpec(it.exercise);
                        return (
                          <View
                            style={[
                              styles.exRow,
                              {
                                backgroundColor: isDragging
                                  ? colors.surfaceAlt
                                  : colors.card,
                                borderColor: isDragging
                                  ? colors.accent
                                  : role === "MOBILITY"
                                    ? `${colors.success}55`
                                    : role === "WARMUP"
                                      ? `${colors.warning}55`
                                      : colors.border,
                                borderWidth: isDragging ? 1.8 : 1,
                              },
                            ]}
                          >
                            <DraggableCardSurface
                              gesture={cardGesture}
                              style={styles.exMainTap}
                            >
                              {sortedActiveDayItems.length > 1 ? (
                                <GripVertical
                                  size={15}
                                  color={isDragging ? colors.accent : colors.inkMuted}
                                  style={{ opacity: isDragging ? 1 : 0.45 }}
                                />
                              ) : null}
                              <ExerciseGif
                                externalId={it.exercise?.externalId}
                                mediaUrl={it.exercise?.mediaUrl}
                                size={52}
                              />
                              <View style={{ flex: 1, gap: 2 }}>
                                {role !== "MAIN" ? (
                                  <View
                                    style={[
                                      styles.roleMicroBadge,
                                      {
                                        backgroundColor:
                                          role === "MOBILITY"
                                            ? `${colors.success}20`
                                            : `${colors.warning}20`,
                                      },
                                    ]}
                                  >
                                    {role === "MOBILITY" ? (
                                      <Activity size={10} color={colors.success} />
                                    ) : (
                                      <Flame size={10} color={colors.warning} />
                                    )}
                                    <Text
                                      style={{
                                        color:
                                          role === "MOBILITY"
                                            ? colors.success
                                            : colors.warning,
                                        fontSize: 9.5,
                                        fontWeight: "900",
                                      }}
                                    >
                                      {role === "MOBILITY" ? "MOBILIDADE" : "AQUECIMENTO"}
                                    </Text>
                                  </View>
                                ) : null}

                                <Text
                                  style={{
                                    color: colors.ink,
                                    fontSize: 13.8,
                                    fontWeight: "800",
                                  }}
                                  numberOfLines={2}
                                >
                                  {it.exercise?.namePt || "Exercício"}
                                </Text>
                                <Text
                                  style={{
                                    color: colors.inkMuted,
                                    fontSize: 11.5,
                                  }}
                                >
                                  {it.setsCount} × {it.repsTarget} ·{" "}
                                  {formatTechniqueShort(it.trainingTechnique)} ·{" "}
                                  {formatSeconds(it.restSeconds)}
                                </Text>
                                {spec.benefitHints[0] ? (
                                  <Text
                                    style={{
                                      color:
                                        role === "MOBILITY"
                                          ? colors.success
                                          : colors.accent,
                                      fontSize: 10.5,
                                      fontWeight: "700",
                                    }}
                                    numberOfLines={1}
                                  >
                                    {spec.benefitHints[0]}
                                  </Text>
                                ) : null}
                              </View>
                            </DraggableCardSurface>
                            <Pressable
                              onPress={() => openEditItem(it)}
                              hitSlop={10}
                              style={[
                                styles.miniIcon,
                                { backgroundColor: colors.surfaceAlt },
                              ]}
                            >
                              <Edit3 size={15} color={colors.ink} />
                            </Pressable>
                            <Pressable
                              onPress={() => void handleDeleteItem(it.id)}
                              disabled={busy}
                              hitSlop={10}
                              style={[
                                styles.miniIcon,
                                { backgroundColor: `${colors.danger}18` },
                              ]}
                            >
                              <Trash2 size={15} color={colors.danger} />
                            </Pressable>
                          </View>
                        );
                      }}
                    />
                  )}
                </View>
              ) : null}
            </>
          ) : (
            /* Formulário de classificação (Principal / Aquecimento / Mobilidade) + séries/reps/técnica */
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              {/* Resumo visual das especificações do exercício selecionado */}
              <View style={styles.specPillRow}>
                <View
                  style={[
                    styles.specPill,
                    {
                      backgroundColor: roleBadgePalette(formExerciseSpec.roleTone).bg,
                      borderColor: roleBadgePalette(formExerciseSpec.roleTone).border,
                    },
                  ]}
                >
                  <Text
                    style={{
                      color: roleBadgePalette(formExerciseSpec.roleTone).fg,
                      fontSize: 10.5,
                      fontWeight: "800",
                    }}
                  >
                    {formExerciseSpec.roleBadgeLabel} · {formExerciseSpec.granularGroupLabel}
                  </Text>
                </View>
                {formExerciseSpec.benefitHints.map((h, i) => (
                  <View
                    key={i}
                    style={[
                      styles.specPill,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <Text
                      style={{
                        color: colors.inkSecondary,
                        fontSize: 10.5,
                        fontWeight: "700",
                      }}
                    >
                      {h}
                    </Text>
                  </View>
                ))}
              </View>

              {formExerciseSpec.sportCodes.length > 0 ? (
                <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                  <Trophy size={13} color={colors.accent} />
                  <Text style={{ color: colors.inkMuted, fontSize: 11.5 }}>
                    Transferência esportiva:{" "}
                    <Text style={{ color: colors.ink, fontWeight: "700" }}>
                      {formExerciseSpec.sportCodes
                        .map((c) => SPORTS_BY_CODE[c]?.shortName)
                        .filter(Boolean)
                        .join(" · ")}
                    </Text>
                  </Text>
                </View>
              ) : null}

              {/* Classificação manual no treino: Principal / Aquecimento / Mobilidade */}
              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                CLASSIFICAÇÃO NO TREINO
              </Text>
              <View style={{ flexDirection: "row", gap: 7 }}>
                {ITEM_ROLE_OPTIONS.map((opt) => {
                  const active = itemRoleDraft === opt.key;
                  const accentCol =
                    opt.key === "MOBILITY"
                      ? colors.success
                      : opt.key === "WARMUP"
                        ? colors.warning
                        : colors.accent;
                  return (
                    <Pressable
                      key={opt.key}
                      onPress={() => handleSelectRoleInForm(opt.key)}
                      style={[
                        styles.roleOptionBtn,
                        {
                          backgroundColor: active ? `${accentCol}1E` : colors.canvas,
                          borderColor: active ? accentCol : colors.border,
                        },
                      ]}
                    >
                      {opt.key === "MOBILITY" ? (
                        <Activity size={14} color={active ? accentCol : colors.inkMuted} />
                      ) : opt.key === "WARMUP" ? (
                        <Flame size={14} color={active ? accentCol : colors.inkMuted} />
                      ) : (
                        <Dumbbell size={14} color={active ? accentCol : colors.inkMuted} />
                      )}
                      <Text
                        style={{
                          color: active ? accentCol : colors.ink,
                          fontSize: 12,
                          fontWeight: "800",
                        }}
                      >
                        {opt.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <View style={{ flexDirection: "row", gap: 8 }}>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>SÉRIES</Text>
                  <TextInput
                    value={setsDraft}
                    onChangeText={setSetsDraft}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                    {itemRoleDraft === "MOBILITY" ? "REPS OU TEMPO" : "REPETIÇÕES"}
                  </Text>
                  <TextInput
                    value={repsDraft}
                    onChangeText={setRepsDraft}
                    placeholder={itemRoleDraft === "MOBILITY" ? "30s ou 10-12" : "8-12"}
                    placeholderTextColor={colors.inkMuted}
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>DESCANSO (S)</Text>
                  <TextInput
                    value={restDraft}
                    onChangeText={setRestDraft}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
              </View>

              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                CADÊNCIA OPCIONAL (EX: 3-1-1-0)
              </Text>
              <TextInput
                value={cadenceDraft}
                onChangeText={setCadenceDraft}
                placeholder="Ex: 3-1-1-0"
                placeholderTextColor={colors.inkMuted}
                style={[
                  styles.input,
                  { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                ]}
              />

              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                ANOTAÇÃO OPCIONAL
              </Text>
              <TextInput
                value={notesDraft}
                onChangeText={setNotesDraft}
                placeholder={
                  itemRoleDraft === "MOBILITY"
                    ? "Ex: fazer bem lento antes de agachar ou jogar"
                    : itemRoleDraft === "WARMUP"
                      ? "Ex: carga leve só para ativar a articulação"
                      : "Ex: foco em explosão na subida"
                }
                placeholderTextColor={colors.inkMuted}
                style={[
                  styles.input,
                  { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                ]}
              />

              {itemRoleDraft === "MAIN" ? (
                <>
                  <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                    TÉCNICA DE TREINO
                  </Text>
                  <View style={styles.chipWrap}>
                    {COMMON_TECHNIQUES.map((tech) => {
                      const active = techDraft === tech;
                      return (
                        <Pressable
                          key={tech}
                          onPress={() => setTechDraft(tech)}
                          style={[
                            styles.chip,
                            {
                              backgroundColor: active ? colors.accentSoft : colors.canvas,
                              borderColor: active ? colors.accent : colors.border,
                            },
                          ]}
                        >
                          <Text
                            style={{
                              color: active ? colors.accent : colors.ink,
                              fontSize: 12,
                              fontWeight: "700",
                            }}
                          >
                            {formatTechniqueShort(tech)}
                          </Text>
                        </Pressable>
                      );
                    })}
                  </View>
                </>
              ) : null}

              <Pressable
                onPress={handleSaveItem}
                disabled={busy}
                style={[
                  styles.primaryBtn,
                  { backgroundColor: colors.accent, opacity: busy ? 0.65 : 1, marginTop: 6 },
                ]}
              >
                {busy ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                    Salvar exercício
                  </Text>
                )}
              </Pressable>
            </View>
          )}
        </ScrollView>
        </KeyboardAvoidingView>
      )}

      <ExerciseInfoModal
        item={infoItem}
        onClose={() => setInfoItem(null)}
        onEditPress={
          infoItem
            ? () => {
                const target = infoItem;
                setInfoItem(null);
                openEditItem(target);
              }
            : undefined
        }
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  topBar: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 14,
    paddingVertical: 11,
    borderBottomWidth: StyleSheet.hairlineWidth,
    gap: 10,
  },
  iconBtn: {
    width: 38,
    height: 38,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  topTitle: {
    flex: 1,
    fontSize: 17,
    fontWeight: "900",
    textAlign: "center",
  },
  scroll: {
    padding: 14,
    paddingBottom: 42,
    gap: 12,
  },
  banner: {
    borderRadius: 13,
    borderWidth: 1,
    padding: 12,
    flexDirection: "row",
    alignItems: "center",
  },
  dowBtn: {
    flex: 1,
    height: 46,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
    gap: 4,
  },
  dowDot: {
    width: 5,
    height: 5,
    borderRadius: 3,
  },
  card: {
    borderRadius: 18,
    borderWidth: 1,
    padding: 14,
    gap: 11,
  },
  coachingCard: {
    borderRadius: 16,
    borderWidth: 1,
    padding: 12,
    gap: 7,
  },
  eyebrow: {
    fontSize: 10,
    fontWeight: "800",
    letterSpacing: 1,
  },
  input: {
    height: 46,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 14,
    fontWeight: "700",
  },
  saveMiniBtn: {
    width: 46,
    height: 46,
    borderRadius: 12,
    alignItems: "center",
    justifyContent: "center",
  },
  switchRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 10,
  },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 7,
    paddingHorizontal: 14,
  },
  exRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    borderRadius: 15,
    borderWidth: 1,
    padding: 10,
  },
  exMainTap: {
    flex: 1,
    flexDirection: "row",
    alignItems: "center",
    gap: 9,
  },
  specPillRow: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 5,
    marginTop: 2,
  },
  specPill: {
    borderRadius: 7,
    borderWidth: 1,
    paddingHorizontal: 7,
    paddingVertical: 2.5,
  },
  roleMicroBadge: {
    alignSelf: "flex-start",
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 7,
    paddingVertical: 2.5,
    borderRadius: 999,
    marginBottom: 1,
  },
  roleOptionBtn: {
    flex: 1,
    height: 42,
    borderRadius: 12,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 5,
  },
  miniIcon: {
    width: 34,
    height: 34,
    borderRadius: 10,
    alignItems: "center",
    justifyContent: "center",
  },
  searchWrap: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    borderRadius: 13,
    borderWidth: 1,
    paddingHorizontal: 12,
    height: 46,
  },
  filterChip: {
    borderRadius: 10,
    borderWidth: 1,
    paddingHorizontal: 12,
    paddingVertical: 7,
  },
  chipWrap: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 6,
  },
  chip: {
    borderRadius: 10,
    borderWidth: 1,
    paddingHorizontal: 10,
    paddingVertical: 7,
  },
});
