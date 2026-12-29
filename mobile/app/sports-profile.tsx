import React, { useCallback, useMemo, useState } from "react";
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
import {
  ArrowLeft,
  Check,
  Medal,
  RotateCcw,
  ShieldCheck,
  Trophy,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { TactilePressable } from "../src/components/MobilePrimitives";
import { profileApi } from "../src/lib/endpoints";
import {
  BRAZIL_SPORTS_CATALOG,
  SPORT_FOCUS_OPTIONS,
} from "../src/lib/exerciseIntelligence";
import { invalidateCachePrefix } from "../src/lib/sqliteCache";
import { fitraaNative } from "../src/lib/nativeBridge";
import type { SportFocusMode } from "../src/lib/types";

const MAX_SPORTS = 3;

export default function SportsProfileScreen() {
  const router = useRouter();
  const { user, setUser } = useAuth();
  const { colors, hapticsEnabled } = useTheme();

  const [selectedSports, setSelectedSports] = useState<string[]>(
    () => (user?.practicedSports ?? []).slice(0, MAX_SPORTS)
  );
  const [sportFocus, setSportFocus] = useState<SportFocusMode>(
    () => (user?.sportFocus as SportFocusMode) || "PERFORMANCE_EXPLOSION"
  );
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const selectedSet = useMemo(() => new Set(selectedSports), [selectedSports]);

  const handleToggleSport = useCallback(
    (code: string) => {
      setError(null);
      if (hapticsEnabled) fitraaNative.vibrate("tick");
      setSelectedSports((prev) => {
        if (prev.includes(code)) {
          return prev.filter((c) => c !== code);
        }
        if (prev.length >= MAX_SPORTS) {
          setError(`Você pode selecionar até ${MAX_SPORTS} esportes na sua ficha.`);
          return prev;
        }
        return [...prev, code];
      });
    },
    [hapticsEnabled]
  );

  const handleClearAll = () => {
    if (hapticsEnabled) fitraaNative.vibrate("tap");
    setSelectedSports([]);
    setSportFocus("NONE");
    setError(null);
  };

  const handleSave = async () => {
    setSaving(true);
    setError(null);
    try {
      const effectiveFocus: SportFocusMode =
        selectedSports.length === 0 ? "NONE" : sportFocus;
      const updated = await profileApi.updateMe({
        practicedSports: selectedSports,
        sportFocus: effectiveFocus,
      });
      setUser(updated);
      await invalidateCachePrefix("athlete_intel");
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      router.back();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível salvar seu perfil esportivo."
      );
    } finally {
      setSaving(false);
    }
  };

  return (
    <SafeAreaView
      edges={["top", "bottom"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* Top Header */}
      <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
        <Pressable
          onPress={() => router.back()}
          style={[
            styles.iconBtn,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <ArrowLeft size={19} color={colors.ink} />
        </Pressable>
        <View style={{ flex: 1, alignItems: "center" }}>
          <Text style={[styles.topTitle, { color: colors.ink }]}>
            Esportes e Foco Esportivo
          </Text>
          <Text style={{ color: colors.inkMuted, fontSize: 11.5, fontWeight: "600" }}>
            {selectedSports.length === 0
              ? "Nenhum esporte selecionado"
              : `${selectedSports.length} de ${MAX_SPORTS} selecionado(s)`}
          </Text>
        </View>
        {selectedSports.length > 0 ? (
          <Pressable
            onPress={handleClearAll}
            style={[
              styles.iconBtn,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <RotateCcw size={16} color={colors.inkSecondary} />
          </Pressable>
        ) : (
          <View style={{ width: 40 }} />
        )}
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
      >
        <View
          style={[
            styles.infoCard,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={[styles.infoIcon, { backgroundColor: colors.accentSoft }]}>
            <Trophy size={18} color={colors.accent} />
          </View>
          <View style={{ flex: 1, gap: 2 }}>
            <Text style={{ color: colors.ink, fontSize: 13.5, fontWeight: "800" }}>
              Quais esportes você pratica além da academia?
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 12, lineHeight: 17 }}>
              Marque até 3 esportes para adaptar suas rotinas personalizadas,
              mobilidades, análise de evolução e dicas de montagem manual.
            </Text>
          </View>
        </View>

        {error ? (
          <View
            style={[
              styles.errorBanner,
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

        <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
          12 PRINCIPAIS ESPORTES NO BRASIL
        </Text>

        <View style={{ gap: 10 }}>
          {BRAZIL_SPORTS_CATALOG.map((sport) => {
            const active = selectedSet.has(sport.code);
            return (
              <Pressable
                key={sport.code}
                onPress={() => handleToggleSport(sport.code)}
                style={({ pressed }) => [
                  styles.sportCard,
                  {
                    backgroundColor: active ? colors.accentSoft : colors.card,
                    borderColor: active ? colors.accent : colors.border,
                    opacity: pressed ? 0.86 : 1,
                  },
                ]}
              >
                <View style={{ flex: 1, gap: 5 }}>
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                    <Medal
                      size={14}
                      color={active ? colors.accent : colors.inkMuted}
                    />
                    <Text
                      style={{
                        color: active ? colors.accent : colors.ink,
                        fontSize: 14.5,
                        fontWeight: "800",
                        flex: 1,
                      }}
                    >
                      {sport.name}
                    </Text>
                  </View>
                  <Text
                    style={{
                      color: colors.inkSecondary,
                      fontSize: 12,
                      lineHeight: 17,
                    }}
                  >
                    {sport.summary}
                  </Text>
                  <View style={styles.demandWrap}>
                    {sport.physicalDemands.slice(0, 3).map((d, idx) => (
                      <View
                        key={idx}
                        style={[
                          styles.demandPill,
                          {
                            backgroundColor: active
                              ? `${colors.accent}20`
                              : colors.surfaceAlt,
                            borderColor: active
                              ? `${colors.accent}55`
                              : colors.border,
                          },
                        ]}
                      >
                        <Text
                          style={{
                            color: active ? colors.accent : colors.inkMuted,
                            fontSize: 10.5,
                            fontWeight: "700",
                          }}
                        >
                          {d}
                        </Text>
                      </View>
                    ))}
                  </View>
                </View>

                <View
                  style={[
                    styles.checkCircle,
                    {
                      backgroundColor: active ? colors.accent : colors.surfaceAlt,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  {active ? (
                    <Check size={15} color={colors.onAccent} strokeWidth={3} />
                  ) : null}
                </View>
              </Pressable>
            );
          })}
        </View>

        {selectedSports.length > 0 ? (
          <View style={{ gap: 10, marginTop: 6 }}>
            <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
              <ShieldCheck size={15} color={colors.accent} />
              <Text style={[styles.eyebrow, { color: colors.ink }]}>
                QUAL É SEU FOCO COM A MUSCULAÇÃO PARA O ESPORTE?
              </Text>
            </View>
            {SPORT_FOCUS_OPTIONS.filter((o) => o.value !== "NONE").map((opt) => {
              const active = sportFocus === opt.value;
              return (
                <Pressable
                  key={opt.value}
                  onPress={() => {
                    if (hapticsEnabled) fitraaNative.vibrate("tick");
                    setSportFocus(opt.value);
                  }}
                  style={[
                    styles.focusCard,
                    {
                      backgroundColor: active ? colors.accentSoft : colors.card,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <View style={{ flex: 1, gap: 2 }}>
                    <Text
                      style={{
                        color: active ? colors.accent : colors.ink,
                        fontSize: 13.5,
                        fontWeight: "800",
                      }}
                    >
                      {opt.label}
                    </Text>
                    <Text
                      style={{
                        color: colors.inkSecondary,
                        fontSize: 12,
                        lineHeight: 16.5,
                      }}
                    >
                      {opt.description}
                    </Text>
                  </View>
                  <View
                    style={[
                      styles.checkCircle,
                      {
                        backgroundColor: active ? colors.accent : colors.surfaceAlt,
                        borderColor: active ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    {active ? (
                      <Check size={15} color={colors.onAccent} strokeWidth={3} />
                    ) : null}
                  </View>
                </Pressable>
              );
            })}
          </View>
        ) : null}
      </ScrollView>

      {/* Bottom Save Dock */}
      <View
        style={[
          styles.footerDock,
          { backgroundColor: colors.canvas, borderTopColor: colors.border },
        ]}
      >
        <TactilePressable
          onPress={() => void handleSave()}
          disabled={saving}
          style={[
            styles.saveBtn,
            { backgroundColor: colors.accent, opacity: saving ? 0.65 : 1 },
          ]}
        >
          {saving ? (
            <ActivityIndicator size="small" color={colors.onAccent} />
          ) : (
            <>
              <Check size={17} color={colors.onAccent} strokeWidth={2.8} />
              <Text
                style={{
                  color: colors.onAccent,
                  fontSize: 15,
                  fontWeight: "800",
                }}
              >
                Salvar perfil esportivo
              </Text>
            </>
          )}
        </TactilePressable>
      </View>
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
  topTitle: { fontSize: 16.5, fontWeight: "900" },
  scroll: { padding: 14, paddingBottom: 24, gap: 12 },
  infoCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 11,
    borderRadius: 16,
    borderWidth: 1,
    padding: 13,
  },
  infoIcon: {
    width: 38,
    height: 38,
    borderRadius: 12,
    alignItems: "center",
    justifyContent: "center",
  },
  errorBanner: {
    borderRadius: 12,
    borderWidth: 1,
    padding: 11,
  },
  eyebrow: {
    fontSize: 11,
    fontWeight: "800",
    letterSpacing: 0.7,
    marginTop: 2,
  },
  sportCard: {
    flexDirection: "row",
    alignItems: "flex-start",
    gap: 10,
    borderRadius: 16,
    borderWidth: 1,
    padding: 13,
  },
  demandWrap: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 5,
    marginTop: 3,
  },
  demandPill: {
    borderRadius: 8,
    borderWidth: 1,
    paddingHorizontal: 7,
    paddingVertical: 3,
  },
  focusCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    borderRadius: 15,
    borderWidth: 1,
    padding: 13,
  },
  checkCircle: {
    width: 26,
    height: 26,
    borderRadius: 13,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
    marginTop: 2,
  },
  footerDock: {
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderTopWidth: StyleSheet.hairlineWidth,
  },
  saveBtn: {
    height: 50,
    borderRadius: 15,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
});
