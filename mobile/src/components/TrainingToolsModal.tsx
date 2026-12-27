import React, { useEffect, useMemo, useRef, useState } from "react";
import { Pressable, StyleSheet, Text, TextInput, View } from "react-native";
import { Calculator, Clock, Disc, Pause, Play, RotateCcw } from "lucide-react-native";
import { useTheme } from "../contexts/ThemeContext";
import { AppSheetModal } from "./AppModal";
import {
  calculatePlatesPerSide,
  formatSeconds,
  MAX_BARBELL_TOTAL_KG,
} from "../lib/format";
import { fitraaNative } from "../lib/nativeBridge";

interface TrainingToolsModalProps {
  visible: boolean;
  onClose: () => void;
}

export function TrainingToolsModal({ visible, onClose }: TrainingToolsModalProps) {
  const { colors, barbellWeightKg, soundEnabled, soundProfile, hapticsEnabled } = useTheme();
  const [tool, setTool] = useState<"PLATES" | "1RM" | "TIMER">("PLATES");

  // Plate calculator (capped at world-record safety limit 550 kg)
  const [totalKg, setTotalKg] = useState("80");
  const [barKg, setBarKg] = useState<10 | 15 | 20>(barbellWeightKg);

  // 1RM Epley + Brzycki calculator
  const [rmWeight, setRmWeight] = useState("80");
  const [rmReps, setRmReps] = useState("8");

  // Free Rest Timer
  const [freeSec, setFreeSec] = useState(90);
  const [freeRunning, setFreeRunning] = useState(false);
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    if (!freeRunning) {
      if (timerRef.current) clearInterval(timerRef.current);
      return;
    }
    timerRef.current = setInterval(() => {
      setFreeSec((prev) => {
        if (prev <= 1) {
          setFreeRunning(false);
          if (hapticsEnabled) fitraaNative.vibrate("rest_end");
          fitraaNative.playCue("rest_end", soundEnabled, soundProfile);
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
    return () => {
      if (timerRef.current) clearInterval(timerRef.current);
    };
  }, [freeRunning, hapticsEnabled, soundEnabled, soundProfile]);

  const plates = useMemo(() => {
    const num = Number(totalKg.replace(",", "."));
    return calculatePlatesPerSide(Number.isFinite(num) ? num : barKg, barKg);
  }, [totalKg, barKg]);

  const estimated1Rm = useMemo(() => {
    const w = Number(rmWeight.replace(",", "."));
    const r = Number(rmReps);
    if (!Number.isFinite(w) || !Number.isFinite(r) || w <= 0 || r <= 0) return 0;
    if (r === 1) return Math.round(w);
    return Math.round(w * (1 + r / 30));
  }, [rmWeight, rmReps]);

  return (
    <AppSheetModal
      visible={visible}
      onClose={onClose}
      title="Ferramentas de treino"
      subtitle="Anilhas, cálculo de 1RM e cronômetro livre"
    >
      <View style={styles.tabs}>
        {(
          [
            { key: "PLATES", label: "Anilhas", Icon: Disc },
            { key: "1RM", label: "1RM", Icon: Calculator },
            { key: "TIMER", label: "Timer", Icon: Clock },
          ] as const
        ).map(({ key, label, Icon }) => {
          const active = tool === key;
          return (
            <Pressable
              key={key}
              onPress={() => setTool(key)}
              style={[
                styles.tabBtn,
                {
                  backgroundColor: active ? colors.accent : colors.surfaceAlt,
                  borderColor: active ? colors.accent : colors.border,
                },
              ]}
            >
              <Icon size={14} color={active ? colors.onAccent : colors.ink} />
              <Text
                style={{
                  color: active ? colors.onAccent : colors.ink,
                  fontWeight: "800",
                  fontSize: 12,
                }}
              >
                {label}
              </Text>
            </Pressable>
          );
        })}
      </View>

      {tool === "PLATES" ? (
        <View style={{ gap: 12 }}>
          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            CARGA TOTAL NA BARRA (MÁX. {MAX_BARBELL_TOTAL_KG} KG)
          </Text>
          <TextInput
            value={totalKg}
            onChangeText={(txt) => {
              const clean = txt.replace(/[^0-9.,]/g, "");
              const n = Number(clean.replace(",", "."));
              if (clean === "" || (Number.isFinite(n) && n <= MAX_BARBELL_TOTAL_KG)) {
                setTotalKg(clean);
              }
            }}
            keyboardType="decimal-pad"
            style={[
              styles.bigInput,
              {
                backgroundColor: colors.canvas,
                borderColor: colors.border,
                color: colors.ink,
              },
            ]}
          />
          <View style={{ flexDirection: "row", gap: 8 }}>
            {([10, 15, 20] as const).map((kg) => {
              const active = barKg === kg;
              return (
                <Pressable
                  key={kg}
                  onPress={() => setBarKg(kg)}
                  style={[
                    styles.pill,
                    {
                      backgroundColor: active ? colors.accentSoft : colors.canvas,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <Text
                    style={{
                      color: active ? colors.accent : colors.ink,
                      fontWeight: "800",
                      fontSize: 12,
                    }}
                  >
                    Barra {kg}kg
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <View
            style={[
              styles.resultBox,
              { backgroundColor: colors.canvas, borderColor: colors.border },
            ]}
          >
            <Text style={[styles.micro, { color: colors.inkMuted }]}>
              ANILHAS POR LADO ({plates.clampedTotal} KG TOTAL)
            </Text>
            {plates.plates.length === 0 ? (
              <Text style={{ color: colors.inkSecondary, fontSize: 14, marginTop: 6 }}>
                Apenas a barra ({barKg} kg).
              </Text>
            ) : (
              <View style={styles.plateChips}>
                {plates.plates.map((p) => (
                  <View
                    key={p.kg}
                    style={[styles.platePill, { backgroundColor: colors.accentSoft }]}
                  >
                    <Text style={{ color: colors.accent, fontWeight: "900", fontSize: 14 }}>
                      {p.count}x {p.kg} kg
                    </Text>
                  </View>
                ))}
              </View>
            )}
          </View>
        </View>
      ) : tool === "1RM" ? (
        <View style={{ gap: 12 }}>
          <View style={{ flexDirection: "row", gap: 10 }}>
            <View style={{ flex: 1, gap: 4 }}>
              <Text style={[styles.micro, { color: colors.inkMuted }]}>CARGA (KG)</Text>
              <TextInput
                value={rmWeight}
                onChangeText={setRmWeight}
                keyboardType="decimal-pad"
                style={[
                  styles.bigInput,
                  { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                ]}
              />
            </View>
            <View style={{ flex: 1, gap: 4 }}>
              <Text style={[styles.micro, { color: colors.inkMuted }]}>REPETIÇÕES</Text>
              <TextInput
                value={rmReps}
                onChangeText={setRmReps}
                keyboardType="number-pad"
                style={[
                  styles.bigInput,
                  { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
                ]}
              />
            </View>
          </View>
          <View
            style={[
              styles.resultBox,
              { backgroundColor: colors.canvas, borderColor: colors.accent },
            ]}
          >
            <Text style={[styles.micro, { color: colors.accent }]}>
              1RM ESTIMADO (EPLEY)
            </Text>
            <Text style={{ color: colors.ink, fontSize: 32, fontWeight: "900", marginTop: 4 }}>
              {estimated1Rm} kg
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 6 }}>
              85% (força): {Math.round(estimated1Rm * 0.85)} kg · 75% (hipertrofia):{" "}
              {Math.round(estimated1Rm * 0.75)} kg
            </Text>
          </View>
        </View>
      ) : (
        <View style={{ gap: 14, alignItems: "center" }}>
          <Text style={{ color: colors.ink, fontSize: 44, fontWeight: "900" }}>
            {formatSeconds(freeSec)}
          </Text>
          <View style={{ flexDirection: "row", gap: 8, width: "100%" }}>
            {[45, 60, 90, 120, 180].map((s) => (
              <Pressable
                key={s}
                onPress={() => {
                  setFreeRunning(false);
                  setFreeSec(s);
                }}
                style={[
                  styles.pill,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontWeight: "800", fontSize: 12 }}>
                  {s}s
                </Text>
              </Pressable>
            ))}
          </View>
          <View style={{ flexDirection: "row", gap: 10, width: "100%" }}>
            <Pressable
              onPress={() => setFreeRunning((r) => !r)}
              style={[styles.primaryBtn, { backgroundColor: colors.accent, flex: 1 }]}
            >
              {freeRunning ? (
                <Pause size={16} color={colors.onAccent} />
              ) : (
                <Play size={16} color={colors.onAccent} />
              )}
              <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                {freeRunning ? "Pausar" : "Iniciar"}
              </Text>
            </Pressable>
            <Pressable
              onPress={() => {
                setFreeRunning(false);
                setFreeSec(90);
              }}
              style={[
                styles.resetBtn,
                { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
              ]}
            >
              <RotateCcw size={16} color={colors.ink} />
            </Pressable>
          </View>
        </View>
      )}
    </AppSheetModal>
  );
}

const styles = StyleSheet.create({
  tabs: { flexDirection: "row", gap: 8, marginBottom: 14 },
  tabBtn: {
    flex: 1,
    height: 38,
    borderRadius: 10,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  micro: { fontSize: 10, fontWeight: "800", letterSpacing: 1 },
  bigInput: {
    height: 48,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 14,
    fontSize: 18,
    fontWeight: "900",
    textAlign: "center",
  },
  pill: {
    flex: 1,
    height: 36,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  resultBox: {
    borderRadius: 16,
    borderWidth: 1,
    padding: 16,
    alignItems: "center",
  },
  plateChips: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 8,
    marginTop: 10,
    justifyContent: "center",
  },
  platePill: { paddingHorizontal: 12, paddingVertical: 7, borderRadius: 10 },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  resetBtn: {
    width: 48,
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
});
