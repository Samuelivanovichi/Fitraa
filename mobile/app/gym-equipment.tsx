import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  ActivityIndicator,
  FlatList,
  Keyboard,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useRouter } from "expo-router";
import {
  ArrowLeft,
  Building2,
  Check,
  RotateCcw,
  Search,
  X,
  XCircle,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { TactilePressable } from "../src/components/MobilePrimitives";
import { profileApi } from "../src/lib/endpoints";
import {
  GYM_EQUIPMENT_CATALOG,
  GYM_EQUIPMENT_CATEGORIES,
} from "../src/lib/clinicalCatalogs";
import { invalidateCachePrefix } from "../src/lib/sqliteCache";
import { fitraaNative } from "../src/lib/nativeBridge";
import type { EquipmentItemView } from "../src/lib/types";

function normalizeSearch(s: string): string {
  return s
    .trim()
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "");
}

const GymEquipmentCard = React.memo(function GymEquipmentCard({
  item,
  isMissing,
  onToggle,
}: {
  item: EquipmentItemView;
  isMissing: boolean;
  onToggle: (code: string) => void;
}) {
  const { colors } = useTheme();
  return (
    <Pressable
      onPress={() => onToggle(item.code)}
      style={({ pressed }) => [
        styles.itemCard,
        {
          backgroundColor: isMissing ? `${colors.danger}14` : colors.card,
          borderColor: isMissing ? colors.danger : colors.border,
          opacity: pressed ? 0.84 : 1,
        },
      ]}
    >
      <View style={{ flex: 1, gap: 3 }}>
        <View style={styles.itemTitleRow}>
          <Text
            style={[
              styles.itemName,
              { color: isMissing ? colors.danger : colors.ink },
            ]}
          >
            {item.name}
          </Text>
        </View>
        <Text style={[styles.itemDesc, { color: colors.inkMuted }]}>
          {item.description}
        </Text>
        <Text
          style={{
            color: isMissing ? colors.danger : colors.success,
            fontSize: 11,
            fontWeight: "700",
            marginTop: 2,
          }}
        >
          {isMissing
            ? "Ausente na minha academia · substituído automaticamente"
            : "Disponível na academia"}
        </Text>
      </View>

      <View
        style={[
          styles.checkCircle,
          {
            backgroundColor: isMissing ? colors.danger : colors.surfaceAlt,
            borderColor: isMissing ? colors.danger : colors.border,
          },
        ]}
      >
        {isMissing ? (
          <X size={16} color="#FFFFFF" strokeWidth={2.8} />
        ) : (
          <Check size={15} color={colors.success} strokeWidth={2.5} />
        )}
      </View>
    </Pressable>
  );
});

export default function GymEquipmentScreen() {
  const router = useRouter();
  const { user, setUser } = useAuth();
  const { colors, hapticsEnabled } = useTheme();

  const [missing, setMissing] = useState<string[]>(
    () => user?.missingGymEquipment ?? []
  );
  const [category, setCategory] = useState<string>("ALL");
  const [search, setSearch] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [keyboardOpen, setKeyboardOpen] = useState(false);

  useEffect(() => {
    const showSub = Keyboard.addListener("keyboardDidShow", () =>
      setKeyboardOpen(true)
    );
    const hideSub = Keyboard.addListener("keyboardDidHide", () =>
      setKeyboardOpen(false)
    );
    return () => {
      showSub.remove();
      hideSub.remove();
    };
  }, []);

  const missingSet = useMemo(() => new Set(missing), [missing]);

  const filtered = useMemo(() => {
    const q = normalizeSearch(search);
    return GYM_EQUIPMENT_CATALOG.filter((item) => {
      if (category !== "ALL" && item.category !== category) return false;
      if (!q) return true;
      return normalizeSearch(
        `${item.name} ${item.description} ${item.categoryLabel}`
      ).includes(q);
    });
  }, [category, search]);

  const handleToggle = useCallback(
    (code: string) => {
      if (hapticsEnabled) fitraaNative.vibrate("tick");
      setMissing((prev) =>
        prev.includes(code)
          ? prev.filter((c) => c !== code)
          : [...prev, code]
      );
    },
    [hapticsEnabled]
  );

  const handleClearAll = () => {
    if (hapticsEnabled) fitraaNative.vibrate("tap");
    setMissing([]);
  };

  const handleSave = async () => {
    setSaving(true);
    setError(null);
    try {
      const updated = await profileApi.updateMe({
        missingGymEquipment: missing,
      });
      setUser(updated);
      await invalidateCachePrefix("athlete_intel");
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      router.back();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível salvar a configuração da academia."
      );
    } finally {
      setSaving(false);
    }
  };

  const renderItem = useCallback(
    ({ item }: { item: EquipmentItemView }) => (
      <GymEquipmentCard
        item={item}
        isMissing={missingSet.has(item.code)}
        onToggle={handleToggle}
      />
    ),
    [missingSet, handleToggle]
  );

  return (
    <SafeAreaView
      edges={["top", "bottom"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* Header nativo */}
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
            Configurar Academia
          </Text>
          <Text style={{ color: colors.inkMuted, fontSize: 11.5, fontWeight: "600" }}>
            {missing.length === 0
              ? "Todos os 36 aparelhos disponíveis"
              : `${missing.length} marcado(s) como ausente(s)`}
          </Text>
        </View>
        {missing.length > 0 ? (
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

      {/* Banner explicativo */}
      <View style={styles.headerBlock}>
        <View
          style={[
            styles.infoCard,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={[styles.infoIcon, { backgroundColor: `${colors.danger}1A` }]}>
            <Building2 size={18} color={colors.danger} />
          </View>
          <View style={{ flex: 1, gap: 2 }}>
            <Text style={{ color: colors.ink, fontSize: 13.5, fontWeight: "800" }}>
              Toque nos aparelhos que NÃO tem na sua academia
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 12, lineHeight: 17 }}>
              Salve esses aparelhos na sua ficha para que suas rotinas usem
              automaticamente alternativas equivalentes disponíveis.
            </Text>
          </View>
        </View>

        {/* Busca rápida */}
        <View
          style={[
            styles.searchBar,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <Search size={16} color={colors.inkMuted} />
          <TextInput
            value={search}
            onChangeText={setSearch}
            placeholder="Buscar aparelho (ex: Hack, Peck Deck, Smith...)"
            placeholderTextColor={colors.inkMuted}
            style={[styles.searchInput, { color: colors.ink }]}
          />
          {search.length > 0 ? (
            <Pressable onPress={() => setSearch("")} hitSlop={8}>
              <XCircle size={16} color={colors.inkMuted} />
            </Pressable>
          ) : null}
        </View>

        {/* Pílulas de categoria */}
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.catRow}
        >
          {GYM_EQUIPMENT_CATEGORIES.map((cat) => {
            const active = category === cat.key;
            const catMissingCount =
              cat.key === "ALL"
                ? missing.length
                : GYM_EQUIPMENT_CATALOG.filter(
                    (i) => i.category === cat.key && missingSet.has(i.code)
                  ).length;
            return (
              <Pressable
                key={cat.key}
                onPress={() => {
                  if (hapticsEnabled) fitraaNative.vibrate("tick");
                  setCategory(cat.key);
                }}
                style={[
                  styles.catPill,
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
                  {cat.label}
                  {catMissingCount > 0 ? ` (${catMissingCount})` : ""}
                </Text>
              </Pressable>
            );
          })}
        </ScrollView>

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
      </View>

      {/* Lista virtualizada 60fps */}
      <FlatList
        data={filtered}
        keyExtractor={(item) => item.code}
        renderItem={renderItem}
        contentContainerStyle={styles.listContent}
        showsVerticalScrollIndicator={false}
        keyboardShouldPersistTaps="handled"
        initialNumToRender={12}
        maxToRenderPerBatch={12}
        windowSize={7}
      />

      {/* Barra inferior fixa thumb-zone (oculta com teclado aberto para dar espaço à busca) */}
      {!keyboardOpen ? (
      <View
        style={[
          styles.bottomBar,
          { backgroundColor: colors.surface, borderTopColor: colors.border },
        ]}
      >
        <TactilePressable
          onPress={handleSave}
          disabled={saving}
          haptic="tap"
          style={[
            styles.saveBtn,
            { backgroundColor: colors.accent, opacity: saving ? 0.65 : 1 },
          ]}
        >
          {saving ? (
            <ActivityIndicator size="small" color={colors.onAccent} />
          ) : (
            <>
              <Check size={18} color={colors.onAccent} strokeWidth={2.6} />
              <Text style={{ color: colors.onAccent, fontSize: 15, fontWeight: "800" }}>
                {missing.length === 0
                  ? "Salvar (Academia completa)"
                  : `Salvar (${missing.length} ausente${missing.length > 1 ? "s" : ""})`}
              </Text>
            </>
          )}
        </TactilePressable>
      </View>
      ) : null}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  topBar: {
    flexDirection: "row",
    alignItems: "center",
    paddingHorizontal: 14,
    paddingVertical: 10,
    borderBottomWidth: StyleSheet.hairlineWidth,
    gap: 10,
  },
  iconBtn: {
    width: 40,
    height: 40,
    borderRadius: 20,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  topTitle: { fontSize: 17, fontWeight: "900" },
  headerBlock: {
    paddingHorizontal: 14,
    paddingTop: 12,
    paddingBottom: 6,
    gap: 10,
  },
  infoCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    borderRadius: 18,
    borderWidth: 1,
    padding: 13,
  },
  infoIcon: {
    width: 40,
    height: 40,
    borderRadius: 14,
    alignItems: "center",
    justifyContent: "center",
  },
  searchBar: {
    height: 44,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 13,
    flexDirection: "row",
    alignItems: "center",
    gap: 9,
  },
  searchInput: {
    flex: 1,
    fontSize: 14,
    fontWeight: "500",
  },
  catRow: {
    gap: 7,
    paddingVertical: 2,
  },
  catPill: {
    paddingHorizontal: 13,
    paddingVertical: 8,
    borderRadius: 999,
    borderWidth: 1,
  },
  errorBox: {
    borderRadius: 12,
    borderWidth: 1,
    padding: 10,
  },
  listContent: {
    paddingHorizontal: 14,
    paddingTop: 6,
    paddingBottom: 24,
    gap: 9,
  },
  itemCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
    borderRadius: 18,
    borderWidth: 1.25,
    padding: 14,
  },
  itemTitleRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
  },
  itemName: {
    fontSize: 14.5,
    fontWeight: "800",
  },
  itemDesc: {
    fontSize: 12,
    lineHeight: 16,
  },
  checkCircle: {
    width: 30,
    height: 30,
    borderRadius: 15,
    borderWidth: 1.5,
    alignItems: "center",
    justifyContent: "center",
  },
  bottomBar: {
    paddingHorizontal: 16,
    paddingTop: 12,
    paddingBottom: 14,
    borderTopWidth: StyleSheet.hairlineWidth,
  },
  saveBtn: {
    height: 52,
    borderRadius: 16,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
});
