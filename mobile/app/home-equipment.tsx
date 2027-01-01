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
  Check,
  Home,
  Plus,
  RotateCcw,
  Search,
  SlidersHorizontal,
  XCircle,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { TactilePressable } from "../src/components/MobilePrimitives";
import { profileApi } from "../src/lib/endpoints";
import {
  HOME_EQUIPMENT_CATALOG,
  HOME_EQUIPMENT_CATEGORIES,
  HOME_STARTER_PRESETS,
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

const HomeEquipmentCard = React.memo(function HomeEquipmentCard({
  item,
  selected,
  onToggle,
}: {
  item: EquipmentItemView;
  selected: boolean;
  onToggle: (code: string) => void;
}) {
  const { colors } = useTheme();
  return (
    <Pressable
      onPress={() => onToggle(item.code)}
      style={({ pressed }) => [
        styles.itemCard,
        {
          backgroundColor: selected ? colors.accentSoft : colors.card,
          borderColor: selected ? colors.accent : colors.border,
          opacity: pressed ? 0.84 : 1,
        },
      ]}
    >
      <View style={{ flex: 1, gap: 3 }}>
        <Text
          style={[
            styles.itemName,
            { color: selected ? colors.accent : colors.ink },
          ]}
        >
          {item.name}
        </Text>
        <Text style={[styles.itemDesc, { color: colors.inkMuted }]}>
          {item.description}
        </Text>
        <Text
          style={{
            color: selected ? colors.accent : colors.inkMuted,
            fontSize: 11,
            fontWeight: "700",
            marginTop: 2,
          }}
        >
          {selected
            ? "Tenho em casa · incluído nos treinos caseiros"
            : "Toque para adicionar aos seus itens de casa"}
        </Text>
      </View>

      <View
        style={[
          styles.checkCircle,
          {
            backgroundColor: selected ? colors.accent : colors.surfaceAlt,
            borderColor: selected ? colors.accent : colors.border,
          },
        ]}
      >
        {selected ? (
          <Check size={16} color={colors.onAccent} strokeWidth={2.8} />
        ) : (
          <Plus size={15} color={colors.inkMuted} strokeWidth={2.2} />
        )}
      </View>
    </Pressable>
  );
});

export default function HomeEquipmentScreen() {
  const router = useRouter();
  const { user, setUser } = useAuth();
  const { colors, hapticsEnabled } = useTheme();

  const [owned, setOwned] = useState<string[]>(
    () => user?.homeEquipment ?? []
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

  const ownedSet = useMemo(() => new Set(owned), [owned]);

  const filtered = useMemo(() => {
    const q = normalizeSearch(search);
    return HOME_EQUIPMENT_CATALOG.filter((item) => {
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
      setOwned((prev) =>
        prev.includes(code)
          ? prev.filter((c) => c !== code)
          : [...prev, code]
      );
    },
    [hapticsEnabled]
  );

  const handleApplyPreset = (codes: string[]) => {
    if (hapticsEnabled) fitraaNative.vibrate("tap");
    setOwned(codes);
  };

  const handleSave = async () => {
    setSaving(true);
    setError(null);
    try {
      const updated = await profileApi.updateMe({
        homeEquipment: owned,
      });
      setUser(updated);
      await invalidateCachePrefix("athlete_intel");
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      router.back();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível salvar seus equipamentos de casa."
      );
    } finally {
      setSaving(false);
    }
  };

  const renderItem = useCallback(
    ({ item }: { item: EquipmentItemView }) => (
      <HomeEquipmentCard
        item={item}
        selected={ownedSet.has(item.code)}
        onToggle={handleToggle}
      />
    ),
    [ownedSet, handleToggle]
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
            Configurar Casa
          </Text>
          <Text style={{ color: colors.inkMuted, fontSize: 11.5, fontWeight: "600" }}>
            {owned.length === 0
              ? "Apenas peso corporal (calistenia)"
              : `${owned.length} equipamento(s) em casa + peso corporal`}
          </Text>
        </View>
        {owned.length > 0 ? (
          <Pressable
            onPress={() => handleApplyPreset([])}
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

      <View style={styles.headerBlock}>
        <View
          style={[
            styles.infoCard,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={[styles.infoIcon, { backgroundColor: colors.accentSoft }]}>
            <Home size={18} color={colors.accent} />
          </View>
          <View style={{ flex: 1, gap: 2 }}>
            <Text style={{ color: colors.ink, fontSize: 13.5, fontWeight: "800" }}>
              Selecione os equipamentos que você TEM em casa
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 12, lineHeight: 17 }}>
              Usado tanto ao criar rotinas caseiras quanto ao trocar seu treino do
              dia para "Treino em Casa". Peso corporal já vem sempre incluído!
            </Text>
          </View>
        </View>

        {/* Atalhos rápidos */}
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.presetRow}
        >
          {HOME_STARTER_PRESETS.map((preset) => {
            const isExactMatch =
              preset.codes.length === owned.length &&
              preset.codes.every((c) => ownedSet.has(c));
            return (
              <Pressable
                key={preset.id}
                onPress={() => handleApplyPreset(preset.codes)}
                style={[
                  styles.presetPill,
                  {
                    backgroundColor: isExactMatch
                      ? colors.accentSoft
                      : colors.surface,
                    borderColor: isExactMatch ? colors.accent : colors.border,
                  },
                ]}
              >
                <SlidersHorizontal
                  size={12}
                  color={isExactMatch ? colors.accent : colors.inkMuted}
                />
                <Text
                  style={{
                    color: isExactMatch ? colors.accent : colors.ink,
                    fontSize: 12,
                    fontWeight: "800",
                  }}
                >
                  {preset.label}
                </Text>
              </Pressable>
            );
          })}
        </ScrollView>

        {/* Busca */}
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
            placeholder="Buscar equipamento (ex: Elástico, Halter, Barra fixa...)"
            placeholderTextColor={colors.inkMuted}
            style={[styles.searchInput, { color: colors.ink }]}
          />
          {search.length > 0 ? (
            <Pressable onPress={() => setSearch("")} hitSlop={8}>
              <XCircle size={16} color={colors.inkMuted} />
            </Pressable>
          ) : null}
        </View>

        {/* Categorias */}
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.catRow}
        >
          {HOME_EQUIPMENT_CATEGORIES.map((cat) => {
            const active = category === cat.key;
            const catCount =
              cat.key === "ALL"
                ? owned.length
                : HOME_EQUIPMENT_CATALOG.filter(
                    (i) => i.category === cat.key && ownedSet.has(i.code)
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
                  {catCount > 0 ? ` (${catCount})` : ""}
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
                {owned.length === 0
                  ? "Salvar (Só peso corporal)"
                  : `Salvar (${owned.length === 1 ? "1 item" : `${owned.length} itens`} em casa)`}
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
    gap: 9,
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
  presetRow: {
    gap: 7,
  },
  presetPill: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 12,
    borderWidth: 1,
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
