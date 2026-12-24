import React, { useCallback, useMemo, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useFocusEffect, useRouter } from "expo-router";
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import Svg, { Circle, Line, Polyline, Text as SvgText } from "react-native-svg";
import {
  Camera,
  Check,
  Edit3,
  Flame,
  Settings,
  Share2,
  Trash2,
  TrendingUp,
} from "lucide-react-native";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { AvatarView } from "../../src/components/AvatarView";
import { AppSheetModal, ConfirmDialog } from "../../src/components/AppModal";
import { WorkoutShareCardModal } from "../../src/components/WorkoutShareCardModal";
import { profileApi, progressApi, sharesApi } from "../../src/lib/endpoints";
import {
  formatFitnessLevel,
  formatGoal,
  formatVolume,
  getTodayIsoDate,
  GOAL_OPTIONS,
  INJURY_OPTIONS,
  LEVEL_OPTIONS,
  PRIORITY_MUSCLE_OPTIONS,
} from "../../src/lib/format";
import { getCached, setCached } from "../../src/lib/sqliteCache";
import { fitraaNative } from "../../src/lib/nativeBridge";
import type {
  FitnessLevel,
  ProgressOverviewResponse,
  SharedWorkoutSummaryView,
  TrainingGoal,
} from "../../src/lib/types";

export default function ProfileScreen() {
  const router = useRouter();
  const { user, setUser, refreshProfile } = useAuth();
  const { colors } = useTheme();

  const [progress, setProgress] = useState<ProgressOverviewResponse | null>(null);
  const [myShares, setMyShares] = useState<SharedWorkoutSummaryView[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  // Edit profile modal (ficha tecnica + lesoes checkbox-only)
  const [editOpen, setEditOpen] = useState(false);
  const [fullName, setFullName] = useState("");
  const [weightKg, setWeightKg] = useState("");
  const [heightCm, setHeightCm] = useState("");
  const [age, setAge] = useState("");
  const [level, setLevel] = useState<FitnessLevel>("INTERMEDIATE");
  const [goal, setGoal] = useState<TrainingGoal>("HYPERTROPHY");
  const [injuries, setInjuries] = useState<string[]>([]);
  const [priorityMuscles, setPriorityMuscles] = useState<string[]>([]);
  const [savingProfile, setSavingProfile] = useState(false);

  // Delete share confirm
  const [deleteShareTarget, setDeleteShareTarget] =
    useState<SharedWorkoutSummaryView | null>(null);
  const [shareCardOpen, setShareCardOpen] = useState(false);

  const loadData = useCallback(async (silent = false) => {
    const cached = await getCached<ProgressOverviewResponse>("progress_overview");
    if (cached) {
      setProgress(cached);
      setLoading(false);
    } else if (!silent) {
      setLoading(true);
    }

    try {
      const [freshProg, freshShares] = await Promise.all([
        progressApi.getOverview(),
        sharesApi.listMine().catch(() => []),
        refreshProfile(),
      ]);
      setProgress(freshProg);
      setMyShares(freshShares.filter((s) => s.active));
      await setCached("progress_overview", freshProg);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [refreshProfile]);

  useFocusEffect(
    useCallback(() => {
      void loadData(true);
    }, [loadData])
  );

  const openEditModal = () => {
    setFullName(user?.fullName ?? "");
    setWeightKg(user?.weightKg ? String(user.weightKg) : "");
    setHeightCm(user?.heightCm ? String(user.heightCm) : "");
    setAge(user?.age ? String(user.age) : "");
    setLevel(user?.fitnessLevel ?? "INTERMEDIATE");
    setGoal(user?.primaryGoal ?? "HYPERTROPHY");
    setInjuries(user?.injuriesLimitations ?? []);
    setPriorityMuscles(user?.priorityMuscleGroups ?? []);
    setEditOpen(true);
  };

  const handleSaveProfile = async () => {
    setSavingProfile(true);
    try {
      const updated = await profileApi.updateMe({
        fullName: fullName.trim() || undefined,
        weightKg: weightKg ? Number(weightKg.replace(",", ".")) : undefined,
        heightCm: heightCm ? Number(heightCm) : undefined,
        age: age ? Number(age) : undefined,
        fitnessLevel: level,
        primaryGoal: goal,
        injuriesLimitations: injuries,
        priorityMuscleGroups: priorityMuscles,
      });
      setUser(updated);
      setEditOpen(false);
      fitraaNative.vibrate("tap");
      setStatusMsg("Ficha atualizada.");
    } finally {
      setSavingProfile(false);
    }
  };

  const handleChangeAvatar = async () => {
    const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!perm.granted) return;
    const res = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ["images"],
      allowsEditing: true,
      aspect: [1, 1],
      quality: 0.9,
    });
    if (res.canceled || !res.assets[0]?.uri) return;
    setAvatarBusy(true);
    try {
      const cropped = await ImageManipulator.manipulateAsync(
        res.assets[0].uri,
        [{ resize: { width: 512, height: 512 } }],
        { compress: 0.85, format: ImageManipulator.SaveFormat.JPEG }
      );
      const updated = await profileApi.uploadAvatar(cropped.uri);
      setUser(updated);
      fitraaNative.vibrate("tap");
      setStatusMsg("Foto de perfil atualizada.");
    } finally {
      setAvatarBusy(false);
    }
  };

  const handleDeleteShare = async () => {
    if (!deleteShareTarget) return;
    try {
      await sharesApi.delete(deleteShareTarget.id);
      setMyShares((prev) => prev.filter((s) => s.id !== deleteShareTarget.id));
      setDeleteShareTarget(null);
    } catch {
      /* ignore */
    }
  };

  // Linear daily consistency chart (ONLY training days in calendar; missed training day = 0)
  const trainingDaysSeries = useMemo(() => {
    const days = progress?.dailyConsistency ?? [];
    const trainingOnly = days.filter(
      (d) =>
        d.trainingDay === true ||
        d.status === "COMPLETED" ||
        d.status === "SKIPPED"
    );
    return trainingOnly.slice(-14).map((d) => ({
      label: d.date.slice(8, 10),
      value:
        d.status === "COMPLETED"
          ? Math.max(1, d.exercisesExecuted ?? Math.ceil((d.setsCompleted || 3) / 3))
          : 0,
    }));
  }, [progress]);

  const chartSvg = useMemo(() => {
    const W = 310;
    const H = 130;
    const padX = 18;
    const padY = 18;
    const maxVal = Math.max(6, ...trainingDaysSeries.map((p) => p.value));
    const n = trainingDaysSeries.length;
    if (n === 0) return null;

    const coords = trainingDaysSeries.map((pt, idx) => {
      const x =
        n === 1 ? W / 2 : padX + (idx / (n - 1)) * (W - padX * 2);
      const y = H - padY - (pt.value / maxVal) * (H - padY * 2);
      return { ...pt, x, y };
    });

    const polyPoints = coords.map((c) => `${c.x},${c.y}`).join(" ");
    return { W, H, padX, padY, coords, polyPoints };
  }, [trainingDaysSeries]);

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      <View style={[styles.header, { borderBottomColor: colors.border }]}>
        <Text style={[styles.headerTitle, { color: colors.ink }]}>Perfil</Text>
        <Pressable
          onPress={() => router.push("/settings")}
          style={[
            styles.iconCircle,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          <Settings size={18} color={colors.ink} />
        </Pressable>
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={() => {
              setRefreshing(true);
              void loadData(true);
            }}
            tintColor={colors.accent}
          />
        }
      >
        {statusMsg ? (
          <View
            style={[
              styles.notice,
              { backgroundColor: `${colors.success}18`, borderColor: `${colors.success}55` },
            ]}
          >
            <Text style={{ color: colors.success, fontSize: 13, fontWeight: "700" }}>
              {statusMsg}
            </Text>
          </View>
        ) : null}

        {/* Athlete Identity Card */}
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={styles.identityRow}>
            <Pressable onPress={handleChangeAvatar} style={styles.avatarTap}>
              <AvatarView
                name={user?.fullName}
                avatarUrl={user?.avatarUrl}
                size={68}
                ringColor={colors.accent}
              />
              <View
                style={[
                  styles.camBadge,
                  { backgroundColor: colors.accent, borderColor: colors.card },
                ]}
              >
                {avatarBusy ? (
                  <ActivityIndicator size={10} color={colors.onAccent} />
                ) : (
                  <Camera size={12} color={colors.onAccent} />
                )}
              </View>
            </Pressable>

            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontSize: 19, fontWeight: "900" }}>
                {user?.fullName || "Atleta"}
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 12, marginTop: 2 }}>
                {formatFitnessLevel(user?.fitnessLevel)} ·{" "}
                {formatGoal(user?.primaryGoal)}
              </Text>
              <View style={styles.bioPills}>
                {user?.weightKg ? (
                  <Text style={[styles.bioTag, { color: colors.inkSecondary }]}>
                    {user.weightKg} kg
                  </Text>
                ) : null}
                {user?.heightCm ? (
                  <Text style={[styles.bioTag, { color: colors.inkSecondary }]}>
                    {user.heightCm} cm
                  </Text>
                ) : null}
                {user?.age ? (
                  <Text style={[styles.bioTag, { color: colors.inkSecondary }]}>
                    {user.age} anos
                  </Text>
                ) : null}
              </View>
            </View>
          </View>

          <View style={{ flexDirection: "row", gap: 8, marginTop: 6 }}>
            <Pressable
              onPress={openEditModal}
              style={[
                styles.actionBtn,
                { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
              ]}
            >
              <Edit3 size={14} color={colors.ink} />
              <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 13 }}>
                Editar ficha
              </Text>
            </Pressable>
            <Pressable
              onPress={() => setShareCardOpen(true)}
              style={[
                styles.actionBtn,
                { backgroundColor: colors.accentSoft, borderColor: colors.accent },
              ]}
            >
              <Share2 size={14} color={colors.accent} />
              <Text style={{ color: colors.accent, fontWeight: "800", fontSize: 13 }}>
                Card de treino
              </Text>
            </Pressable>
          </View>
        </View>

        {/* Key Stats */}
        {loading && !progress ? (
          <ActivityIndicator color={colors.accent} style={{ padding: 28 }} />
        ) : progress ? (
          <>
            <View style={styles.statsGrid}>
              <View
                style={[
                  styles.statCard,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <View style={{ flexDirection: "row", alignItems: "center", gap: 5 }}>
                  <Flame size={16} color={colors.accent} />
                  <Text style={{ color: colors.accent, fontSize: 22, fontWeight: "900" }}>
                    {progress.currentStreakDays}
                  </Text>
                </View>
                <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 2 }}>
                  Sequencia de dias
                </Text>
              </View>
              <View
                style={[
                  styles.statCard,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 22, fontWeight: "900" }}>
                  {progress.totalWorkoutsCompleted}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 2 }}>
                  Treinos feitos
                </Text>
              </View>
              <View
                style={[
                  styles.statCard,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 22, fontWeight: "900" }}>
                  {formatVolume(progress.totalVolumeLifted, user?.weightUnit)}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11, marginTop: 2 }}>
                  Volume total
                </Text>
              </View>
            </View>

            {/* Linear Daily Consistency Chart (Training Days Only) */}
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
                <TrendingUp size={16} color={colors.accent} />
                <Text style={[styles.eyebrow, { color: colors.ink }]}>
                  CONSISTENCIA DIARIA (EXERCICIOS POR DIA DE TREINO)
                </Text>
              </View>
              {chartSvg ? (
                <View style={{ alignItems: "center", marginTop: 4 }}>
                  <Svg width="100%" height={140} viewBox={`0 0 ${chartSvg.W} ${chartSvg.H}`}>
                    <Line
                      x1={chartSvg.padX}
                      y1={chartSvg.H - chartSvg.padY}
                      x2={chartSvg.W - chartSvg.padX}
                      y2={chartSvg.H - chartSvg.padY}
                      stroke={colors.border}
                      strokeWidth="1"
                    />
                    <Polyline
                      points={chartSvg.polyPoints}
                      fill="none"
                      stroke={colors.accent}
                      strokeWidth="2.5"
                      strokeLinejoin="round"
                      strokeLinecap="round"
                    />
                    {chartSvg.coords.map((c, idx) => (
                      <React.Fragment key={idx}>
                        <Circle
                          cx={c.x}
                          cy={c.y}
                          r={c.value > 0 ? 4 : 3}
                          fill={c.value > 0 ? colors.accent : colors.danger}
                        />
                        {idx % 2 === 0 || idx === chartSvg.coords.length - 1 ? (
                          <SvgText
                            x={c.x}
                            y={chartSvg.H - 3}
                            fill={colors.inkMuted}
                            fontSize="9"
                            textAnchor="middle"
                          >
                            {c.label}
                          </SvgText>
                        ) : null}
                      </React.Fragment>
                    ))}
                  </Svg>
                </View>
              ) : (
                <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
                  Conclua treinos para acompanhar sua linha de consistencia diaria.
                </Text>
              )}
            </View>

            {/* Top Tracked Exercises */}
            {progress.trackedExercises.length > 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                  EVOLUCAO DE CARGAS
                </Text>
                {progress.trackedExercises.slice(0, 6).map((ex) => (
                  <View
                    key={ex.exerciseId}
                    style={[
                      styles.exRow,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <View style={{ flex: 1 }}>
                      <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                        {ex.namePt}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                        {ex.sessionsCount} sessoes · {ex.totalSets} series
                      </Text>
                    </View>
                    <View style={{ alignItems: "flex-end" }}>
                      <Text style={{ color: colors.accent, fontSize: 14, fontWeight: "900" }}>
                        {ex.bestWeight ?? 0} {user?.weightUnit?.toLowerCase() || "kg"}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 10 }}>
                        Melhor carga
                      </Text>
                    </View>
                  </View>
                ))}
              </View>
            ) : null}
          </>
        ) : null}

        {/* Active Shared Routines */}
        {myShares.length > 0 ? (
          <View
            style={[
              styles.card,
              { backgroundColor: colors.card, borderColor: colors.border },
            ]}
          >
            <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
              ROTINAS COMPARTILHADAS
            </Text>
            {myShares.map((sh) => (
              <View
                key={sh.id}
                style={[
                  styles.exRow,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <View style={{ flex: 1 }}>
                  <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                    {sh.splitName}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                    Codigo: {sh.shareCode} · {sh.importCount} importacoes
                  </Text>
                </View>
                <Pressable onPress={() => setDeleteShareTarget(sh)} hitSlop={10}>
                  <Trash2 size={16} color={colors.danger} />
                </Pressable>
              </View>
            ))}
          </View>
        ) : null}
      </ScrollView>

      {/* Edit Profile & Injuries Modal */}
      <AppSheetModal
        visible={editOpen}
        onClose={() => setEditOpen(false)}
        title="Editar ficha tecnica"
        subtitle="Dados usados para personalizar seus treinos"
      >
        <View style={{ gap: 12 }}>
          <View style={{ gap: 4 }}>
            <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>NOME</Text>
            <TextInput
              value={fullName}
              onChangeText={setFullName}
              style={[
                styles.input,
                { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
              ]}
            />
          </View>

          <View style={{ flexDirection: "row", gap: 8 }}>
            <View style={{ flex: 1, gap: 4 }}>
              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>PESO (KG)</Text>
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
              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>ALTURA (CM)</Text>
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
              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>IDADE</Text>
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

          <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>NIVEL</Text>
          <View style={styles.chipWrap}>
            {LEVEL_OPTIONS.map((opt) => {
              const active = level === opt.value;
              return (
                <Pressable
                  key={opt.value}
                  onPress={() => setLevel(opt.value)}
                  style={[
                    styles.chip,
                    {
                      backgroundColor: active ? colors.accentSoft : colors.canvas,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                    {opt.label}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>OBJETIVO</Text>
          <View style={styles.chipWrap}>
            {GOAL_OPTIONS.map((opt) => {
              const active = goal === opt.value;
              return (
                <Pressable
                  key={opt.value}
                  onPress={() => setGoal(opt.value)}
                  style={[
                    styles.chip,
                    {
                      backgroundColor: active ? colors.accentSoft : colors.canvas,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                    {opt.label}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
            GRUPOS PRIORITARIOS (ATE 10)
          </Text>
          <View style={styles.chipWrap}>
            {PRIORITY_MUSCLE_OPTIONS.map((opt) => {
              const active = priorityMuscles.includes(opt.value);
              return (
                <Pressable
                  key={opt.value}
                  onPress={() =>
                    setPriorityMuscles((prev) =>
                      prev.includes(opt.value)
                        ? prev.filter((x) => x !== opt.value)
                        : [...prev, opt.value]
                    )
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
                    {opt.label}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
            LESOES OU LIMITACOES (SELECIONE)
          </Text>
          <View style={styles.chipWrap}>
            {INJURY_OPTIONS.map((opt) => {
              const active = injuries.includes(opt.value);
              return (
                <Pressable
                  key={opt.value}
                  onPress={() =>
                    setInjuries((prev) =>
                      prev.includes(opt.value)
                        ? prev.filter((x) => x !== opt.value)
                        : [...prev, opt.value]
                    )
                  }
                  style={[
                    styles.chip,
                    {
                      backgroundColor: active ? `${colors.warning}22` : colors.canvas,
                      borderColor: active ? colors.warning : colors.border,
                    },
                  ]}
                >
                  <Text style={{ color: active ? colors.warning : colors.ink, fontSize: 12, fontWeight: "700" }}>
                    {opt.label}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Pressable
            onPress={handleSaveProfile}
            disabled={savingProfile}
            style={[styles.primaryBtn, { backgroundColor: colors.accent, marginTop: 6 }]}
          >
            {savingProfile ? (
              <ActivityIndicator size="small" color={colors.onAccent} />
            ) : (
              <>
                <Check size={16} color={colors.onAccent} />
                <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                  Salvar ficha
                </Text>
              </>
            )}
          </Pressable>
        </View>
      </AppSheetModal>

      <ConfirmDialog
        visible={Boolean(deleteShareTarget)}
        title="Remover compartilhamento"
        message={`O codigo ${deleteShareTarget?.shareCode || ""} deixara de funcionar.`}
        confirmLabel="Remover"
        destructive
        onConfirm={handleDeleteShare}
        onCancel={() => setDeleteShareTarget(null)}
      />

      <WorkoutShareCardModal
        visible={shareCardOpen}
        onClose={() => setShareCardOpen(false)}
        athleteName={user?.fullName || "Atleta"}
        avatarUrl={user?.avatarUrl ?? null}
        workoutTitle="Resumo FITRAA"
        dateIso={getTodayIsoDate()}
        setsCompleted={progress?.totalSetsCompleted ?? 0}
        exercisesCount={progress?.trackedExercises?.length ?? 0}
        durationMinutes={45}
        totalVolume={progress?.totalVolumeLifted ?? 0}
        streakDays={progress?.currentStreakDays ?? 0}
        unit={user?.weightUnit ?? "KG"}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  header: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 18,
    paddingVertical: 12,
    borderBottomWidth: 1,
  },
  headerTitle: { fontSize: 22, fontWeight: "900" },
  iconCircle: {
    width: 38,
    height: 38,
    borderRadius: 19,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: { padding: 16, paddingBottom: 34, gap: 14 },
  notice: { borderRadius: 14, borderWidth: 1, padding: 12 },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 10 },
  identityRow: { flexDirection: "row", alignItems: "center", gap: 14 },
  avatarTap: { position: "relative" },
  camBadge: {
    position: "absolute",
    bottom: 0,
    right: 0,
    width: 26,
    height: 26,
    borderRadius: 13,
    borderWidth: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  bioPills: { flexDirection: "row", gap: 10, marginTop: 6 },
  bioTag: { fontSize: 12, fontWeight: "700" },
  actionBtn: {
    flex: 1,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  statsGrid: { flexDirection: "row", gap: 8 },
  statCard: {
    flex: 1,
    borderRadius: 16,
    borderWidth: 1,
    paddingVertical: 14,
    paddingHorizontal: 8,
    alignItems: "center",
  },
  eyebrow: { fontSize: 11, fontWeight: "800", letterSpacing: 1 },
  exRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 12,
    borderRadius: 12,
    borderWidth: 1,
  },
  input: {
    height: 46,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 14,
    fontWeight: "600",
  },
  chipWrap: { flexDirection: "row", flexWrap: "wrap", gap: 8 },
  chip: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 10,
    borderWidth: 1,
  },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
});
