import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Modal,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { activateKeepAwakeAsync, deactivateKeepAwake } from "expo-keep-awake";
import {
  AlertTriangle,
  Check,
  CheckCircle2,
  FastForward,
  Flame,
  Minus,
  Pause,
  Play,
  Plus,
  RotateCcw,
  SlidersHorizontal,
  Trash2,
  Trophy,
  Volume2,
  VolumeX,
  X,
} from "lucide-react-native";
import { useTheme } from "../contexts/ThemeContext";
import { progressApi, workoutsApi } from "../lib/endpoints";
import {
  decodeCadence,
  formatSeconds,
  formatTechniqueShort,
  MAX_BARBELL_TOTAL_KG,
} from "../lib/format";
import { fitraaNative } from "../lib/nativeBridge";
import {
  type AdaptiveTimerState,
  type TimerEvent,
  adjustCurrentPhaseSeconds,
  advancePhase,
  computeWarmupRampSets,
  createConfigFromWorkoutItem,
  createInitialState,
  formatTimerClock,
  getBlockUnitLabel,
  getTechniquePhaseCue,
  getTimerSnapshot,
  pause,
  reset,
  resume,
  start,
  supportsIntraRestMode,
  tick,
  updateConfig,
} from "../lib/adaptiveTimerEngine";
import type {
  ExerciseProgressDetailResponse,
  InstantSetFeedback,
  WeightUnit,
  WorkoutItemView,
  WorkoutSetLogView,
} from "../lib/types";

interface AdaptiveTimerModalProps {
  visible: boolean;
  logId: string | null;
  item: WorkoutItemView | null;
  loggedSets: WorkoutSetLogView[];
  weightUnit: WeightUnit;
  splitDayName?: string | null;
  onClose: () => void;
  onSetRecorded: (setLog: WorkoutSetLogView) => void;
  onSetDeleted: (setLogId: string) => void;
}

interface PendingSetCapture {
  setNumber: number;
  event: Extract<TimerEvent, { type: "SET_COMPLETED" }>;
}

const RPE_OPTIONS = [6, 7, 8, 9, 10];

export function AdaptiveTimerModal({
  visible,
  logId,
  item,
  loggedSets,
  weightUnit,
  splitDayName,
  onClose,
  onSetRecorded,
  onSetDeleted,
}: AdaptiveTimerModalProps) {
  const {
    colors,
    soundEnabled,
    soundProfile,
    hapticsEnabled,
    keepScreenAwake,
    prepareSeconds,
  } = useTheme();
  const insets = useSafeAreaInsets();

  const unitLabel = weightUnit.toLowerCase();

  const initialConfig = useMemo(() => {
    const base = item
      ? createConfigFromWorkoutItem(item, splitDayName)
      : createConfigFromWorkoutItem({
          setMode: "STANDARD",
          trainingTechnique: "STRAIGHT_SETS",
          setsCount: 3,
          workSeconds: 40,
          restSeconds: 60,
          intraRestSeconds: null,
          clustersPerSet: null,
        });
    return { ...base, prepareSeconds };
  }, [item, splitDayName, prepareSeconds]);

  const [timerState, setTimerState] = useState<AdaptiveTimerState>(() =>
    createInitialState(initialConfig)
  );
  const [nowMs, setNowMs] = useState(() => Date.now());
  const [muted, setMuted] = useState(!soundEnabled);
  const [showConfig, setShowConfig] = useState(false);
  const [showWarmup, setShowWarmup] = useState(false);
  const [completedWarmups, setCompletedWarmups] = useState<number[]>([]);

  const [history, setHistory] = useState<ExerciseProgressDetailResponse | null>(
    null
  );
  const [workingWeight, setWorkingWeight] = useState("");
  const [pendingCapture, setPendingCapture] =
    useState<PendingSetCapture | null>(null);
  const [popupWeight, setPopupWeight] = useState("");
  const [popupReps, setPopupReps] = useState("10");
  const [popupRpe, setPopupRpe] = useState<number>(8);
  const [popupCompletedToEnd, setPopupCompletedToEnd] = useState(true);
  const [savingSet, setSavingSet] = useState(false);
  const [instantFeedback, setInstantFeedback] =
    useState<InstantSetFeedback | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);

  // Live config drafts
  const [setsDraft, setSetsDraft] = useState(String(initialConfig.setsCount));
  const [workDraft, setWorkDraft] = useState(String(initialConfig.workSeconds));
  const [restDraft, setRestDraft] = useState(String(initialConfig.restSeconds));
  const [clustersDraft, setClustersDraft] = useState(
    String(initialConfig.clustersPerSet)
  );
  const [intraRestDraft, setIntraRestDraft] = useState(
    String(initialConfig.intraRestSeconds)
  );

  const stateRef = useRef(timerState);
  stateRef.current = timerState;
  const weightRef = useRef(workingWeight);
  weightRef.current = workingWeight;
  const loggedSetsRef = useRef(loggedSets);
  loggedSetsRef.current = loggedSets;

  // Reset on open
  useEffect(() => {
    if (!visible || !item) return;
    const fresh = createInitialState(initialConfig);
    setTimerState(fresh);
    stateRef.current = fresh;
    setNowMs(Date.now());
    setMuted(!soundEnabled);
    setShowConfig(false);
    setShowWarmup(false);
    setCompletedWarmups([]);
    setPendingCapture(null);
    setInstantFeedback(null);
    setSaveError(null);
    setSetsDraft(String(initialConfig.setsCount));
    setWorkDraft(String(initialConfig.workSeconds));
    setRestDraft(String(initialConfig.restSeconds));
    setClustersDraft(String(initialConfig.clustersPerSet));
    setIntraRestDraft(String(initialConfig.intraRestSeconds));

    const lastLogged = loggedSets[loggedSets.length - 1];
    const baseW = lastLogged?.weightUsed ?? item.targetWeight ?? null;
    setWorkingWeight(baseW != null ? String(baseW) : "");

    let active = true;
    setHistory(null);
    void progressApi
      .getExerciseProgress(item.exerciseId)
      .then((res) => {
        if (!active) return;
        setHistory(res);
        if (!weightRef.current) {
          const suggested =
            res.coachRecommendation?.recommendedWeight ?? res.lastWeight;
          if (suggested != null) setWorkingWeight(String(suggested));
        }
      })
      .catch(() => undefined);

    return () => {
      active = false;
    };
  }, [visible, item?.id, initialConfig, soundEnabled]);

  // Keep screen awake while running
  useEffect(() => {
    if (visible && timerState.status === "RUNNING" && keepScreenAwake) {
      void activateKeepAwakeAsync("fitraa-adaptive-timer");
    } else {
      void deactivateKeepAwake("fitraa-adaptive-timer");
    }
    return () => {
      void deactivateKeepAwake("fitraa-adaptive-timer");
    };
  }, [visible, timerState.status, keepScreenAwake]);

  const handleEngineEvents = useCallback(
    (events: TimerEvent[]) => {
      for (const ev of events) {
        if (ev.type === "COUNTDOWN_TICK") {
          if (!muted) fitraaNative.playCue("countdown", true, soundProfile);
          if (hapticsEnabled) fitraaNative.vibrate("tick");
        } else if (
          ev.type === "WORK_STARTED" ||
          ev.type === "REST_STARTED" ||
          ev.type === "INTRA_REST_STARTED" ||
          ev.type === "REST_ENDED"
        ) {
          if (!muted) {
            fitraaNative.playCue(
              ev.type === "WORK_STARTED" || ev.type === "REST_ENDED"
                ? "rest_end"
                : "prompt",
              true,
              soundProfile
            );
          }
          if (hapticsEnabled) fitraaNative.vibrate("rest_end");
        } else if (ev.type === "EXERCISE_COMPLETED") {
          if (!muted) fitraaNative.playCue("workout_done", true, soundProfile);
          if (hapticsEnabled) fitraaNative.vibrate("workout_done");
        } else if (ev.type === "SET_COMPLETED") {
          if (hapticsEnabled) fitraaNative.vibrate("rest_end");
          const nextNum = Math.max(
            ev.setNumber,
            loggedSetsRef.current.length + 1
          );
          const defaultReps =
            item?.repsTarget?.match(/\d+/)?.[0] ??
            (history?.lastReps ? String(history.lastReps) : "10");
          setPopupWeight(weightRef.current);
          setPopupReps(defaultReps);
          setPopupRpe(8);
          setPopupCompletedToEnd(true);
          setSaveError(null);
          setPendingCapture({ setNumber: nextNum, event: ev });
        }
      }
    },
    [muted, hapticsEnabled, soundProfile, item?.repsTarget, history?.lastReps]
  );

  // 200ms high-precision ticker
  useEffect(() => {
    if (!visible || timerState.status !== "RUNNING") return;
    const interval = setInterval(() => {
      const now = Date.now();
      setNowMs(now);
      const res = tick(stateRef.current, now);
      if (res.events.length > 0 || res.state !== stateRef.current) {
        stateRef.current = res.state;
        setTimerState(res.state);
        if (res.events.length > 0) handleEngineEvents(res.events);
      }
    }, 200);
    return () => clearInterval(interval);
  }, [visible, timerState.status, handleEngineEvents]);

  const applyTransition = (
    fn: (s: AdaptiveTimerState, now: number) => {
      state: AdaptiveTimerState;
      events: TimerEvent[];
    }
  ) => {
    const now = Date.now();
    setNowMs(now);
    const res = fn(stateRef.current, now);
    stateRef.current = res.state;
    setTimerState(res.state);
    if (res.events.length > 0) handleEngineEvents(res.events);
  };

  const handleSaveCapturedSet = async () => {
    if (!pendingCapture || !logId || !item) return;
    setSavingSet(true);
    setSaveError(null);
    const parsedW = popupWeight.trim()
      ? Math.min(
          MAX_BARBELL_TOTAL_KG,
          Math.max(0, Number(popupWeight.replace(",", ".")))
        )
      : null;
    const parsedReps = Math.max(
      0,
      Math.min(500, parseInt(popupReps, 10) || 0)
    );
    if (parsedW != null && Number.isFinite(parsedW)) {
      setWorkingWeight(String(parsedW));
    }

    try {
      const recorded = await workoutsApi.recordSetLog(logId, {
        workoutItemId: item.id,
        exerciseId: item.exerciseId,
        setNumber: pendingCapture.setNumber,
        setMode: item.setMode,
        trainingTechnique: item.trainingTechnique,
        repsCompleted: parsedReps,
        weightUsed: Number.isFinite(parsedW) ? parsedW : null,
        workSecondsActual: pendingCapture.event.workSecondsActual,
        restSecondsActual: pendingCapture.event.restSecondsActual,
        intraRestSecondsActual:
          pendingCapture.event.intraRestSecondsActual > 0
            ? pendingCapture.event.intraRestSecondsActual
            : null,
        clustersCompleted:
          pendingCapture.event.clustersCompleted > 1
            ? pendingCapture.event.clustersCompleted
            : null,
        completedToEnd: popupCompletedToEnd,
        rpe: popupRpe,
      });
      onSetRecorded(recorded);
      if (recorded.instantFeedback) {
        setInstantFeedback(recorded.instantFeedback);
      }
      setPendingCapture(null);
      if (hapticsEnabled) fitraaNative.vibrate("tap");
    } catch (err) {
      setSaveError(
        err instanceof Error ? err.message : "Erro ao salvar série."
      );
    } finally {
      setSavingSet(false);
    }
  };

  const handleDeleteLoggedSet = async (setLogId: string) => {
    if (!logId) return;
    try {
      await workoutsApi.deleteSetLog(logId, setLogId);
      onSetDeleted(setLogId);
    } catch {
      /* ignore */
    }
  };

  const handleApplyLiveConfig = () => {
    const sets = Math.max(1, Math.min(20, parseInt(setsDraft, 10) || 3));
    const work = Math.max(10, Math.min(600, parseInt(workDraft, 10) || 40));
    const rest = Math.max(10, Math.min(600, parseInt(restDraft, 10) || 60));
    const clusters = Math.max(
      1,
      Math.min(10, parseInt(clustersDraft, 10) || 1)
    );
    const intra = Math.max(
      5,
      Math.min(120, parseInt(intraRestDraft, 10) || 15)
    );
    const res = updateConfig(
      stateRef.current,
      {
        setsCount: sets,
        workSeconds: work,
        restSeconds: rest,
        clustersPerSet: clusters,
        intraRestSeconds: intra,
      },
      Date.now()
    );
    stateRef.current = res.state;
    setTimerState(res.state);
    setShowConfig(false);
    fitraaNative.vibrate("tap");
  };

  const stepWeight = (
    val: string,
    setter: (v: string) => void,
    delta: number
  ) => {
    const cur = Number(val.replace(",", ".")) || 0;
    const next = Math.min(MAX_BARBELL_TOTAL_KG, Math.max(0, cur + delta));
    setter(String(Math.round(next * 100) / 100));
    if (hapticsEnabled) fitraaNative.vibrate("tick");
  };

  const snapshot = getTimerSnapshot(timerState, nowMs);
  const phaseCue = getTechniquePhaseCue(timerState, "pt-BR");
  const cadenceText =
    decodeCadence(
      item?.cadence,
      item?.exercise?.nameEn || item?.exercise?.namePt
    ) || phaseCue.cadenceGuide;
  const hasIntra = supportsIntraRestMode(timerState.config.setMode);
  const blockUnit = getBlockUnitLabel(
    timerState.config.setMode,
    timerState.config.trainingTechnique,
    "pt-BR"
  );

  const warmupSets = useMemo(() => {
    const num = Number(workingWeight.replace(",", "."));
    if (!Number.isFinite(num) || num < 20) return [];
    return computeWarmupRampSets(num, weightUnit);
  }, [workingWeight, weightUnit]);

  const safetyWarn = useMemo(() => {
    const safety = history?.loadSafety;
    const candidate = Number((pendingCapture ? popupWeight : workingWeight).replace(",", "."));
    if (!safety || !Number.isFinite(candidate) || candidate <= 0) return null;
    if (candidate >= safety.highRiskThresholdWeight) {
      return {
        level: "HIGH" as const,
        text: `Carga acima do teto seguro (${safety.highRiskThresholdWeight} ${unitLabel}). Reduza ou use apoio.`,
      };
    }
    if (candidate >= safety.cautionThresholdWeight) {
      return {
        level: "CAUTION" as const,
        text: `Zona de atenção (acima de ${safety.cautionThresholdWeight} ${unitLabel}). Mantenha técnica rigorosa.`,
      };
    }
    return null;
  }, [history?.loadSafety, popupWeight, workingWeight, pendingCapture, unitLabel]);

  const phaseTitle =
    timerState.phase === "PREPARE"
      ? "PREPARE-SE"
      : timerState.phase === "WORK"
        ? `SÉRIE ${timerState.currentSet} DE ${timerState.config.setsCount}`
        : timerState.phase === "INTRA_REST"
          ? `PAUSA INTRA-SÉRIE (${blockUnit} ${timerState.currentCluster}/${timerState.config.clustersPerSet})`
          : timerState.phase === "REST"
            ? `DESCANSO · PRÓXIMA SÉRIE ${Math.min(timerState.config.setsCount, timerState.currentSet + 1)}`
            : timerState.phase === "COMPLETED"
              ? "EXERCÍCIO CONCLUÍDO"
              : "PRONTO PARA INICIAR";

  const phaseColor =
    timerState.phase === "WORK"
      ? colors.accent
      : timerState.phase === "REST" || timerState.phase === "INTRA_REST"
        ? "#3B82F6"
        : timerState.phase === "COMPLETED"
          ? colors.success
          : colors.warning;

  if (!item) return null;

  return (
    <Modal
      visible={visible}
      animationType="slide"
      statusBarTranslucent
      onRequestClose={onClose}
    >
      <View
        style={[
          styles.safe,
          {
            backgroundColor: colors.canvas,
            paddingTop: Math.max(insets.top, 24),
            paddingBottom: Math.max(insets.bottom, 12),
          },
        ]}
      >
        {/* Top Bar */}
        <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
          <View style={{ flex: 1 }}>
            <Text
              style={{ color: colors.ink, fontSize: 16, fontWeight: "900" }}
              numberOfLines={1}
            >
              {item.exercise?.namePt || "Exercício"}
            </Text>
            <View style={{ flexDirection: "row", alignItems: "center", gap: 8, marginTop: 2 }}>
              <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                {formatTechniqueShort(item.trainingTechnique)}
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                {timerState.config.setsCount} x {item.repsTarget} ·{" "}
                {formatSeconds(timerState.config.restSeconds)}
              </Text>
            </View>
          </View>

          <View style={{ flexDirection: "row", gap: 8 }}>
            <Pressable
              onPress={() => setMuted((m) => !m)}
              style={[
                styles.iconBtn,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              {muted ? (
                <VolumeX size={17} color={colors.inkMuted} />
              ) : (
                <Volume2 size={17} color={colors.ink} />
              )}
            </Pressable>
            <Pressable
              onPress={() => setShowConfig((v) => !v)}
              style={[
                styles.iconBtn,
                {
                  backgroundColor: showConfig ? colors.accentSoft : colors.surface,
                  borderColor: showConfig ? colors.accent : colors.border,
                },
              ]}
            >
              <SlidersHorizontal
                size={17}
                color={showConfig ? colors.accent : colors.ink}
              />
            </Pressable>
            <Pressable
              onPress={onClose}
              style={[
                styles.iconBtn,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <X size={18} color={colors.ink} />
            </Pressable>
          </View>
        </View>

        <KeyboardAvoidingView
          style={{ flex: 1 }}
          behavior={Platform.OS === "ios" ? "padding" : undefined}
          keyboardVerticalOffset={Platform.OS === "ios" ? 64 : 0}
        >
        <ScrollView
          contentContainerStyle={[
            styles.scroll,
            { paddingBottom: Math.max(40, insets.bottom + 24) },
          ]}
          showsVerticalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
        >
          {/* Series Division Strip (S1, S2, S3, S4...) */}
          <View style={styles.seriesStrip}>
            {Array.from({ length: timerState.config.setsCount }).map((_, i) => {
              const setNum = i + 1;
              const isDone =
                setNum <= loggedSets.length ||
                timerState.phase === "COMPLETED" ||
                setNum < timerState.currentSet;
              const isCurrent =
                setNum === timerState.currentSet &&
                timerState.phase !== "IDLE" &&
                timerState.phase !== "COMPLETED";
              return (
                <View
                  key={setNum}
                  style={[
                    styles.setPill,
                    {
                      backgroundColor: isDone
                        ? `${colors.success}22`
                        : isCurrent
                          ? colors.accentSoft
                          : colors.surface,
                      borderColor: isDone
                        ? colors.success
                        : isCurrent
                          ? colors.accent
                          : colors.border,
                    },
                  ]}
                >
                  {isDone ? (
                    <Check size={12} color={colors.success} />
                  ) : null}
                  <Text
                    style={{
                      color: isDone
                        ? colors.success
                        : isCurrent
                          ? colors.accent
                          : colors.inkMuted,
                      fontSize: 12,
                      fontWeight: "800",
                    }}
                  >
                    S{setNum}
                  </Text>
                </View>
              );
            })}
          </View>

          {/* Intra-set Cluster / Rest-Pause Division Strip */}
          {hasIntra && timerState.config.clustersPerSet > 1 ? (
            <View style={styles.clusterRow}>
              <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "700" }}>
                {blockUnit}:
              </Text>
              {Array.from({ length: timerState.config.clustersPerSet }).map(
                (_, idx) => {
                  const num = idx + 1;
                  const active =
                    num === timerState.currentCluster &&
                    (timerState.phase === "WORK" ||
                      timerState.phase === "INTRA_REST");
                  const passed = num < timerState.currentCluster;
                  return (
                    <View
                      key={num}
                      style={[
                        styles.clusterDot,
                        {
                          backgroundColor: active
                            ? colors.accent
                            : passed
                              ? colors.success
                              : colors.surfaceAlt,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color:
                            active || passed ? "#FFFFFF" : colors.inkMuted,
                          fontSize: 10,
                          fontWeight: "800",
                        }}
                      >
                        {num}
                      </Text>
                    </View>
                  );
                }
              )}
            </View>
          ) : null}

          {/* Live Config Editor */}
          {showConfig ? (
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.accent },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                AJUSTAR TEMPOS E SÉRIES
              </Text>
              <View style={styles.configGrid}>
                <View style={styles.configField}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>SÉRIES</Text>
                  <TextInput
                    value={setsDraft}
                    onChangeText={setSetsDraft}
                    keyboardType="number-pad"
                    style={[
                      styles.smallInput,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                    ]}
                  />
                </View>
                <View style={styles.configField}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>EXECUÇÃO (S)</Text>
                  <TextInput
                    value={workDraft}
                    onChangeText={setWorkDraft}
                    keyboardType="number-pad"
                    style={[
                      styles.smallInput,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                    ]}
                  />
                </View>
                <View style={styles.configField}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>DESCANSO (S)</Text>
                  <TextInput
                    value={restDraft}
                    onChangeText={setRestDraft}
                    keyboardType="number-pad"
                    style={[
                      styles.smallInput,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                    ]}
                  />
                </View>
              </View>
              {hasIntra ? (
                <View style={styles.configGrid}>
                  <View style={styles.configField}>
                    <Text style={[styles.micro, { color: colors.inkMuted }]}>BLOCOS</Text>
                    <TextInput
                      value={clustersDraft}
                      onChangeText={setClustersDraft}
                      keyboardType="number-pad"
                      style={[
                        styles.smallInput,
                        { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                      ]}
                    />
                  </View>
                  <View style={styles.configField}>
                    <Text style={[styles.micro, { color: colors.inkMuted }]}>INTRA-PAUSA (S)</Text>
                    <TextInput
                      value={intraRestDraft}
                      onChangeText={setIntraRestDraft}
                      keyboardType="number-pad"
                      style={[
                        styles.smallInput,
                        { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                      ]}
                    />
                  </View>
                </View>
              ) : null}
              <Pressable
                onPress={handleApplyLiveConfig}
                style={[styles.primaryBtn, { backgroundColor: colors.accent, height: 42 }]}
              >
                <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 13 }}>
                  Aplicar ajustes
                </Text>
              </Pressable>
            </View>
          ) : null}

          {/* Instant Coach Feedback Banner */}
          {instantFeedback ? (
            <View
              style={[
                styles.feedbackCard,
                {
                  backgroundColor: colors.accentSoft,
                  borderColor: colors.accent,
                },
              ]}
            >
              <Trophy size={16} color={colors.accent} />
              <View style={{ flex: 1 }}>
                <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                  {instantFeedback.title}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12 }}>
                  {instantFeedback.message}
                </Text>
              </View>
            </View>
          ) : null}

          {/* Main Phase Clock Card */}
          <View
            style={[
              styles.clockCard,
              { backgroundColor: colors.card, borderColor: phaseColor },
            ]}
          >
            <Text style={[styles.phaseEyebrow, { color: phaseColor }]}>
              {phaseTitle}
            </Text>

            <Text style={[styles.bigClock, { color: colors.ink }]}>
              {timerState.phase === "IDLE"
                ? formatTimerClock(timerState.config.workSeconds * 1000)
                : timerState.phase === "COMPLETED"
                  ? "00:00"
                  : formatTimerClock(snapshot.displayMs)}
            </Text>

            <View style={[styles.progressTrack, { backgroundColor: colors.surfaceAlt }]}>
              <View
                style={[
                  styles.progressFill,
                  {
                    backgroundColor: phaseColor,
                    width: `${Math.round(snapshot.progress * 100)}%`,
                  },
                ]}
              />
            </View>

            {cadenceText ? (
              <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800", marginTop: 6 }}>
                CADÊNCIA: {cadenceText}
              </Text>
            ) : null}

            {phaseCue.subtitle ? (
              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 12,
                  textAlign: "center",
                  marginTop: 4,
                  lineHeight: 17,
                }}
              >
                {phaseCue.subtitle}
              </Text>
            ) : null}

            {/* Primary Controls */}
            {timerState.phase === "IDLE" ? (
              <View style={{ width: "100%", gap: 12, marginTop: 12 }}>
                <View style={styles.weightStepperRow}>
                  <Pressable
                    onPress={() => stepWeight(workingWeight, setWorkingWeight, -2.5)}
                    style={[
                      styles.stepBtn,
                      { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                    ]}
                  >
                    <Minus size={16} color={colors.ink} />
                  </Pressable>
                  <View style={{ flex: 1, alignItems: "center" }}>
                    <Text style={[styles.micro, { color: colors.inkMuted }]}>
                      CARGA DE TRABALHO ({unitLabel.toUpperCase()})
                    </Text>
                    <TextInput
                      value={workingWeight}
                      onChangeText={setWorkingWeight}
                      placeholder="0"
                      placeholderTextColor={colors.inkMuted}
                      keyboardType="decimal-pad"
                      style={[styles.weightCenterInput, { color: colors.ink }]}
                    />
                  </View>
                  <Pressable
                    onPress={() => stepWeight(workingWeight, setWorkingWeight, 2.5)}
                    style={[
                      styles.stepBtn,
                      { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                    ]}
                  >
                    <Plus size={16} color={colors.ink} />
                  </Pressable>
                </View>

                <Pressable
                  onPress={() => applyTransition(start)}
                  style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
                >
                  <Play size={18} color={colors.onAccent} fill={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontSize: 15, fontWeight: "900" }}>
                    Iniciar Série {loggedSets.length + 1}
                  </Text>
                </Pressable>
              </View>
            ) : timerState.phase === "COMPLETED" ? (
              <View style={{ flexDirection: "row", gap: 10, width: "100%", marginTop: 12 }}>
                <Pressable
                  onPress={() => {
                    const fresh = reset(stateRef.current.config);
                    stateRef.current = fresh;
                    setTimerState(fresh);
                  }}
                  style={[
                    styles.secondaryBtn,
                    { backgroundColor: colors.surfaceAlt, borderColor: colors.border, flex: 1 },
                  ]}
                >
                  <RotateCcw size={16} color={colors.ink} />
                  <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 13 }}>
                    Reiniciar
                  </Text>
                </Pressable>
                <Pressable
                  onPress={onClose}
                  style={[styles.primaryBtn, { backgroundColor: colors.success, flex: 1 }]}
                >
                  <CheckCircle2 size={17} color="#FFFFFF" />
                  <Text style={{ color: "#FFFFFF", fontWeight: "800", fontSize: 14 }}>
                    Voltar ao treino
                  </Text>
                </Pressable>
              </View>
            ) : (
              <View style={{ width: "100%", gap: 10, marginTop: 12 }}>
                <View style={{ flexDirection: "row", gap: 10 }}>
                  <Pressable
                    onPress={() =>
                      applyTransition(
                        timerState.status === "RUNNING" ? pause : resume
                      )
                    }
                    style={[
                      styles.secondaryBtn,
                      { backgroundColor: colors.surfaceAlt, borderColor: colors.border, flex: 1 },
                    ]}
                  >
                    {timerState.status === "RUNNING" ? (
                      <>
                        <Pause size={16} color={colors.ink} />
                        <Text style={{ color: colors.ink, fontWeight: "800", fontSize: 14 }}>
                          Pausar
                        </Text>
                      </>
                    ) : (
                      <>
                        <Play size={16} color={colors.ink} />
                        <Text style={{ color: colors.ink, fontWeight: "800", fontSize: 14 }}>
                          Retomar
                        </Text>
                      </>
                    )}
                  </Pressable>

                  <Pressable
                    onPress={() => applyTransition(advancePhase)}
                    style={[styles.primaryBtn, { backgroundColor: phaseColor, flex: 1.3 }]}
                  >
                    <FastForward size={16} color="#FFFFFF" />
                    <Text style={{ color: "#FFFFFF", fontWeight: "800", fontSize: 14 }}>
                      {timerState.phase === "WORK"
                        ? "Concluir série"
                        : "Pular fase"}
                    </Text>
                  </Pressable>
                </View>

                {timerState.phase === "REST" ||
                timerState.phase === "INTRA_REST" ? (
                  <View style={{ flexDirection: "row", gap: 8 }}>
                    <Pressable
                      onPress={() => {
                        const next = adjustCurrentPhaseSeconds(
                          stateRef.current,
                          -15,
                          Date.now()
                        );
                        stateRef.current = next;
                        setTimerState(next);
                      }}
                      style={[
                        styles.adjustPill,
                        { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                      ]}
                    >
                      <Text style={{ color: colors.ink, fontWeight: "800", fontSize: 13 }}>
                        -15s
                      </Text>
                    </Pressable>
                    <Pressable
                      onPress={() => {
                        const next = adjustCurrentPhaseSeconds(
                          stateRef.current,
                          15,
                          Date.now()
                        );
                        stateRef.current = next;
                        setTimerState(next);
                      }}
                      style={[
                        styles.adjustPill,
                        { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
                      ]}
                    >
                      <Text style={{ color: colors.ink, fontWeight: "800", fontSize: 13 }}>
                        +15s
                      </Text>
                    </Pressable>
                  </View>
                ) : null}
              </View>
            )}
          </View>

          {/* Load Safety Warning */}
          {safetyWarn ? (
            <View
              style={[
                styles.safetyBox,
                {
                  backgroundColor:
                    safetyWarn.level === "HIGH"
                      ? `${colors.danger}1A`
                      : `${colors.warning}1A`,
                  borderColor:
                    safetyWarn.level === "HIGH"
                      ? colors.danger
                      : colors.warning,
                },
              ]}
            >
              <AlertTriangle
                size={16}
                color={
                  safetyWarn.level === "HIGH" ? colors.danger : colors.warning
                }
              />
              <Text style={{ color: colors.ink, fontSize: 12, flex: 1 }}>
                {safetyWarn.text}
              </Text>
            </View>
          ) : null}

          {/* Post-Set Registration Card (Weight + Reps + RPE + Completed to end) */}
          {pendingCapture ? (
            <View
              style={[
                styles.captureCard,
                { backgroundColor: colors.card, borderColor: colors.accent },
              ]}
            >
              <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
                <Text style={[styles.eyebrow, { color: colors.accent }]}>
                  REGISTRAR SÉRIE {pendingCapture.setNumber}
                </Text>
                <Pressable onPress={() => setPendingCapture(null)}>
                  <X size={16} color={colors.inkMuted} />
                </Pressable>
              </View>

              {saveError ? (
                <Text style={{ color: colors.danger, fontSize: 12, fontWeight: "700" }}>
                  {saveError}
                </Text>
              ) : null}

              <View style={{ flexDirection: "row", gap: 10 }}>
                <View style={{ flex: 1, gap: 6 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>
                    PESO ({unitLabel.toUpperCase()})
                  </Text>
                  <View style={styles.inlineStepper}>
                    <Pressable
                      onPress={() => stepWeight(popupWeight, setPopupWeight, -2.5)}
                      style={[styles.miniStep, { backgroundColor: colors.surfaceAlt }]}
                    >
                      <Minus size={14} color={colors.ink} />
                    </Pressable>
                    <TextInput
                      value={popupWeight}
                      onChangeText={setPopupWeight}
                      keyboardType="decimal-pad"
                      style={[styles.miniNumInput, { color: colors.ink }]}
                    />
                    <Pressable
                      onPress={() => stepWeight(popupWeight, setPopupWeight, 2.5)}
                      style={[styles.miniStep, { backgroundColor: colors.surfaceAlt }]}
                    >
                      <Plus size={14} color={colors.ink} />
                    </Pressable>
                  </View>
                </View>

                <View style={{ flex: 1, gap: 6 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>
                    REPETIÇÕES
                  </Text>
                  <View style={styles.inlineStepper}>
                    <Pressable
                      onPress={() =>
                        setPopupReps((r) =>
                          String(Math.max(0, (parseInt(r, 10) || 0) - 1))
                        )
                      }
                      style={[styles.miniStep, { backgroundColor: colors.surfaceAlt }]}
                    >
                      <Minus size={14} color={colors.ink} />
                    </Pressable>
                    <TextInput
                      value={popupReps}
                      onChangeText={setPopupReps}
                      keyboardType="number-pad"
                      style={[styles.miniNumInput, { color: colors.ink }]}
                    />
                    <Pressable
                      onPress={() =>
                        setPopupReps((r) =>
                          String((parseInt(r, 10) || 0) + 1)
                        )
                      }
                      style={[styles.miniStep, { backgroundColor: colors.surfaceAlt }]}
                    >
                      <Plus size={14} color={colors.ink} />
                    </Pressable>
                  </View>
                </View>
              </View>

              {/* RPE Selector */}
              <View style={{ gap: 6 }}>
                <Text style={[styles.micro, { color: colors.inkMuted }]}>
                  ESFORÇO (RPE)
                </Text>
                <View style={{ flexDirection: "row", gap: 6 }}>
                  {RPE_OPTIONS.map((r) => {
                    const active = popupRpe === r;
                    return (
                      <Pressable
                        key={r}
                        onPress={() => setPopupRpe(r)}
                        style={[
                          styles.rpeBtn,
                          {
                            backgroundColor: active
                              ? colors.accent
                              : colors.canvas,
                            borderColor: active ? colors.accent : colors.border,
                          },
                        ]}
                      >
                        <Text
                          style={{
                            color: active ? colors.onAccent : colors.ink,
                            fontWeight: "800",
                            fontSize: 13,
                          }}
                        >
                          {r}
                        </Text>
                      </Pressable>
                    );
                  })}
                </View>
              </View>

              {/* Completed to end toggle */}
              <View style={{ flexDirection: "row", gap: 8 }}>
                <Pressable
                  onPress={() => setPopupCompletedToEnd(true)}
                  style={[
                    styles.toggleChip,
                    {
                      backgroundColor: popupCompletedToEnd
                        ? `${colors.success}22`
                        : colors.canvas,
                      borderColor: popupCompletedToEnd
                        ? colors.success
                        : colors.border,
                    },
                  ]}
                >
                  <Text
                    style={{
                      color: popupCompletedToEnd
                        ? colors.success
                        : colors.inkSecondary,
                      fontWeight: "800",
                      fontSize: 12,
                    }}
                  >
                    Concluiu até o fim
                  </Text>
                </Pressable>
                <Pressable
                  onPress={() => setPopupCompletedToEnd(false)}
                  style={[
                    styles.toggleChip,
                    {
                      backgroundColor: !popupCompletedToEnd
                        ? `${colors.warning}22`
                        : colors.canvas,
                      borderColor: !popupCompletedToEnd
                        ? colors.warning
                        : colors.border,
                    },
                  ]}
                >
                  <Text
                    style={{
                      color: !popupCompletedToEnd
                        ? colors.warning
                        : colors.inkSecondary,
                      fontWeight: "800",
                      fontSize: 12,
                    }}
                  >
                    Falhou antes
                  </Text>
                </Pressable>
              </View>

              <Pressable
                onPress={handleSaveCapturedSet}
                disabled={savingSet}
                style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
              >
                {savingSet ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <>
                    <Check size={17} color={colors.onAccent} />
                    <Text
                      style={{
                        color: colors.onAccent,
                        fontWeight: "900",
                        fontSize: 14,
                      }}
                    >
                      Salvar série {pendingCapture.setNumber}
                    </Text>
                  </>
                )}
              </Pressable>
            </View>
          ) : null}

          {/* Coach Recommendation + Warmup Ramp */}
          {history?.coachRecommendation ? (
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                <Flame size={15} color={colors.accent} />
                <Text style={[styles.eyebrow, { color: colors.accent }]}>
                  PROGRESSÃO DE CARGA
                </Text>
              </View>
              <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                {history.coachRecommendation.headline}
              </Text>
              <Text style={{ color: colors.inkSecondary, fontSize: 12 }}>
                {history.coachRecommendation.nextStep}
              </Text>
              {history.personalRecordWeight ? (
                <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 2 }}>
                  Recorde pessoal: {history.personalRecordWeight} {unitLabel} · Última:{" "}
                  {history.lastWeight ?? 0} {unitLabel} x {history.lastReps ?? 0}
                </Text>
              ) : null}
            </View>
          ) : null}

          {warmupSets.length > 0 ? (
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Pressable
                onPress={() => setShowWarmup((v) => !v)}
                style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}
              >
                <Text style={[styles.eyebrow, { color: colors.inkSecondary }]}>
                  SÉRIES DE AQUECIMENTO ({warmupSets.length})
                </Text>
                <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "800" }}>
                  {showWarmup ? "Ocultar" : "Ver"}
                </Text>
              </Pressable>
              {showWarmup
                ? warmupSets.map((w, idx) => {
                    const done = completedWarmups.includes(idx);
                    return (
                      <Pressable
                        key={idx}
                        onPress={() =>
                          setCompletedWarmups((prev) =>
                            prev.includes(idx)
                              ? prev.filter((x) => x !== idx)
                              : [...prev, idx]
                          )
                        }
                        style={[
                          styles.loggedRow,
                          {
                            backgroundColor: done
                              ? `${colors.success}16`
                              : colors.canvas,
                            borderColor: done ? colors.success : colors.border,
                          },
                        ]}
                      >
                        <Text
                          style={{
                            color: done ? colors.success : colors.ink,
                            fontSize: 13,
                            fontWeight: "700",
                          }}
                        >
                          Aquecimento {idx + 1}: {w.weight} {unitLabel} x {w.reps} ({Math.round(w.pct * 100)}%)
                        </Text>
                        {done ? <Check size={15} color={colors.success} /> : null}
                      </Pressable>
                    );
                  })
                : null}
            </View>
          ) : null}

          {/* Session Logged Sets */}
          {loggedSets.length > 0 ? (
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                SÉRIES REGISTRADAS NESTA SESSÃO
              </Text>
              {loggedSets.map((s) => (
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
                    {s.rpe ? ` · RPE ${s.rpe}` : ""}
                  </Text>
                  <Pressable
                    onPress={() => handleDeleteLoggedSet(s.id)}
                    hitSlop={10}
                  >
                    <Trash2 size={15} color={colors.danger} />
                  </Pressable>
                </View>
              ))}
            </View>
          ) : null}
        </ScrollView>
        </KeyboardAvoidingView>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  topBar: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 16,
    paddingVertical: 12,
    borderBottomWidth: 1,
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
  scroll: { padding: 16, paddingBottom: 36, gap: 14 },
  seriesStrip: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 8,
    justifyContent: "center",
  },
  setPill: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 12,
    height: 32,
    borderRadius: 999,
    borderWidth: 1,
  },
  clusterRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  clusterDot: {
    width: 24,
    height: 24,
    borderRadius: 12,
    alignItems: "center",
    justifyContent: "center",
  },
  card: { borderRadius: 18, borderWidth: 1, padding: 14, gap: 10 },
  eyebrow: { fontSize: 11, fontWeight: "800", letterSpacing: 1.1 },
  micro: { fontSize: 10, fontWeight: "800", letterSpacing: 0.8 },
  configGrid: { flexDirection: "row", gap: 8 },
  configField: { flex: 1, gap: 4 },
  smallInput: {
    height: 42,
    borderRadius: 10,
    borderWidth: 1,
    textAlign: "center",
    fontSize: 15,
    fontWeight: "800",
  },
  feedbackCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    padding: 12,
    borderRadius: 14,
    borderWidth: 1,
  },
  clockCard: {
    borderRadius: 22,
    borderWidth: 1.5,
    padding: 20,
    alignItems: "center",
    gap: 8,
  },
  phaseEyebrow: { fontSize: 12, fontWeight: "900", letterSpacing: 1.4 },
  bigClock: { fontSize: 56, fontWeight: "900", fontVariant: ["tabular-nums"] },
  progressTrack: {
    width: "100%",
    height: 8,
    borderRadius: 4,
    overflow: "hidden",
    marginTop: 4,
  },
  progressFill: { height: "100%", borderRadius: 4 },
  weightStepperRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  stepBtn: {
    width: 46,
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  weightCenterInput: {
    fontSize: 24,
    fontWeight: "900",
    textAlign: "center",
    minWidth: 90,
    paddingVertical: 2,
  },
  primaryBtn: {
    height: 50,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  secondaryBtn: {
    height: 50,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  adjustPill: {
    flex: 1,
    height: 38,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  safetyBox: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    padding: 12,
    borderRadius: 14,
    borderWidth: 1,
  },
  captureCard: {
    borderRadius: 20,
    borderWidth: 1.5,
    padding: 16,
    gap: 12,
  },
  inlineStepper: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
  },
  miniStep: {
    width: 36,
    height: 40,
    borderRadius: 10,
    alignItems: "center",
    justifyContent: "center",
  },
  miniNumInput: {
    flex: 1,
    height: 40,
    textAlign: "center",
    fontSize: 18,
    fontWeight: "900",
  },
  rpeBtn: {
    flex: 1,
    height: 38,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  toggleChip: {
    flex: 1,
    height: 38,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  loggedRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 11,
    borderRadius: 12,
    borderWidth: 1,
  },
});
