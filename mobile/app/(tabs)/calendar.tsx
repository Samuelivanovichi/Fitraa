import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  ActivityIndicator,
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
import { useFocusEffect, useRouter } from "expo-router";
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
  Search,
  Share2,
  Sparkles,
  Trash2,
} from "lucide-react-native";
import { useTheme } from "../../src/contexts/ThemeContext";
import { AppSheetModal, ConfirmDialog } from "../../src/components/AppModal";
import { ExerciseGif } from "../../src/components/ExerciseGif";
import {
  aiLocalApi,
  calendarApi,
  exercisesApi,
  sharesApi,
  splitsApi,
} from "../../src/lib/endpoints";
import {
  COMMON_TECHNIQUES,
  formatBodyPart,
  formatEquipment,
  formatHolidayTitle,
  formatMonthName,
  formatSeconds,
  formatSplitType,
  formatTargetMuscle,
  formatTechniqueShort,
  formatWeekdayShort,
  getTodayIsoDate,
  PRIMARY_SPLIT_TYPES,
} from "../../src/lib/format";
import {
  getCached,
  getCachedSync,
  invalidateCachePrefix,
  setCached,
} from "../../src/lib/sqliteCache";
import { fitraaNative } from "../../src/lib/nativeBridge";
import type {
  AnnualCalendarView,
  AthleteIntelligenceReport,
  CalendarDayView,
  ExerciseSummary,
  SplitDayView,
  SplitType,
  TrainingTechnique,
  WorkoutItemView,
  WorkoutSplitDetailView,
  WorkoutSplitSummaryView,
} from "../../src/lib/types";

export default function CalendarScreen() {
  const router = useRouter();
  const { colors } = useTheme();
  const todayIso = useMemo(() => getTodayIsoDate(), []);
  const now = new Date();

  const [tab, setTab] = useState<"CALENDAR" | "ROUTINES">("CALENDAR");
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [calendar, setCalendar] = useState<AnnualCalendarView | null>(() =>
    getCachedSync<AnnualCalendarView>(`calendar_${now.getFullYear()}`)
  );
  const [splits, setSplits] = useState<WorkoutSplitSummaryView[]>(
    () => getCachedSync<WorkoutSplitSummaryView[]>("splits_list") ?? []
  );
  const [intelligence, setIntelligence] =
    useState<AthleteIntelligenceReport | null>(null);
  const [loading, setLoading] = useState(() => !getCachedSync(`calendar_${now.getFullYear()}`));
  const [refreshing, setRefreshing] = useState(false);
  const [selectedDay, setSelectedDay] = useState<CalendarDayView | null>(null);

  // Create manual routine modal
  const [createOpen, setCreateOpen] = useState(false);
  const [newSplitName, setNewSplitName] = useState("");
  const [newSplitType, setNewSplitType] = useState<SplitType>("UPPER_LOWER");
  const [newSplitDays, setNewSplitDays] = useState(4);

  // Routine Detail Editor modal
  const [editingSplit, setEditingSplit] = useState<WorkoutSplitDetailView | null>(null);
  const [editingDayDow, setEditingDayDow] = useState<number>(1);
  const [dayNameDraft, setDayNameDraft] = useState("");
  const [dayRestDraft, setDayRestDraft] = useState(false);

  // Exercise Catalog Picker (all 1,324 exercises)
  const [pickerOpen, setPickerOpen] = useState(false);
  const [exSearch, setExSearch] = useState("");
  const [exResults, setExResults] = useState<ExerciseSummary[]>([]);
  const [exSearching, setExSearching] = useState(false);

  // Edit / Add Workout Item form
  const [itemFormExercise, setItemFormExercise] = useState<ExerciseSummary | null>(null);
  const [editingItem, setEditingItem] = useState<WorkoutItemView | null>(null);
  const [setsDraft, setSetsDraft] = useState("3");
  const [repsDraft, setRepsDraft] = useState("8-12");
  const [restDraft, setRestDraft] = useState("90");
  const [techDraft, setTechDraft] = useState<TrainingTechnique>("STRAIGHT_SETS");
  const [cadenceDraft, setCadenceDraft] = useState("");

  // Import routine modal (ONLY inside Routines)
  const [importOpen, setImportOpen] = useState(false);
  const [importCode, setImportCode] = useState("");
  const [importBusy, setImportBusy] = useState(false);
  const [importError, setImportError] = useState<string | null>(null);

  // Share code modal
  const [sharedCodeModal, setSharedCodeModal] = useState<{
    name: string;
    code: string;
  } | null>(null);
  const [copiedCode, setCopiedCode] = useState(false);

  const [deleteTarget, setDeleteTarget] =
    useState<WorkoutSplitSummaryView | null>(null);
  const [actionBusy, setActionBusy] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const loadData = useCallback(
    async (silent = false) => {
      const calKey = `calendar_${year}`;
      const spKey = "splits_list";
      const [cCal, cSp] = await Promise.all([
        getCached<AnnualCalendarView>(calKey),
        getCached<WorkoutSplitSummaryView[]>(spKey),
      ]);
      if (cCal) setCalendar(cCal);
      if (cSp) setSplits(cSp);
      if (cCal || cSp) setLoading(false);
      else if (!silent) setLoading(true);

      try {
        const [freshCal, freshSplits, freshIntel] = await Promise.all([
          calendarApi.getYear(year),
          splitsApi.list(),
          aiLocalApi.getIntelligence("pt-BR").catch(() => null),
        ]);
        setCalendar(freshCal);
        setSplits(freshSplits);
        if (freshIntel) setIntelligence(freshIntel);
        await Promise.all([
          setCached(calKey, freshCal),
          setCached(spKey, freshSplits),
        ]);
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

  // Search 1,324-exercise catalog
  useEffect(() => {
    if (!pickerOpen) return;
    const timer = setTimeout(async () => {
      setExSearching(true);
      try {
        const page = await exercisesApi.search({
          name: exSearch.trim() || undefined,
          size: 25,
          page: 0,
        });
        setExResults(page.content);
      } catch {
        setExResults([]);
      } finally {
        setExSearching(false);
      }
    }, 260);
    return () => clearTimeout(timer);
  }, [pickerOpen, exSearch]);

  const currentMonthView = useMemo(
    () => calendar?.months.find((m) => m.month === month) ?? null,
    [calendar, month]
  );

  const openSplitEditor = async (splitId: string) => {
    setActionBusy(true);
    try {
      const detail = await splitsApi.getById(splitId);
      setEditingSplit(detail);
      const firstDay = detail.days[0];
      const dow = firstDay?.dayOfWeek ?? 1;
      setEditingDayDow(dow);
      setDayNameDraft(firstDay?.name ?? "Treino A");
      setDayRestDraft(Boolean(firstDay?.restDay));
    } finally {
      setActionBusy(false);
    }
  };

  const activeEditorDay: SplitDayView | null = useMemo(() => {
    if (!editingSplit) return null;
    return editingSplit.days.find((d) => d.dayOfWeek === editingDayDow) ?? null;
  }, [editingSplit, editingDayDow]);

  const selectEditorDow = (dow: number) => {
    setEditingDayDow(dow);
    const found = editingSplit?.days.find((d) => d.dayOfWeek === dow);
    setDayNameDraft(found?.name ?? `Dia ${formatWeekdayShort(dow)}`);
    setDayRestDraft(found ? found.restDay : true);
  };

  const handleSaveDayMeta = async () => {
    if (!editingSplit) return;
    setActionBusy(true);
    try {
      await splitsApi.upsertDay(editingSplit.id, editingDayDow, {
        name: dayNameDraft.trim() || `Dia ${formatWeekdayShort(editingDayDow)}`,
        restDay: dayRestDraft,
      });
      const updated = await splitsApi.getById(editingSplit.id);
      setEditingSplit(updated);
      await invalidateCachePrefix("workout_day_");
      fitraaNative.vibrate("tap");
    } finally {
      setActionBusy(false);
    }
  };

  const handleSaveWorkoutItem = async () => {
    if (!editingSplit || !activeEditorDay) return;
    const exerciseId = editingItem?.exerciseId ?? itemFormExercise?.id;
    if (!exerciseId) return;
    setActionBusy(true);
    try {
      const payload = {
        exerciseId,
        setMode: "STANDARD" as const,
        trainingTechnique: techDraft,
        cadence: cadenceDraft.trim() || null,
        setsCount: Math.max(1, Math.min(15, parseInt(setsDraft, 10) || 3)),
        repsTarget: repsDraft.trim() || "8-12",
        restSeconds: Math.max(15, Math.min(480, parseInt(restDraft, 10) || 90)),
      };
      if (editingItem) {
        await splitsApi.updateItem(
          editingSplit.id,
          activeEditorDay.id,
          editingItem.id,
          payload
        );
      } else {
        await splitsApi.addItem(editingSplit.id, activeEditorDay.id, payload);
      }
      const updated = await splitsApi.getById(editingSplit.id);
      setEditingSplit(updated);
      setItemFormExercise(null);
      setEditingItem(null);
      await invalidateCachePrefix("workout_day_");
      fitraaNative.vibrate("tap");
    } finally {
      setActionBusy(false);
    }
  };

  const handleDeleteWorkoutItem = async (itemId: string) => {
    if (!editingSplit || !activeEditorDay) return;
    setActionBusy(true);
    try {
      await splitsApi.deleteItem(editingSplit.id, activeEditorDay.id, itemId);
      const updated = await splitsApi.getById(editingSplit.id);
      setEditingSplit(updated);
      await invalidateCachePrefix("workout_day_");
    } finally {
      setActionBusy(false);
    }
  };

  const handleCreateManualSplit = async () => {
    if (newSplitName.trim().length < 2) return;
    setActionBusy(true);
    try {
      const created = await splitsApi.create({
        name: newSplitName.trim(),
        splitType: newSplitType,
        daysPerWeek: newSplitDays,
        activate: true,
      });
      await calendarApi.generate(year, created.id);
      setCreateOpen(false);
      setNewSplitName("");
      await invalidateCachePrefix("workout_day_");
      await invalidateCachePrefix("calendar_");
      await loadData(true);
      await openSplitEditor(created.id);
    } finally {
      setActionBusy(false);
    }
  };

  const handleActivateSplit = async (splitId: string) => {
    setActionBusy(true);
    setStatusMsg(null);
    try {
      await splitsApi.activate(splitId);
      await calendarApi.generate(year, splitId);
      await invalidateCachePrefix("workout_day_");
      await invalidateCachePrefix("calendar_");
      await loadData(true);
      fitraaNative.vibrate("tap");
      setStatusMsg("Rotina ativada e sincronizada com Treino e Calendario.");
    } finally {
      setActionBusy(false);
    }
  };

  const handleDeleteSplit = async () => {
    if (!deleteTarget) return;
    setActionBusy(true);
    setStatusMsg(null);
    try {
      const wasActive = deleteTarget.active;
      const remaining = splits.filter((s) => s.id !== deleteTarget.id);
      await splitsApi.delete(deleteTarget.id);
      if (wasActive && remaining.length > 0) {
        await splitsApi.activate(remaining[0].id);
        await calendarApi.generate(year, remaining[0].id);
      }
      await invalidateCachePrefix("workout_day_");
      await invalidateCachePrefix("calendar_");
      await invalidateCachePrefix("splits_");
      setDeleteTarget(null);
      await loadData(true);
      fitraaNative.vibrate("tap");
    } finally {
      setActionBusy(false);
    }
  };

  const handleShareSplit = async (sp: WorkoutSplitSummaryView) => {
    setActionBusy(true);
    try {
      const res = await sharesApi.create(sp.id);
      setCopiedCode(false);
      setSharedCodeModal({ name: sp.name, code: res.shareCode });
    } finally {
      setActionBusy(false);
    }
  };

  const handleImportRoutine = async () => {
    if (!importCode.trim()) return;
    setImportBusy(true);
    setImportError(null);
    try {
      await sharesApi.importByCode(importCode.trim(), {
        activate: true,
        calendarYear: year,
      });
      await invalidateCachePrefix("workout_day_");
      await invalidateCachePrefix("calendar_");
      await invalidateCachePrefix("splits_");
      setImportOpen(false);
      setImportCode("");
      await loadData(true);
      fitraaNative.vibrate("workout_done");
      setStatusMsg("Rotina importada e ativada.");
    } catch (err) {
      setImportError(
        err instanceof Error ? err.message : "Codigo de rotina invalido."
      );
    } finally {
      setImportBusy(false);
    }
  };

  const handleApplySwap = async (workoutItemId: string, newExerciseId: string) => {
    setActionBusy(true);
    try {
      await aiLocalApi.applySwap(workoutItemId, newExerciseId);
      await invalidateCachePrefix("workout_day_");
      await loadData(true);
      fitraaNative.vibrate("tap");
      setStatusMsg("Exercicio atualizado na rotina.");
    } finally {
      setActionBusy(false);
    }
  };

  const changeMonth = (delta: number) => {
    const next = month + delta;
    if (next < 1) {
      setYear((y) => y - 1);
      setMonth(12);
    } else if (next > 12) {
      setYear((y) => y + 1);
      setMonth(1);
    } else {
      setMonth(next);
    }
  };

  const firstDowOffset = useMemo(() => {
    const first = currentMonthView?.days?.[0];
    if (!first) return 0;
    return Math.max(0, first.dayOfWeek - 1);
  }, [currentMonthView]);

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      <View style={[styles.header, { borderBottomColor: colors.border }]}>
        <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
          <Text style={[styles.headerTitle, { color: colors.ink }]}>
            Calendario e Rotinas
          </Text>
          <Pressable
            onPress={() => router.push("/ai-builder")}
            style={[styles.aiTopPill, { backgroundColor: colors.accent }]}
          >
            <Sparkles size={14} color={colors.onAccent} />
            <Text style={{ color: colors.onAccent, fontSize: 12, fontWeight: "800" }}>
              Criar com IA
            </Text>
          </Pressable>
        </View>

        <View
          style={[
            styles.segmentWrap,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          {(
            [
              { key: "CALENDAR", label: "Calendario" },
              { key: "ROUTINES", label: "Rotinas" },
            ] as const
          ).map((item) => {
            const active = tab === item.key;
            return (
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
              void loadData(true);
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

        {loading && !calendar ? (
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
              style={[
                styles.gridCard,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={styles.gridWrap}>
                {Array.from({ length: firstDowOffset }).map((_, i) => (
                  <View key={`pad-${i}`} style={styles.dayCell} />
                ))}
                {(currentMonthView?.days ?? []).map((day) => {
                  const dayNum = Number(day.date.slice(8, 10));
                  const isToday = day.date === todayIso;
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
                      key={day.date}
                      onPress={() => setSelectedDay(day)}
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
                          fontWeight: isToday ? "900" : "600",
                        }}
                      >
                        {dayNum}
                      </Text>
                      <View
                        style={[styles.statusDot, { backgroundColor: dotColor }]}
                      />
                    </Pressable>
                  );
                })}
              </View>

              <View style={styles.legendRow}>
                {[
                  { label: "Concluido", color: colors.success },
                  { label: "Treino", color: colors.accent },
                  { label: "Feriado", color: colors.warning },
                  { label: "Pulado", color: colors.danger },
                ].map((lg) => (
                  <View key={lg.label} style={styles.legendItem}>
                    <View
                      style={[styles.legendDot, { backgroundColor: lg.color }]}
                    />
                    <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                      {lg.label}
                    </Text>
                  </View>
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
                  FERIADOS DO MES
                </Text>
                {(currentMonthView?.days ?? [])
                  .filter((d) => d.holiday)
                  .map((d) => (
                    <View key={d.date} style={styles.holidayRow}>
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
                  { label: "Concluidos", value: calendar.totalCompleted, color: colors.success },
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
          /* ROUTINES TAB */
          <View style={{ gap: 14 }}>
            <View style={{ flexDirection: "row", gap: 8 }}>
              <Pressable
                onPress={() => router.push("/ai-builder")}
                style={[styles.primaryBtn, { backgroundColor: colors.accent, flex: 1 }]}
              >
                <Sparkles size={15} color={colors.onAccent} />
                <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 12 }}>
                  Gerador IA
                </Text>
              </Pressable>
              <Pressable
                onPress={() => setCreateOpen(true)}
                style={[
                  styles.secondaryBtn,
                  { backgroundColor: colors.surface, borderColor: colors.border, flex: 1 },
                ]}
              >
                <Plus size={15} color={colors.ink} />
                <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 12 }}>
                  Nova manual
                </Text>
              </Pressable>
              <Pressable
                onPress={() => {
                  setImportError(null);
                  setImportOpen(true);
                }}
                style={[
                  styles.secondaryBtn,
                  { backgroundColor: colors.surface, borderColor: colors.border, flex: 1 },
                ]}
              >
                <Download size={15} color={colors.ink} />
                <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 12 }}>
                  Importar
                </Text>
              </Pressable>
            </View>

            {(intelligence?.swapSuggestions?.length ?? 0) > 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.sectionEyebrow, { color: colors.accent }]}>
                  TROCAS PONTUAIS SUGERIDAS
                </Text>
                {intelligence!.swapSuggestions.slice(0, 3).map((sw) => (
                  <View
                    key={sw.workoutItemId}
                    style={[
                      styles.swapCard,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                      {sw.splitDayName} · {sw.currentExerciseName}
                    </Text>
                    <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                      {sw.suggestedExerciseName}
                    </Text>
                    <Text style={{ color: colors.inkSecondary, fontSize: 12 }}>
                      {sw.reasonText}
                    </Text>
                    <Pressable
                      onPress={() =>
                        handleApplySwap(sw.workoutItemId, sw.suggestedExerciseId)
                      }
                      disabled={actionBusy}
                      style={[
                        styles.miniBtn,
                        { backgroundColor: colors.accentSoft, borderColor: colors.accent },
                      ]}
                    >
                      <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "800" }}>
                        Trocar somente este exercicio
                      </Text>
                    </Pressable>
                  </View>
                ))}
              </View>
            ) : null}

            {(intelligence?.muscleVolumes?.length ?? 0) > 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>
                  TREINOS NA SEMANA POR GRUPO MUSCULAR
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

            <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>
              SUAS ROTINAS ({splits.length})
            </Text>

            {splits.map((sp) => (
              <View
                key={sp.id}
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
                    <View
                      style={[styles.activeBadge, { backgroundColor: colors.accentSoft }]}
                    >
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
                      onPress={() => handleActivateSplit(sp.id)}
                      disabled={actionBusy}
                      style={[styles.splitBtn, { backgroundColor: colors.accent }]}
                    >
                      <Text style={{ color: colors.onAccent, fontSize: 12, fontWeight: "800" }}>
                        Ativar
                      </Text>
                    </Pressable>
                  ) : null}
                  <Pressable
                    onPress={() => openSplitEditor(sp.id)}
                    disabled={actionBusy}
                    style={[
                      styles.splitBtn,
                      { backgroundColor: colors.surfaceAlt, borderWidth: 1, borderColor: colors.border },
                    ]}
                  >
                    <Edit3 size={13} color={colors.ink} />
                    <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                      Editar
                    </Text>
                  </Pressable>
                  <Pressable
                    onPress={() => handleShareSplit(sp)}
                    disabled={actionBusy}
                    style={[
                      styles.splitBtn,
                      { backgroundColor: colors.surfaceAlt, borderWidth: 1, borderColor: colors.border },
                    ]}
                  >
                    <Share2 size={13} color={colors.ink} />
                    <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                      Codigo
                    </Text>
                  </Pressable>
                  <Pressable
                    onPress={() => setDeleteTarget(sp)}
                    disabled={actionBusy}
                    style={[
                      styles.splitIconBtn,
                      { backgroundColor: `${colors.danger}16`, borderColor: `${colors.danger}44` },
                    ]}
                  >
                    <Trash2 size={15} color={colors.danger} />
                  </Pressable>
                </View>
              </View>
            ))}
          </View>
        )}
      </ScrollView>

      {/* Selected Calendar Day Modal */}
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
                  ? "Concluido"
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

      {/* Create Manual Routine Modal */}
      <AppSheetModal
        visible={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Nova rotina manual"
        subtitle="Monte sua divisao do zero"
      >
        <View style={{ gap: 12 }}>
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
            TIPO DE DIVISAO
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
                  <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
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

          <Pressable
            onPress={handleCreateManualSplit}
            disabled={actionBusy}
            style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
          >
            <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
              Criar e editar exercicios
            </Text>
          </Pressable>
        </View>
      </AppSheetModal>

      {/* Full Routine & Day Editor Modal */}
      <AppSheetModal
        visible={Boolean(editingSplit)}
        onClose={() => setEditingSplit(null)}
        title={editingSplit?.name || "Editar rotina"}
        subtitle="Selecione o dia da semana para gerenciar exercicios"
      >
        {editingSplit ? (
          <View style={{ gap: 12 }}>
            <View style={{ flexDirection: "row", gap: 5 }}>
              {[1, 2, 3, 4, 5, 6, 7].map((dow) => {
                const active = editingDayDow === dow;
                return (
                  <Pressable
                    key={dow}
                    onPress={() => selectEditorDow(dow)}
                    style={[
                      styles.dowBtn,
                      {
                        backgroundColor: active ? colors.accent : colors.canvas,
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
                  </Pressable>
                );
              })}
            </View>

            <View style={{ flexDirection: "row", gap: 8, alignItems: "center" }}>
              <TextInput
                value={dayNameDraft}
                onChangeText={setDayNameDraft}
                placeholder="Nome do treino (ex: Peito e Triceps)"
                placeholderTextColor={colors.inkMuted}
                style={[
                  styles.modalInput,
                  { flex: 1, backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                ]}
              />
              <Pressable
                onPress={handleSaveDayMeta}
                style={[styles.saveMiniBtn, { backgroundColor: colors.accent }]}
              >
                <Check size={16} color={colors.onAccent} />
              </Pressable>
            </View>

            <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
              <Text style={{ color: colors.inkSecondary, fontSize: 13, fontWeight: "700" }}>
                Dia de descanso
              </Text>
              <Switch
                value={dayRestDraft}
                onValueChange={(v) => {
                  setDayRestDraft(v);
                }}
                trackColor={{ false: colors.border, true: colors.accent }}
                thumbColor="#FFFFFF"
              />
            </View>

            {!dayRestDraft && activeEditorDay ? (
              <>
                <Pressable
                  onPress={() => {
                    setExSearch("");
                    setPickerOpen(true);
                  }}
                  style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
                >
                  <Plus size={16} color={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                    Adicionar exercicio (1.324 opcoes)
                  </Text>
                </Pressable>

                {activeEditorDay.items.map((it) => (
                  <View
                    key={it.id}
                    style={[
                      styles.editorExRow,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <ExerciseGif
                      externalId={it.exercise?.externalId}
                      mediaUrl={it.exercise?.mediaUrl}
                      size={48}
                    />
                    <View style={{ flex: 1 }}>
                      <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                        {it.exercise?.namePt || "Exercicio"}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                        {it.setsCount}x{it.repsTarget} · {formatTechniqueShort(it.trainingTechnique)} · {formatSeconds(it.restSeconds)}
                      </Text>
                    </View>
                    <Pressable
                      onPress={() => {
                        setEditingItem(it);
                        setSetsDraft(String(it.setsCount));
                        setRepsDraft(it.repsTarget);
                        setRestDraft(String(it.restSeconds));
                        setTechDraft(it.trainingTechnique);
                        setCadenceDraft(it.cadence || "");
                      }}
                      hitSlop={8}
                    >
                      <Edit3 size={16} color={colors.inkSecondary} />
                    </Pressable>
                    <Pressable
                      onPress={() => handleDeleteWorkoutItem(it.id)}
                      hitSlop={8}
                    >
                      <Trash2 size={16} color={colors.danger} />
                    </Pressable>
                  </View>
                ))}
              </>
            ) : null}
          </View>
        ) : null}
      </AppSheetModal>

      {/* 1,324 Exercise Catalog Picker Modal */}
      <AppSheetModal
        visible={pickerOpen}
        onClose={() => setPickerOpen(false)}
        title="Escolher exercicio"
        subtitle="Catalogo completo com GIFs animados"
      >
        <View style={{ gap: 10 }}>
          <View
            style={[
              styles.searchWrap,
              { backgroundColor: colors.canvas, borderColor: colors.border },
            ]}
          >
            <Search size={16} color={colors.inkMuted} />
            <TextInput
              value={exSearch}
              onChangeText={setExSearch}
              placeholder="Buscar exercicio (ex: supino, agachamento...)"
              placeholderTextColor={colors.inkMuted}
              style={{ flex: 1, color: colors.ink, fontSize: 14 }}
            />
          </View>

          {exSearching ? (
            <ActivityIndicator color={colors.accent} style={{ padding: 20 }} />
          ) : (
            exResults.map((ex) => (
              <Pressable
                key={ex.id}
                onPress={() => {
                  setPickerOpen(false);
                  setEditingItem(null);
                  setItemFormExercise(ex);
                  setSetsDraft("3");
                  setRepsDraft("8-12");
                  setRestDraft("90");
                  setTechDraft("STRAIGHT_SETS");
                  setCadenceDraft("");
                }}
                style={[
                  styles.editorExRow,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <ExerciseGif externalId={ex.externalId} mediaUrl={ex.mediaUrl} size={48} />
                <View style={{ flex: 1 }}>
                  <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                    {ex.namePt}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                    {formatBodyPart(ex.bodyPart)} · {formatTargetMuscle(ex.targetMuscle)} · {formatEquipment(ex.equipment)}
                  </Text>
                </View>
                <Plus size={16} color={colors.accent} />
              </Pressable>
            ))
          )}
        </View>
      </AppSheetModal>

      {/* Add / Edit Workout Item Params Modal */}
      <AppSheetModal
        visible={Boolean(itemFormExercise || editingItem)}
        onClose={() => {
          setItemFormExercise(null);
          setEditingItem(null);
        }}
        title={
          editingItem?.exercise?.namePt ||
          itemFormExercise?.namePt ||
          "Configurar exercicio"
        }
        centered
      >
        <View style={{ gap: 12 }}>
          <View style={{ flexDirection: "row", gap: 8 }}>
            <View style={{ flex: 1, gap: 4 }}>
              <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>SERIES</Text>
              <TextInput
                value={setsDraft}
                onChangeText={setSetsDraft}
                keyboardType="number-pad"
                style={[
                  styles.modalInput,
                  { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                ]}
              />
            </View>
            <View style={{ flex: 1, gap: 4 }}>
              <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>REPS</Text>
              <TextInput
                value={repsDraft}
                onChangeText={setRepsDraft}
                style={[
                  styles.modalInput,
                  { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                ]}
              />
            </View>
            <View style={{ flex: 1, gap: 4 }}>
              <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>DESC. (S)</Text>
              <TextInput
                value={restDraft}
                onChangeText={setRestDraft}
                keyboardType="number-pad"
                style={[
                  styles.modalInput,
                  { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                ]}
              />
            </View>
          </View>

          <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>
            CADENCIA OPCIONAL (EX: 3-1-1-0)
          </Text>
          <TextInput
            value={cadenceDraft}
            onChangeText={setCadenceDraft}
            placeholder="Ex: 3-1-1-0"
            placeholderTextColor={colors.inkMuted}
            style={[
              styles.modalInput,
              { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
            ]}
          />

          <Text style={[styles.sectionEyebrow, { color: colors.inkMuted }]}>
            TECNICA DE TREINO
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
                  <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 11, fontWeight: "700" }}>
                    {formatTechniqueShort(tech)}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Pressable
            onPress={handleSaveWorkoutItem}
            disabled={actionBusy}
            style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
          >
            <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
              Salvar exercicio
            </Text>
          </Pressable>
        </View>
      </AppSheetModal>

      {/* Import Routine Modal */}
      <AppSheetModal
        visible={importOpen}
        onClose={() => setImportOpen(false)}
        title="Importar rotina"
        subtitle="Digite o codigo compartilhado por um amigo"
        centered
      >
        <View style={{ gap: 12 }}>
          {importError ? (
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "600" }}>
              {importError}
            </Text>
          ) : null}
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
          <Pressable
            onPress={handleImportRoutine}
            disabled={importBusy}
            style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
          >
            {importBusy ? (
              <ActivityIndicator size="small" color={colors.onAccent} />
            ) : (
              <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                Importar e ativar
              </Text>
            )}
          </Pressable>
        </View>
      </AppSheetModal>

      {/* Shared Code Modal */}
      <AppSheetModal
        visible={Boolean(sharedCodeModal)}
        onClose={() => setSharedCodeModal(null)}
        title="Codigo da rotina"
        subtitle={sharedCodeModal?.name}
        centered
      >
        {sharedCodeModal ? (
          <View style={{ gap: 14, alignItems: "center" }}>
            <View
              style={[
                styles.codeBox,
                { backgroundColor: colors.canvas, borderColor: colors.accent },
              ]}
            >
              <Text
                style={{
                  color: colors.accent,
                  fontSize: 22,
                  fontWeight: "900",
                  letterSpacing: 2,
                }}
              >
                {sharedCodeModal.code}
              </Text>
            </View>
            <Pressable
              onPress={async () => {
                await Clipboard.setStringAsync(sharedCodeModal.code);
                setCopiedCode(true);
                fitraaNative.vibrate("tap");
              }}
              style={[styles.primaryBtn, { backgroundColor: colors.accent, width: "100%" }]}
            >
              <Copy size={16} color={colors.onAccent} />
              <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                {copiedCode ? "Codigo copiado" : "Copiar codigo"}
              </Text>
            </Pressable>
          </View>
        ) : null}
      </AppSheetModal>

      <ConfirmDialog
        visible={Boolean(deleteTarget)}
        title="Excluir rotina"
        message={`Deseja excluir "${deleteTarget?.name || ""}"? Se ela estiver ativa, outra rotina sera ativada automaticamente.`}
        confirmLabel="Excluir"
        destructive
        busy={actionBusy}
        onConfirm={handleDeleteSplit}
        onCancel={() => setDeleteTarget(null)}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  header: {
    paddingHorizontal: 18,
    paddingTop: 12,
    paddingBottom: 14,
    borderBottomWidth: 1,
    gap: 12,
  },
  headerTitle: { fontSize: 20, fontWeight: "900" },
  aiTopPill: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 12,
    height: 34,
    borderRadius: 11,
  },
  segmentWrap: {
    flexDirection: "row",
    borderRadius: 14,
    borderWidth: 1,
    padding: 4,
    gap: 4,
  },
  segmentBtn: {
    flex: 1,
    height: 36,
    borderRadius: 10,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: { padding: 16, paddingBottom: 34, gap: 14 },
  notice: { borderRadius: 14, borderWidth: 1, padding: 12 },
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
  monthTitle: { fontSize: 17, fontWeight: "900" },
  weekRow: { flexDirection: "row", paddingHorizontal: 8 },
  weekHead: {
    flex: 1,
    textAlign: "center",
    fontSize: 11,
    fontWeight: "800",
  },
  gridCard: { borderRadius: 20, borderWidth: 1, padding: 10, gap: 10 },
  gridWrap: { flexDirection: "row", flexWrap: "wrap" },
  dayCell: {
    width: "14.28%",
    aspectRatio: 1,
    alignItems: "center",
    justifyContent: "center",
    borderRadius: 12,
    gap: 3,
  },
  statusDot: { width: 6, height: 6, borderRadius: 3 },
  legendRow: {
    flexDirection: "row",
    justifyContent: "space-around",
    paddingTop: 6,
  },
  legendItem: { flexDirection: "row", alignItems: "center", gap: 5 },
  legendDot: { width: 8, height: 8, borderRadius: 4 },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 10 },
  sectionEyebrow: { fontSize: 11, fontWeight: "800", letterSpacing: 1.1 },
  holidayRow: { flexDirection: "row", alignItems: "center", gap: 8 },
  statsRow: { flexDirection: "row", gap: 10 },
  statBox: {
    flex: 1,
    borderRadius: 16,
    borderWidth: 1,
    padding: 14,
    alignItems: "center",
  },
  primaryBtn: {
    height: 44,
    borderRadius: 13,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  secondaryBtn: {
    height: 44,
    borderRadius: 13,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  swapCard: { borderRadius: 14, borderWidth: 1, padding: 12, gap: 4 },
  miniBtn: {
    alignSelf: "flex-start",
    marginTop: 6,
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderRadius: 10,
    borderWidth: 1,
  },
  muscleGrid: { flexDirection: "row", flexWrap: "wrap", gap: 8 },
  muscleChip: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    width: "48%",
    paddingHorizontal: 12,
    paddingVertical: 9,
    borderRadius: 12,
    borderWidth: 1,
  },
  splitTop: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 8,
  },
  activeBadge: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 999,
  },
  splitActions: { flexDirection: "row", gap: 6, marginTop: 4 },
  splitBtn: {
    flex: 1,
    height: 36,
    borderRadius: 10,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 5,
  },
  splitIconBtn: {
    width: 36,
    height: 36,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  modalInput: {
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 14,
  },
  chipWrap: { flexDirection: "row", flexWrap: "wrap", gap: 7 },
  chip: {
    paddingHorizontal: 11,
    paddingVertical: 7,
    borderRadius: 9,
    borderWidth: 1,
  },
  dayPill: {
    flex: 1,
    height: 40,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  dowBtn: {
    flex: 1,
    height: 36,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  saveMiniBtn: {
    width: 44,
    height: 44,
    borderRadius: 12,
    alignItems: "center",
    justifyContent: "center",
  },
  editorExRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    padding: 10,
    borderRadius: 13,
    borderWidth: 1,
  },
  searchWrap: {
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
  },
  codeInput: {
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    fontSize: 16,
    fontWeight: "800",
    textAlign: "center",
    letterSpacing: 1.5,
  },
  codeBox: {
    width: "100%",
    paddingVertical: 18,
    borderRadius: 16,
    borderWidth: 1,
    alignItems: "center",
  },
});
