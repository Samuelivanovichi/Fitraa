import React, { useEffect, useState } from "react";
import {
  ActivityIndicator,
  Keyboard,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useRouter } from "expo-router";
import { ArrowLeft, ArrowRight, Check, Info } from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { profileApi } from "../src/lib/endpoints";
import {
  INJURY_PROTOCOL_CATALOG,
  normalizeInjuryCodes,
} from "../src/lib/clinicalCatalogs";
import {
  EQUIPMENT_OPTIONS,
  GOAL_OPTIONS,
  LEVEL_OPTIONS,
  MAX_PRIORITY_MUSCLES,
  PRIORITY_MUSCLE_OPTIONS,
  SEX_OPTIONS,
} from "../src/lib/format";
import type {
  EquipmentAccess,
  FitnessLevel,
  Sex,
  TrainingGoal,
} from "../src/lib/types";
import { fitraaNative } from "../src/lib/nativeBridge";

export default function OnboardingScreen() {
  const router = useRouter();
  const { user, setUser } = useAuth();
  const { colors, hapticsEnabled } = useTheme();

  const [step, setStep] = useState<1 | 2 | 3>(1);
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
  const [priorityMuscles, setPriorityMuscles] = useState<string[]>(
    user?.priorityMuscleGroups ?? []
  );
  const [injuries, setInjuries] = useState<string[]>(() =>
    normalizeInjuryCodes(user?.injuriesLimitations)
  );
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [keyboardVisible, setKeyboardVisible] = useState(false);

  useEffect(() => {
    const showEv = Platform.OS === "ios" ? "keyboardWillShow" : "keyboardDidShow";
    const hideEv = Platform.OS === "ios" ? "keyboardWillHide" : "keyboardDidHide";
    const s1 = Keyboard.addListener(showEv, () => setKeyboardVisible(true));
    const s2 = Keyboard.addListener(hideEv, () => setKeyboardVisible(false));
    return () => {
      s1.remove();
      s2.remove();
    };
  }, []);

  const toggleItem = (
    list: string[],
    setter: React.Dispatch<React.SetStateAction<string[]>>,
    value: string
  ) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    setter(
      list.includes(value)
        ? list.filter((i) => i !== value)
        : [...list, value]
    );
  };

  const handleFinish = async () => {
    setError(null);
    const w = Number(weightKg.replace(",", "."));
    const h = Number(heightCm.replace(",", "."));
    const a = Number(age);
    if (!Number.isFinite(w) || w < 30 || w > 250) {
      setError("Informe um peso válido (30 a 250 kg).");
      return;
    }
    if (!Number.isFinite(h) || h < 120 || h > 230) {
      setError("Informe uma altura válida (120 a 230 cm).");
      return;
    }
    if (!Number.isFinite(a) || a < 14 || a > 95) {
      setError("Informe uma idade válida.");
      return;
    }

    setBusy(true);
    try {
      const updated = await profileApi.updateMe({
        weightKg: w,
        heightCm: h,
        age: a,
        sex,
        fitnessLevel: level,
        primaryGoal: goal,
        daysPerWeekAvailable: daysPerWeek,
        sessionDurationMinutes: duration,
        equipmentAccess: equipment,
        priorityMuscleGroups: priorityMuscles,
        injuriesLimitations: injuries,
        onboardingCompleted: true,
      });
      setUser(updated);
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      // Nunca cria treino automaticamente ao criar conta: leva direto para o app!
      router.replace("/(tabs)/today");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao salvar perfil.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === "ios" ? "padding" : undefined}
      >
      <View style={styles.topBar}>
        {step > 1 ? (
          <Pressable
            onPress={() => setStep((s) => (s - 1) as 1 | 2 | 3)}
            style={[
              styles.iconBtn,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <ArrowLeft size={18} color={colors.ink} />
          </Pressable>
        ) : (
          <View style={{ width: 40 }} />
        )}
        <View style={styles.stepDots}>
          {[1, 2, 3].map((n) => (
            <View
              key={n}
              style={[
                styles.stepBar,
                {
                  backgroundColor: n <= step ? colors.accent : colors.border,
                  width: n === step ? 28 : 14,
                },
              ]}
            />
          ))}
        </View>
        <Text style={[styles.stepLabel, { color: colors.inkMuted }]}>
          {step}/3
        </Text>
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
            <Text
              style={{ color: colors.danger, fontSize: 13, fontWeight: "600" }}
            >
              {error}
            </Text>
          </View>
        ) : null}

        {step === 1 && (
          <View style={styles.section}>
            <Text style={[styles.title, { color: colors.ink }]}>
              Seus dados físicos
            </Text>
            <Text style={[styles.sub, { color: colors.inkSecondary }]}>
              Base para calibrar cargas, volume e fisiologia do plano.
            </Text>

            <View style={styles.row3}>
              <View style={{ flex: 1, gap: 6 }}>
                <Text style={[styles.label, { color: colors.inkSecondary }]}>
                  PESO (KG)
                </Text>
                <TextInput
                  value={weightKg}
                  onChangeText={setWeightKg}
                  keyboardType="decimal-pad"
                  style={[
                    styles.input,
                    {
                      backgroundColor: colors.surface,
                      borderColor: colors.border,
                      color: colors.ink,
                    },
                  ]}
                />
              </View>
              <View style={{ flex: 1, gap: 6 }}>
                <Text style={[styles.label, { color: colors.inkSecondary }]}>
                  ALTURA (CM)
                </Text>
                <TextInput
                  value={heightCm}
                  onChangeText={setHeightCm}
                  keyboardType="number-pad"
                  style={[
                    styles.input,
                    {
                      backgroundColor: colors.surface,
                      borderColor: colors.border,
                      color: colors.ink,
                    },
                  ]}
                />
              </View>
              <View style={{ flex: 1, gap: 6 }}>
                <Text style={[styles.label, { color: colors.inkSecondary }]}>
                  IDADE
                </Text>
                <TextInput
                  value={age}
                  onChangeText={setAge}
                  keyboardType="number-pad"
                  style={[
                    styles.input,
                    {
                      backgroundColor: colors.surface,
                      borderColor: colors.border,
                      color: colors.ink,
                    },
                  ]}
                />
              </View>
            </View>

            <Text style={[styles.label, { color: colors.inkSecondary }]}>
              SEXO BIOLÓGICO
            </Text>
            <View style={styles.chipGrid}>
              {SEX_OPTIONS.map((opt) => {
                const active = sex === opt.value;
                return (
                  <Pressable
                    key={opt.value}
                    onPress={() => setSex(opt.value)}
                    style={[
                      styles.chip,
                      {
                        backgroundColor: active
                          ? colors.accentSoft
                          : colors.surface,
                        borderColor: active ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    <Text
                      style={[
                        styles.chipText,
                        { color: active ? colors.accent : colors.ink },
                      ]}
                    >
                      {opt.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <Text style={[styles.label, { color: colors.inkSecondary }]}>
              NÍVEL DE TREINO
            </Text>
            <View style={styles.chipGrid}>
              {LEVEL_OPTIONS.map((opt) => {
                const active = level === opt.value;
                return (
                  <Pressable
                    key={opt.value}
                    onPress={() => setLevel(opt.value)}
                    style={[
                      styles.chip,
                      {
                        backgroundColor: active
                          ? colors.accentSoft
                          : colors.surface,
                        borderColor: active ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    <Text
                      style={[
                        styles.chipText,
                        { color: active ? colors.accent : colors.ink },
                      ]}
                    >
                      {opt.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>
          </View>
        )}

        {step === 2 && (
          <View style={styles.section}>
            <Text style={[styles.title, { color: colors.ink }]}>
              Rotina e objetivo
            </Text>
            <Text style={[styles.sub, { color: colors.inkSecondary }]}>
              Define divisão semanal e seleção de exercícios.
            </Text>

            <Text style={[styles.label, { color: colors.inkSecondary }]}>
              OBJETIVO PRINCIPAL
            </Text>
            <View style={styles.chipGrid}>
              {GOAL_OPTIONS.map((opt) => {
                const active = goal === opt.value;
                return (
                  <Pressable
                    key={opt.value}
                    onPress={() => setGoal(opt.value)}
                    style={[
                      styles.chip,
                      {
                        backgroundColor: active
                          ? colors.accentSoft
                          : colors.surface,
                        borderColor: active ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    <Text
                      style={[
                        styles.chipText,
                        { color: active ? colors.accent : colors.ink },
                      ]}
                    >
                      {opt.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <Text style={[styles.label, { color: colors.inkSecondary }]}>
              DIAS POR SEMANA
            </Text>
            <View style={styles.rowDays}>
              {[2, 3, 4, 5, 6].map((d) => {
                const active = daysPerWeek === d;
                return (
                  <Pressable
                    key={d}
                    onPress={() => setDaysPerWeek(d)}
                    style={[
                      styles.dayPill,
                      {
                        backgroundColor: active ? colors.accent : colors.surface,
                        borderColor: active ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    <Text
                      style={{
                        color: active ? colors.onAccent : colors.ink,
                        fontWeight: "800",
                        fontSize: 15,
                      }}
                    >
                      {d}x
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <Text style={[styles.label, { color: colors.inkSecondary }]}>
              DURAÇÃO MÉDIA DO TREINO
            </Text>
            <View style={styles.rowDays}>
              {[35, 45, 60, 75, 90].map((m) => {
                const active = duration === m;
                return (
                  <Pressable
                    key={m}
                    onPress={() => setDuration(m)}
                    style={[
                      styles.dayPill,
                      {
                        backgroundColor: active ? colors.accent : colors.surface,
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
                      {m}m
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <Text style={[styles.label, { color: colors.inkSecondary }]}>
              LOCAL / EQUIPAMENTOS
            </Text>
            <View style={styles.chipGrid}>
              {EQUIPMENT_OPTIONS.map((opt) => {
                const active = equipment === opt.value;
                return (
                  <Pressable
                    key={opt.value}
                    onPress={() => setEquipment(opt.value)}
                    style={[
                      styles.chip,
                      {
                        backgroundColor: active
                          ? colors.accentSoft
                          : colors.surface,
                        borderColor: active ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    <Text
                      style={[
                        styles.chipText,
                        { color: active ? colors.accent : colors.ink },
                      ]}
                    >
                      {opt.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <View
              style={[
                styles.tipCard,
                { backgroundColor: colors.surface, borderColor: colors.border },
              ]}
            >
              <Info size={15} color={colors.accent} />
              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 12,
                  lineHeight: 17,
                  flex: 1,
                }}
              >
                Depois, em Configurações você pode marcar exatamente quais
                aparelhos faltam na sua academia e o que você tem em casa.
              </Text>
            </View>
          </View>
        )}

        {step === 3 && (
          <View style={styles.section}>
            <Text style={[styles.title, { color: colors.ink }]}>
              Foco e proteção articular
            </Text>
            <Text style={[styles.sub, { color: colors.inkSecondary }]}>
              Opcional. Usamos essas informações para adaptar o aquecimento e
              fortalecer músculos que protegem suas articulações.
            </Text>

            <Text style={[styles.label, { color: colors.inkSecondary }]}>
              GRUPOS PRIORITÁRIOS (ATÉ {MAX_PRIORITY_MUSCLES}) ·{" "}
              {priorityMuscles.length}/{MAX_PRIORITY_MUSCLES}
            </Text>
            <View style={styles.chipGrid}>
              {PRIORITY_MUSCLE_OPTIONS.map((opt) => {
                const active = priorityMuscles.includes(opt.value);
                const blocked =
                  !active && priorityMuscles.length >= MAX_PRIORITY_MUSCLES;
                return (
                  <Pressable
                    key={opt.value}
                    onPress={() => {
                      if (
                        !active &&
                        priorityMuscles.length >= MAX_PRIORITY_MUSCLES
                      ) {
                        return;
                      }
                      toggleItem(priorityMuscles, setPriorityMuscles, opt.value);
                    }}
                    style={[
                      styles.chip,
                      {
                        backgroundColor: active
                          ? colors.accentSoft
                          : colors.surface,
                        borderColor: active ? colors.accent : colors.border,
                        opacity: blocked ? 0.45 : 1,
                      },
                    ]}
                  >
                    <Text
                      style={[
                        styles.chipText,
                        { color: active ? colors.accent : colors.ink },
                      ]}
                    >
                      {opt.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <Text style={[styles.label, { color: colors.inkSecondary }]}>
              LESÕES OU LIMITAÇÕES ARTICULARES
            </Text>
            <View style={{ gap: 8 }}>
              {INJURY_PROTOCOL_CATALOG.map((proto) => {
                const active = injuries.includes(proto.code);
                return (
                  <Pressable
                    key={proto.code}
                    onPress={() => toggleItem(injuries, setInjuries, proto.code)}
                    style={[
                      styles.injuryRow,
                      {
                        backgroundColor: active
                          ? `${colors.warning}1A`
                          : colors.surface,
                        borderColor: active ? colors.warning : colors.border,
                      },
                    ]}
                  >
                    <View
                      style={[
                        styles.checkBox,
                        {
                          backgroundColor: active
                            ? colors.warning
                            : "transparent",
                          borderColor: active ? colors.warning : colors.border,
                        },
                      ]}
                    >
                      {active ? (
                        <Check size={12} color="#09090B" strokeWidth={3} />
                      ) : null}
                    </View>
                    <View style={{ flex: 1 }}>
                      <Text
                        style={{
                          color: active ? colors.warning : colors.ink,
                          fontSize: 13.5,
                          fontWeight: "800",
                        }}
                      >
                        {proto.name}
                      </Text>
                      <Text
                        style={{
                          color: colors.inkMuted,
                          fontSize: 11.5,
                          marginTop: 1,
                        }}
                      >
                        {proto.shortDescription}
                      </Text>
                    </View>
                  </Pressable>
                );
              })}
            </View>
          </View>
        )}
      </ScrollView>

      {!keyboardVisible ? (
        <View
          style={[
            styles.bottomBar,
            { backgroundColor: colors.canvas, borderTopColor: colors.border },
          ]}
        >
          {step < 3 ? (
            <Pressable
              onPress={() => setStep((s) => (s + 1) as 1 | 2 | 3)}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              <Text style={[styles.primaryText, { color: colors.onAccent }]}>
                Continuar
              </Text>
              <ArrowRight size={18} color={colors.onAccent} />
            </Pressable>
          ) : (
            <Pressable
              onPress={() => void handleFinish()}
              disabled={busy}
              style={[
                styles.primaryBtn,
                { backgroundColor: colors.accent, opacity: busy ? 0.6 : 1 },
              ]}
            >
              {busy ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <>
                  <Check size={18} color={colors.onAccent} />
                  <Text style={[styles.primaryText, { color: colors.onAccent }]}>
                    Concluir e entrar no app
                  </Text>
                </>
              )}
            </Pressable>
          )}
        </View>
      ) : null}
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  topBar: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 20,
    paddingVertical: 12,
  },
  iconBtn: {
    width: 40,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  stepDots: { flexDirection: "row", alignItems: "center", gap: 6 },
  stepBar: { height: 5, borderRadius: 3 },
  stepLabel: {
    fontSize: 13,
    fontWeight: "700",
    width: 40,
    textAlign: "right",
  },
  scroll: { paddingHorizontal: 20, paddingBottom: 32 },
  errorBox: {
    borderWidth: 1,
    borderRadius: 12,
    padding: 12,
    marginBottom: 14,
  },
  section: { gap: 14 },
  title: { fontSize: 25, fontWeight: "900" },
  sub: { fontSize: 14, marginBottom: 4, lineHeight: 20 },
  label: { fontSize: 11, fontWeight: "800", letterSpacing: 1, marginTop: 4 },
  row3: { flexDirection: "row", gap: 10 },
  input: {
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    fontSize: 16,
    fontWeight: "700",
  },
  chipGrid: { flexDirection: "row", flexWrap: "wrap", gap: 8 },
  chip: {
    paddingHorizontal: 14,
    paddingVertical: 10,
    borderRadius: 12,
    borderWidth: 1,
  },
  chipText: { fontSize: 13, fontWeight: "700" },
  rowDays: { flexDirection: "row", gap: 8 },
  dayPill: {
    flex: 1,
    height: 46,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  tipCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    borderRadius: 14,
    borderWidth: 1,
    padding: 12,
  },
  injuryRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 11,
    borderRadius: 14,
    borderWidth: 1,
    padding: 12,
  },
  checkBox: {
    width: 20,
    height: 20,
    borderRadius: 6,
    borderWidth: 1.8,
    alignItems: "center",
    justifyContent: "center",
  },
  bottomBar: {
    padding: 16,
    borderTopWidth: StyleSheet.hairlineWidth,
  },
  primaryBtn: {
    height: 52,
    borderRadius: 16,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  primaryText: { fontSize: 15, fontWeight: "800" },
  secondaryBtn: {
    height: 46,
    borderRadius: 16,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
});
