import React, { useEffect, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useRouter } from "expo-router";
import { ArrowLeft, Check, Sparkles } from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { aiLocalApi } from "../src/lib/endpoints";
import {
  formatSplitType,
  formatWeekdayShort,
} from "../src/lib/format";
import { invalidateCachePrefix } from "../src/lib/sqliteCache";
import { fitraaNative } from "../src/lib/nativeBridge";
import type {
  LocalAiPlanPreviewView,
  QuestionnaireQuestion,
} from "../src/lib/types";

export default function AiBuilderScreen() {
  const router = useRouter();
  const { user } = useAuth();
  const { colors } = useTheme();

  const [questions, setQuestions] = useState<QuestionnaireQuestion[]>([]);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [daysPerWeek, setDaysPerWeek] = useState<number>(
    user?.daysPerWeekAvailable ?? 4
  );
  const [preview, setPreview] = useState<LocalAiPlanPreviewView | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    void (async () => {
      try {
        const qs = await aiLocalApi.getQuestionnaire("SHORT", "pt-BR");
        setQuestions(qs);
        const defaults: Record<string, string> = {};
        for (const q of qs) {
          if (q.options?.[0]?.value) defaults[q.id] = q.options[0].value;
        }
        setAnswers(defaults);
      } catch (err) {
        setError(
          err instanceof Error ? err.message : "Erro ao carregar questionario."
        );
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  const buildPayload = () => ({
    weightKg: user?.weightKg ?? 75,
    heightCm: user?.heightCm ?? 175,
    age: user?.age ?? 25,
    sex: user?.sex ?? "MALE",
    fitnessLevel: user?.fitnessLevel ?? "INTERMEDIATE",
    sessionDurationMinutes: user?.sessionDurationMinutes ?? 60,
    daysPerWeek,
    primaryGoal: user?.primaryGoal ?? "HYPERTROPHY",
    equipmentAccess: user?.equipmentAccess ?? "FULL_GYM",
    injuriesLimitations: user?.injuriesLimitations ?? [],
    priorityMuscleGroups: user?.priorityMuscleGroups ?? [],
    questionnaireMode: "SHORT" as const,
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
      await invalidateCachePrefix("workout_day_");
      await invalidateCachePrefix("calendar_");
      await invalidateCachePrefix("splits_");
      fitraaNative.vibrate("workout_done");
      router.replace("/(tabs)/today");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao salvar rotina.");
    } finally {
      setBusy(false);
    }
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
          Montar rotina inteligente
        </Text>
        <View style={{ width: 40 }} />
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
      >
        {error ? (
          <View
            style={[
              styles.errorBox,
              { backgroundColor: `${colors.danger}18`, borderColor: `${colors.danger}55` },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "600" }}>
              {error}
            </Text>
          </View>
        ) : null}

        {loading ? (
          <ActivityIndicator
            size="large"
            color={colors.accent}
            style={{ paddingVertical: 50 }}
          />
        ) : preview ? (
          <View style={{ gap: 14 }}>
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.accent },
              ]}
            >
              <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                PLANO PRONTO · {formatSplitType(preview.splitType)}
              </Text>
              <Text style={{ color: colors.ink, fontSize: 20, fontWeight: "900" }}>
                {preview.name}
              </Text>
              <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}>
                {preview.daysPerWeek}x/semana · ~{preview.estimatedSessionMinutes} min por sessao
              </Text>
            </View>

            {preview.days.map((d) => (
              <View
                key={d.dayOfWeek}
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "800" }}>
                  {formatWeekdayShort(d.dayOfWeek)} · {d.name}
                </Text>
                {d.restDay ? (
                  <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                    Descanso
                  </Text>
                ) : (
                  d.items.map((it, idx) => (
                    <Text
                      key={idx}
                      style={{ color: colors.inkSecondary, fontSize: 13 }}
                    >
                      • {it.exercise?.namePt || "Exercicio"} ({it.setsCount}x{it.repsTarget})
                    </Text>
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
                    Ativar esta rotina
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
                Ajustar respostas
              </Text>
            </Pressable>
          </View>
        ) : (
          <View style={{ gap: 16 }}>
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "800" }}>
                Quantos dias por semana voce treina?
              </Text>
              <View style={styles.daysRow}>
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
            </View>

            {questions.map((q) => (
              <View
                key={q.id}
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "800" }}>
                  {q.prompt}
                </Text>
                <View style={{ gap: 8 }}>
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
                            fontSize: 14,
                            fontWeight: "700",
                          }}
                        >
                          {opt.label}
                        </Text>
                      </Pressable>
                    );
                  })}
                </View>
              </View>
            ))}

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
                    Gerar minha rotina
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
  scroll: { padding: 16, paddingBottom: 32 },
  errorBox: { borderWidth: 1, borderRadius: 12, padding: 12, marginBottom: 12 },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 10 },
  daysRow: { flexDirection: "row", gap: 8 },
  dayPill: {
    flex: 1,
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  optRow: {
    paddingHorizontal: 14,
    paddingVertical: 12,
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
