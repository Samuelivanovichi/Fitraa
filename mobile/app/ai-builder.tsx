import React, { useMemo, useState } from "react";
import {
  ActivityIndicator,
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
import { useRouter } from "expo-router";
import {
  ArrowLeft,
  ArrowRight,
  BookOpen,
  Building2,
  Check,
  ClipboardCheck,
  Clock,
  Flame,
  GripVertical,
  HeartPulse,
  Home,
  ShieldCheck,
  SlidersHorizontal,
  Trash2,
  Trophy,
  Zap,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { ExerciseGif } from "../src/components/ExerciseGif";
import {
  ExerciseInfoModal,
  type ExerciseInfoTarget,
} from "../src/components/ExerciseInfoModal";
import {
  DraggableCardSurface,
  ReorderableExerciseList,
} from "../src/components/ReorderableExerciseList";
import {
  SectionLabel,
  SettingsRow,
  TactilePressable,
} from "../src/components/MobilePrimitives";
import { aiLocalApi } from "../src/lib/endpoints";
import {
  normalizeInjuryCodes,
  summarizeGymMissingShort,
  summarizeHomeGearShort,
} from "../src/lib/clinicalCatalogs";
import { summarizeSportsShort } from "../src/lib/exerciseIntelligence";
import {
  formatSeconds,
  formatSplitType,
  formatTargetMuscle,
  formatTechniqueShort,
  formatWeekdayLong,
  formatWeekdayShort,
} from "../src/lib/format";
import { invalidateCachePrefix } from "../src/lib/sqliteCache";
import {
  markLocalWindowDirty,
  syncFourMonthBundle,
} from "../src/lib/localWorkoutStore";
import { fitraaNative } from "../src/lib/nativeBridge";
import type {
  LocalAiPlanPreviewView,
  LocalAiPreviewDayView,
  QuestionnaireMode,
  QuestionnaireQuestion,
} from "../src/lib/types";

type Phase = "SELECT_MODE" | "QUESTIONNAIRE" | "PREVIEW";

type EditablePreviewItem = LocalAiPreviewDayView["items"][number] & {
  _uid: string;
};

type EditablePreviewDay = Omit<LocalAiPreviewDayView, "items"> & {
  items: EditablePreviewItem[];
};

export default function PersonalizedRoutineScreen() {
  const router = useRouter();
  const { user, refreshProfile } = useAuth();
  const { colors, hapticsEnabled } = useTheme();

  const [phase, setPhase] = useState<Phase>("SELECT_MODE");
  const [mode, setMode] = useState<QuestionnaireMode>("SHORT");
  const [questions, setQuestions] = useState<QuestionnaireQuestion[]>([]);
  const [currentIdx, setCurrentIdx] = useState(0);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [allowAdvanced, setAllowAdvanced] = useState(true);
  const [syncProfile, setSyncProfile] = useState(true);

  // Prévia editável
  const [preview, setPreview] = useState<LocalAiPlanPreviewView | null>(null);
  const [planName, setPlanName] = useState("");
  const [editableDays, setEditableDays] = useState<EditablePreviewDay[]>([]);
  const [selectedDay, setSelectedDay] = useState<number>(1);
  const [isDraggingOrder, setIsDraggingOrder] = useState(false);
  const [infoPreviewItem, setInfoPreviewItem] =
    useState<ExerciseInfoTarget | null>(null);

  const [loadingQs, setLoadingQs] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [applying, setApplying] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const activeInjuries = useMemo(
    () => normalizeInjuryCodes(user?.injuriesLimitations),
    [user?.injuriesLimitations]
  );
  const missingGymCount = user?.missingGymEquipment?.length ?? 0;
  const homeGearCount = user?.homeEquipment?.length ?? 0;
  const practicedSportsCount = user?.practicedSports?.length ?? 0;

  const buildBaseProfile = () => ({
    weightKg: user?.weightKg ?? 75,
    heightCm: user?.heightCm ?? 175,
    age: user?.age ?? 26,
    sex: user?.sex ?? ("MALE" as const),
    fitnessLevel: user?.fitnessLevel ?? ("INTERMEDIATE" as const),
    sessionDurationMinutes: user?.sessionDurationMinutes ?? 60,
    daysPerWeek: user?.daysPerWeekAvailable ?? null,
    allowAdvancedSetModes: allowAdvanced,
    primaryGoal: user?.primaryGoal ?? null,
    trainingExperienceMonths: user?.trainingExperienceMonths ?? null,
    equipmentAccess: user?.equipmentAccess ?? null,
    sleepHoursAvg: user?.sleepHoursAvg ?? null,
    stressLevel: user?.stressLevel ?? null,
    recoveryCapacity: user?.recoveryCapacity ?? null,
    activityLevel: user?.activityLevel ?? null,
    injuriesLimitations: activeInjuries,
    priorityMuscleGroups: user?.priorityMuscleGroups ?? [],
    missingGymEquipment: user?.missingGymEquipment ?? [],
    homeEquipment: user?.homeEquipment ?? [],
    practicedSports: user?.practicedSports ?? [],
    sportFocus: user?.sportFocus ?? null,
    preferredSplitType: user?.preferredSplitType ?? null,
    language: "pt-BR" as const,
  });

  const handleStartQuestionnaire = async (selectedMode: QuestionnaireMode) => {
    setError(null);
    setMode(selectedMode);
    setLoadingQs(true);
    try {
      const list = await aiLocalApi.getQuestionnaire(selectedMode, "pt-BR");
      const sorted = [...list].sort((a, b) => a.order - b.order);
      if (sorted.length === 0) {
        setError("Não foi possível carregar as perguntas agora.");
        return;
      }
      setQuestions(sorted);
      setCurrentIdx(0);
      setAnswers({});
      setPhase("QUESTIONNAIRE");
      if (hapticsEnabled) fitraaNative.vibrate("tick");
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Erro ao carregar questionário."
      );
    } finally {
      setLoadingQs(false);
    }
  };

  const handleGeneratePlan = async (finalAnswers: Record<string, string>) => {
    setGenerating(true);
    setError(null);
    try {
      const result = await aiLocalApi.preview({
        ...buildBaseProfile(),
        questionnaireMode: mode,
        questionnaireAnswers: finalAnswers,
      });
      setPreview(result);
      setPlanName(result.name);
      setEditableDays(
        result.days.map((d) => ({
          ...d,
          items: d.items.map((it, idx) => ({
            ...it,
            _uid: `${d.dayOfWeek}-${it.exerciseId}-${idx}`,
          })),
        }))
      );
      const firstTraining = result.days.find((d) => !d.restDay);
      setSelectedDay(firstTraining?.dayOfWeek ?? 1);
      setPhase("PREVIEW");
      if (hapticsEnabled) fitraaNative.vibrate("tap");
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível montar sua rotina agora."
      );
    } finally {
      setGenerating(false);
    }
  };

  const parseSelectedValues = (raw: string | undefined): string[] => {
    if (!raw) return [];
    return raw
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
  };

  const handleSelectOption = (
    question: QuestionnaireQuestion,
    value: string
  ) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");

    if (!question.multiSelect) {
      setAnswers((prev) => ({ ...prev, [question.id]: value }));
      return;
    }

    const exclusive = question.exclusiveOptionValue ?? null;
    const maxSel = question.maxSelections && question.maxSelections > 0
      ? question.maxSelections
      : 3;

    setAnswers((prev) => {
      const current = parseSelectedValues(prev[question.id]);
      if (exclusive && value === exclusive) {
        return { ...prev, [question.id]: exclusive };
      }

      const withoutExclusive = exclusive
        ? current.filter((v) => v !== exclusive)
        : current;

      if (withoutExclusive.includes(value)) {
        const next = withoutExclusive.filter((v) => v !== value);
        return { ...prev, [question.id]: next.join(",") };
      }

      if (withoutExclusive.length >= maxSel) {
        return prev;
      }

      return { ...prev, [question.id]: [...withoutExclusive, value].join(",") };
    });
  };

  const currentQuestion = questions[currentIdx] ?? null;
  const currentSelectedValues = currentQuestion
    ? parseSelectedValues(answers[currentQuestion.id])
    : [];
  const canProceedQuestion = currentSelectedValues.length > 0;

  const handleNextOrGenerate = () => {
    if (!currentQuestion || !canProceedQuestion) return;
    if (currentIdx < questions.length - 1) {
      setCurrentIdx((i) => i + 1);
    } else {
      void handleGeneratePlan(answers);
    }
  };

  const handleRemovePreviewItem = (dayOfWeek: number, uid: string) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    setEditableDays((prev) =>
      prev.map((d) =>
        d.dayOfWeek === dayOfWeek
          ? { ...d, items: d.items.filter((it) => it._uid !== uid) }
          : d
      )
    );
  };

  const handleReorderPreviewItems = (
    dayOfWeek: number,
    nextItems: EditablePreviewItem[]
  ) => {
    setEditableDays((prev) =>
      prev.map((d) =>
        d.dayOfWeek === dayOfWeek
          ? {
              ...d,
              items: nextItems.map((it, idx) => ({ ...it, orderIndex: idx })),
            }
          : d
      )
    );
  };

  const handleApplyPlan = async () => {
    if (!preview) return;
    setApplying(true);
    setError(null);
    try {
      await aiLocalApi.apply({
        ...buildBaseProfile(),
        questionnaireMode: mode,
        questionnaireAnswers: answers,
        name: planName.trim() || preview.name,
        description: preview.description,
        splitType: preview.splitType,
        rationale: preview.rationale,
        days: editableDays.map((d) => ({
          dayOfWeek: d.dayOfWeek,
          name: d.name,
          restDay: d.restDay,
          notes: d.notes ?? null,
          items: d.restDay
            ? []
            : d.items.map((it) => ({
                exerciseId: it.exerciseId,
                setMode: it.setMode,
                trainingTechnique: it.trainingTechnique,
                itemRole: it.itemRole ?? null,
                cadence: it.cadence ?? null,
                supersetGroup: it.supersetGroup ?? null,
                setsCount: it.setsCount,
                repsTarget: it.repsTarget,
                workSeconds: it.workSeconds ?? null,
                restSeconds: it.restSeconds,
                intraRestSeconds: it.intraRestSeconds ?? null,
                clustersPerSet: it.clustersPerSet ?? null,
                targetWeight: it.targetWeight ?? null,
                notes: it.notes ?? null,
              })),
        })),
        calendarYear: new Date().getFullYear(),
        syncProfile,
      });

      markLocalWindowDirty();
      await Promise.all([
        invalidateCachePrefix("workout_day_"),
        invalidateCachePrefix("calendar_"),
        invalidateCachePrefix("splits_"),
        invalidateCachePrefix("athlete_intel"),
        refreshProfile(),
      ]);
      void syncFourMonthBundle(true);
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      router.replace("/(tabs)/today");
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Erro ao salvar e ativar rotina."
      );
    } finally {
      setApplying(false);
    }
  };

  const isLastQuestion =
    questions.length > 0 && currentIdx === questions.length - 1;
  const progressPct =
    questions.length > 0
      ? Math.round(((currentIdx + 1) / questions.length) * 100)
      : 0;

  const activePreviewDay = useMemo(
    () => editableDays.find((d) => d.dayOfWeek === selectedDay) ?? null,
    [editableDays, selectedDay]
  );

  const handleBack = () => {
    if (phase === "PREVIEW") {
      setPhase("QUESTIONNAIRE");
      return;
    }
    if (phase === "QUESTIONNAIRE") {
      if (currentIdx > 0) {
        setCurrentIdx((i) => i - 1);
      } else {
        setPhase("SELECT_MODE");
      }
      return;
    }
    router.back();
  };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
        <TactilePressable
          haptic="tick"
          onPress={handleBack}
          style={[
            styles.iconBtn,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <ArrowLeft size={18} color={colors.ink} />
        </TactilePressable>
        <Text style={[styles.topTitle, { color: colors.ink }]}>
          Nova rotina personalizada
        </Text>
        <View style={{ width: 38 }} />
      </View>

      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === "ios" ? "padding" : undefined}
      >
      <ScrollView
        scrollEnabled={!isDraggingOrder}
        contentContainerStyle={[
          styles.scroll,
          phase === "QUESTIONNAIRE" && { paddingBottom: 112 },
        ]}
        showsVerticalScrollIndicator={false}
        keyboardShouldPersistTaps="handled"
      >
        {error ? (
          <View
            style={[
              styles.errorBox,
              {
                backgroundColor: `${colors.danger}18`,
                borderColor: `${colors.danger}55`,
              },
            ]}
          >
            <Text
              style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}
            >
              {error}
            </Text>
          </View>
        ) : null}

        {phase === "SELECT_MODE" ? (
          <View style={{ gap: 14 }}>
            <View style={{ gap: 5 }}>
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                PRESCRIÇÃO CIENTÍFICA PERSONALIZADA
              </Text>
              <Text
                style={{ color: colors.ink, fontSize: 22, fontWeight: "900" }}
              >
                Escolha seu formulário
              </Text>
              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 13,
                  lineHeight: 19,
                }}
              >
                Cruzamos suas respostas com seus equipamentos de academia, casa
                e cuidados articulares para montar um plano sob medida.
              </Text>
            </View>

            {/* Ficha Técnica Ativa usada na montagem */}
            <SectionLabel
              title="Sua Ficha Técnica Ativa"
              rightText="Toque para ajustar"
            />
            <View
              style={[
                styles.groupedCard,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <SettingsRow
                icon={<Building2 size={17} color={colors.accent} />}
                iconBg={colors.accentSoft}
                title="Academia"
                subtitle={summarizeGymMissingShort(user?.missingGymEquipment)}
                badgeText={
                  missingGymCount === 0
                    ? "Completa"
                    : `${missingGymCount} ausentes`
                }
                badgeColor={
                  missingGymCount === 0 ? colors.success : colors.warning
                }
                onPress={() => router.push("/gym-equipment")}
                showDivider
              />
              <SettingsRow
                icon={<Home size={17} color={colors.success} />}
                iconBg={`${colors.success}1C`}
                title="Casa"
                subtitle={summarizeHomeGearShort(user?.homeEquipment)}
                badgeText={
                  homeGearCount === 0 ? "Corporal" : `${homeGearCount} itens`
                }
                badgeColor={colors.accent}
                onPress={() => router.push("/home-equipment")}
                showDivider
              />
              <SettingsRow
                icon={<HeartPulse size={17} color={colors.warning} />}
                iconBg={`${colors.warning}1E`}
                title="Lesões e limitações"
                subtitle={
                  activeInjuries.length === 0
                    ? "Nenhuma limitação ativa"
                    : `${activeInjuries.length} cuidado(s) articular(es) ativo(s)`
                }
                badgeText={
                  activeInjuries.length === 0
                    ? "Livre"
                    : `${activeInjuries.length} ativa(s)`
                }
                badgeColor={
                  activeInjuries.length === 0 ? colors.success : colors.warning
                }
                onPress={() => router.push("/injuries")}
                showDivider
              />
              <SettingsRow
                icon={<Trophy size={17} color={colors.accent} />}
                iconBg={colors.accentSoft}
                title="Esportes"
                subtitle={summarizeSportsShort(user?.practicedSports)}
                badgeText={
                  practicedSportsCount === 0
                    ? "Opcional"
                    : `${practicedSportsCount} ativo(s)`
                }
                badgeColor={
                  practicedSportsCount === 0 ? colors.inkMuted : colors.accent
                }
                onPress={() => router.push("/sports-profile")}
              />
            </View>

            <SectionLabel title="Formulários Científicos" />

            {/* Formulário 1: Essencial Científico (8 perguntas) */}
            <TactilePressable
              haptic="tick"
              onPress={() => void handleStartQuestionnaire("SHORT")}
              disabled={loadingQs}
              style={[
                styles.modeCard,
                {
                  backgroundColor: colors.card,
                  borderColor: colors.accent,
                },
              ]}
            >
              <View style={styles.modeHeader}>
                <View
                  style={[
                    styles.modeIcon,
                    { backgroundColor: colors.accentSoft },
                  ]}
                >
                  <Zap size={20} color={colors.accent} />
                </View>
                <View style={{ flex: 1 }}>
                  <Text
                    style={{
                      color: colors.ink,
                      fontSize: 16.5,
                      fontWeight: "900",
                    }}
                  >
                    Formulário Essencial
                  </Text>
                  <View
                    style={{
                      flexDirection: "row",
                      alignItems: "center",
                      gap: 6,
                      marginTop: 2,
                    }}
                  >
                    <Clock size={12} color={colors.accent} />
                    <Text
                      style={{
                        color: colors.accent,
                        fontSize: 12,
                        fontWeight: "700",
                      }}
                    >
                      9 perguntas diretas · ~1 minuto
                    </Text>
                  </View>
                </View>
                {loadingQs && mode === "SHORT" ? (
                  <ActivityIndicator color={colors.accent} />
                ) : (
                  <ArrowRight size={18} color={colors.accent} />
                )}
              </View>
              <View style={styles.sciencePillRow}>
                <View
                  style={[
                    styles.scienceBadge,
                    { backgroundColor: colors.surfaceAlt },
                  ]}
                >
                  <BookOpen size={11} color={colors.inkSecondary} />
                  <Text
                    style={{
                      color: colors.inkSecondary,
                      fontSize: 10.5,
                      fontWeight: "700",
                    }}
                  >
                    FITT-VP · NSCA · RIR · Múltipla escolha
                  </Text>
                </View>
              </View>
              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 13,
                  lineHeight: 19,
                }}
              >
                Sem redundâncias: local (academia, casa ou híbrido), objetivo,
                frequência, tempo real, divisão, até 2 grupos prioritários,
                esportes praticados, intensidade e recuperação.
              </Text>
            </TactilePressable>

            {/* Formulário 2: Avaliação Clínica & Biomecânica Completa (18 perguntas) */}
            <TactilePressable
              haptic="tick"
              onPress={() => void handleStartQuestionnaire("LONG")}
              disabled={loadingQs}
              style={[
                styles.modeCard,
                {
                  backgroundColor: colors.card,
                  borderColor: colors.border,
                },
              ]}
            >
              <View style={styles.modeHeader}>
                <View
                  style={[
                    styles.modeIcon,
                    { backgroundColor: colors.surfaceAlt },
                  ]}
                >
                  <ClipboardCheck size={20} color={colors.ink} />
                </View>
                <View style={{ flex: 1 }}>
                  <Text
                    style={{
                      color: colors.ink,
                      fontSize: 16.5,
                      fontWeight: "900",
                    }}
                  >
                    Avaliação Clínica & Biomecânica
                  </Text>
                  <View
                    style={{
                      flexDirection: "row",
                      alignItems: "center",
                      gap: 6,
                      marginTop: 2,
                    }}
                  >
                    <SlidersHorizontal size={12} color={colors.inkMuted} />
                    <Text
                      style={{
                        color: colors.inkMuted,
                        fontSize: 12,
                        fontWeight: "700",
                      }}
                    >
                      20 perguntas científicas · ~2,5 minutos
                    </Text>
                  </View>
                </View>
                {loadingQs && mode === "LONG" ? (
                  <ActivityIndicator color={colors.accent} />
                ) : (
                  <ArrowRight size={18} color={colors.inkMuted} />
                )}
              </View>
              <View style={styles.sciencePillRow}>
                <View
                  style={[
                    styles.scienceBadge,
                    { backgroundColor: colors.surfaceAlt },
                  ]}
                >
                  <ShieldCheck size={11} color={colors.success} />
                  <Text
                    style={{
                      color: colors.inkSecondary,
                      fontSize: 10.5,
                      fontWeight: "700",
                    }}
                  >
                    PAR-Q+ · ACSM · FMS · McGill · Periodização
                  </Text>
                </View>
              </View>
              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 13,
                  lineHeight: 19,
                }}
              >
                Inclui triagem de saúde (PAR-Q+), proporções corporais,
                restrições de mobilidade, tolerância lombar, resposta a volume,
                assimetrias, aquecimento e progressão.
              </Text>
            </TactilePressable>

            {/* Técnicas avançadas */}
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View
                style={{
                  flexDirection: "row",
                  alignItems: "center",
                  justifyContent: "space-between",
                  gap: 12,
                }}
              >
                <View style={{ flex: 1 }}>
                  <Text
                    style={{
                      color: colors.ink,
                      fontSize: 14,
                      fontWeight: "800",
                    }}
                  >
                    Incluir técnicas avançadas
                  </Text>
                  <Text
                    style={{
                      color: colors.inkMuted,
                      fontSize: 12,
                      marginTop: 2,
                    }}
                  >
                    Cluster Set, Rest-Pause, Drop Set, Pirâmide e Cadência
                    controlada
                  </Text>
                </View>
                <Switch
                  value={allowAdvanced}
                  onValueChange={setAllowAdvanced}
                  trackColor={{ false: colors.border, true: colors.accent }}
                  thumbColor="#FFFFFF"
                />
              </View>
            </View>
          </View>
        ) : phase === "QUESTIONNAIRE" && currentQuestion ? (
          <View style={{ gap: 14 }}>
            {/* Barra de Progresso */}
            <View style={{ gap: 6 }}>
              <View
                style={{
                  flexDirection: "row",
                  justifyContent: "space-between",
                  alignItems: "center",
                }}
              >
                <Text style={[styles.eyebrow, { color: colors.accent }]}>
                  {currentQuestion.category.toUpperCase()}
                </Text>
                <Text
                  style={{
                    color: colors.inkMuted,
                    fontSize: 12,
                    fontWeight: "800",
                  }}
                >
                  {currentIdx + 1} / {questions.length}
                </Text>
              </View>
              <View
                style={[
                  styles.progressTrack,
                  { backgroundColor: colors.surfaceAlt },
                ]}
              >
                <View
                  style={[
                    styles.progressFill,
                    {
                      backgroundColor: colors.accent,
                      width: `${progressPct}%`,
                    },
                  ]}
                />
              </View>
            </View>

            {/* Base científica + indicador de múltipla escolha */}
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              {currentQuestion.scientificBasis ? (
                <View
                  style={[
                    styles.scienceBadge,
                    { backgroundColor: colors.surfaceAlt },
                  ]}
                >
                  <BookOpen size={11} color={colors.accent} />
                  <Text
                    style={{
                      color: colors.inkSecondary,
                      fontSize: 11,
                      fontWeight: "700",
                    }}
                  >
                    Base: {currentQuestion.scientificBasis}
                  </Text>
                </View>
              ) : null}

              {currentQuestion.multiSelect ? (
                <View
                  style={[
                    styles.scienceBadge,
                    { backgroundColor: colors.accentSoft },
                  ]}
                >
                  <Text
                    style={{
                      color: colors.accent,
                      fontSize: 11,
                      fontWeight: "800",
                    }}
                  >
                    Múltipla escolha · {currentSelectedValues.length}/
                    {currentQuestion.maxSelections || 3}
                  </Text>
                </View>
              ) : null}
            </View>

            <Text
              style={{
                color: colors.ink,
                fontSize: 20,
                fontWeight: "900",
                lineHeight: 27,
              }}
            >
              {currentQuestion.prompt}
            </Text>

            <View style={{ gap: 10 }}>
              {currentQuestion.options.map((opt) => {
                const selected = currentSelectedValues.includes(opt.value);
                const maxSel =
                  currentQuestion.maxSelections &&
                  currentQuestion.maxSelections > 0
                    ? currentQuestion.maxSelections
                    : 3;
                const isExclusive =
                  currentQuestion.exclusiveOptionValue === opt.value;
                const limitReached =
                  Boolean(currentQuestion.multiSelect) &&
                  !selected &&
                  !isExclusive &&
                  currentSelectedValues.filter(
                    (v) => v !== currentQuestion.exclusiveOptionValue
                  ).length >= maxSel;

                return (
                  <Pressable
                    key={opt.value}
                    onPress={() => handleSelectOption(currentQuestion, opt.value)}
                    style={({ pressed }) => [
                      styles.optCard,
                      {
                        backgroundColor: selected
                          ? colors.accentSoft
                          : colors.card,
                        borderColor: selected ? colors.accent : colors.border,
                        opacity: limitReached ? 0.48 : pressed ? 0.88 : 1,
                      },
                    ]}
                  >
                    <View
                      style={{
                        flexDirection: "row",
                        alignItems: "center",
                        gap: 11,
                      }}
                    >
                      {currentQuestion.multiSelect ? (
                        <View
                          style={[
                            styles.checkboxOuter,
                            {
                              borderColor: selected
                                ? colors.accent
                                : colors.border,
                              backgroundColor: selected
                                ? colors.accent
                                : "transparent",
                            },
                          ]}
                        >
                          {selected ? (
                            <Check
                              size={13}
                              color={colors.onAccent}
                              strokeWidth={3}
                            />
                          ) : null}
                        </View>
                      ) : (
                        <View
                          style={[
                            styles.radioOuter,
                            {
                              borderColor: selected
                                ? colors.accent
                                : colors.border,
                            },
                          ]}
                        >
                          {selected ? (
                            <View
                              style={[
                                styles.radioInner,
                                { backgroundColor: colors.accent },
                              ]}
                            />
                          ) : null}
                        </View>
                      )}

                      <View style={{ flex: 1 }}>
                        <Text
                          style={{
                            color: selected ? colors.accent : colors.ink,
                            fontSize: 14.5,
                            fontWeight: "800",
                          }}
                        >
                          {opt.label}
                        </Text>
                        {opt.hint ? (
                          <Text
                            style={{
                              color: colors.inkSecondary,
                              fontSize: 12,
                              lineHeight: 17,
                              marginTop: 3,
                            }}
                          >
                            {opt.hint}
                          </Text>
                        ) : null}
                      </View>
                    </View>
                  </Pressable>
                );
              })}
            </View>
          </View>
        ) : preview ? (
          /* FASE 3: PRÉVIA EDITÁVEL DO PLANO */
          <View style={{ gap: 14 }}>
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.accent },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                PLANO MONTADO · {formatSplitType(preview.splitType)}
              </Text>
              <TextInput
                value={planName}
                onChangeText={setPlanName}
                style={[
                  styles.nameInput,
                  {
                    backgroundColor: colors.canvas,
                    borderColor: colors.border,
                    color: colors.ink,
                  },
                ]}
              />
              <Text style={{ color: colors.inkSecondary, fontSize: 13 }}>
                {preview.daysPerWeek}x por semana · ~
                {preview.estimatedSessionMinutes} min por treino
                {preview.bmi ? ` · IMC ${preview.bmi.toFixed(1)}` : ""}
              </Text>
              {preview.rationale ? (
                <Text
                  style={{
                    color: colors.inkMuted,
                    fontSize: 12,
                    lineHeight: 18,
                  }}
                >
                  {preview.rationale}
                </Text>
              ) : null}
            </View>

            {/* Abas Seg..Dom */}
            <View style={{ flexDirection: "row", gap: 5 }}>
              {editableDays.map((d) => {
                const active = selectedDay === d.dayOfWeek;
                return (
                  <Pressable
                    key={d.dayOfWeek}
                    onPress={() => {
                      if (hapticsEnabled) fitraaNative.vibrate("tick");
                      setSelectedDay(d.dayOfWeek);
                    }}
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
                      {formatWeekdayShort(d.dayOfWeek)}
                    </Text>
                    <View
                      style={[
                        styles.dowDot,
                        {
                          backgroundColor: d.restDay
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

            {activePreviewDay ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <View
                  style={{
                    flexDirection: "row",
                    justifyContent: "space-between",
                    alignItems: "center",
                  }}
                >
                  <View style={{ flex: 1 }}>
                    <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                      {formatWeekdayLong(
                        activePreviewDay.dayOfWeek
                      ).toUpperCase()}
                    </Text>
                    <Text
                      style={{
                        color: colors.ink,
                        fontSize: 17,
                        fontWeight: "900",
                        marginTop: 2,
                      }}
                    >
                      {activePreviewDay.name}
                    </Text>
                  </View>
                  {!activePreviewDay.restDay ? (
                    <Text
                      style={{
                        color: colors.accent,
                        fontSize: 12,
                        fontWeight: "800",
                      }}
                    >
                      ~{activePreviewDay.estimatedMinutes} min
                    </Text>
                  ) : null}
                </View>

                {activePreviewDay.restDay ? (
                  <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
                    Dia de descanso planejado para recuperação muscular.
                  </Text>
                ) : (
                  <View style={{ gap: 9 }}>
                    {activePreviewDay.items.length > 0 ? (
                      <Text
                        style={{
                          color: isDraggingOrder ? colors.accent : colors.inkMuted,
                          fontSize: 11,
                          fontWeight: isDraggingOrder ? "800" : "500",
                        }}
                      >
                        {isDraggingOrder
                          ? "Deslize para cima ou para baixo"
                          : activePreviewDay.items.length > 1
                            ? "Toque p/ detalhes · Segure p/ reordenar"
                            : "Toque em um exercício para ver detalhes"}
                      </Text>
                    ) : null}
                    <ReorderableExerciseList
                      items={activePreviewDay.items}
                      keyExtractor={(it) => it._uid}
                      gap={9}
                      onDragStateChange={setIsDraggingOrder}
                      onTapItem={(it) => {
                        if (hapticsEnabled) fitraaNative.vibrate("tick");
                        setInfoPreviewItem(it);
                      }}
                      onReorderCommit={(next) =>
                        handleReorderPreviewItems(activePreviewDay.dayOfWeek, next)
                      }
                      renderRow={({ item: it, isDragging, cardGesture }) => {
                        const isPhysioWarmup =
                          it.notes
                            ?.toLowerCase()
                            .includes("proteger a articulação") ||
                          it.notes
                            ?.toLowerCase()
                            .startsWith("aquecimento fisioterap");
                        const isWarmup =
                          !isPhysioWarmup &&
                          it.notes?.toLowerCase().startsWith("aquecimento");
                        return (
                          <View
                            style={[
                              styles.previewExRow,
                              {
                                backgroundColor: isDragging
                                  ? colors.surfaceAlt
                                  : colors.canvas,
                                borderColor: isDragging
                                  ? colors.accent
                                  : isPhysioWarmup
                                    ? `${colors.success}66`
                                    : colors.border,
                                borderWidth: isDragging ? 1.8 : 1,
                              },
                            ]}
                          >
                            <DraggableCardSurface
                              gesture={cardGesture}
                              style={styles.previewMainTap}
                            >
                              {activePreviewDay.items.length > 1 ? (
                                <GripVertical
                                  size={14}
                                  color={
                                    isDragging ? colors.accent : colors.inkMuted
                                  }
                                  style={{
                                    opacity: isDragging ? 1 : 0.45,
                                    marginTop: 14,
                                  }}
                                />
                              ) : null}
                              <ExerciseGif
                                externalId={it.exercise?.externalId}
                                mediaUrl={it.exercise?.mediaUrl}
                                size={46}
                              />
                              <View style={{ flex: 1, gap: 2 }}>
                                {isPhysioWarmup ? (
                                  <View
                                    style={[
                                      styles.itemTag,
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
                                      styles.itemTag,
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
                                  style={{
                                    color: colors.ink,
                                    fontSize: 13.5,
                                    fontWeight: "800",
                                  }}
                                >
                                  {it.exercise?.namePt || "Exercício"}
                                </Text>
                                <Text
                                  style={{
                                    color: colors.inkMuted,
                                    fontSize: 11,
                                  }}
                                >
                                  {it.setsCount} × {it.repsTarget} ·{" "}
                                  {formatSeconds(it.restSeconds)} ·{" "}
                                  {formatTechniqueShort(it.trainingTechnique)}
                                  {it.cadence ? ` · ${it.cadence}` : ""}
                                </Text>
                                {it.exercise?.targetMuscle ? (
                                  <Text
                                    style={{
                                      color: colors.inkMuted,
                                      fontSize: 10.5,
                                    }}
                                  >
                                    {formatTargetMuscle(it.exercise.targetMuscle)}
                                  </Text>
                                ) : null}
                                {it.notes ? (
                                  <Text
                                    style={{
                                      color: isPhysioWarmup
                                        ? colors.success
                                        : colors.inkSecondary,
                                      fontSize: 11,
                                      lineHeight: 15.5,
                                      marginTop: 2,
                                    }}
                                    numberOfLines={3}
                                  >
                                    {it.notes}
                                  </Text>
                                ) : null}
                              </View>
                            </DraggableCardSurface>
                            <Pressable
                              onPress={() =>
                                handleRemovePreviewItem(
                                  activePreviewDay.dayOfWeek,
                                  it._uid
                                )
                              }
                              hitSlop={10}
                            >
                              <Trash2 size={15} color={colors.danger} />
                            </Pressable>
                          </View>
                        );
                      }}
                    />
                  </View>
                )}
              </View>
            ) : null}

            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View
                style={{
                  flexDirection: "row",
                  alignItems: "center",
                  justifyContent: "space-between",
                  gap: 10,
                }}
              >
                <Text
                  style={{
                    color: colors.ink,
                    fontSize: 13,
                    fontWeight: "700",
                    flex: 1,
                  }}
                >
                  Atualizar minha ficha técnica com essas respostas
                </Text>
                <Switch
                  value={syncProfile}
                  onValueChange={setSyncProfile}
                  trackColor={{ false: colors.border, true: colors.accent }}
                  thumbColor="#FFFFFF"
                />
              </View>
            </View>

            <TactilePressable
              haptic="tap"
              onPress={handleApplyPlan}
              disabled={applying}
              style={[
                styles.primaryBtn,
                {
                  backgroundColor: colors.accent,
                  opacity: applying ? 0.65 : 1,
                },
              ]}
            >
              {applying ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <>
                  <Check size={17} color={colors.onAccent} />
                  <Text
                    style={{
                      color: colors.onAccent,
                      fontSize: 15,
                      fontWeight: "800",
                    }}
                  >
                    Ativar rotina e gerar calendário
                  </Text>
                </>
              )}
            </TactilePressable>

            <Pressable
              onPress={() => setPhase("SELECT_MODE")}
              disabled={applying}
              style={[
                styles.secondaryBtn,
                {
                  backgroundColor: colors.surface,
                  borderColor: colors.border,
                },
              ]}
            >
              <Text
                style={{ color: colors.ink, fontWeight: "700", fontSize: 13 }}
              >
                Refazer questionário
              </Text>
            </Pressable>
          </View>
        ) : null}
      </ScrollView>
      </KeyboardAvoidingView>

      {/* Barra inferior fixa na zona do polegar durante o Questionário */}
      {phase === "QUESTIONNAIRE" && currentQuestion ? (
        <View
          style={[
            styles.stickyFooter,
            { backgroundColor: colors.surface, borderTopColor: colors.border },
          ]}
        >
          <Pressable
            onPress={handleBack}
            disabled={generating}
            style={[
              styles.secondaryBtn,
              {
                backgroundColor: colors.canvas,
                borderColor: colors.border,
                flex: 1,
              },
            ]}
          >
            <Text
              style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}
            >
              Anterior
            </Text>
          </Pressable>

          <TactilePressable
            haptic="tick"
            onPress={handleNextOrGenerate}
            disabled={!canProceedQuestion || generating}
            style={[
              styles.primaryBtn,
              {
                backgroundColor: canProceedQuestion
                  ? colors.accent
                  : colors.surfaceAlt,
                flex: 1.6,
                opacity: generating ? 0.65 : 1,
              },
            ]}
          >
            {generating ? (
              <ActivityIndicator size="small" color={colors.onAccent} />
            ) : (
              <>
                <Text
                  style={{
                    color: canProceedQuestion
                      ? colors.onAccent
                      : colors.inkMuted,
                    fontWeight: "800",
                    fontSize: 14,
                  }}
                >
                  {isLastQuestion ? "Montar minha rotina" : "Próxima"}
                </Text>
                <ArrowRight
                  size={16}
                  color={
                    canProceedQuestion ? colors.onAccent : colors.inkMuted
                  }
                />
              </>
            )}
          </TactilePressable>
        </View>
      ) : null}
      <ExerciseInfoModal
        item={infoPreviewItem}
        onClose={() => setInfoPreviewItem(null)}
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
  },
  iconBtn: {
    width: 38,
    height: 38,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  topTitle: { fontSize: 17, fontWeight: "900" },
  scroll: {
    padding: 16,
    paddingBottom: 44,
    gap: 12,
  },
  errorBox: {
    borderRadius: 14,
    borderWidth: 1,
    padding: 12,
  },
  eyebrow: {
    fontSize: 10.5,
    fontWeight: "800",
    letterSpacing: 0.9,
  },
  groupedCard: {
    borderRadius: 20,
    borderWidth: 1,
    overflow: "hidden",
  },
  modeCard: {
    borderRadius: 20,
    borderWidth: 1.5,
    padding: 16,
    gap: 10,
  },
  modeHeader: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
  },
  modeIcon: {
    width: 44,
    height: 44,
    borderRadius: 14,
    alignItems: "center",
    justifyContent: "center",
  },
  sciencePillRow: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 6,
  },
  scienceBadge: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 999,
  },
  card: {
    borderRadius: 20,
    borderWidth: 1,
    padding: 15,
    gap: 10,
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
  optCard: {
    borderRadius: 16,
    borderWidth: 1.3,
    padding: 14,
  },
  radioOuter: {
    width: 21,
    height: 21,
    borderRadius: 11,
    borderWidth: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  radioInner: {
    width: 10,
    height: 10,
    borderRadius: 5,
  },
  checkboxOuter: {
    width: 21,
    height: 21,
    borderRadius: 6,
    borderWidth: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  nameInput: {
    height: 46,
    borderRadius: 13,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 16,
    fontWeight: "800",
  },
  dowBtn: {
    flex: 1,
    height: 44,
    borderRadius: 13,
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
  previewExRow: {
    flexDirection: "row",
    alignItems: "flex-start",
    gap: 8,
    borderRadius: 15,
    borderWidth: 1,
    padding: 10,
  },
  previewMainTap: {
    flex: 1,
    flexDirection: "row",
    alignItems: "flex-start",
    gap: 9,
  },
  itemTag: {
    alignSelf: "flex-start",
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 7,
    paddingVertical: 3,
    borderRadius: 999,
    marginBottom: 2,
  },
  primaryBtn: {
    height: 50,
    borderRadius: 16,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingHorizontal: 16,
  },
  secondaryBtn: {
    height: 48,
    borderRadius: 16,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingHorizontal: 14,
  },
  stickyFooter: {
    flexDirection: "row",
    gap: 10,
    paddingHorizontal: 16,
    paddingTop: 12,
    paddingBottom: 16,
    borderTopWidth: StyleSheet.hairlineWidth,
  },
});
