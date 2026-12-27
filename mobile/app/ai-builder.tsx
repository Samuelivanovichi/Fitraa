import React, { useMemo, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useRouter } from "expo-router";
import {
  ArrowLeft,
  ArrowRight,
  Check,
  ClipboardCheck,
  Clock,
  SlidersHorizontal,
  Trash2,
  Zap,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { ExerciseGif } from "../src/components/ExerciseGif";
import { aiLocalApi } from "../src/lib/endpoints";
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
  const [editableDays, setEditableDays] = useState<LocalAiPreviewDayView[]>([]);
  const [selectedDay, setSelectedDay] = useState<number>(1);

  const [loadingQs, setLoadingQs] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [applying, setApplying] = useState(false);
  const [error, setError] = useState<string | null>(null);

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
    injuriesLimitations: user?.injuriesLimitations ?? [],
    priorityMuscleGroups: user?.priorityMuscleGroups ?? [],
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
      setEditableDays(result.days);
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

  const handleSelectOption = (questionId: string, value: string) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    const nextAnswers = { ...answers, [questionId]: value };
    setAnswers(nextAnswers);
  };

  const handleNextOrGenerate = () => {
    const q = questions[currentIdx];
    if (!q || !answers[q.id]) return;
    if (currentIdx < questions.length - 1) {
      setCurrentIdx((i) => i + 1);
    } else {
      void handleGeneratePlan(answers);
    }
  };

  const handleRemovePreviewItem = (dayOfWeek: number, idx: number) => {
    setEditableDays((prev) =>
      prev.map((d) =>
        d.dayOfWeek === dayOfWeek
          ? { ...d, items: d.items.filter((_, i) => i !== idx) }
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

  const currentQuestion = questions[currentIdx] ?? null;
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
        <Pressable
          onPress={handleBack}
          style={[
            styles.iconBtn,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <ArrowLeft size={18} color={colors.ink} />
        </Pressable>
        <Text style={[styles.topTitle, { color: colors.ink }]}>
          Nova rotina personalizada
        </Text>
        <View style={{ width: 40 }} />
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        keyboardShouldPersistTaps="handled"
      >
        {error ? (
          <View
            style={[
              styles.errorBox,
              { backgroundColor: `${colors.danger}18`, borderColor: `${colors.danger}55` },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}>
              {error}
            </Text>
          </View>
        ) : null}

        {phase === "SELECT_MODE" ? (
          <View style={{ gap: 14 }}>
            <View style={{ gap: 4 }}>
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                QUESTIONÁRIO DE TREINO
              </Text>
              <Text style={{ color: colors.ink, fontSize: 22, fontWeight: "900" }}>
                Escolha como montar seu plano
              </Text>
              <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}>
                Cada resposta define sua divisão semanal, escolha de exercícios,
                volume, descanso e proteções para suas articulações.
              </Text>
            </View>

            {/* Opção 1: Questionário Rápido (10 perguntas) */}
            <Pressable
              onPress={() => void handleStartQuestionnaire("SHORT")}
              disabled={loadingQs}
              style={({ pressed }) => [
                styles.modeCard,
                {
                  backgroundColor: colors.card,
                  borderColor: colors.accent,
                  opacity: pressed ? 0.85 : 1,
                },
              ]}
            >
              <View style={styles.modeHeader}>
                <View style={[styles.modeIcon, { backgroundColor: colors.accentSoft }]}>
                  <Zap size={20} color={colors.accent} />
                </View>
                <View style={{ flex: 1 }}>
                  <Text style={{ color: colors.ink, fontSize: 17, fontWeight: "900" }}>
                    Questionário Rápido
                  </Text>
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 6, marginTop: 2 }}>
                    <Clock size={12} color={colors.accent} />
                    <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "700" }}>
                      10 perguntas · ~1 minuto
                    </Text>
                  </View>
                </View>
                {loadingQs && mode === "SHORT" ? (
                  <ActivityIndicator color={colors.accent} />
                ) : (
                  <ArrowRight size={18} color={colors.accent} />
                )}
              </View>
              <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}>
                Define objetivo, frequência semanal (2 a 6 dias), divisão, equipamentos,
                destaque muscular, tempo de sessão e estilo de treino.
              </Text>
            </Pressable>

            {/* Opção 2: Questionário Completo (30 perguntas) */}
            <Pressable
              onPress={() => void handleStartQuestionnaire("LONG")}
              disabled={loadingQs}
              style={({ pressed }) => [
                styles.modeCard,
                {
                  backgroundColor: colors.card,
                  borderColor: colors.border,
                  opacity: pressed ? 0.85 : 1,
                },
              ]}
            >
              <View style={styles.modeHeader}>
                <View style={[styles.modeIcon, { backgroundColor: colors.surfaceAlt }]}>
                  <ClipboardCheck size={20} color={colors.ink} />
                </View>
                <View style={{ flex: 1 }}>
                  <Text style={{ color: colors.ink, fontSize: 17, fontWeight: "900" }}>
                    Questionário Completo
                  </Text>
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 6, marginTop: 2 }}>
                    <SlidersHorizontal size={12} color={colors.inkMuted} />
                    <Text style={{ color: colors.inkMuted, fontSize: 12, fontWeight: "700" }}>
                      30 perguntas · ~3 minutos
                    </Text>
                  </View>
                </View>
                {loadingQs && mode === "LONG" ? (
                  <ActivityIndicator color={colors.accent} />
                ) : (
                  <ArrowRight size={18} color={colors.inkMuted} />
                )}
              </View>
              <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}>
                Avaliação aprofundada: pontos fracos superiores e inferiores, mobilidade
                de ombros/quadril/joelhos, sono, estresse, recuperação, platô e cadência.
              </Text>
            </Pressable>

            {/* Técnicas avançadas */}
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between", gap: 12 }}>
                <View style={{ flex: 1 }}>
                  <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                    Incluir técnicas avançadas
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 12, marginTop: 2 }}>
                    Cluster Set, Rest-Pause, Drop Set, Pirâmide e Cadência controlada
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
              <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
                <Text style={[styles.eyebrow, { color: colors.accent }]}>
                  {currentQuestion.category.toUpperCase()}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 12, fontWeight: "800" }}>
                  Pergunta {currentIdx + 1} de {questions.length}
                </Text>
              </View>
              <View style={[styles.progressTrack, { backgroundColor: colors.surfaceAlt }]}>
                <View
                  style={[
                    styles.progressFill,
                    { backgroundColor: colors.accent, width: `${progressPct}%` },
                  ]}
                />
              </View>
            </View>

            <Text style={{ color: colors.ink, fontSize: 20, fontWeight: "900", lineHeight: 27 }}>
              {currentQuestion.prompt}
            </Text>

            <View style={{ gap: 10 }}>
              {currentQuestion.options.map((opt) => {
                const selected = answers[currentQuestion.id] === opt.value;
                return (
                  <Pressable
                    key={opt.value}
                    onPress={() => handleSelectOption(currentQuestion.id, opt.value)}
                    style={[
                      styles.optCard,
                      {
                        backgroundColor: selected ? colors.accentSoft : colors.card,
                        borderColor: selected ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
                      <View
                        style={[
                          styles.radioOuter,
                          { borderColor: selected ? colors.accent : colors.border },
                        ]}
                      >
                        {selected ? (
                          <View style={[styles.radioInner, { backgroundColor: colors.accent }]} />
                        ) : null}
                      </View>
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

            {/* Botões Anterior / Próxima ou Gerar */}
            <View style={{ flexDirection: "row", gap: 10, marginTop: 6 }}>
              <Pressable
                onPress={handleBack}
                disabled={generating}
                style={[
                  styles.secondaryBtn,
                  { backgroundColor: colors.surface, borderColor: colors.border, flex: 1 },
                ]}
              >
                <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}>
                  Anterior
                </Text>
              </Pressable>
              <Pressable
                onPress={handleNextOrGenerate}
                disabled={!answers[currentQuestion.id] || generating}
                style={[
                  styles.primaryBtn,
                  {
                    backgroundColor: answers[currentQuestion.id]
                      ? colors.accent
                      : colors.surfaceAlt,
                    flex: 1.5,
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
                        color: answers[currentQuestion.id]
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
                        answers[currentQuestion.id]
                          ? colors.onAccent
                          : colors.inkMuted
                      }
                    />
                  </>
                )}
              </Pressable>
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
                {preview.daysPerWeek}x por semana · ~{preview.estimatedSessionMinutes} min por treino
                {preview.bmi ? ` · IMC ${preview.bmi.toFixed(1)}` : ""}
              </Text>
              {preview.rationale ? (
                <Text style={{ color: colors.inkMuted, fontSize: 12, lineHeight: 18 }}>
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
                    onPress={() => setSelectedDay(d.dayOfWeek)}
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
                <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
                  <View style={{ flex: 1 }}>
                    <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                      {formatWeekdayLong(activePreviewDay.dayOfWeek).toUpperCase()}
                    </Text>
                    <Text style={{ color: colors.ink, fontSize: 17, fontWeight: "900", marginTop: 2 }}>
                      {activePreviewDay.name}
                    </Text>
                  </View>
                  {!activePreviewDay.restDay ? (
                    <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "800" }}>
                      ~{activePreviewDay.estimatedMinutes} min
                    </Text>
                  ) : null}
                </View>

                {activePreviewDay.restDay ? (
                  <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
                    Dia de descanso planejado para recuperação muscular.
                  </Text>
                ) : (
                  <View style={{ gap: 8 }}>
                    {activePreviewDay.items.map((it, idx) => (
                      <View
                        key={`${it.exerciseId}-${idx}`}
                        style={[
                          styles.previewExRow,
                          { backgroundColor: colors.canvas, borderColor: colors.border },
                        ]}
                      >
                        <ExerciseGif
                          externalId={it.exercise?.externalId}
                          mediaUrl={it.exercise?.mediaUrl}
                          size={46}
                        />
                        <View style={{ flex: 1 }}>
                          <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                            {it.exercise?.namePt || "Exercício"}
                          </Text>
                          <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 2 }}>
                            {it.setsCount} × {it.repsTarget} · {formatSeconds(it.restSeconds)} ·{" "}
                            {formatTechniqueShort(it.trainingTechnique)}
                          </Text>
                          {it.exercise?.targetMuscle ? (
                            <Text style={{ color: colors.inkMuted, fontSize: 10.5 }}>
                              {formatTargetMuscle(it.exercise.targetMuscle)}
                            </Text>
                          ) : null}
                        </View>
                        <Pressable
                          onPress={() =>
                            handleRemovePreviewItem(activePreviewDay.dayOfWeek, idx)
                          }
                          hitSlop={10}
                        >
                          <Trash2 size={15} color={colors.danger} />
                        </Pressable>
                      </View>
                    ))}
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
              <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between", gap: 10 }}>
                <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "700", flex: 1 }}>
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

            <Pressable
              onPress={handleApplyPlan}
              disabled={applying}
              style={[
                styles.primaryBtn,
                { backgroundColor: colors.accent, opacity: applying ? 0.65 : 1 },
              ]}
            >
              {applying ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <>
                  <Check size={17} color={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontSize: 15, fontWeight: "800" }}>
                    Ativar rotina e gerar calendário
                  </Text>
                </>
              )}
            </Pressable>

            <Pressable
              onPress={() => setPhase("SELECT_MODE")}
              disabled={applying}
              style={[
                styles.secondaryBtn,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 13 }}>
                Refazer questionário
              </Text>
            </Pressable>
          </View>
        ) : null}
      </ScrollView>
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
    borderBottomWidth: 1,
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
    borderRadius: 12,
    borderWidth: 1,
    padding: 12,
  },
  eyebrow: {
    fontSize: 10,
    fontWeight: "800",
    letterSpacing: 1,
  },
  modeCard: {
    borderRadius: 18,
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
  card: {
    borderRadius: 18,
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
    borderRadius: 15,
    borderWidth: 1.2,
    padding: 14,
  },
  radioOuter: {
    width: 20,
    height: 20,
    borderRadius: 10,
    borderWidth: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  radioInner: {
    width: 10,
    height: 10,
    borderRadius: 5,
  },
  nameInput: {
    height: 46,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 16,
    fontWeight: "800",
  },
  dowBtn: {
    flex: 1,
    height: 44,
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
  previewExRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    borderRadius: 13,
    borderWidth: 1,
    padding: 9,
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
});
