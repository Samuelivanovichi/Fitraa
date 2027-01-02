import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  PanResponder,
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
import * as Clipboard from "expo-clipboard";
import {
  Calendar as CalendarIcon,
  Check,
  ChevronLeft,
  ChevronRight,
  Copy,
  Download,
  Edit3,
  Plus,
  Share2,
  SlidersHorizontal,
  Trash2,
  Zap,
} from "lucide-react-native";
import { useTheme } from "../../src/contexts/ThemeContext";
import { useTutorial } from "../../src/contexts/TutorialContext";
import { AppSheetModal, ConfirmDialog } from "../../src/components/AppModal";
import { TutorialTarget } from "../../src/components/TutorialTarget";
import {
  aiLocalApi,
  calendarApi,
  sharesApi,
  splitsApi,
} from "../../src/lib/endpoints";
import {
  formatHolidayTitle,
  formatMonthName,
  formatSplitType,
  getTodayIsoDate,
  PRIMARY_SPLIT_TYPES,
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
  markLocalWindowDirty,
  removeLocalSplit,
  subscribeLocalSync,
  syncFourMonthBundle,
  upsertLocalSplitDetail,
} from "../../src/lib/localWorkoutStore";
import { fitraaNative } from "../../src/lib/nativeBridge";
import type {
  AnnualCalendarView,
  AthleteIntelligenceReport,
  CalendarDayView,
  SplitType,
  WorkoutSplitSummaryView,
} from "../../src/lib/types";

type CreateSheetView = "NONE" | "MENU" | "MANUAL" | "IMPORT";

const CalendarDayCell = React.memo(function CalendarDayCell({
  day,
  isToday,
  colors,
  onSelect,
}: {
  day: CalendarDayView;
  isToday: boolean;
  colors: ThemePalette;
  onSelect: (day: CalendarDayView) => void;
}) {
  const dayNum = Number(day.date.slice(8, 10));
  const dotColor =
    day.status === "COMPLETED"
      ? colors.success
      : day.status === "PLANNED"
        ? colors.accent
        : day.status === "SKIPPED"
          ? colors.danger
          : day.holiday
            ? colors.warning
            : "transparent";

  return (
    <Pressable
      onPress={() => onSelect(day)}
      style={[
        styles.dayCell,
        isToday && {
          backgroundColor: colors.accentSoft,
          borderColor: colors.accent,
          borderWidth: 1,
        },
      ]}
    >
      <Text
        style={{
          color: isToday ? colors.accent : colors.ink,
          fontSize: 13,
          fontWeight: isToday ? "900" : "700",
        }}
      >
        {dayNum}
      </Text>
      <View style={[styles.dot, { backgroundColor: dotColor }]} />
    </Pressable>
  );
});

const SplitRoutineCard = React.memo(function SplitRoutineCard({
  sp,
  isBusy,
  anyBusy,
  colors,
  onActivate,
  onEdit,
  onShare,
  onDelete,
}: {
  sp: WorkoutSplitSummaryView;
  isBusy: boolean;
  anyBusy: boolean;
  colors: ThemePalette;
  onActivate: (id: string) => void;
  onEdit: (id: string) => void;
  onShare: (sp: WorkoutSplitSummaryView) => void;
  onDelete: (sp: WorkoutSplitSummaryView) => void;
}) {
  return (
    <View
      style={[
        styles.card,
        {
          backgroundColor: colors.card,
          borderColor: sp.active ? colors.accent : colors.border,
        },
      ]}
    >
      <View style={styles.splitTop}>
        <View style={{ flex: 1 }}>
          <Text style={{ color: colors.ink, fontSize: 16, fontWeight: "800" }}>
            {sp.name}
          </Text>
          <Text style={{ color: colors.inkMuted, fontSize: 12, marginTop: 2 }}>
            {formatSplitType(sp.splitType)} · {sp.daysPerWeek}x/semana
          </Text>
        </View>
        {sp.active ? (
          <View style={[styles.activeBadge, { backgroundColor: colors.accentSoft }]}>
            <Check size={12} color={colors.accent} />
            <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
              Ativa
            </Text>
          </View>
        ) : null}
      </View>

      <View style={styles.splitActions}>
        {!sp.active ? (
          <Pressable
            onPress={() => onActivate(sp.id)}
            disabled={anyBusy}
            style={[styles.splitBtn, { backgroundColor: colors.accent }]}
          >
            {isBusy ? (
              <ActivityIndicator size="small" color={colors.onAccent} />
            ) : (
              <Text style={{ color: colors.onAccent, fontSize: 12, fontWeight: "800" }}>
                Ativar
              </Text>
            )}
          </Pressable>
        ) : null}
        <Pressable
          onPress={() => onEdit(sp.id)}
          style={[
            styles.splitBtn,
            {
              backgroundColor: colors.surfaceAlt,
              borderWidth: 1,
              borderColor: colors.border,
            },
          ]}
        >
          <Edit3 size={13} color={colors.ink} />
          <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
            Editar
          </Text>
        </Pressable>
        <Pressable
          onPress={() => onShare(sp)}
          disabled={anyBusy}
          style={[
            styles.splitBtn,
            {
              backgroundColor: colors.surfaceAlt,
              borderWidth: 1,
              borderColor: colors.border,
            },
          ]}
        >
          <Share2 size={13} color={colors.ink} />
          <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
            Código
          </Text>
        </Pressable>
        <Pressable
          onPress={() => onDelete(sp)}
          disabled={anyBusy}
          style={[
            styles.splitIconBtn,
            {
              backgroundColor: `${colors.danger}16`,
              borderColor: `${colors.danger}44`,
            },
          ]}
        >
          <Trash2 size={15} color={colors.danger} />
        </Pressable>
      </View>
    </View>
  );
});

function swapReasonLabel(code: string | undefined): {
  text: string;
  tone: "danger" | "success" | "accent";
} | null {
  if (!code) return null;
  if (code === "MISSING_EQUIPMENT_CONFLICT") {
    return { text: "APARELHO AUSENTE NA ACADEMIA", tone: "danger" };
  }
  if (code === "INJURY_PROTECTION" || code === "INJURY_CONFLICT") {
    return { text: "PROTEÇÃO ARTICULAR", tone: "success" };
  }
  if (code === "PLATEAU" || code === "STAGNATION") {
    return { text: "QUEBRA DE PLATÔ", tone: "accent" };
  }
  return null;
}

export default function CalendarScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ tab?: string }>();
  const { colors, hapticsEnabled } = useTheme();
  const { subTabDirective } = useTutorial();
  const todayIso = useMemo(() => getTodayIsoDate(), []);
  const now = new Date();

  const [tab, setTab] = useState<"CALENDAR" | "ROUTINES">(() =>
    params.tab === "ROUTINES" ? "ROUTINES" : "CALENDAR"
  );

  useEffect(() => {
    if (params.tab === "ROUTINES") {
      setTab("ROUTINES");
    } else if (params.tab === "CALENDAR") {
      setTab("CALENDAR");
    }
  }, [params.tab]);

  useEffect(() => {
    if (subTabDirective?.tab === "calendar") {
      if (subTabDirective.subTab === "ROUTINES" || subTabDirective.subTab === "CALENDAR") {
        setTab(subTabDirective.subTab);
      }
    }
  }, [subTabDirective]);
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [calendar, setCalendar] = useState<AnnualCalendarView | null>(() =>
    getCachedSync<AnnualCalendarView>(`calendar_${now.getFullYear()}`)
  );
  const [splits, setSplits] = useState<WorkoutSplitSummaryView[]>(
    () => getCachedSync<WorkoutSplitSummaryView[]>("splits_list") ?? []
  );
  const [intelligence, setIntelligence] =
    useState<AthleteIntelligenceReport | null>(
      () => getCachedSync<AthleteIntelligenceReport>("athlete_intel")
    );
  const [loading, setLoading] = useState(
    () => !getCachedSync(`calendar_${now.getFullYear()}`)
  );
  const [refreshing, setRefreshing] = useState(false);
  const [selectedDay, setSelectedDay] = useState<CalendarDayView | null>(null);

  // Single unified Create Routine sheet (zero nested Android modals!)
  const [sheetView, setSheetView] = useState<CreateSheetView>("NONE");
  const [newSplitName, setNewSplitName] = useState("");
  const [newSplitType, setNewSplitType] = useState<SplitType>("UPPER_LOWER");
  const [newSplitDays, setNewSplitDays] = useState(4);
  const [sheetError, setSheetError] = useState<string | null>(null);
  const [sheetBusy, setSheetBusy] = useState(false);

  // Import routine state (inside Criar rotina)
  const [importCode, setImportCode] = useState("");

  // Share code modal
  const [sharedCodeModal, setSharedCodeModal] = useState<{
    name: string;
    code: string;
  } | null>(null);
  const [copiedCode, setCopiedCode] = useState(false);

  const [deleteTarget, setDeleteTarget] =
    useState<WorkoutSplitSummaryView | null>(null);
  const [actionBusyId, setActionBusyId] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadData = useCallback(
    async (silent = false, force = false) => {
      const calKey = `calendar_${year}`;
      const spKey = "splits_list";

      const syncCal = getCachedSync<AnnualCalendarView>(calKey);
      const syncSp = getCachedSync<WorkoutSplitSummaryView[]>(spKey);
      const syncIntel = getCachedSync<AthleteIntelligenceReport>("athlete_intel");
      if (syncCal) setCalendar(syncCal);
      if (syncSp) setSplits(syncSp);
      if (syncIntel) setIntelligence(syncIntel);
      if (syncCal || syncSp) {
        setLoading(false);
        if (!force && isCacheFresh(calKey, 180_000) && isCacheFresh(spKey, 180_000)) {
          setRefreshing(false);
          return;
        }
      } else {
        const [cCal, cSp, cIntel] = await Promise.all([
          getCached<AnnualCalendarView>(calKey),
          getCached<WorkoutSplitSummaryView[]>(spKey),
          getCached<AthleteIntelligenceReport>("athlete_intel"),
        ]);
        if (cCal) setCalendar(cCal);
        if (cSp) setSplits(cSp);
        if (cIntel) setIntelligence(cIntel);
        if (cCal || cSp) {
          setLoading(false);
          if (!force && isCacheFresh(calKey, 180_000) && isCacheFresh(spKey, 180_000)) {
            setRefreshing(false);
            return;
          }
        } else if (!silent) setLoading(true);
      }

      try {
        // Desacopla splits e calendário para a aba Rotinas responder instantaneamente sem esperar 365 dias
        let loadedSplitsCount = 0;
        const splitsReq = splitsApi
          .list()
          .then(async (freshSplits) => {
            loadedSplitsCount = freshSplits.length;
            setSplits(freshSplits);
            await setCached(spKey, freshSplits);
          });
        const calReq = calendarApi
          .getYear(year)
          .then(async (freshCal) => {
            setCalendar(freshCal);
            await setCached(calKey, freshCal);
          });
        await Promise.all([splitsReq, calReq]);

        // Busca sugestões pontuais apenas quando o usuário já possui ao menos uma rotina
        if (loadedSplitsCount > 0 && (force || !isCacheFresh("athlete_intel", 600_000))) {
          void aiLocalApi
            .getIntelligence("pt-BR")
            .then((freshIntel) => {
              setIntelligence(freshIntel);
              return setCached("athlete_intel", freshIntel);
            })
            .catch(() => undefined);
        }
      } catch (err) {
        if (!syncCal && !syncSp) {
          setErrorMsg(
            err instanceof Error ? err.message : "Erro ao carregar calendário."
          );
        }
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [year]
  );

  useFocusEffect(
    useCallback(() => {
      void loadData(true);
    }, [loadData])
  );

  // Atualiza imediatamente quando o sync em lote de ±2 meses termina em segundo plano
  useEffect(() => {
    return subscribeLocalSync(() => {
      const cCal = getCachedSync<AnnualCalendarView>(`calendar_${year}`);
      const cSp = getCachedSync<WorkoutSplitSummaryView[]>("splits_list");
      if (cCal) setCalendar(cCal);
      if (cSp) setSplits(cSp);
      if (cCal || cSp) setLoading(false);
    });
  }, [year]);

  const currentMonthView = useMemo(
    () => calendar?.months.find((m) => m.month === month) ?? null,
    [calendar, month]
  );

  const handleCreateManualSplit = async () => {
    if (newSplitName.trim().length < 2) {
      setSheetError("Digite um nome com pelo menos 2 caracteres.");
      return;
    }
    setSheetBusy(true);
    setSheetError(null);
    try {
      const created = await splitsApi.create({
        name: newSplitName.trim(),
        splitType: newSplitType,
        daysPerWeek: newSplitDays,
        activate: true,
      });
      setSheetView("NONE");
      setNewSplitName("");

      // Atualiza RAM e SQLite IMEDIATAMENTE com a rotina recém-criada (0ms ao abrir o editor!)
      const trainingDaysCount = created.days.filter((d) => !d.restDay).length;
      const newSummary: WorkoutSplitSummaryView = {
        id: created.id,
        name: created.name,
        description: created.description,
        splitType: created.splitType,
        daysPerWeek: created.daysPerWeek,
        active: created.active,
        generatedByLocalAi: created.generatedByLocalAi,
        trainingDaysCount,
        restDaysCount: Math.max(0, 7 - trainingDaysCount),
        createdAt: created.createdAt,
        updatedAt: created.updatedAt,
      };
      const updatedList = [
        newSummary,
        ...splits
          .filter((s) => s.id !== created.id)
          .map((s) => (created.active ? { ...s, active: false } : s)),
      ];
      setSplits(updatedList);
      markLocalWindowDirty();
      await Promise.all([
        upsertLocalSplitDetail(created),
        setCached("splits_list", updatedList),
        invalidateCachePrefix("workout_day_"),
        invalidateCachePrefix("calendar_"),
      ]);
      void syncFourMonthBundle(true);
      if (hapticsEnabled) fitraaNative.vibrate("tap");
      router.push({
        pathname: "/routine-editor",
        params: { splitId: created.id },
      });
    } catch (err) {
      setSheetError(
        err instanceof Error ? err.message : "Não foi possível criar a rotina."
      );
    } finally {
      setSheetBusy(false);
    }
  };

  const handleImportRoutine = async () => {
    if (!importCode.trim()) {
      setSheetError("Digite o código de compartilhamento da rotina.");
      return;
    }
    setSheetBusy(true);
    setSheetError(null);
    try {
      const imported = await sharesApi.importByCode(importCode.trim(), {
        activate: true,
        calendarYear: year,
      });
      markLocalWindowDirty();
      await Promise.all([
        upsertLocalSplitDetail(imported),
        invalidateCachePrefix("workout_day_"),
        invalidateCachePrefix("calendar_"),
        invalidateCachePrefix("splits_"),
      ]);
      setSheetView("NONE");
      setImportCode("");
      void syncFourMonthBundle(true);
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      setStatusMsg("Rotina importada e ativada.");
    } catch (err) {
      setSheetError(
        err instanceof Error ? err.message : "Código de rotina inválido."
      );
    } finally {
      setSheetBusy(false);
    }
  };

  const handleEditSplit = useCallback(
    (splitId: string) => {
      router.push({ pathname: "/routine-editor", params: { splitId } });
    },
    [router]
  );

  const handleActivateSplit = async (splitId: string) => {
    setStatusMsg(null);
    setErrorMsg(null);
    const prevSplits = splits;
    // Atualização otimista imediata (0ms)
    const nextSplits = splits.map((s) => ({ ...s, active: s.id === splitId }));
    setSplits(nextSplits);
    if (hapticsEnabled) fitraaNative.vibrate("tap");
    setStatusMsg("Rotina ativada.");
    void setCached("splits_list", nextSplits);

    setActionBusyId(splitId);
    try {
      // Backend já ativa a rotina e sincroniza o calendário anual em uma única chamada rápida
      const activated = await splitsApi.activate(splitId);
      markLocalWindowDirty();
      await Promise.all([
        upsertLocalSplitDetail(activated),
        invalidateCachePrefix("workout_day_"),
        invalidateCachePrefix("calendar_"),
      ]);
      // Apenas 1 sync limpo em segundo plano (sem tempestade de 4 requisições simultâneas!)
      void syncFourMonthBundle(true);
    } catch (err) {
      setSplits(prevSplits);
      void setCached("splits_list", prevSplits);
      setStatusMsg(null);
      setErrorMsg(
        err instanceof Error ? err.message : "Não foi possível ativar a rotina."
      );
    } finally {
      setActionBusyId(null);
    }
  };

  const handleDeleteSplit = async () => {
    if (!deleteTarget) return;
    const target = deleteTarget;
    const prevSplits = splits;
    const remaining = splits.filter((s) => s.id !== target.id);
    const optimisticSplits = target.active && remaining.length > 0
      ? remaining.map((s, idx) => ({ ...s, active: idx === 0 }))
      : remaining;

    // Fecha o modal e remove da tela + disco local na hora (0ms, sem travar as outras rotinas!)
    setDeleteTarget(null);
    setStatusMsg("Rotina excluída.");
    setErrorMsg(null);
    setSplits(optimisticSplits);
    if (hapticsEnabled) fitraaNative.vibrate("tap");
    void setCached("splits_list", optimisticSplits);
    void removeLocalSplit(target.id);

    try {
      await splitsApi.delete(target.id);
      markLocalWindowDirty();
      await Promise.all([
        invalidateCachePrefix("workout_day_"),
        invalidateCachePrefix("calendar_"),
        invalidateCachePrefix("splits_details_"),
      ]);
      // 1 único sync em segundo plano em vez de disparar 4 requests ao mesmo tempo
      void syncFourMonthBundle(true);
    } catch (err) {
      setSplits(prevSplits);
      void setCached("splits_list", prevSplits);
      setStatusMsg(null);
      setErrorMsg(
        err instanceof Error ? err.message : "Erro ao excluir rotina."
      );
    }
  };

  const handleShareSplit = async (sp: WorkoutSplitSummaryView) => {
    setActionBusyId(sp.id);
    setErrorMsg(null);
    try {
      const res = await sharesApi.create(sp.id);
      setCopiedCode(false);
      setSharedCodeModal({ name: sp.name, code: res.shareCode });
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : "Erro ao gerar código da rotina."
      );
    } finally {
      setActionBusyId(null);
    }
  };

  const handleApplySwap = async (workoutItemId: string, newExerciseId: string) => {
    setErrorMsg(null);
    const prevIntel = intelligence;
    if (intelligence) {
      setIntelligence({
        ...intelligence,
        swapSuggestions: intelligence.swapSuggestions.filter(
          (sw) => sw.workoutItemId !== workoutItemId
        ),
      });
    }
    if (hapticsEnabled) fitraaNative.vibrate("tap");
    setStatusMsg("Exercício atualizado na rotina.");
    setActionBusyId(workoutItemId);
    try {
      await aiLocalApi.applySwap(workoutItemId, newExerciseId);
      await invalidateCachePrefix("workout_day_");
      void loadData(true, true);
    } catch (err) {
      setIntelligence(prevIntel);
      setStatusMsg(null);
      setErrorMsg(
        err instanceof Error ? err.message : "Erro ao trocar exercício."
      );
    } finally {
      setActionBusyId(null);
    }
  };

  const changeMonth = useCallback(
    (delta: number) => {
      if (hapticsEnabled) fitraaNative.vibrate("tick");
      setMonth((curMonth) => {
        const next = curMonth + delta;
        if (next < 1) {
          setYear((y) => y - 1);
          return 12;
        }
        if (next > 12) {
          setYear((y) => y + 1);
          return 1;
        }
        return next;
      });
    },
    [hapticsEnabled]
  );

  const changeMonthRef = useRef(changeMonth);
  changeMonthRef.current = changeMonth;

  const calendarSwipe = useMemo(
    () =>
      PanResponder.create({
        onMoveShouldSetPanResponder: (_, g) =>
          Math.abs(g.dx) > 22 && Math.abs(g.dx) > Math.abs(g.dy) * 1.6,
        onPanResponderRelease: (_, g) => {
          if (g.dx < -45) changeMonthRef.current(1);
          else if (g.dx > 45) changeMonthRef.current(-1);
        },
      }),
    []
  );

  const firstDowOffset = useMemo(() => {
    const first = currentMonthView?.days?.[0];
    if (!first) return 0;
    return Math.max(0, first.dayOfWeek - 1);
  }, [currentMonthView]);

  const sheetTitle =
    sheetView === "MANUAL"
      ? "Nova rotina manual"
      : sheetView === "IMPORT"
        ? "Importar rotina"
        : "Criar rotina";

  const sheetSubtitle =
    sheetView === "MANUAL"
      ? "Defina o nome e monte seus dias e exercícios do zero"
      : sheetView === "IMPORT"
        ? "Digite o código compartilhado por outro usuário"
        : "Escolha como deseja montar sua nova rotina";

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      <View style={[styles.header, { borderBottomColor: colors.border }]}>
        <Text style={[styles.headerTitle, { color: colors.ink }]}>
          Calendário e Rotinas
        </Text>

        <View
          style={[
            styles.segmentWrap,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          {(
            [
              { key: "CALENDAR", label: "Calendário" },
              { key: "ROUTINES", label: "Rotinas" },
            ] as const
          ).map((item) => {
            const active = tab === item.key;
            const btn = (
              <Pressable
                key={item.key}
                onPress={() => setTab(item.key)}
                style={[
                  styles.segmentBtn,
                  active && { backgroundColor: colors.accent },
                ]}
              >
                <Text
                  style={{
                    color: active ? colors.onAccent : colors.inkSecondary,
                    fontSize: 13,
                    fontWeight: "800",
                  }}
                >
                  {item.label}
                </Text>
              </Pressable>
            );
            return item.key === "ROUTINES" ? (
              <TutorialTarget
                key={item.key}
                id="calendar-subtab-routines"
                style={{ flex: 1 }}
              >
                {btn}
              </TutorialTarget>
            ) : (
              btn
            );
          })}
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
              void loadData(true, true);
            }}
            tintColor={colors.accent}
          />
        }
      >
        {statusMsg ? (
          <View
            style={[
              styles.notice,
              { backgroundColor: `${colors.success}18`, borderColor: `${colors.success}55` },
            ]}
          >
            <Text style={{ color: colors.success, fontSize: 13, fontWeight: "700" }}>
              {statusMsg}
            </Text>
          </View>
        ) : null}

        {errorMsg ? (
          <View
            style={[
              styles.notice,
              { backgroundColor: `${colors.danger}18`, borderColor: `${colors.danger}55` },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}>
              {errorMsg}
            </Text>
          </View>
        ) : null}

        {tab === "CALENDAR" && loading && !calendar ? (
          <ActivityIndicator
            size="large"
            color={colors.accent}
            style={{ paddingVertical: 60 }}
          />
        ) : tab === "CALENDAR" ? (
          <>
            <View style={styles.monthHeader}>
              <Pressable
                onPress={() => changeMonth(-1)}
                style={[
                  styles.arrowBtn,
                  { backgroundColor: colors.surface, borderColor: colors.border },
                ]}
              >
                <ChevronLeft size={18} color={colors.ink} />
              </Pressable>
              <View style={{ alignItems: "center" }}>
                <Text style={[styles.monthTitle, { color: colors.ink }]}>
                  {formatMonthName(month)} {year}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                  {calendar?.activeSplitName || "Sem rotina ativa"}
                </Text>
              </View>
              <Pressable
                onPress={() => changeMonth(1)}
                style={[
                  styles.arrowBtn,
                  { backgroundColor: colors.surface, borderColor: colors.border },
                ]}
              >
                <ChevronRight size={18} color={colors.ink} />
              </Pressable>
            </View>

            <View style={styles.weekRow}>
              {["S", "T", "Q", "Q", "S", "S", "D"].map((d, idx) => (
                <Text
                  key={idx}
                  style={[styles.weekHead, { color: colors.inkMuted }]}
                >
                  {d}
                </Text>
              ))}
            </View>

            <View
              {...calendarSwipe.panHandlers}
              style={[
                styles.gridCard,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={styles.gridWrap}>
                {Array.from({ length: firstDowOffset }).map((_, i) => (
                  <View key={`pad-${i}`} style={styles.dayCell} />
                ))}
                {(currentMonthView?.days ?? []).map((day) => (
                  <CalendarDayCell
                    key={day.date}
                    day={day}
                    isToday={day.date === todayIso}
                    colors={colors}
                    onSelect={setSelectedDay}
                  />
                ))}
              </View>
            </View>

            {(currentMonthView?.days ?? []).some((d) => d.holiday) ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.sectionEyebrow, { color: colors.warning }]}>
                  Feriados do mês
                </Text>
                {(currentMonthView?.days ?? [])
                  .filter((d) => d.holiday)
                  .map((d) => (
                    <View
                      key={d.date}
                      style={{ flexDirection: "row", alignItems: "center", gap: 8 }}
                    >
                      <CalendarIcon size={14} color={colors.warning} />
                      <Text
                        style={{
                          color: colors.ink,
                          fontSize: 13,
                          fontWeight: "700",
                          flex: 1,
                        }}
                      >
                        {d.date.slice(8, 10)}/{d.date.slice(5, 7)} ·{" "}
                        {formatHolidayTitle(d.holidayName)}
                      </Text>
                    </View>
                  ))}
              </View>
            ) : null}

            {calendar ? (
              <View style={styles.statsRow}>
                {[
                  { label: "Concluídos", value: calendar.totalCompleted, color: colors.success },
                  { label: "Planejados", value: calendar.totalPlanned, color: colors.accent },
                  { label: "Descansos", value: calendar.totalRest, color: colors.inkMuted },
                ].map((st) => (
                  <View
                    key={st.label}
                    style={[
                      styles.statBox,
                      { backgroundColor: colors.card, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: st.color, fontSize: 20, fontWeight: "900" }}>
                      {st.value}
                    </Text>
                    <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 2 }}>
                      {st.label}
                    </Text>
                  </View>
                ))}
              </View>
            ) : null}
          </>
        ) : (
          /* ABA ROTINAS */
          <View style={{ gap: 14 }}>
            {/* Botão único "Criar rotina" com Manual + Personalizada + Importar dentro */}
            <TutorialTarget id="calendar-create-routine">
              <Pressable
                onPress={() => {
                  setSheetError(null);
                  setSheetView("MENU");
                }}
                style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
              >
                <Plus size={18} color={colors.onAccent} />
                <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 15 }}>
                  Criar rotina
                </Text>
              </Pressable>
            </TutorialTarget>

            {(intelligence?.swapSuggestions?.length ?? 0) > 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.sectionEyebrow, { color: colors.accent }]}>
                  Trocas sugeridas para sua rotina
                </Text>
                {intelligence!.swapSuggestions.slice(0, 4).map((sw) => {
                  const badge = swapReasonLabel(sw.reasonCode);
                  const badgeColor =
                    badge?.tone === "danger"
                      ? colors.danger
                      : badge?.tone === "success"
                        ? colors.success
                        : colors.accent;
                  return (
                    <View
                      key={sw.workoutItemId}
                      style={[
                        styles.swapCard,
                        { backgroundColor: colors.canvas, borderColor: colors.border },
                      ]}
                    >
                      {badge ? (
                        <View
                          style={[
                            styles.reasonPill,
                            { backgroundColor: `${badgeColor}1C` },
                          ]}
                        >
                          <Text
                            style={{
                              color: badgeColor,
                              fontSize: 9.5,
                              fontWeight: "900",
                            }}
                          >
                            {badge.text}
                          </Text>
                        </View>
                      ) : null}
                      <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                        {sw.splitDayName} · {sw.currentExerciseName}
                      </Text>
                      <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                        {sw.suggestedExerciseName}
                      </Text>
                      <Text style={{ color: colors.inkSecondary, fontSize: 12, lineHeight: 17 }}>
                        {sw.reasonText}
                      </Text>
                      <Pressable
                        onPress={() =>
                          void handleApplySwap(sw.workoutItemId, sw.suggestedExerciseId)
                        }
                        disabled={Boolean(actionBusyId)}
                        style={[
                          styles.miniBtn,
                          { backgroundColor: colors.accentSoft, borderColor: colors.accent },
                        ]}
                      >
                        {actionBusyId === sw.workoutItemId ? (
                          <ActivityIndicator size="small" color={colors.accent} />
                        ) : (
                          <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "800" }}>
                            Trocar somente este exercício
                          </Text>
                        )}
                      </Pressable>
                    </View>
                  );
                })}
              </View>
            ) : null}

            {(intelligence?.muscleVolumes?.length ?? 0) > 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.sectionEyebrow, { color: colors.ink }]}>
                  Frequência semanal por grupo
                </Text>
                <View style={styles.muscleGrid}>
                  {intelligence!.muscleVolumes.slice(0, 8).map((mv) => (
                    <View
                      key={mv.muscleKey}
                      style={[
                        styles.muscleChip,
                        { backgroundColor: colors.canvas, borderColor: colors.border },
                      ]}
                    >
                      <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {mv.muscleLabel}
                      </Text>
                      <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "900" }}>
                        {mv.weeklyWorkoutsCount ??
                          Math.max(1, Math.round(mv.avgWeeklySets / 4))}
                        x/sem
                      </Text>
                    </View>
                  ))}
                </View>
              </View>
            ) : null}

            <Text style={[styles.sectionEyebrow, { color: colors.ink }]}>
              Suas rotinas ({splits.length})
            </Text>

            {splits.length === 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border, alignItems: "center" },
                ]}
              >
                <Text style={{ color: colors.inkSecondary, fontSize: 13, textAlign: "center" }}>
                  Você ainda não tem nenhuma rotina cadastrada. Toque em "Criar rotina" acima para começar.
                </Text>
              </View>
            ) : (
              splits.map((sp) => (
                <SplitRoutineCard
                  key={sp.id}
                  sp={sp}
                  isBusy={actionBusyId === sp.id}
                  anyBusy={Boolean(actionBusyId)}
                  colors={colors}
                  onActivate={(id) => void handleActivateSplit(id)}
                  onEdit={handleEditSplit}
                  onShare={(target) => void handleShareSplit(target)}
                  onDelete={setDeleteTarget}
                />
              ))
            )}
          </View>
        )}
      </ScrollView>

      {/* Modal de Detalhes do Dia do Calendário */}
      <AppSheetModal
        visible={Boolean(selectedDay)}
        onClose={() => setSelectedDay(null)}
        title={selectedDay?.splitDayName || "Detalhes do dia"}
        subtitle={selectedDay?.date}
        centered
      >
        {selectedDay ? (
          <View style={{ gap: 12 }}>
            {selectedDay.holiday ? (
              <Text style={{ color: colors.warning, fontWeight: "800", fontSize: 14 }}>
                {formatHolidayTitle(selectedDay.holidayName)}
              </Text>
            ) : null}
            <Text style={{ color: colors.inkSecondary, fontSize: 14 }}>
              Status:{" "}
              <Text style={{ color: colors.ink, fontWeight: "800" }}>
                {selectedDay.status === "COMPLETED"
                  ? "Concluído"
                  : selectedDay.status === "PLANNED"
                    ? "Planejado"
                    : selectedDay.status === "SKIPPED"
                      ? "Pulado"
                      : "Descanso"}
              </Text>
            </Text>
            {selectedDay.rescheduledNote ? (
              <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
                {selectedDay.rescheduledNote}
              </Text>
            ) : null}
            <Pressable
              onPress={() => {
                const dt = selectedDay.date;
                setSelectedDay(null);
                router.push({ pathname: "/(tabs)/today", params: { date: dt } });
              }}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                Abrir este dia no Treino
              </Text>
            </Pressable>
          </View>
        ) : null}
      </AppSheetModal>

      {/* Modal Único "Criar rotina" (Menu → Personalizada / Manual / Importar) */}
      <AppSheetModal
        visible={sheetView !== "NONE"}
        onClose={() => {
          if (!sheetBusy) setSheetView("NONE");
        }}
        title={sheetTitle}
        subtitle={sheetSubtitle}
      >
        {sheetError ? (
          <View
            style={[
              styles.notice,
              {
                backgroundColor: `${colors.danger}18`,
                borderColor: `${colors.danger}55`,
                marginBottom: 12,
              },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}>
              {sheetError}
            </Text>
          </View>
        ) : null}

        {sheetView === "MENU" ? (
          <View style={{ gap: 10 }}>
            <Pressable
              onPress={() => {
                setSheetView("NONE");
                setTimeout(() => router.push("/ai-builder"), 60);
              }}
              style={[
                styles.menuOptionCard,
                { backgroundColor: colors.accentSoft, borderColor: colors.accent },
              ]}
            >
              <View style={[styles.menuIcon, { backgroundColor: colors.accent }]}>
                <Zap size={18} color={colors.onAccent} />
              </View>
              <View style={{ flex: 1 }}>
                <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "800" }}>
                  Nova rotina personalizada
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                  Formulário Essencial (8 perguntas) ou Avaliação Clínica (18 perguntas) usando sua academia, casa e lesões.
                </Text>
              </View>
              <ChevronRight size={18} color={colors.accent} />
            </Pressable>

            <Pressable
              onPress={() => {
                setSheetError(null);
                setNewSplitName("");
                setSheetView("MANUAL");
              }}
              style={[
                styles.menuOptionCard,
                { backgroundColor: colors.canvas, borderColor: colors.border },
              ]}
            >
              <View style={[styles.menuIcon, { backgroundColor: colors.surfaceAlt }]}>
                <SlidersHorizontal size={18} color={colors.ink} />
              </View>
              <View style={{ flex: 1 }}>
                <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "800" }}>
                  Nova rotina manual
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                  Monte seus dias da semana, descansos e exercícios direto da base.
                </Text>
              </View>
              <ChevronRight size={18} color={colors.inkMuted} />
            </Pressable>

            <Pressable
              onPress={() => {
                setSheetError(null);
                setImportCode("");
                setSheetView("IMPORT");
              }}
              style={[
                styles.menuOptionCard,
                { backgroundColor: colors.canvas, borderColor: colors.border },
              ]}
            >
              <View style={[styles.menuIcon, { backgroundColor: colors.surfaceAlt }]}>
                <Download size={18} color={colors.ink} />
              </View>
              <View style={{ flex: 1 }}>
                <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "800" }}>
                  Importar rotina
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                  Use um código compartilhado para copiar uma rotina pronta.
                </Text>
              </View>
              <ChevronRight size={18} color={colors.inkMuted} />
            </Pressable>
          </View>
        ) : sheetView === "MANUAL" ? (
          <View style={{ gap: 12 }}>
            <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>
              NOME DA ROTINA
            </Text>
            <TextInput
              value={newSplitName}
              onChangeText={setNewSplitName}
              placeholder="Ex: Upper Lower Hipertrofia"
              placeholderTextColor={colors.inkMuted}
              style={[
                styles.modalInput,
                { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
              ]}
            />

            <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>
              TIPO DE DIVISÃO
            </Text>
            <View style={styles.chipWrap}>
              {PRIMARY_SPLIT_TYPES.map((st) => {
                const active = newSplitType === st;
                return (
                  <Pressable
                    key={st}
                    onPress={() => setNewSplitType(st)}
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
                      {formatSplitType(st)}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>
              DIAS POR SEMANA
            </Text>
            <View style={{ flexDirection: "row", gap: 6 }}>
              {[2, 3, 4, 5, 6].map((d) => {
                const active = newSplitDays === d;
                return (
                  <Pressable
                    key={d}
                    onPress={() => setNewSplitDays(d)}
                    style={[
                      styles.dayPill,
                      {
                        backgroundColor: active ? colors.accent : colors.canvas,
                        borderColor: active ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    <Text style={{ color: active ? colors.onAccent : colors.ink, fontWeight: "800" }}>
                      {d}x
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <View style={{ flexDirection: "row", gap: 8, marginTop: 4 }}>
              <Pressable
                onPress={() => setSheetView("MENU")}
                disabled={sheetBusy}
                style={[
                  styles.secondaryBtn,
                  { backgroundColor: colors.surfaceAlt, borderColor: colors.border, flex: 1 },
                ]}
              >
                <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 13 }}>
                  Voltar
                </Text>
              </Pressable>
              <Pressable
                onPress={handleCreateManualSplit}
                disabled={sheetBusy}
                style={[
                  styles.primaryBtn,
                  { backgroundColor: colors.accent, flex: 1.6, opacity: sheetBusy ? 0.65 : 1 },
                ]}
              >
                {sheetBusy ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                    Criar e editar dias
                  </Text>
                )}
              </Pressable>
            </View>
          </View>
        ) : (
          <View style={{ gap: 12 }}>
            <TextInput
              value={importCode}
              onChangeText={setImportCode}
              placeholder="Ex: FIT-8A4K2"
              placeholderTextColor={colors.inkMuted}
              autoCapitalize="characters"
              style={[
                styles.codeInput,
                { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
              ]}
            />
            <View style={{ flexDirection: "row", gap: 8 }}>
              <Pressable
                onPress={() => setSheetView("MENU")}
                disabled={sheetBusy}
                style={[
                  styles.secondaryBtn,
                  { backgroundColor: colors.surfaceAlt, borderColor: colors.border, flex: 1 },
                ]}
              >
                <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 13 }}>
                  Voltar
                </Text>
              </Pressable>
              <Pressable
                onPress={handleImportRoutine}
                disabled={sheetBusy}
                style={[
                  styles.primaryBtn,
                  { backgroundColor: colors.accent, flex: 1.5, opacity: sheetBusy ? 0.65 : 1 },
                ]}
              >
                {sheetBusy ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                    Importar e ativar
                  </Text>
                )}
              </Pressable>
            </View>
          </View>
        )}
      </AppSheetModal>

      {/* Modal Código de Rotina */}
      <AppSheetModal
        visible={Boolean(sharedCodeModal)}
        onClose={() => setSharedCodeModal(null)}
        title="Código da rotina"
        subtitle={sharedCodeModal?.name}
        centered
      >
        {sharedCodeModal ? (
          <View style={{ gap: 12, alignItems: "center" }}>
            <Text
              style={{
                color: colors.accent,
                fontSize: 26,
                fontWeight: "900",
                letterSpacing: 2,
              }}
            >
              {sharedCodeModal.code}
            </Text>
            <Pressable
              onPress={async () => {
                await Clipboard.setStringAsync(sharedCodeModal.code);
                setCopiedCode(true);
                if (hapticsEnabled) fitraaNative.vibrate("tap");
              }}
              style={[styles.primaryBtn, { backgroundColor: colors.accent, width: "100%" }]}
            >
              <Copy size={16} color={colors.onAccent} />
              <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                {copiedCode ? "Código copiado" : "Copiar código"}
              </Text>
            </Pressable>
          </View>
        ) : null}
      </AppSheetModal>

      <ConfirmDialog
        visible={Boolean(deleteTarget)}
        title="Excluir rotina"
        message={`Deseja excluir "${deleteTarget?.name}"? Se ela for a rotina ativa, outra rotina será ativada automaticamente no treino e calendário.`}
        confirmLabel="Excluir"
        destructive
        busy={Boolean(actionBusyId)}
        onConfirm={handleDeleteSplit}
        onCancel={() => setDeleteTarget(null)}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  header: {
    paddingHorizontal: 16,
    paddingTop: 12,
    paddingBottom: 12,
    borderBottomWidth: StyleSheet.hairlineWidth,
    gap: 10,
  },
  headerTitle: { fontSize: 22, fontWeight: "900" },
  segmentWrap: {
    flexDirection: "row",
    borderRadius: 14,
    borderWidth: 1,
    padding: 3,
  },
  segmentBtn: {
    flex: 1,
    height: 36,
    borderRadius: 11,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: {
    paddingHorizontal: 14,
    paddingTop: 14,
    paddingBottom: 34,
    gap: 12,
  },
  notice: {
    borderRadius: 12,
    borderWidth: 1,
    padding: 12,
  },
  monthHeader: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
  },
  arrowBtn: {
    width: 38,
    height: 38,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  monthTitle: { fontSize: 18, fontWeight: "900" },
  weekRow: { flexDirection: "row" },
  weekHead: {
    flex: 1,
    textAlign: "center",
    fontSize: 11,
    fontWeight: "800",
  },
  gridCard: {
    borderRadius: 18,
    borderWidth: 1,
    padding: 8,
  },
  gridWrap: {
    flexDirection: "row",
    flexWrap: "wrap",
  },
  dayCell: {
    width: "14.285%",
    aspectRatio: 1,
    alignItems: "center",
    justifyContent: "center",
    borderRadius: 11,
    gap: 3,
  },
  dot: { width: 5, height: 5, borderRadius: 3 },
  statsRow: { flexDirection: "row", gap: 8 },
  statBox: {
    flex: 1,
    borderRadius: 16,
    borderWidth: 1,
    padding: 12,
    alignItems: "center",
  },
  card: {
    borderRadius: 18,
    borderWidth: 1,
    padding: 14,
    gap: 10,
  },
  sectionEyebrow: {
    fontSize: 13.5,
    fontWeight: "700",
  },
  swapCard: {
    borderRadius: 15,
    borderWidth: 1,
    padding: 12,
    gap: 4,
  },
  reasonPill: {
    alignSelf: "flex-start",
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 999,
    marginBottom: 2,
  },
  miniBtn: {
    marginTop: 6,
    height: 34,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  muscleGrid: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 8,
  },
  muscleChip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    borderRadius: 11,
    borderWidth: 1,
    paddingHorizontal: 10,
    paddingVertical: 7,
  },
  splitTop: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 10,
  },
  activeBadge: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 10,
  },
  splitActions: {
    flexDirection: "row",
    gap: 8,
    alignItems: "center",
  },
  splitBtn: {
    flex: 1,
    height: 38,
    borderRadius: 11,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 5,
  },
  splitIconBtn: {
    width: 38,
    height: 38,
    borderRadius: 11,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingHorizontal: 14,
  },
  secondaryBtn: {
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
    paddingHorizontal: 12,
  },
  menuOptionCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    borderRadius: 16,
    borderWidth: 1.2,
    padding: 14,
  },
  menuIcon: {
    width: 42,
    height: 42,
    borderRadius: 13,
    alignItems: "center",
    justifyContent: "center",
  },
  modalInput: {
    height: 46,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 14,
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
  dayPill: {
    flex: 1,
    height: 40,
    borderRadius: 11,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  codeInput: {
    height: 52,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    fontSize: 18,
    fontWeight: "900",
    letterSpacing: 1.8,
    textAlign: "center",
  },
});
