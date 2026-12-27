import React, { useMemo, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import {
  CheckCircle2,
  Send,
  ShieldCheck,
  Sparkles,
} from "lucide-react-native";
import { useAuth } from "../contexts/AuthContext";
import { useTheme } from "../contexts/ThemeContext";
import { AppSheetModal } from "./AppModal";
import { aiLocalApi } from "../lib/endpoints";
import {
  findInjuryProtocol,
  normalizeInjuryCodes,
  summarizeGymMissingShort,
  summarizeHomeGearShort,
} from "../lib/clinicalCatalogs";
import { fitraaNative } from "../lib/nativeBridge";
import type { CoachAnswer } from "../lib/types";

interface AiCoachModalProps {
  visible: boolean;
  onClose: () => void;
  initialPrompt?: string;
}

interface Exchange {
  id: string;
  question: string;
  response: CoachAnswer;
}

export function AiCoachModal({
  visible,
  onClose,
  initialPrompt,
}: AiCoachModalProps) {
  const { user } = useAuth();
  const { colors, hapticsEnabled } = useTheme();

  const [question, setQuestion] = useState(initialPrompt ?? "");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [exchanges, setExchanges] = useState<Exchange[]>([]);

  const activeInjuries = useMemo(
    () => normalizeInjuryCodes(user?.injuriesLimitations),
    [user?.injuriesLimitations]
  );

  const quickPrompts = useMemo(() => {
    const prompts: { label: string; query: string }[] = [];
    if (activeInjuries.length > 0) {
      const firstProto = findInjuryProtocol(activeInjuries[0]);
      if (firstProto) {
        prompts.push({
          label: `Reabilitar ${firstProto.regionLabel.toLowerCase()}`,
          query: `Como devo treinar e fazer fisioterapia com ${firstProto.name}?`,
        });
      }
    }
    prompts.push(
      {
        label: "Dor no joelho / condromalácia",
        query: "Tenho condromalácia no joelho, quais músculos fortalecem e protegem o joelho?",
      },
      {
        label: "Entorse no tornozelo",
        query: "Como fazer mobilidade e fortalecer o tornozelo após entorse?",
      },
      {
        label: "Hérnia / proteção lombar",
        query: "Quais cuidados e exercícios protegem a coluna lombar e hérnia de disco?",
      },
      {
        label: "Proteína e creatina",
        query: "Quanta proteína, água e creatina devo consumir por dia para meu peso?",
      },
      {
        label: "Como subir carga?",
        query: "Como aplicar sobrecarga progressiva e saber quando subir peso sem me lesionar?",
      },
      {
        label: "Treino em casa",
        query: "Como montar treinos eficientes em casa com os equipamentos que eu tenho?",
      }
    );
    return prompts.slice(0, 6);
  }, [activeInjuries]);

  const handleAsk = async (rawQuery?: string) => {
    const text = (rawQuery ?? question).trim();
    if (!text || loading) return;
    setError(null);
    setLoading(true);
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    try {
      const res = await aiLocalApi.askCoach(text, "pt-BR");
      setExchanges((prev) => [
        { id: `${Date.now()}`, question: text, response: res },
        ...prev.slice(0, 5),
      ]);
      setQuestion("");
      if (hapticsEnabled) fitraaNative.vibrate("tap");
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível consultar o Coach IA agora."
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <AppSheetModal
      visible={visible}
      onClose={onClose}
      title="Coach IA Científico"
      subtitle="Fisioterapia, biomecânica, treino, equipamentos e nutrição"
    >
      <View style={{ gap: 14 }}>
        {/* Contexto vivo da ficha técnica */}
        <View
          style={[
            styles.contextCard,
            { backgroundColor: colors.canvas, borderColor: colors.border },
          ]}
        >
          <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
            <ShieldCheck size={14} color={colors.accent} />
            <Text style={{ color: colors.accent, fontSize: 11.5, fontWeight: "800" }}>
              USANDO SUA FICHA TÉCNICA
            </Text>
          </View>
          <Text style={{ color: colors.inkSecondary, fontSize: 12, lineHeight: 17 }}>
            Academia: {summarizeGymMissingShort(user?.missingGymEquipment)} · Casa:{" "}
            {summarizeHomeGearShort(user?.homeEquipment)}
            {activeInjuries.length > 0
              ? ` · ${activeInjuries.length} protocolo(s) de lesão ativo(s)`
              : " · Sem lesões ativas"}
          </Text>
        </View>

        {/* Barra de pergunta */}
        <View style={styles.inputRow}>
          <TextInput
            value={question}
            onChangeText={setQuestion}
            placeholder="Pergunte sobre lesão, treino, carga, postura..."
            placeholderTextColor={colors.inkMuted}
            returnKeyType="send"
            onSubmitEditing={() => void handleAsk()}
            style={[
              styles.input,
              {
                backgroundColor: colors.canvas,
                borderColor: colors.border,
                color: colors.ink,
              },
            ]}
          />
          <Pressable
            onPress={() => void handleAsk()}
            disabled={!question.trim() || loading}
            style={[
              styles.sendBtn,
              {
                backgroundColor: question.trim()
                  ? colors.accent
                  : colors.surfaceAlt,
                opacity: loading ? 0.65 : 1,
              },
            ]}
          >
            {loading ? (
              <ActivityIndicator size="small" color={colors.onAccent} />
            ) : (
              <Send
                size={17}
                color={question.trim() ? colors.onAccent : colors.inkMuted}
              />
            )}
          </Pressable>
        </View>

        {/* Chips rápidos */}
        <View style={{ gap: 6 }}>
          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            PERGUNTAS RÁPIDAS
          </Text>
          <View style={styles.chipWrap}>
            {quickPrompts.map((p) => (
              <Pressable
                key={p.label}
                onPress={() => void handleAsk(p.query)}
                disabled={loading}
                style={({ pressed }) => [
                  styles.chip,
                  {
                    backgroundColor: colors.canvas,
                    borderColor: colors.border,
                    opacity: pressed ? 0.72 : 1,
                  },
                ]}
              >
                <Sparkles size={11} color={colors.accent} />
                <Text
                  style={{
                    color: colors.ink,
                    fontSize: 12,
                    fontWeight: "700",
                  }}
                >
                  {p.label}
                </Text>
              </Pressable>
            ))}
          </View>
        </View>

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
            <Text style={{ color: colors.danger, fontSize: 12.5, fontWeight: "700" }}>
              {error}
            </Text>
          </View>
        ) : null}

        {/* Respostas */}
        {exchanges.length === 0 ? (
          <View
            style={[
              styles.emptyCard,
              { backgroundColor: colors.canvas, borderColor: colors.border },
            ]}
          >
            <Sparkles size={22} color={colors.accent} />
            <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
              Fisioterapia, biomecânica e periodização
            </Text>
            <Text
              style={{
                color: colors.inkSecondary,
                fontSize: 12.5,
                lineHeight: 18,
                textAlign: "center",
              }}
            >
              Toque em uma sugestão acima ou digite sua dúvida sobre tornozelo,
              joelho, lombar, ombro, aquecimento, cargas, aparelhos ou nutrição.
            </Text>
          </View>
        ) : (
          <View style={{ gap: 12 }}>
            {exchanges.map((ex) => (
              <View
                key={ex.id}
                style={[
                  styles.answerCard,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text
                  style={{
                    color: colors.inkMuted,
                    fontSize: 11.5,
                    fontWeight: "700",
                  }}
                >
                  “{ex.question}”
                </Text>
                <Text
                  style={{
                    color: colors.accent,
                    fontSize: 14.5,
                    fontWeight: "900",
                    lineHeight: 20,
                  }}
                >
                  {ex.response.headline}
                </Text>
                <Text
                  style={{
                    color: colors.ink,
                    fontSize: 13,
                    lineHeight: 19.5,
                  }}
                >
                  {ex.response.answer}
                </Text>
                {ex.response.actionableSteps?.length > 0 ? (
                  <View
                    style={[
                      styles.stepsBox,
                      {
                        backgroundColor: colors.surface,
                        borderColor: colors.border,
                      },
                    ]}
                  >
                    <Text
                      style={{
                        color: colors.inkMuted,
                        fontSize: 10.5,
                        fontWeight: "800",
                        letterSpacing: 0.6,
                      }}
                    >
                      AÇÕES RECOMENDADAS
                    </Text>
                    {ex.response.actionableSteps.map((step, idx) => (
                      <View
                        key={idx}
                        style={{
                          flexDirection: "row",
                          alignItems: "flex-start",
                          gap: 7,
                        }}
                      >
                        <CheckCircle2
                          size={14}
                          color={colors.success}
                          style={{ marginTop: 2 }}
                        />
                        <Text
                          style={{
                            color: colors.inkSecondary,
                            fontSize: 12.5,
                            lineHeight: 18,
                            flex: 1,
                          }}
                        >
                          {step}
                        </Text>
                      </View>
                    ))}
                  </View>
                ) : null}
              </View>
            ))}
          </View>
        )}
      </View>
    </AppSheetModal>
  );
}

const styles = StyleSheet.create({
  contextCard: {
    borderRadius: 14,
    borderWidth: 1,
    padding: 12,
    gap: 4,
  },
  inputRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
  },
  input: {
    flex: 1,
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    fontSize: 13.5,
    fontWeight: "600",
  },
  sendBtn: {
    width: 46,
    height: 46,
    borderRadius: 14,
    alignItems: "center",
    justifyContent: "center",
  },
  micro: {
    fontSize: 10.5,
    fontWeight: "800",
    letterSpacing: 0.6,
  },
  chipWrap: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 7,
  },
  chip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 11,
    paddingVertical: 8,
    borderRadius: 999,
    borderWidth: 1,
  },
  errorBox: {
    borderRadius: 12,
    borderWidth: 1,
    padding: 11,
  },
  emptyCard: {
    borderRadius: 16,
    borderWidth: 1,
    padding: 20,
    alignItems: "center",
    gap: 8,
  },
  answerCard: {
    borderRadius: 16,
    borderWidth: 1,
    padding: 14,
    gap: 8,
  },
  stepsBox: {
    borderRadius: 12,
    borderWidth: 1,
    padding: 11,
    gap: 7,
    marginTop: 2,
  },
});
