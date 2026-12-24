import React, { useCallback, useEffect, useMemo, useState } from "react";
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
import * as Clipboard from "expo-clipboard";
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import Svg, { Circle, Line, Polyline, Rect, Text as SvgText } from "react-native-svg";
import {
  BarChart3,
  Camera,
  Check,
  ChevronLeft,
  ChevronRight,
  Copy,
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
  ACTIVITY_OPTIONS,
  calculateBmi,
  EQUIPMENT_OPTIONS,
  formatMonthName,
  formatVolume,
  getTodayIsoDate,
  GOAL_OPTIONS,
  INJURY_OPTIONS,
  LEVEL_OPTIONS,
  PRIORITY_MUSCLE_OPTIONS,
  RECOVERY_OPTIONS,
  SEX_OPTIONS,
  STRESS_OPTIONS,
} from "../../src/lib/format";
import { getCached, getCachedSync, setCached } from "../../src/lib/sqliteCache";
import { fitraaNative } from "../../src/lib/nativeBridge";
import type {
  ActivityLevel,
  EquipmentAccess,
  ExerciseProgressDetailResponse,
  FitnessLevel,
  ProgressOverviewResponse,
  RecoveryCapacity,
  Sex,
  SharedWorkoutSummaryView,
  StressLevel,
  SystemicCoachOverview,
  TrainingGoal,
} from "../../src/lib/types";

type ProfileSubTab = "PROGRESS" | "FICHA" | "SHARES";

export default function ProfileScreen() {
  const router = useRouter();
  const { user, setUser, refreshProfile } = useAuth();
  const { colors, weightUnit } = useTheme();
  const now = new Date();

  const [subTab, setSubTab] = useState<ProfileSubTab>("PROGRESS");
  const [selYear, setSelYear] = useState(now.getFullYear());
  const [selMonth, setSelMonth] = useState(now.getMonth() + 1);

  const progKey = `progress_${selYear}_${selMonth}`;
  const [progress, setProgress] = useState<ProgressOverviewResponse | null>(() =>
    getCachedSync<ProgressOverviewResponse>(progKey)
  );
  const [coach, setCoach] = useState<SystemicCoachOverview | null>(() =>
    getCachedSync<SystemicCoachOverview>("progress_coach")
  );
  const [myShares, setMyShares] = useState<SharedWorkoutSummaryView[]>([]);
  const [loading, setLoading] = useState(() => !getCachedSync(progKey));
  const [refreshing, setRefreshing] = useState(false);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  // Exercise progress detail modal
  const [exDetail, setExDetail] = useState<ExerciseProgressDetailResponse | null>(null);
  const [loadingExDetail, setLoadingExDetail] = useState(false);

  // Full Scientific Ficha Tecnica form (directly in Profile!)
  const [fullName, setFullName] = useState(user?.fullName ?? "");
  const [weightKg, setWeightKg] = useState(user?.weightKg ? String(user.weightKg) : "");
  const [heightCm, setHeightCm] = useState(user?.heightCm ? String(user.heightCm) : "");
  const [age, setAge] = useState(user?.age ? String(user.age) : "");
  const [bodyFat, setBodyFat] = useState(
    user?.bodyFatPercentage ? String(user.bodyFatPercentage) : ""
  );
  const [sex, setSex] = useState<Sex>(user?.sex ?? "MALE");
  const [level, setLevel] = useState<FitnessLevel>(user?.fitnessLevel ?? "INTERMEDIATE");
  const [expMonths, setExpMonths] = useState(
    user?.trainingExperienceMonths ? String(user.trainingExperienceMonths) : "12"
  );
  const [goal, setGoal] = useState<TrainingGoal>(user?.primaryGoal ?? "HYPERTROPHY");
  const [daysPerWeek, setDaysPerWeek] = useState<number>(user?.daysPerWeekAvailable ?? 4);
  const [duration, setDuration] = useState<number>(user?.sessionDurationMinutes ?? 60);
  const [equipment, setEquipment] = useState<EquipmentAccess>(
    user?.equipmentAccess ?? "FULL_GYM"
  );
  const [sleepHours, setSleepHours] = useState(
    user?.sleepHoursAvg ? String(user.sleepHoursAvg) : "7"
  );
  const [stress, setStress] = useState<StressLevel>(user?.stressLevel ?? "MODERATE");
  const [recovery, setRecovery] = useState<RecoveryCapacity>(
    user?.recoveryCapacity ?? "MODERATE"
  );
  const [activity, setActivity] = useState<ActivityLevel>(
    user?.activityLevel ?? "MODERATE"
  );
  const [injuries, setInjuries] = useState<string[]>(user?.injuriesLimitations ?? []);
  const [priorityMuscles, setPriorityMuscles] = useState<string[]>(
    user?.priorityMuscleGroups ?? []
  );
  const [savingFicha, setSavingFicha] = useState(false);

  const [deleteShareTarget, setDeleteShareTarget] =
    useState<SharedWorkoutSummaryView | null>(null);
  const [shareCardOpen, setShareCardOpen] = useState(false);

  // Sync form with user profile
  useEffect(() => {
    if (!user) return;
    setFullName(user.fullName ?? "");
    setWeightKg(user.weightKg ? String(user.weightKg) : "");
    setHeightCm(user.heightCm ? String(user.heightCm) : "");
    setAge(user.age ? String(user.age) : "");
    setBodyFat(user.bodyFatPercentage ? String(user.bodyFatPercentage) : "");
    if (user.sex) setSex(user.sex);
    if (user.fitnessLevel) setLevel(user.fitnessLevel);
    if (user.trainingExperienceMonths != null)
      setExpMonths(String(user.trainingExperienceMonths));
    if (user.primaryGoal) setGoal(user.primaryGoal);
    if (user.daysPerWeekAvailable) setDaysPerWeek(user.daysPerWeekAvailable);
    if (user.sessionDurationMinutes) setDuration(user.sessionDurationMinutes);
    if (user.equipmentAccess) setEquipment(user.equipmentAccess);
    if (user.sleepHoursAvg != null) setSleepHours(String(user.sleepHoursAvg));
    if (user.stressLevel) setStress(user.stressLevel);
    if (user.recoveryCapacity) setRecovery(user.recoveryCapacity);
    if (user.activityLevel) setActivity(user.activityLevel);
    setInjuries(user.injuriesLimitations ?? []);
    setPriorityMuscles(user.priorityMuscleGroups ?? []);
  }, [user?.id, user?.updatedAt]);

  const loadData = useCallback(
    async (silent = false) => {
      const cached = await getCached<ProgressOverviewResponse>(progKey);
      if (cached) {
        setProgress(cached);
        setLoading(false);
      } else if (!silent) {
        setLoading(true);
      }

      try {
        const [freshProg, freshCoach, freshShares] = await Promise.all([
          progressApi.getOverview({ year: selYear, month: selMonth }),
          progressApi.getCoach("pt-BR").catch(() => null),
          sharesApi.listMine().catch(() => []),
          refreshProfile(),
        ]);
        setProgress(freshProg);
        if (freshCoach) {
          setCoach(freshCoach);
          await setCached("progress_coach", freshCoach);
        }
        setMyShares(freshShares.filter((s) => s.active));
        await setCached(progKey, freshProg);
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [progKey, selYear, selMonth, refreshProfile]
  );

  useFocusEffect(
    useCallback(() => {
      void loadData(true);
    }, [loadData])
  );

  const bmi = useMemo(
    () =>
      calculateBmi(
        Number(weightKg.replace(",", ".")),
        Number(heightCm.replace(",", "."))
      ),
    [weightKg, heightCm]
  );

  const handleSaveFicha = async () => {
    setSavingFicha(true);
    setStatusMsg(null);
    try {
      const updated = await profileApi.updateMe({
        fullName: fullName.trim() || undefined,
        weightKg: weightKg ? Number(weightKg.replace(",", ".")) : undefined,
        heightCm: heightCm ? Number(heightCm) : undefined,
        age: age ? Number(age) : undefined,
        bodyFatPercentage: bodyFat ? Number(bodyFat.replace(",", ".")) : undefined,
        sex,
        fitnessLevel: level,
        trainingExperienceMonths: expMonths ? Number(expMonths) : undefined,
        primaryGoal: goal,
        daysPerWeekAvailable: daysPerWeek,
        sessionDurationMinutes: duration,
        equipmentAccess: equipment,
        sleepHoursAvg: sleepHours ? Number(sleepHours.replace(",", ".")) : undefined,
        stressLevel: stress,
        recoveryCapacity: recovery,
        activityLevel: activity,
        injuriesLimitations: injuries,
        priorityMuscleGroups: priorityMuscles,
      });
      setUser(updated);
      fitraaNative.vibrate("workout_done");
      setStatusMsg("Ficha tecnica salva com sucesso.");
    } finally {
      setSavingFicha(false);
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

  const handleRemoveAvatar = async () => {
    setAvatarBusy(true);
    try {
      const updated = await profileApi.deleteAvatar();
      setUser(updated);
      setStatusMsg("Foto removida.");
    } finally {
      setAvatarBusy(false);
    }
  };

  const handleOpenExerciseDetail = async (exerciseId: string) => {
    setLoadingExDetail(true);
    try {
      const d = await progressApi.getExerciseProgress(exerciseId);
      setExDetail(d);
    } finally {
      setLoadingExDetail(false);
    }
  };

  const changeMonth = (delta: number) => {
    const next = selMonth + delta;
    if (next < 1) {
      setSelYear((y) => y - 1);
      setSelMonth(12);
    } else if (next > 12) {
      setSelYear((y) => y + 1);
      setSelMonth(1);
    } else {
      setSelMonth(next);
    }
  };

  // Linear Daily Consistency SVG (ONLY training days; missed day = 0)
  const dailyLineSvg = useMemo(() => {
    const days = progress?.dailyConsistency ?? [];
    const trainingOnly = days
      .filter(
        (d) =>
          d.trainingDay === true ||
          d.status === "COMPLETED" ||
          d.status === "SKIPPED"
      )
      .map((d) => ({
        label: d.date.slice(8, 10),
        value:
          d.status === "COMPLETED"
            ? Math.max(1, d.exercisesExecuted ?? Math.ceil((d.setsCompleted || 3) / 3))
            : 0,
      }));
    if (trainingOnly.length === 0) return null;
    const W = 310;
    const H = 135;
    const padX = 18;
    const padY = 18;
    const maxVal = Math.max(6, ...trainingOnly.map((p) => p.value));
    const n = trainingOnly.length;
    const coords = trainingOnly.map((pt, idx) => ({
      ...pt,
      x: n === 1 ? W / 2 : padX + (idx / (n - 1)) * (W - padX * 2),
      y: H - padY - (pt.value / maxVal) * (H - padY * 2),
    }));
    return {
      W,
      H,
      padX,
      padY,
      coords,
      poly: coords.map((c) => `${c.x},${c.y}`).join(" "),
    };
  }, [progress]);

  // Monthly Workouts Bar Chart SVG (Jan-Dec)
  const monthlyBarSvg = useMemo(() => {
    const months = progress?.monthlyWorkouts ?? [];
    if (months.length === 0) return null;
    const W = 310;
    const H = 115;
    const maxC = Math.max(4, ...months.map((m) => m.completedCount));
    const barW = 14;
    const gap = (W - 24 - barW * 12) / 11;
    return { W, H, maxC, barW, gap, months };
  }, [progress]);

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      <View style={[styles.header, { borderBottomColor: colors.border }]}>
        <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between" }}>
          <View style={{ flexDirection: "row", alignItems: "center", gap: 12, flex: 1 }}>
            <Pressable onPress={handleChangeAvatar} style={{ position: "relative" }}>
              <AvatarView
                name={user?.fullName}
                avatarUrl={user?.avatarUrl}
                size={48}
                ringColor={colors.accent}
              />
              <View
                style={[
                  styles.miniCam,
                  { backgroundColor: colors.accent, borderColor: colors.canvas },
                ]}
              >
                <Camera size={10} color={colors.onAccent} />
              </View>
            </Pressable>
            <View style={{ flex: 1 }}>
              <Text
                style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}
                numberOfLines={1}
              >
                {user?.fullName || "Atleta"}
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 11 }} numberOfLines={1}>
                {user?.email}
              </Text>
            </View>
          </View>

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

        <View
          style={[
            styles.segmentWrap,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          {(
            [
              { key: "PROGRESS", label: "Evolucao" },
              { key: "FICHA", label: "Ficha Tecnica" },
              { key: "SHARES", label: "Compartilhar" },
            ] as { key: ProfileSubTab; label: string }[]
          ).map((item) => {
            const active = subTab === item.key;
            return (
              <Pressable
                key={item.key}
                onPress={() => setSubTab(item.key)}
                style={[
                  styles.segmentBtn,
                  active && { backgroundColor: colors.accent },
                ]}
              >
                <Text
                  style={{
                    color: active ? colors.onAccent : colors.inkSecondary,
                    fontSize: 12,
                    fontWeight: "800",
                  }}
                >
                  {item.label}
                </Text>
              </Pressable>
            );
          })}
        </View>
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        keyboardShouldPersistTaps="handled"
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

        {subTab === "PROGRESS" ? (
          loading && !progress ? (
            <ActivityIndicator color={colors.accent} style={{ padding: 48 }} />
          ) : progress ? (
            <>
              {/* 4 KPI Cards */}
              <View style={styles.kpiGrid}>
                <View
                  style={[
                    styles.kpiCard,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 4 }}>
                    <Flame size={15} color={colors.accent} />
                    <Text style={{ color: colors.accent, fontSize: 22, fontWeight: "900" }}>
                      {progress.currentStreakDays}
                    </Text>
                  </View>
                  <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                    Sequencia de dias
                  </Text>
                </View>
                <View
                  style={[
                    styles.kpiCard,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.ink, fontSize: 22, fontWeight: "900" }}>
                    {progress.totalWorkoutsCompleted}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                    Treinos feitos
                  </Text>
                </View>
                <View
                  style={[
                    styles.kpiCard,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.ink, fontSize: 22, fontWeight: "900" }}>
                    {progress.totalSetsCompleted}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                    Series totais
                  </Text>
                </View>
                <View
                  style={[
                    styles.kpiCard,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.ink, fontSize: 20, fontWeight: "900" }}>
                    {formatVolume(progress.totalVolumeLifted, weightUnit)}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                    Volume total
                  </Text>
                </View>
              </View>

              {/* Systemic Coach Overview */}
              {coach ? (
                <View
                  style={[
                    styles.card,
                    { backgroundColor: colors.card, borderColor: colors.accent },
                  ]}
                >
                  <Text style={[styles.eyebrow, { color: colors.accent }]}>
                    COACH SISTEMICO · ULTIMOS 28 DIAS
                  </Text>
                  <Text style={{ color: colors.ink, fontSize: 16, fontWeight: "900" }}>
                    {coach.headline}
                  </Text>
                  <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}>
                    {coach.advice}
                  </Text>
                  <View style={{ flexDirection: "row", gap: 8, marginTop: 4 }}>
                    <View style={[styles.badgePill, { backgroundColor: `${colors.success}20` }]}>
                      <Text style={{ color: colors.success, fontSize: 11, fontWeight: "800" }}>
                        {coach.exercisesReadyToProgressCount} prontos p/ subir carga
                      </Text>
                    </View>
                    {coach.exercisesToReduceLoadCount > 0 ? (
                      <View style={[styles.badgePill, { backgroundColor: `${colors.warning}20` }]}>
                        <Text style={{ color: colors.warning, fontSize: 11, fontWeight: "800" }}>
                          {coach.exercisesToReduceLoadCount} revisar carga
                        </Text>
                      </View>
                    ) : null}
                  </View>
                </View>
              ) : null}

              {/* Linear Daily Consistency Chart with Month Selector */}
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between" }}>
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                    <TrendingUp size={15} color={colors.accent} />
                    <Text style={[styles.eyebrow, { color: colors.ink }]}>
                      CONSISTENCIA DIARIA
                    </Text>
                  </View>
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                    <Pressable onPress={() => changeMonth(-1)} hitSlop={8}>
                      <ChevronLeft size={16} color={colors.ink} />
                    </Pressable>
                    <Text style={{ color: colors.inkSecondary, fontSize: 12, fontWeight: "800" }}>
                      {formatMonthName(selMonth).slice(0, 3)}/{selYear}
                    </Text>
                    <Pressable onPress={() => changeMonth(1)} hitSlop={8}>
                      <ChevronRight size={16} color={colors.ink} />
                    </Pressable>
                  </View>
                </View>

                {dailyLineSvg ? (
                  <Svg
                    width="100%"
                    height={145}
                    viewBox={`0 0 ${dailyLineSvg.W} ${dailyLineSvg.H}`}
                  >
                    <Line
                      x1={dailyLineSvg.padX}
                      y1={dailyLineSvg.H - dailyLineSvg.padY}
                      x2={dailyLineSvg.W - dailyLineSvg.padX}
                      y2={dailyLineSvg.H - dailyLineSvg.padY}
                      stroke={colors.border}
                      strokeWidth="1"
                    />
                    <Polyline
                      points={dailyLineSvg.poly}
                      fill="none"
                      stroke={colors.accent}
                      strokeWidth="2.5"
                      strokeLinejoin="round"
                      strokeLinecap="round"
                    />
                    {dailyLineSvg.coords.map((c, idx) => (
                      <React.Fragment key={idx}>
                        <Circle
                          cx={c.x}
                          cy={c.y}
                          r={c.value > 0 ? 4 : 3}
                          fill={c.value > 0 ? colors.accent : colors.danger}
                        />
                        {idx % 2 === 0 || idx === dailyLineSvg.coords.length - 1 ? (
                          <SvgText
                            x={c.x}
                            y={dailyLineSvg.H - 3}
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
                ) : (
                  <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                    Nenhum dia de treino registrado neste mes ainda.
                  </Text>
                )}
              </View>

              {/* Monthly Workouts Bar Chart */}
              {monthlyBarSvg ? (
                <View
                  style={[
                    styles.card,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                    <BarChart3 size={15} color={colors.accent} />
                    <Text style={[styles.eyebrow, { color: colors.ink }]}>
                      TREINOS POR MES ({selYear})
                    </Text>
                  </View>
                  <Svg
                    width="100%"
                    height={120}
                    viewBox={`0 0 ${monthlyBarSvg.W} ${monthlyBarSvg.H}`}
                  >
                    {monthlyBarSvg.months.map((m, idx) => {
                      const h = Math.max(
                        4,
                        (m.completedCount / monthlyBarSvg.maxC) * 78
                      );
                      const x = 12 + idx * (monthlyBarSvg.barW + monthlyBarSvg.gap);
                      const y = 92 - h;
                      const isCurrent = m.month === selMonth;
                      return (
                        <React.Fragment key={m.month}>
                          <Rect
                            x={x}
                            y={y}
                            width={monthlyBarSvg.barW}
                            height={h}
                            rx={4}
                            fill={
                              m.completedCount > 0
                                ? isCurrent
                                  ? colors.accent
                                  : `${colors.accent}88`
                                : colors.surfaceAlt
                            }
                          />
                          <SvgText
                            x={x + monthlyBarSvg.barW / 2}
                            y={108}
                            fill={colors.inkMuted}
                            fontSize="8"
                            textAnchor="middle"
                          >
                            {formatMonthName(m.month).slice(0, 1)}
                          </SvgText>
                        </React.Fragment>
                      );
                    })}
                  </Svg>
                </View>
              ) : null}

              {/* Tracked Exercises (Tap for full PR & set history!) */}
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                  EVOLUCAO POR EXERCICIO ({progress.trackedExercises.length})
                </Text>
                {progress.trackedExercises.length === 0 ? (
                  <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
                    Registre series nos seus treinos para acompanhar recordes e evolucao de carga.
                  </Text>
                ) : (
                  progress.trackedExercises.slice(0, 15).map((ex) => (
                    <Pressable
                      key={ex.exerciseId}
                      onPress={() => handleOpenExerciseDetail(ex.exerciseId)}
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
                          {ex.weightProgressionPct != null
                            ? ` · ${ex.weightProgressionPct >= 0 ? "+" : ""}${ex.weightProgressionPct.toFixed(0)}%`
                            : ""}
                        </Text>
                      </View>
                      <View style={{ alignItems: "flex-end" }}>
                        <Text style={{ color: colors.accent, fontSize: 14, fontWeight: "900" }}>
                          {ex.bestWeight ?? 0} {weightUnit.toLowerCase()}
                        </Text>
                        <Text style={{ color: colors.inkMuted, fontSize: 10 }}>
                          PR / Toque p/ ver
                        </Text>
                      </View>
                    </Pressable>
                  ))
                )}
              </View>
            </>
          ) : null
        ) : subTab === "FICHA" ? (
          /* COMPLETE SCIENTIFIC FICHA TECNICA FORM */
          <View style={{ gap: 14 }}>
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                FOTO DE PERFIL (COM RECORTE)
              </Text>
              <View style={{ flexDirection: "row", alignItems: "center", gap: 14 }}>
                <AvatarView
                  name={user?.fullName}
                  avatarUrl={user?.avatarUrl}
                  size={64}
                  ringColor={colors.accent}
                />
                <View style={{ flex: 1, gap: 8 }}>
                  <Pressable
                    onPress={handleChangeAvatar}
                    disabled={avatarBusy}
                    style={[styles.primaryBtn, { backgroundColor: colors.accent, height: 40 }]}
                  >
                    <Camera size={14} color={colors.onAccent} />
                    <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 12 }}>
                      {avatarBusy ? "Enviando..." : "Escolher e recortar foto"}
                    </Text>
                  </Pressable>
                  {user?.avatarUrl ? (
                    <Pressable onPress={handleRemoveAvatar}>
                      <Text style={{ color: colors.danger, fontSize: 12, fontWeight: "700" }}>
                        Remover foto
                      </Text>
                    </Pressable>
                  ) : null}
                </View>
              </View>
            </View>

            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                BIOMETRIA E DADOS FISICOS
              </Text>

              <View style={{ gap: 4 }}>
                <Text style={[styles.micro, { color: colors.inkMuted }]}>NOME COMPLETO</Text>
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
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>PESO (KG)</Text>
                  <TextInput
                    value={weightKg}
                    onChangeText={setWeightKg}
                    keyboardType="decimal-pad"
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>ALTURA (CM)</Text>
                  <TextInput
                    value={heightCm}
                    onChangeText={setHeightCm}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>IDADE</Text>
                  <TextInput
                    value={age}
                    onChangeText={setAge}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                    ]}
                  />
                </View>
              </View>

              {bmi ? (
                <Text style={{ color: colors.inkSecondary, fontSize: 12, fontWeight: "700" }}>
                  IMC: {bmi.value} ({bmi.category})
                </Text>
              ) : null}

              <View style={{ flexDirection: "row", gap: 8 }}>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>% GORDURA (OPC.)</Text>
                  <TextInput
                    value={bodyFat}
                    onChangeText={setBodyFat}
                    keyboardType="decimal-pad"
                    placeholder="Ex: 16"
                    placeholderTextColor={colors.inkMuted}
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>EXPERIENCIA (MESES)</Text>
                  <TextInput
                    value={expMonths}
                    onChangeText={setExpMonths}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>SONO (H)</Text>
                  <TextInput
                    value={sleepHours}
                    onChangeText={setSleepHours}
                    keyboardType="decimal-pad"
                    style={[
                      styles.input,
                      { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink, textAlign: "center" },
                    ]}
                  />
                </View>
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>SEXO</Text>
              <View style={styles.chipWrap}>
                {SEX_OPTIONS.map((o) => {
                  const active = sex === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setSex(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>NIVEL</Text>
              <View style={styles.chipWrap}>
                {LEVEL_OPTIONS.map((o) => {
                  const active = level === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setLevel(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>OBJETIVO</Text>
              <View style={styles.chipWrap}>
                {GOAL_OPTIONS.map((o) => {
                  const active = goal === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setGoal(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>DIAS DISPONIVEIS / SEMANA</Text>
              <View style={{ flexDirection: "row", gap: 6 }}>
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
                      <Text style={{ color: active ? colors.onAccent : colors.ink, fontWeight: "800" }}>
                        {d}x
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>DURACAO DA SESSAO</Text>
              <View style={{ flexDirection: "row", gap: 6 }}>
                {[35, 45, 60, 75, 90].map((m) => {
                  const active = duration === m;
                  return (
                    <Pressable
                      key={m}
                      onPress={() => setDuration(m)}
                      style={[
                        styles.dayPill,
                        {
                          backgroundColor: active ? colors.accent : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.onAccent : colors.ink, fontWeight: "800", fontSize: 12 }}>
                        {m}m
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>EQUIPAMENTOS</Text>
              <View style={styles.chipWrap}>
                {EQUIPMENT_OPTIONS.map((o) => {
                  const active = equipment === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setEquipment(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>ESTRESSE</Text>
              <View style={styles.chipWrap}>
                {STRESS_OPTIONS.map((o) => {
                  const active = stress === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setStress(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>RECUPERACAO</Text>
              <View style={styles.chipWrap}>
                {RECOVERY_OPTIONS.map((o) => {
                  const active = recovery === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setRecovery(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>ATIVIDADE DIARIA</Text>
              <View style={styles.chipWrap}>
                {ACTIVITY_OPTIONS.map((o) => {
                  const active = activity === o.value;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => setActivity(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text style={{ color: active ? colors.accent : colors.ink, fontSize: 12, fontWeight: "700" }}>
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                GRUPOS PRIORITARIOS (ATE 10)
              </Text>
              <View style={styles.chipWrap}>
                {PRIORITY_MUSCLE_OPTIONS.map((o) => {
                  const active = priorityMuscles.includes(o.value);
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() =>
                        setPriorityMuscles((prev) =>
                          prev.includes(o.value)
                            ? prev.filter((x) => x !== o.value)
                            : [...prev, o.value]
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
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                LESOES OU LIMITACOES (SELECIONE)
              </Text>
              <View style={styles.chipWrap}>
                {INJURY_OPTIONS.map((o) => {
                  const active = injuries.includes(o.value);
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() =>
                        setInjuries((prev) =>
                          prev.includes(o.value)
                            ? prev.filter((x) => x !== o.value)
                            : [...prev, o.value]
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
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Pressable
                onPress={handleSaveFicha}
                disabled={savingFicha}
                style={[styles.primaryBtn, { backgroundColor: colors.accent, marginTop: 6 }]}
              >
                {savingFicha ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <>
                    <Check size={16} color={colors.onAccent} />
                    <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                      Salvar ficha tecnica
                    </Text>
                  </>
                )}
              </Pressable>
            </View>
          </View>
        ) : (
          /* SHARES SUB-TAB */
          <View style={{ gap: 14 }}>
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.accent }]}>
                CARD PARA STORIES (ESCURO / CLARO / TRANSPARENTE)
              </Text>
              <Text style={{ color: colors.inkSecondary, fontSize: 13 }}>
                Gere o card com sua foto de perfil e sequencia de dias para colar sobre fotos no Instagram.
              </Text>
              <Pressable
                onPress={() => setShareCardOpen(true)}
                style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
              >
                <Share2 size={16} color={colors.onAccent} />
                <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                  Abrir card de treino
                </Text>
              </Pressable>
            </View>

            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                ROTINAS COMPARTILHADAS ({myShares.length})
              </Text>
              {myShares.length === 0 ? (
                <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
                  Compartilhe uma rotina na aba Calendario → Rotinas para gerar um codigo.
                </Text>
              ) : (
                myShares.map((sh) => (
                  <View
                    key={sh.id}
                    style={[
                      styles.exRow,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <View style={{ flex: 1 }}>
                      <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                        {sh.splitName}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                        {sh.shareCode} · {sh.importCount} importacoes
                      </Text>
                    </View>
                    <View style={{ flexDirection: "row", gap: 10 }}>
                      <Pressable
                        onPress={async () => {
                          await Clipboard.setStringAsync(sh.shareCode);
                          fitraaNative.vibrate("tap");
                          setStatusMsg(`Codigo ${sh.shareCode} copiado.`);
                        }}
                        hitSlop={8}
                      >
                        <Copy size={16} color={colors.accent} />
                      </Pressable>
                      <Pressable
                        onPress={() => setDeleteShareTarget(sh)}
                        hitSlop={8}
                      >
                        <Trash2 size={16} color={colors.danger} />
                      </Pressable>
                    </View>
                  </View>
                ))
              )}
            </View>
          </View>
        )}
      </ScrollView>

      {/* Exercise Detail Progress Modal */}
      <AppSheetModal
        visible={Boolean(exDetail) || loadingExDetail}
        onClose={() => setExDetail(null)}
        title={exDetail?.namePt || "Historico do exercicio"}
        subtitle={
          exDetail
            ? `${exDetail.sessionsCount} sessoes · ${exDetail.totalSets} series`
            : undefined
        }
      >
        {loadingExDetail ? (
          <ActivityIndicator color={colors.accent} style={{ padding: 24 }} />
        ) : exDetail ? (
          <View style={{ gap: 12 }}>
            <View style={{ flexDirection: "row", gap: 8 }}>
              <View
                style={[
                  styles.kpiCard,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 18, fontWeight: "900" }}>
                  {exDetail.personalRecordWeight ?? 0} {weightUnit.toLowerCase()}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>Recorde</Text>
              </View>
              <View
                style={[
                  styles.kpiCard,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}>
                  {exDetail.bestEstimated1Rm
                    ? `${Math.round(exDetail.bestEstimated1Rm)} ${weightUnit.toLowerCase()}`
                    : "--"}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>1RM est.</Text>
              </View>
            </View>

            {exDetail.coachRecommendation ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.accentSoft, borderColor: colors.accent },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                  {exDetail.coachRecommendation.headline}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12 }}>
                  {exDetail.coachRecommendation.nextStep}
                </Text>
              </View>
            ) : null}

            <Text style={[styles.micro, { color: colors.inkMuted }]}>
              ULTIMAS SERIES REGISTRADAS
            </Text>
            {exDetail.history.slice(0, 12).map((h) => (
              <View
                key={h.setLogId}
                style={[
                  styles.exRow,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>{h.date}</Text>
                <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                  {h.weightUsed ?? 0} {weightUnit.toLowerCase()} x {h.repsCompleted ?? 0}
                  {h.rpe ? ` · RPE ${h.rpe}` : ""}
                </Text>
              </View>
            ))}
          </View>
        ) : null}
      </AppSheetModal>

      <ConfirmDialog
        visible={Boolean(deleteShareTarget)}
        title="Remover compartilhamento"
        message={`O codigo ${deleteShareTarget?.shareCode || ""} deixara de funcionar.`}
        confirmLabel="Remover"
        destructive
        onConfirm={async () => {
          if (!deleteShareTarget) return;
          await sharesApi.delete(deleteShareTarget.id);
          setMyShares((prev) =>
            prev.filter((s) => s.id !== deleteShareTarget.id)
          );
          setDeleteShareTarget(null);
        }}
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
        unit={weightUnit}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  header: {
    paddingHorizontal: 16,
    paddingTop: 12,
    paddingBottom: 14,
    borderBottomWidth: 1,
    gap: 12,
  },
  miniCam: {
    position: "absolute",
    bottom: -2,
    right: -2,
    width: 20,
    height: 20,
    borderRadius: 10,
    borderWidth: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  iconCircle: {
    width: 38,
    height: 38,
    borderRadius: 19,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  segmentWrap: {
    flexDirection: "row",
    borderRadius: 14,
    borderWidth: 1,
    padding: 4,
    gap: 4,
  },
  segmentBtn: {
    flex: 1,
    height: 36,
    borderRadius: 10,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: { padding: 16, paddingBottom: 36, gap: 14 },
  notice: { borderRadius: 14, borderWidth: 1, padding: 12 },
  kpiGrid: { flexDirection: "row", flexWrap: "wrap", gap: 8 },
  kpiCard: {
    width: "48.5%",
    borderRadius: 16,
    borderWidth: 1,
    paddingVertical: 14,
    paddingHorizontal: 12,
    alignItems: "center",
    gap: 2,
  },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 10 },
  eyebrow: { fontSize: 11, fontWeight: "800", letterSpacing: 1 },
  micro: { fontSize: 10, fontWeight: "800", letterSpacing: 0.9, marginTop: 2 },
  badgePill: { paddingHorizontal: 10, paddingVertical: 5, borderRadius: 999 },
  exRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 12,
    borderRadius: 12,
    borderWidth: 1,
  },
  input: {
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 14,
    fontWeight: "600",
  },
  chipWrap: { flexDirection: "row", flexWrap: "wrap", gap: 7 },
  chip: {
    paddingHorizontal: 11,
    paddingVertical: 7,
    borderRadius: 10,
    borderWidth: 1,
  },
  dayPill: {
    flex: 1,
    height: 40,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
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
