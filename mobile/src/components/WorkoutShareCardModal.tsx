import React, { useRef, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  View,
} from "react-native";
import ViewShot from "react-native-view-shot";
import * as Sharing from "expo-sharing";
import { Download, Flame, Share2 } from "lucide-react-native";
import { useTheme } from "../contexts/ThemeContext";
import { AppSheetModal } from "./AppModal";
import { AvatarView } from "./AvatarView";
import { FitraaLogoGlyph } from "./FitraaMark";
import { FitraaMark } from "./FitraaMark";
import { fitraaNative } from "../lib/nativeBridge";
import { formatDateHeader, formatVolume } from "../lib/format";
import type { WeightUnit } from "../lib/types";

type ShareStyle = "DARK" | "LIGHT" | "TRANSPARENT";

interface WorkoutShareCardModalProps {
  visible: boolean;
  onClose: () => void;
  athleteName: string;
  avatarUrl: string | null;
  workoutTitle: string;
  dateIso: string;
  setsCompleted: number;
  exercisesCount: number;
  durationMinutes: number;
  totalVolume: number;
  streakDays: number;
  unit?: WeightUnit;
}

export function WorkoutShareCardModal({
  visible,
  onClose,
  athleteName,
  avatarUrl,
  workoutTitle,
  dateIso,
  setsCompleted,
  exercisesCount,
  durationMinutes,
  totalVolume,
  streakDays,
  unit = "KG",
}: WorkoutShareCardModalProps) {
  const { colors } = useTheme();
  const shotRef = useRef<ViewShot | null>(null);
  const [styleMode, setStyleMode] = useState<ShareStyle>("DARK");
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  const isLight = styleMode === "LIGHT";
  const isTransparent = styleMode === "TRANSPARENT";

  const cardBg = isTransparent
    ? "transparent"
    : isLight
      ? "#FFFFFF"
      : "#0E0E12";
  const primaryText = isLight ? "#09090B" : "#FFFFFF";
  const mutedText = isLight ? "#52525B" : "#D4D4D8";
  const statBg = isTransparent
    ? "rgba(10,10,14,0.58)"
    : isLight
      ? "#F4F4F6"
      : "#18181F";
  const borderCol = isTransparent
    ? "rgba(255,255,255,0.22)"
    : isLight
      ? "#E4E4E7"
      : "#27272F";

  const capturePng = async (): Promise<string | null> => {
    if (!shotRef.current?.capture) return null;
    return shotRef.current.capture();
  };

  const handleShare = async () => {
    setBusy(true);
    setFeedback(null);
    try {
      const uri = await capturePng();
      if (!uri) return;
      const canShare = await Sharing.isAvailableAsync();
      if (canShare) {
        await Sharing.shareAsync(uri, {
          mimeType: "image/png",
          dialogTitle: "Compartilhar treino Fitraa",
        });
      }
    } catch {
      setFeedback("Não foi possível gerar a imagem agora.");
    } finally {
      setBusy(false);
    }
  };

  const handleSave = async () => {
    setBusy(true);
    setFeedback(null);
    try {
      const uri = await capturePng();
      if (!uri) return;
      const saved = await fitraaNative.saveImageToGallery(
        uri,
        `Fitraa_${dateIso}_${styleMode.toLowerCase()}.png`
      );
      if (saved) {
        fitraaNative.vibrate("workout_done");
        setFeedback("Salvo na galeria (Pictures/Fitraa).");
      } else {
        await Sharing.shareAsync(uri, { mimeType: "image/png" });
      }
    } catch {
      setFeedback("Não foi possível salvar na galeria.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <AppSheetModal
      visible={visible}
      onClose={onClose}
      title="Compartilhar treino"
      subtitle="Escolha o estilo para postar nos Stories"
    >
      <View style={styles.modeRow}>
        {(
          [
            { key: "DARK", label: "Escuro" },
            { key: "LIGHT", label: "Claro" },
            { key: "TRANSPARENT", label: "Transparente" },
          ] as { key: ShareStyle; label: string }[]
        ).map((opt) => {
          const active = styleMode === opt.key;
          return (
            <Pressable
              key={opt.key}
              onPress={() => setStyleMode(opt.key)}
              style={[
                styles.modeChip,
                {
                  backgroundColor: active ? colors.accent : colors.surfaceAlt,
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
                {opt.label}
              </Text>
            </Pressable>
          );
        })}
      </View>

      <View
        style={[
          styles.previewFrame,
          {
            backgroundColor: isTransparent ? "#1F2937" : colors.canvas,
            borderColor: colors.border,
          },
        ]}
      >
        <ViewShot
          ref={shotRef}
          options={{
            format: "png",
            quality: 1,
            result: "tmpfile",
          }}
        >
          <View
            style={[
              styles.cardCanvas,
              {
                backgroundColor: cardBg,
                borderColor: borderCol,
                borderWidth: isTransparent ? 0 : 1,
              },
            ]}
          >
            <View style={styles.cardTop}>
              <View style={styles.athleteRow}>
                <AvatarView
                  name={athleteName}
                  avatarUrl={avatarUrl}
                  size={44}
                  ringColor={colors.accent}
                />
                <View>
                  <Text style={[styles.athleteName, { color: primaryText }]}>
                    {athleteName}
                  </Text>
                  <Text style={[styles.dateText, { color: mutedText }]}>
                    {formatDateHeader(dateIso)}
                  </Text>
                </View>
              </View>
              <FitraaMark size={26} showWordmark={false} />
            </View>

            <View style={styles.headlineWrap}>
              <Text style={[styles.workoutName, { color: primaryText }]}>
                {workoutTitle}
              </Text>
              <View
                style={[
                  styles.streakPill,
                  { backgroundColor: `${colors.accent}28` },
                ]}
              >
                <Flame size={15} color={colors.accent} />
                <Text style={[styles.streakText, { color: colors.accent }]}>
                  {streakDays} {streakDays === 1 ? "dia" : "dias"} de sequência
                </Text>
              </View>
            </View>

            <View style={styles.statsGrid}>
              <View style={[styles.statTile, { backgroundColor: statBg }]}>
                <Text style={[styles.statValue, { color: primaryText }]}>
                  {exercisesCount}
                </Text>
                <Text style={[styles.statLabel, { color: mutedText }]}>
                  Exercícios
                </Text>
              </View>
              <View style={[styles.statTile, { backgroundColor: statBg }]}>
                <Text style={[styles.statValue, { color: primaryText }]}>
                  {setsCompleted}
                </Text>
                <Text style={[styles.statLabel, { color: mutedText }]}>
                  Séries
                </Text>
              </View>
              <View style={[styles.statTile, { backgroundColor: statBg }]}>
                <Text style={[styles.statValue, { color: primaryText }]}>
                  {durationMinutes > 0 ? `${durationMinutes}m` : "--"}
                </Text>
                <Text style={[styles.statLabel, { color: mutedText }]}>
                  Tempo
                </Text>
              </View>
              <View style={[styles.statTile, { backgroundColor: statBg }]}>
                <Text style={[styles.statValue, { color: primaryText }]}>
                  {formatVolume(totalVolume, unit)}
                </Text>
                <Text style={[styles.statLabel, { color: mutedText }]}>
                  Volume
                </Text>
              </View>
            </View>

            <View style={styles.cardFooter}>
              <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                <FitraaLogoGlyph
                  size={16}
                  primaryColor={primaryText}
                  accentColor={colors.accent}
                />
                <Text style={[styles.brandTag, { color: primaryText }]}>
                  Fitraa
                </Text>
              </View>
              <Text style={[styles.brandSub, { color: mutedText }]}>
                Treino concluído
              </Text>
            </View>
          </View>
        </ViewShot>
      </View>

      {isTransparent ? (
        <Text style={[styles.hint, { color: colors.inkMuted }]}>
          Fundo 100% transparente em PNG para colar sobre sua foto no Instagram Stories.
        </Text>
      ) : null}

      {feedback ? (
        <Text style={[styles.feedback, { color: colors.success }]}>
          {feedback}
        </Text>
      ) : null}

      <View style={styles.actionRow}>
        <Pressable
          onPress={handleSave}
          disabled={busy}
          style={[
            styles.btnSecondary,
            { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
          ]}
        >
          <Download size={16} color={colors.ink} />
          <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}>
            Salvar PNG
          </Text>
        </Pressable>
        <Pressable
          onPress={handleShare}
          disabled={busy}
          style={[styles.btnPrimary, { backgroundColor: colors.accent }]}
        >
          {busy ? (
            <ActivityIndicator size="small" color={colors.onAccent} />
          ) : (
            <>
              <Share2 size={16} color={colors.onAccent} />
              <Text
                style={{
                  color: colors.onAccent,
                  fontWeight: "800",
                  fontSize: 14,
                }}
              >
                Compartilhar
              </Text>
            </>
          )}
        </Pressable>
      </View>
    </AppSheetModal>
  );
}

const styles = StyleSheet.create({
  modeRow: { flexDirection: "row", gap: 8, marginBottom: 14 },
  modeChip: {
    flex: 1,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  previewFrame: {
    borderRadius: 24,
    borderWidth: 1,
    padding: 12,
    marginBottom: 12,
  },
  cardCanvas: {
    borderRadius: 24,
    padding: 20,
    gap: 18,
  },
  cardTop: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
  },
  athleteRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  athleteName: { fontSize: 15, fontWeight: "800" },
  dateText: { fontSize: 11, fontWeight: "600", marginTop: 2 },
  headlineWrap: { gap: 10 },
  workoutName: { fontSize: 22, fontWeight: "900", letterSpacing: -0.3 },
  streakPill: {
    alignSelf: "flex-start",
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderRadius: 999,
  },
  streakText: { fontSize: 12, fontWeight: "800" },
  statsGrid: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 8,
  },
  statTile: {
    width: "48%",
    borderRadius: 16,
    paddingVertical: 12,
    paddingHorizontal: 14,
  },
  statValue: { fontSize: 20, fontWeight: "900" },
  statLabel: { fontSize: 11, fontWeight: "600", marginTop: 2 },
  cardFooter: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    paddingTop: 4,
  },
  brandTag: { fontSize: 13.5, fontWeight: "900", letterSpacing: -0.3 },
  brandSub: { fontSize: 11, fontWeight: "600" },
  hint: { fontSize: 12, textAlign: "center", marginBottom: 12 },
  feedback: {
    fontSize: 13,
    fontWeight: "700",
    textAlign: "center",
    marginBottom: 10,
  },
  actionRow: { flexDirection: "row", gap: 10 },
  btnSecondary: {
    flex: 1,
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  btnPrimary: {
    flex: 1.2,
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
});
