import React, { useMemo, useState } from "react";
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
  AlertTriangle,
  ArrowLeft,
  Check,
  ChevronDown,
  ChevronUp,
  Info,
  ShieldAlert,
  ShieldCheck,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { SectionLabel, TactilePressable } from "../src/components/MobilePrimitives";
import { profileApi } from "../src/lib/endpoints";
import {
  INJURY_PROTOCOL_CATALOG,
  normalizeInjuryCodes,
} from "../src/lib/clinicalCatalogs";
import { invalidateCachePrefix } from "../src/lib/sqliteCache";
import { fitraaNative } from "../src/lib/nativeBridge";
import type { InjuryProtocolView } from "../src/lib/types";

export default function InjuriesConfigScreen() {
  const router = useRouter();
  const { user, setUser } = useAuth();
  const { colors, hapticsEnabled } = useTheme();

  const initialCodes = useMemo(
    () => normalizeInjuryCodes(user?.injuriesLimitations),
    [user?.injuriesLimitations]
  );

  const [selected, setSelected] = useState<string[]>(initialCodes);
  const [regionFilter, setRegionFilter] = useState<string>("ALL");
  const [expandedCode, setExpandedCode] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const regions = useMemo(() => {
    const labels = Array.from(
      new Set(INJURY_PROTOCOL_CATALOG.map((p) => p.regionLabel))
    );
    return [{ key: "ALL", label: "Todas" }, ...labels.map((l) => ({ key: l, label: l }))];
  }, []);

  const grouped = useMemo(() => {
    const map = new Map<string, InjuryProtocolView[]>();
    for (const proto of INJURY_PROTOCOL_CATALOG) {
      if (regionFilter !== "ALL" && proto.regionLabel !== regionFilter) continue;
      const arr = map.get(proto.regionLabel) ?? [];
      arr.push(proto);
      map.set(proto.regionLabel, arr);
    }
    return Array.from(map.entries()).map(([regionLabel, items]) => ({
      regionLabel,
      items,
    }));
  }, [regionFilter]);

  const toggleCode = (code: string) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    setError(null);
    setSelected((prev) => {
      if (prev.includes(code)) {
        return prev.filter((c) => c !== code);
      }
      setExpandedCode(code);
      return [...prev, code];
    });
  };

  const handleClearAll = () => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    setSelected([]);
    setError(null);
  };

  const handleSave = async () => {
    setSaving(true);
    setError(null);
    try {
      const updated = await profileApi.updateMe({
        injuriesLimitations: selected,
      });
      setUser(updated);
      await invalidateCachePrefix("athlete_intel");
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      router.back();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível salvar suas limitações agora."
      );
    } finally {
      setSaving(false);
    }
  };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      <View style={[styles.topBar, { borderBottomColor: colors.border }]}>
        <TactilePressable
          haptic="tick"
          onPress={() => router.back()}
          style={[
            styles.iconBtn,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <ArrowLeft size={18} color={colors.ink} />
        </TactilePressable>
        <View style={{ flex: 1, alignItems: "center" }}>
          <Text style={[styles.topTitle, { color: colors.ink }]}>
            Lesões e limitações
          </Text>
          <Text style={{ color: colors.inkMuted, fontSize: 11.5, fontWeight: "600" }}>
            {selected.length === 0
              ? "Nenhuma limitação ativa"
              : `${selected.length} cuidado(s) ativo(s)`}
          </Text>
        </View>
        {selected.length > 0 ? (
          <Pressable onPress={handleClearAll} hitSlop={8}>
            <Text style={{ color: colors.danger, fontSize: 12, fontWeight: "800" }}>
              Limpar
            </Text>
          </Pressable>
        ) : (
          <View style={{ width: 38 }} />
        )}
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
      >
        {error ? (
          <View
            style={[
              styles.notice,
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

        {/* Introdução humanizada */}
        <View
          style={[
            styles.heroCard,
            {
              backgroundColor: colors.card,
              borderColor:
                selected.length > 0 ? `${colors.warning}70` : colors.border,
            },
          ]}
        >
          <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
            <View
              style={[
                styles.heroIcon,
                {
                  backgroundColor:
                    selected.length > 0
                      ? `${colors.warning}22`
                      : `${colors.success}1C`,
                },
              ]}
            >
              {selected.length > 0 ? (
                <ShieldAlert size={20} color={colors.warning} />
              ) : (
                <ShieldCheck size={20} color={colors.success} />
              )}
            </View>
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "900" }}>
                Proteção articular nos seus treinos
              </Text>
              <Text
                style={{
                  color: selected.length > 0 ? colors.warning : colors.success,
                  fontSize: 12,
                  fontWeight: "700",
                }}
              >
                {selected.length === 0
                  ? "Selecione apenas se sentir dor ou tiver histórico"
                  : `${selected.length} adaptação(ões) ativa(s) na sua ficha`}
              </Text>
            </View>
          </View>
          <Text style={{ color: colors.inkSecondary, fontSize: 12.5, lineHeight: 18.5 }}>
            Ao marcar uma região sensível, suas rotinas evitam movimentos que
            sobrecarregam a articulação, incluem mobilidade no aquecimento e
            fortalecem os músculos que dão suporte à região.
          </Text>
        </View>

        {/* Filtros por região */}
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={{ gap: 7, paddingVertical: 2 }}
        >
          {regions.map((r) => {
            const active = regionFilter === r.key;
            return (
              <Pressable
                key={r.key}
                onPress={() => {
                  if (hapticsEnabled) fitraaNative.vibrate("tick");
                  setRegionFilter(r.key);
                }}
                style={[
                  styles.filterChip,
                  {
                    backgroundColor: active ? colors.accent : colors.surface,
                    borderColor: active ? colors.accent : colors.border,
                  },
                ]}
              >
                <Text
                  style={{
                    color: active ? colors.onAccent : colors.inkSecondary,
                    fontSize: 12,
                    fontWeight: "800",
                  }}
                >
                  {r.label}
                </Text>
              </Pressable>
            );
          })}
        </ScrollView>

        {/* Lista agrupada */}
        {grouped.map((group) => (
          <View key={group.regionLabel} style={{ gap: 8 }}>
            <SectionLabel
              title={group.regionLabel}
              rightText={`${group.items.filter((i) => selected.includes(i.code)).length}/${group.items.length}`}
            />
            {group.items.map((proto) => {
              const active = selected.includes(proto.code);
              const expanded = active || expandedCode === proto.code;
              return (
                <View
                  key={proto.code}
                  style={[
                    styles.injuryCard,
                    {
                      backgroundColor: active ? `${colors.warning}10` : colors.card,
                      borderColor: active ? colors.warning : colors.border,
                    },
                  ]}
                >
                  <Pressable
                    onPress={() => toggleCode(proto.code)}
                    style={styles.injuryHeaderRow}
                  >
                    <View
                      style={[
                        styles.checkSquare,
                        {
                          backgroundColor: active ? colors.warning : "transparent",
                          borderColor: active ? colors.warning : colors.border,
                        },
                      ]}
                    >
                      {active ? (
                        <Check size={13} color="#09090B" strokeWidth={3} />
                      ) : null}
                    </View>

                    <View style={{ flex: 1, gap: 2 }}>
                      <Text
                        style={{
                          color: active ? colors.warning : colors.ink,
                          fontSize: 14.5,
                          fontWeight: "800",
                        }}
                      >
                        {proto.name}
                      </Text>
                      <Text
                        style={{
                          color: colors.inkSecondary,
                          fontSize: 12,
                          lineHeight: 16.5,
                        }}
                      >
                        {proto.shortDescription}
                      </Text>
                    </View>

                    <Pressable
                      onPress={() =>
                        setExpandedCode((cur) =>
                          cur === proto.code ? null : proto.code
                        )
                      }
                      hitSlop={10}
                      style={{ padding: 4 }}
                    >
                      {expanded ? (
                        <ChevronUp size={17} color={colors.inkMuted} />
                      ) : (
                        <ChevronDown size={17} color={colors.inkMuted} />
                      )}
                    </Pressable>
                  </Pressable>

                  {expanded ? (
                    <View
                      style={[
                        styles.protocolBox,
                        {
                          backgroundColor: colors.canvas,
                          borderColor: colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: colors.inkSecondary,
                          fontSize: 12,
                          lineHeight: 17.5,
                        }}
                      >
                        {proto.clinicalMechanism}
                      </Text>

                      <View style={{ gap: 6 }}>
                        <View style={{ flexDirection: "row", alignItems: "flex-start", gap: 6 }}>
                          <AlertTriangle
                            size={13}
                            color={colors.danger}
                            style={{ marginTop: 2 }}
                          />
                          <Text
                            style={{
                              color: colors.ink,
                              fontSize: 12,
                              lineHeight: 17,
                              flex: 1,
                            }}
                          >
                            <Text style={{ color: colors.danger, fontWeight: "800" }}>
                              O que evitamos:{" "}
                            </Text>
                            {proto.avoidSummary}
                          </Text>
                        </View>

                        <View style={{ flexDirection: "row", alignItems: "flex-start", gap: 6 }}>
                          <ShieldCheck
                            size={13}
                            color={colors.success}
                            style={{ marginTop: 2 }}
                          />
                          <Text
                            style={{
                              color: colors.ink,
                              fontSize: 12,
                              lineHeight: 17,
                              flex: 1,
                            }}
                          >
                            <Text style={{ color: colors.success, fontWeight: "800" }}>
                              Como adaptamos:{" "}
                            </Text>
                            {proto.rehabFocusSummary}
                          </Text>
                        </View>
                      </View>

                      <View style={styles.chipWrap}>
                        {proto.protectiveMuscles.map((m) => (
                          <View
                            key={m}
                            style={[
                              styles.muscleTag,
                              { backgroundColor: `${colors.success}18` },
                            ]}
                          >
                            <Text
                              style={{
                                color: colors.success,
                                fontSize: 11,
                                fontWeight: "700",
                              }}
                            >
                              {m}
                            </Text>
                          </View>
                        ))}
                      </View>

                      <View
                        style={{
                          flexDirection: "row",
                          justifyContent: "space-between",
                          alignItems: "center",
                          flexWrap: "wrap",
                          gap: 6,
                          paddingTop: 4,
                          borderTopWidth: StyleSheet.hairlineWidth,
                          borderTopColor: colors.border,
                        }}
                      >
                        <Text
                          style={{
                            color: colors.accent,
                            fontSize: 11,
                            fontWeight: "800",
                          }}
                        >
                          Ritmo recomendado: {proto.prescribedTempo}
                        </Text>
                        <Text
                          style={{
                            color: colors.inkMuted,
                            fontSize: 11,
                            flexShrink: 1,
                          }}
                        >
                          {proto.painRule}
                        </Text>
                      </View>
                    </View>
                  ) : null}
                </View>
              );
            })}
          </View>
        ))}

        {/* Aviso legal / saúde */}
        <View
          style={[
            styles.disclaimerBox,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <Info size={15} color={colors.inkMuted} style={{ marginTop: 1 }} />
          <Text
            style={{
              color: colors.inkMuted,
              fontSize: 11.5,
              lineHeight: 16.5,
              flex: 1,
            }}
          >
            Aviso de saúde: estas adaptações têm caráter educacional e de
            organização de treino. Elas não substituem avaliação médica,
            fisioterapêutica ou acompanhamento presencial de um profissional
            habilitado. Interrompa qualquer movimento diante de dor aguda.
          </Text>
        </View>
      </ScrollView>

      {/* Barra inferior fixa */}
      <View
        style={[
          styles.stickyFooter,
          { backgroundColor: colors.surface, borderTopColor: colors.border },
        ]}
      >
        <TactilePressable
          haptic="tap"
          onPress={handleSave}
          disabled={saving}
          style={[
            styles.primaryBtn,
            { backgroundColor: colors.accent, opacity: saving ? 0.65 : 1 },
          ]}
        >
          {saving ? (
            <ActivityIndicator size="small" color={colors.onAccent} />
          ) : (
            <>
              <Check size={17} color={colors.onAccent} />
              <Text style={{ color: colors.onAccent, fontSize: 15, fontWeight: "800" }}>
                Salvar na ficha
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
    paddingVertical: 10,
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
  scroll: {
    padding: 16,
    paddingBottom: 108,
    gap: 12,
  },
  notice: { borderRadius: 14, borderWidth: 1, padding: 12 },
  heroCard: {
    borderRadius: 20,
    borderWidth: 1.2,
    padding: 15,
    gap: 10,
  },
  heroIcon: {
    width: 40,
    height: 40,
    borderRadius: 13,
    alignItems: "center",
    justifyContent: "center",
  },
  filterChip: {
    paddingHorizontal: 13,
    paddingVertical: 8,
    borderRadius: 999,
    borderWidth: 1,
  },
  injuryCard: {
    borderRadius: 18,
    borderWidth: 1.2,
    padding: 13,
    gap: 10,
  },
  injuryHeaderRow: {
    flexDirection: "row",
    alignItems: "flex-start",
    gap: 11,
  },
  checkSquare: {
    width: 22,
    height: 22,
    borderRadius: 7,
    borderWidth: 1.8,
    alignItems: "center",
    justifyContent: "center",
    marginTop: 2,
  },
  protocolBox: {
    borderRadius: 14,
    borderWidth: 1,
    padding: 12,
    gap: 9,
  },
  chipWrap: { flexDirection: "row", flexWrap: "wrap", gap: 6 },
  muscleTag: {
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 999,
  },
  disclaimerBox: {
    flexDirection: "row",
    alignItems: "flex-start",
    gap: 9,
    borderRadius: 14,
    borderWidth: 1,
    padding: 12,
    marginTop: 4,
  },
  stickyFooter: {
    paddingHorizontal: 16,
    paddingTop: 12,
    paddingBottom: 16,
    borderTopWidth: StyleSheet.hairlineWidth,
  },
  primaryBtn: {
    height: 50,
    borderRadius: 16,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
});
