import React, { useEffect, useMemo, useState } from "react";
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
import { ArrowLeft, Check, Sparkles } from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { aiLocalApi } from "../src/lib/endpoints";
import {
  calculateBmi,
  EQUIPMENT_OPTIONS,
  formatSeconds,
  formatSplitType,
  formatTechniqueShort,
  formatWeekdayShort,
  GOAL_OPTIONS,
  INJURY_OPTIONS,
  LEVEL_OPTIONS,
  PRIORITY_MUSCLE_OPTIONS,
  RECOVERY_OPTIONS,
  SEX_OPTIONS,
  STRESS_OPTIONS,
} from "../src/lib/format";
import { invalidateCachePrefix } from "../src/lib/sqliteCache";
import { fitraaNative } from "../src/lib/nativeBridge";
import type {
  EquipmentAccess,
  FitnessLevel,
  LocalAiPlanPreviewView,
  QuestionnaireMode,
  QuestionnaireQuestion,
  RecoveryCapacity,
  Sex,
  StressLevel,
  TrainingGoal,
} from "../src/lib/types";

export default function AiBuilderScreen() {
  const router = useRouter();
  const { user, refreshProfile } = useAuth();
  const { colors } = useTheme();

  const [mode, setMode] = useState<QuestionnaireMode>("SHORT");
  const [questions, setQuestions] = useState<QuestionnaireQuestion[]>([]);
  const [answers, setAnswers] = useState<Record<string, string>>({});

  // Full editable athlete parameters
  const [weightKg, setWeightKg] = useState(
    user?.weightKg ? String(user.weightKg) : "75"
  );
  const [heightCm, setHeightCm] = useState(
    user?.heightCm ? String(user.heightCm) : "175"
  );
  const [age, setAge] = useState(user?.age ? String(user.age) : "25");
  const [sex, setSex] = useState<Sex>(user?.sex ?? "MALE");
  const [level, setLevel] = useState<FitnessLevel>(
    user?.fitnessLevel ?? "INTERMEDIATE"
  );
  const [goal, setGoal] = useState<TrainingGoal>(
    user?.primaryGoal ?? "HYPERTROPHY"
  );
  const [daysPerWeek, setDaysPerWeek] = useState<number>(
    user?.daysPerWeekAvailable ?? 4
  );
  const [duration, setDuration] = useState<number>(
    user?.sessionDurationMinutes ?? 60
  );
  const [equipment, setEquipment] = useState<EquipmentAccess>(
    user?.equipmentAccess ?? "FULL_GYM"
  );
  const [sleepHours, setSleepHours] = useState(
    user?.sleepHoursAvg ? String(user.sleepHoursAvg) : "7"
  );
  const [stress, setStress] = useState<StressLevel>(
    user?.stressLevel ?? "MODERATE"
  );
  const [recovery, setRecovery] = useState<RecoveryCapacity>(
    user?.recoveryCapacity ?? "MODERATE"
  );
  const [allowAdvanced, setAllowAdvanced] = useState(true);
  const [priorityMuscles, setPriorityMuscles] = useState<string[]>(
    user?.priorityMuscleGroups ?? []
  );
  const [injuries, setInjuries] = useState<string[]>(
    user?.injuriesLimitations ?? []
  );

  const [preview, setPreview] = useState<LocalAiPlanPreviewView | null>(null);
  const [loadingQs, setLoadingQs] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setLoadingQs(true);
    void aiLocalApi
      .getQuestionnaire(mode, "pt-BR")
      .then((qs) => {
        if (!active) return;
        setQuestions(qs);
        setAnswers((prev) => {
          const next = { ...prev };
          for (const q of qs) {
            if (!next[q.id] && q.options?.[0]?.value) {
              next[q.id] = q.options[0].value;
            }
          }
          return next;
        });
      })
      .catch((err) => {
        if (active) {
          setError(
            err instanceof Error ? err.message : "Erro ao carregar questionario."
          );
        }
      })
      .finally(() => {
        if (active) setLoadingQs(false);
      });
    return () => {
      active = false;
    };
  }, [mode]);

  const bmi = useMemo(
    () =>
      calculateBmi(
        Number(weightKg.replace(",", ".")),
        Number(heightCm.replace(",", "."))
      ),
    [weightKg, heightCm]
  );

  const buildPayload = () => ({
    weightKg: Math.max(30, Number(weightKg.replace(",", ".")) || 75),
    heightCm: Math.max(120, Number(heightCm) || 175),
    age: Math.max(14, Number(age) || 25),
    sex,
    fitnessLevel: level,
    sessionDurationMinutes: duration,
    daysPerWeek,
    allowAdvancedSetModes: allowAdvanced,
    primaryGoal: goal,
    equipmentAccess: equipment,
    sleepHoursAvg: Math.min(14, Math.max(3, Number(sleepHours.replace(",", ".")) || 7)),
    stressLevel: stress,
    recoveryCapacity: recovery,
    injuriesLimitations: injuries,
    priorityMuscleGroups: priorityMuscles,
    questionnaireMode: mode,
    questionnaireAnswers: answers,
    language: "pt-BR" as const,
  });

  const handleGeneratePreview = async () => {
    setBusy(true);
    setError(null);
    try {
      const res = await aiLocalApi.preview(buildPayload());
      setPreview(res);
      fitraaNative.vibrate("tap");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao montar plano.");
    } finally {
      setBusy(false);
    }
  };

  const handleApplyPlan = async () => {
    if (!preview) return;
    setBusy(true);
    setError(null);
    try {
      await aiLocalApi.apply({
        ...buildPayload(),
        name: preview.name,
        description: preview.description,
        splitType: preview.splitType,
        rationale: preview.rationale,
        calendarYear: new Date().getFullYear(),
        syncProfile: true,
      });
      await Promise.all([
        invalidateCachePrefix("workout_day_"),
        invalidateCachePrefix("calendar_"),
        invalidateCachePrefix("splits_"),
        refreshProfile(),
      ]);
      fitraaNative.vibrate("workout_done");
      router.replace("/(tabs)/today");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao salvar rotina.");
    } finally {
      setBusy(false);
    }
  };

  const toggleVal = (
    list: string[],
    setter: React.Dispatch<React.SetStateAction<string[]>>,
    val: string
  ) => {
    setter(list.includes(val) ? list.filter((x) => x !== val) : [...list, val]);
  };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
        <Pressable
          onPress={() => router.back()}
          style={[
            styles.iconBtn,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <ArrowLeft size={18} color={colors.ink} />
        </Pressable>
        <Text style={[styles.topTitle, { color: colors.ink }]}>
          Gerador de Treinos IA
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
              {
                backgroundColor: `${colors.danger}18`,
                borderColor: `${colors.danger}55`,
              },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}>
              {error}
            </Text>
          </View>
        ) : null}

        {preview ? (
          <View style={{ gap: 14 }}>
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.accent },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                PLANO GERADO · {formatSplitType(preview.splitType)}
              </Text>
              <Text style={{ color: colors.ink, fontSize: 20, fontWeight: "900" }}>
                {preview.name}
              </Text>
              <Text style={{ color: colors.inkSecondary, fontSize: 13 }}>
                {preview.daysPerWeek}x/semana · ~{preview.estimatedSessionMinutes} min/treino
                {preview.bmi ? ` · IMC ${preview.bmi.toFixed(1)}` : ""}
              </Text>
              {preview.rationale ? (
                <Text style={{ color: colors.inkMuted, fontSize: 12, lineHeight: 18 }}>
                  {preview.rationale}
                </Text>
              ) : null}
            </View>

            {preview.days.map((d) => (
              <View
                key={d.dayOfWeek}
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
                  <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "900" }}>
                    {formatWeekdayShort(d.dayOfWeek)} · {d.name}
                  </Text>
                  {!d.restDay ? (
                    <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                      ~{d.estimatedMinutes} min
                    </Text>
                  ) : null}
                </View>
                {d.restDay ? (
                  <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                    Descanso planejado
                  </Text>
                ) : (
                  d.items.map((it, idx) => (
                    <View
                      key={idx}
                      style={[
                        styles.previewItem,
                        { backgroundColor: colors.canvas, borderColor: colors.border },
                      ]}
                    >
                      <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                        {it.exercise?.namePt || "Exercicio"}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 2 }}>
                        {it.setsCount}x{it.repsTarget} ·{" "}
                        {formatTechniqueShort(it.trainingTechnique)} ·{" "}
                        {formatSeconds(it.restSeconds)}
                      </Text>
                    </View>
                  ))
                )}
              </View>
            ))}

            <Pressable
              onPress={handleApplyPlan}
              disabled={busy}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              {busy ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <>
                  <Check size={18} color={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontSize: 15, fontWeight: "800" }}>
                    Ativar rotina e gerar calendario
                  </Text>
                </>
              )}
            </Pressable>

            <Pressable
              onPress={() => setPreview(null)}
              style={[
                styles.secondaryBtn,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                Voltar e ajustar formulario
              </Text>
            </Pressable>
          </View>
        ) : (
          <View style={{ gap: 14 }}>
            {/* Mode Switcher: Short vs Long Questionnaire */}
            <View
              style={[
                styles.segmentWrap,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              {(
                [
                  { key: "SHORT", label: "Questionario Curto" },
                  { key: "LONG", label: "Avaliacao Completa" },
                ] as const
              ).map((m) => {
                const active = mode === m.key;
                return (
                  <Pressable
                    key={m.key}
                    onPress={() => setMode(m.key)}
                    style={[
                      styles.segmentBtn,
                      active && { backgroundColor: colors.accent },
                    ]}
                  >
                    <Text
                      style={{
                        color: active ? colors.onAccent : colors.inkSecondary,
                        fontSize: 12,
                        fontWeight: "800",
                      }}
                    >
                      {m.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            {/* Full Biometrics & Availability Form */}
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                DADOS DO ATLETA E DISPONIBILIDADE
              </Text>

              <View style={{ flexDirection: "row", gap: 8 }}>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>PESO (KG)</Text>
                  <TextInput
                    value={weightKg}
                    onChangeText={setWeightKg}
                    keyboardType="decimal-pad"
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>ALTURA (CM)</Text>
                  <TextInput
                    value={heightCm}
                    onChangeText={setHeightCm}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>IDADE</Text>
                  <TextInput
                    value={age}
                    onChangeText={setAge}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                    ]}
                  />
                </View>
              </View>

              {bmi ? (
                <Text style={{ color: colors.inkSecondary, fontSize: 12, fontWeight: "700" }}>
                  IMC estimado: {bmi.value} ({bmi.category})
                </Text>
              ) : null}

              <Text style={[styles.micro, { color: colors.inkMuted }]}>DIAS POR SEMANA</Text>
              <View style={{ flexDirection: "row", gap: 6 }}>
                {[2, 3, 4, 5, 6].map((d) => {
                  const active = daysPerWeek === d;
                  return (
                    <Pressable
                      key={d}
                      onPress={() => setDaysPerWeek(d)}
                      style={[
                        styles.dayPill,
                        {
                          backgroundColor: active ? colors.accent : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.onAccent : colors.ink,
                          fontWeight: "800",
                        }}
                      >
                        {d}x
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>DURACAO DA SESSAO</Text>
              <View style={{ flexDirection: "row", gap: 6 }}>
                {[35, 45, 60, 75, 90].map((m) => {
                  const active = duration === m;
                  return (
                    <Pressable
                      key={m}
                      onPress={() => setDuration(m)}
                      style={[
                        styles.dayPill,
                        {
                          backgroundColor: active ? colors.accent : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.onAccent : colors.ink,
                          fontWeight: "800",
                          fontSize: 12,
                        }}
                      >
                        {m}m
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>SEXO</Text>
              <View style={styles.chipWrap}>
                {SEX_OPTIONS.map((o) => {
                  const active = sex === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setSex(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>NIVEL</Text>
              <View style={styles.chipWrap}>
                {LEVEL_OPTIONS.map((o) => {
                  const active = level === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setLevel(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>OBJETIVO</Text>
              <View style={styles.chipWrap}>
                {GOAL_OPTIONS.map((o) => {
                  const active = goal === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setGoal(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>EQUIPAMENTO</Text>
              <View style={styles.chipWrap}>
                {EQUIPMENT_OPTIONS.map((o) => {
                  const active = equipment === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setEquipment(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              {mode === "LONG" ? (
                <>
                  <View style={{ flexDirection: "row", gap: 10 }}>
                    <View style={{ flex: 1, gap: 4 }}>
                      <Text style={[styles.micro, { color: colors.inkMuted }]}>SONO (HORAS)</Text>
                      <TextInput
                        value={sleepHours}
                        onChangeText={setSleepHours}
                        keyboardType="decimal-pad"
                        style={[
                          styles.input,
                          { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                        ]}
                      />
                    </View>
                  </View>

                  <Text style={[styles.micro, { color: colors.inkMuted }]}>ESTRESSE DIARIO</Text>
                  <View style={styles.chipWrap}>
                    {STRESS_OPTIONS.map((o) => {
                      const active = stress === o.value;
                      return (
                        <Pressable
                          key={o.value}
                          onPress={() => setStress(o.value)}
                          style={[
                            styles.chip,
                            {
                              backgroundColor: active ? colors.accentSoft : colors.canvas,
                              borderColor: active ? colors.accent : colors.border,
                            },
                          ]}
                        >
                          <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                            {o.label}
                          </Text>
                        </Pressable>
                      );
                    })}
                  </View>

                  <Text style={[styles.micro, { color: colors.inkMuted }]}>RECUPERACAO</Text>
                  <View style={styles.chipWrap}>
                    {RECOVERY_OPTIONS.map((o) => {
                      const active = recovery === o.value;
                      return (
                        <Pressable
                          key={o.value}
                          onPress={() => setRecovery(o.value)}
                          style={[
                            styles.chip,
                            {
                              backgroundColor: active ? colors.accentSoft : colors.canvas,
                              borderColor: active ? colors.accent : colors.border,
                            },
                          ]}
                        >
                          <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                            {o.label}
                          </Text>
                        </Pressable>
                      );
                    })}
                  </View>
                </>
              ) : null}

              <View style={styles.switchRow}>
                <View style={{ flex: 1 }}>
                  <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "700" }}>
                    Usar tecnicas avancadas
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                    Cluster, Rest-Pause, Drop-set, Cadencia
                  </Text>
                </View>
                <Switch
                  value={allowAdvanced}
                  onValueChange={setAllowAdvanced}
                  trackColor={{ false: colors.border, true: colors.accent }}
                  thumbColor="#FFFFFF"
                />
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                GRUPOS PRIORITARIOS (ATE 10)
              </Text>
              <View style={styles.chipWrap}>
                {PRIORITY_MUSCLE_OPTIONS.map((o) => {
                  const active = priorityMuscles.includes(o.value);
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() =>
                        toggleVal(priorityMuscles, setPriorityMuscles, o.value)
                      }
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                LESOES OU LIMITACOES (SELECIONE)
              </Text>
              <View style={styles.chipWrap}>
                {INJURY_OPTIONS.map((o) => {
                  const active = injuries.includes(o.value);
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => toggleVal(injuries, setInjuries, o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? `${colors.warning}22` : colors.canvas,
                          borderColor: active ? colors.warning : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.warning : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
            </View>

            {/* AI Questionnaire Questions */}
            {loadingQs ? (
              <ActivityIndicator color={colors.accent} style={{ padding: 20 }} />
            ) : (
              questions.map((q) => (
                <View
                  key={q.id}
                  style={[
                    styles.card,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                    {q.order}. {q.prompt}
                  </Text>
                  <View style={{ gap: 7 }}>
                    {q.options.map((opt) => {
                      const selected = answers[q.id] === opt.value;
                      return (
                        <Pressable
                          key={opt.value}
                          onPress={() =>
                            setAnswers((prev) => ({ ...prev, [q.id]: opt.value }))
                          }
                          style={[
                            styles.optRow,
                            {
                              backgroundColor: selected
                                ? colors.accentSoft
                                : colors.canvas,
                              borderColor: selected ? colors.accent : colors.border,
                            },
                          ]}
                        >
                          <Text
                            style={{
                              color: selected ? colors.accent : colors.ink,
                              fontSize: 13,
                              fontWeight: "800",
                            }}
                          >
                            {opt.label}
                          </Text>
                          {opt.hint ? (
                            <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 2 }}>
                              {opt.hint}
                            </Text>
                          ) : null}
                        </Pressable>
                      );
                    })}
                  </View>
                </View>
              ))
            )}

            <Pressable
              onPress={handleGeneratePreview}
              disabled={busy}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              {busy ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <>
                  <Sparkles size={18} color={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontSize: 15, fontWeight: "800" }}>
                    Gerar previa do treino
                  </Text>
                </>
              )}
            </Pressable>
          </View>
        )}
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
    paddingHorizontal: 16,
    paddingVertical: 12,
    borderBottomWidth: 1,
  },
  iconBtn: {
    width: 40,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  topTitle: { fontSize: 17, fontWeight: "900" },
  scroll: { padding: 16, paddingBottom: 38 },
  errorBox: { borderWidth: 1, borderRadius: 12, padding: 12, marginBottom: 12 },
  segmentWrap: {
    flexDirection: "row",
    borderRadius: 14,
    borderWidth: 1,
    padding: 4,
    gap: 4,
  },
  segmentBtn: {
    flex: 1,
    height: 38,
    borderRadius: 10,
    alignItems: "center",
    justifyContent: "center",
  },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 10 },
  eyebrow: { fontSize: 11, fontWeight: "800", letterSpacing: 1.1 },
  micro: { fontSize: 10, fontWeight: "800", letterSpacing: 0.9, marginTop: 2 },
  input: {
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 15,
    fontWeight: "700",
    textAlign: "center",
  },
  dayPill: {
    flex: 1,
    height: 42,
    borderRadius: 11,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  chipWrap: { flexDirection: "row", flexWrap: "wrap", gap: 7 },
  chip: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 10,
    borderWidth: 1,
  },
  switchRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 10,
    paddingVertical: 4,
  },
  optRow: {
    paddingHorizontal: 13,
    paddingVertical: 11,
    borderRadius: 12,
    borderWidth: 1,
  },
  previewItem: {
    padding: 11,
    borderRadius: 12,
    borderWidth: 1,
  },
  primaryBtn: {
    height: 52,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  secondaryBtn: {
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
});
