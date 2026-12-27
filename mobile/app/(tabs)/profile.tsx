import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  RefreshControl,
  ScrollView,
  Share,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useFocusEffect, useRouter } from "expo-router";
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import * as Clipboard from "expo-clipboard";
import Svg, { Circle, Line, Polyline, Rect, Text as SvgText } from "react-native-svg";
import {
  BarChart3,
  Camera,
  Check,
  ChevronLeft,
  ChevronRight,
  Copy,
  Flame,
  QrCode,
  Settings,
  Share2,
  TrendingUp,
} from "lucide-react-native";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { AvatarView } from "../../src/components/AvatarView";
import { AppSheetModal } from "../../src/components/AppModal";
import { QrCodeSvg } from "../../src/components/QrCodeSvg";
import {
  profileApi,
  progressApi,
  socialApi,
} from "../../src/lib/endpoints";
import {
  ACTIVITY_OPTIONS,
  calculateBmi,
  EQUIPMENT_OPTIONS,
  formatMonthName,
  GOAL_OPTIONS,
  INJURY_OPTIONS,
  LEVEL_OPTIONS,
  MAX_PRIORITY_MUSCLES,
  pluralize,
  PRIORITY_MUSCLE_OPTIONS,
  RECOVERY_OPTIONS,
  SEX_OPTIONS,
  STRESS_OPTIONS,
} from "../../src/lib/format";
import {
  getCached,
  getCachedSync,
  isCacheFresh,
  setCached,
} from "../../src/lib/sqliteCache";
import { subscribeLocalSync } from "../../src/lib/localWorkoutStore";
import { fitraaNative } from "../../src/lib/nativeBridge";
import type {
  ActivityLevel,
  EquipmentAccess,
  ExerciseProgressDetailResponse,
  FitnessLevel,
  ProgressOverviewResponse,
  RecoveryCapacity,
  Sex,
  SocialOverviewView,
  StressLevel,
  SystemicCoachOverview,
  TrainingGoal,
} from "../../src/lib/types";

type ProfileSubTab = "PROGRESS" | "FICHA" | "SHARES";

export default function ProfileScreen() {
  const router = useRouter();
  const { user, setUser, refreshProfile } = useAuth();
  const { colors, weightUnit, hapticsEnabled } = useTheme();
  const now = new Date();

  const [subTab, setSubTab] = useState<ProfileSubTab>("PROGRESS");
  const [selYear, setSelYear] = useState(now.getFullYear());
  const [selMonth, setSelMonth] = useState(now.getMonth() + 1);
  const progKey = `progress_${selYear}_${selMonth}`;

  const [progress, setProgress] = useState<ProgressOverviewResponse | null>(
    () => getCachedSync<ProgressOverviewResponse>(progKey)
  );
  const [coach, setCoach] = useState<SystemicCoachOverview | null>(() =>
    getCachedSync<SystemicCoachOverview>("progress_coach")
  );
  const [friendCode, setFriendCode] = useState<string>(
    () => getCachedSync<SocialOverviewView>("social_overview")?.myFriendCode ?? ""
  );
  const friendCodeRef = useRef(friendCode);
  friendCodeRef.current = friendCode;
  const [loading, setLoading] = useState(() => !getCachedSync(progKey));
  const [refreshing, setRefreshing] = useState(false);

  // Detalhe do exercício
  const [exDetail, setExDetail] = useState<ExerciseProgressDetailResponse | null>(null);
  const [loadingExDetail, setLoadingExDetail] = useState(false);

  // Ficha técnica completa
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
    user?.trainingExperienceMonths != null ? String(user.trainingExperienceMonths) : ""
  );
  const [goal, setGoal] = useState<TrainingGoal>(user?.primaryGoal ?? "HYPERTROPHY");
  const [daysPerWeek, setDaysPerWeek] = useState<number>(user?.daysPerWeekAvailable ?? 4);
  const [duration, setDuration] = useState<number>(user?.sessionDurationMinutes ?? 60);
  const [equipment, setEquipment] = useState<EquipmentAccess>(
    user?.equipmentAccess ?? "FULL_GYM"
  );
  const [sleepHours, setSleepHours] = useState(
    user?.sleepHoursAvg != null ? String(user.sleepHoursAvg) : "7"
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
    (user?.priorityMuscleGroups ?? []).slice(0, MAX_PRIORITY_MUSCLES)
  );
  const [savingFicha, setSavingFicha] = useState(false);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [codeCopied, setCodeCopied] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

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
    setPriorityMuscles(
      (user.priorityMuscleGroups ?? []).slice(0, MAX_PRIORITY_MUSCLES)
    );
  }, [user?.id, user?.updatedAt]);

  const loadData = useCallback(
    async (silent = false, force = false) => {
      const syncProg = getCachedSync<ProgressOverviewResponse>(progKey);
      const syncSocial = getCachedSync<SocialOverviewView>("social_overview");
      if (syncProg) {
        setProgress(syncProg);
        setLoading(false);
      }
      if (syncSocial?.myFriendCode) {
        setFriendCode(syncSocial.myFriendCode);
      }
      if (syncProg && !force && isCacheFresh(progKey, 180_000)) {
        setRefreshing(false);
        return;
      }

      if (!syncProg) {
        const [cachedProg, cachedSocial] = await Promise.all([
          getCached<ProgressOverviewResponse>(progKey),
          getCached<SocialOverviewView>("social_overview"),
        ]);
        if (cachedProg) {
          setProgress(cachedProg);
          setLoading(false);
        } else if (!silent) {
          setLoading(true);
        }
        if (cachedSocial?.myFriendCode) {
          setFriendCode(cachedSocial.myFriendCode);
        }
        if (cachedProg && !force && isCacheFresh(progKey, 180_000)) {
          setRefreshing(false);
          return;
        }
      }

      try {
        // Carrega primeiro apenas o progresso principal para liberar a tela imediatamente
        const freshProg = await progressApi.getOverview({
          year: selYear,
          month: selMonth,
        });
        setProgress(freshProg);
        await setCached(progKey, freshProg);

        // Coach e código de amizade rodam desacoplados sem travar a abertura do Perfil
        if (force || !isCacheFresh("progress_coach", 300_000)) {
          void progressApi
            .getCoach("pt-BR")
            .then((freshCoach) => {
              setCoach(freshCoach);
              return setCached("progress_coach", freshCoach);
            })
            .catch(() => undefined);
        }
        if (force || !friendCodeRef.current) {
          void socialApi
            .getOverview()
            .then((freshSocial) => {
              setFriendCode(freshSocial.myFriendCode);
              return setCached("social_overview", freshSocial);
            })
            .catch(() => undefined);
        }
        if (force) {
          void refreshProfile();
        }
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

  // Recebe os dados de evolução e coach assim que o sync único em lote finalizar
  useEffect(() => {
    return subscribeLocalSync(() => {
      const p = getCachedSync<ProgressOverviewResponse>(progKey);
      const c = getCachedSync<SystemicCoachOverview>("progress_coach");
      if (p) {
        setProgress(p);
        setLoading(false);
      }
      if (c) setCoach(c);
    });
  }, [progKey]);

  const bmi = useMemo(
    () =>
      calculateBmi(
        Number(weightKg.replace(",", ".")),
        Number(heightCm.replace(",", "."))
      ),
    [weightKg, heightCm]
  );

  const handleTogglePriorityMuscle = (val: string) => {
    setErrorMsg(null);
    setPriorityMuscles((prev) => {
      if (prev.includes(val)) {
        return prev.filter((x) => x !== val);
      }
      if (prev.length >= MAX_PRIORITY_MUSCLES) {
        setErrorMsg(
          `Você pode selecionar no máximo ${MAX_PRIORITY_MUSCLES} grupos prioritários.`
        );
        return prev;
      }
      if (hapticsEnabled) fitraaNative.vibrate("tick");
      return [...prev, val];
    });
  };

  const handleSaveFicha = async () => {
    setSavingFicha(true);
    setStatusMsg(null);
    setErrorMsg(null);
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
        priorityMuscleGroups: priorityMuscles.slice(0, MAX_PRIORITY_MUSCLES),
      });
      setUser(updated);
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      setStatusMsg("Ficha técnica salva com sucesso.");
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : "Erro ao salvar ficha técnica."
      );
    } finally {
      setSavingFicha(false);
    }
  };

  const handleChangeAvatar = async () => {
    const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!perm.granted) {
      setErrorMsg("Permita acesso à galeria para trocar sua foto.");
      return;
    }
    const res = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ["images"],
      allowsEditing: true,
      aspect: [1, 1],
      quality: 0.9,
    });
    if (res.canceled || !res.assets[0]?.uri) return;
    setAvatarBusy(true);
    setErrorMsg(null);
    try {
      const cropped = await ImageManipulator.manipulateAsync(
        res.assets[0].uri,
        [{ resize: { width: 512, height: 512 } }],
        { compress: 0.85, format: ImageManipulator.SaveFormat.JPEG }
      );
      const updated = await profileApi.uploadAvatar(cropped.uri);
      setUser(updated);
      if (hapticsEnabled) fitraaNative.vibrate("tap");
      setStatusMsg("Foto de perfil atualizada.");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Erro ao enviar foto.");
    } finally {
      setAvatarBusy(false);
    }
  };

  const handleRemoveAvatar = async () => {
    setAvatarBusy(true);
    setErrorMsg(null);
    try {
      const updated = await profileApi.deleteAvatar();
      setUser(updated);
      setStatusMsg("Foto removida.");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Erro ao remover foto.");
    } finally {
      setAvatarBusy(false);
    }
  };

  const handleOpenExerciseDetail = async (exerciseId: string) => {
    const key = `ex_progress_${exerciseId}`;
    const cached = getCachedSync<ExerciseProgressDetailResponse>(key) ?? (await getCached<ExerciseProgressDetailResponse>(key));
    if (cached) {
      setExDetail(cached);
      setLoadingExDetail(false);
    } else {
      setLoadingExDetail(true);
    }
    try {
      const d = await progressApi.getExerciseProgress(exerciseId);
      setExDetail(d);
      void setCached(key, d);
    } catch (err) {
      if (!cached) {
        setErrorMsg(
          err instanceof Error ? err.message : "Erro ao abrir histórico do exercício."
        );
      }
    } finally {
      setLoadingExDetail(false);
    }
  };

  const handleShareProfileInvite = async () => {
    if (!friendCode) return;
    try {
      await Share.share({
        message: `Me adicione no Fitraa usando meu código de amizade: ${friendCode}`,
      });
    } catch {
      /* user cancelled */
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

  // Gráfico Linear de Consistência Diária (apenas dias de treino; falta = 0)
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
    const step =
      trainingOnly.length > 1
        ? (W - padX * 2) / (trainingOnly.length - 1)
        : 0;
    const coords = trainingOnly.map((pt, i) => ({
      x: trainingOnly.length > 1 ? padX + i * step : W / 2,
      y: H - padY - (pt.value / maxVal) * (H - padY * 2),
      ...pt,
    }));
    const poly = coords.map((c) => `${c.x.toFixed(1)},${c.y.toFixed(1)}`).join(" ");
    return { W, H, padX, padY, coords, poly };
  }, [progress]);

  // Gráfico de Barras Mensais (Jan–Dez)
  const monthlyBarSvg = useMemo(() => {
    const months = progress?.monthlyWorkouts ?? [];
    if (months.length === 0) return null;
    const W = 310;
    const H = 115;
    const maxC = Math.max(4, ...months.map((m) => m.completedCount));
    const barW = 16;
    const gap = (W - 24 - months.length * barW) / Math.max(1, months.length - 1);
    return { W, H, months, maxC, barW, gap };
  }, [progress]);

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* Cabeçalho do Perfil */}
      <View style={[styles.header, { borderBottomColor: colors.border }]}>
        <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between" }}>
          <View style={{ flexDirection: "row", alignItems: "center", gap: 12, flex: 1 }}>
            <Pressable onPress={handleChangeAvatar} disabled={avatarBusy}>
              <AvatarView
                name={user?.fullName}
                avatarUrl={user?.avatarUrl}
                size={52}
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
              <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }} numberOfLines={1}>
                {user?.fullName || "Meu Perfil"}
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
              { key: "PROGRESS", label: "Evolução" },
              { key: "FICHA", label: "Ficha Técnica" },
              { key: "SHARES", label: "Compartilhar" },
            ] as { key: ProfileSubTab; label: string }[]
          ).map((item) => {
            const active = subTab === item.key;
            return (
              <Pressable
                key={item.key}
                onPress={() => {
                  setSubTab(item.key);
                  setErrorMsg(null);
                  setStatusMsg(null);
                }}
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
              void loadData(true, true);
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

        {errorMsg ? (
          <View
            style={[
              styles.notice,
              { backgroundColor: `${colors.danger}18`, borderColor: `${colors.danger}55` },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}>
              {errorMsg}
            </Text>
          </View>
        ) : null}

        {subTab === "PROGRESS" ? (
          loading && !progress ? (
            <ActivityIndicator color={colors.accent} style={{ padding: 48 }} />
          ) : progress ? (
            <>
              {/* Apenas Sequência de dias e Treinos feitos */}
              <View style={styles.kpiRow}>
                <View
                  style={[
                    styles.kpiCard,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 5 }}>
                    <Flame size={17} color={colors.accent} />
                    <Text style={{ color: colors.accent, fontSize: 26, fontWeight: "900" }}>
                      {progress.currentStreakDays}
                    </Text>
                  </View>
                  <Text style={{ color: colors.inkMuted, fontSize: 12, fontWeight: "600" }}>
                    Sequência de dias
                  </Text>
                </View>

                <View
                  style={[
                    styles.kpiCard,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.ink, fontSize: 26, fontWeight: "900" }}>
                    {progress.totalWorkoutsCompleted}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 12, fontWeight: "600" }}>
                    Treinos feitos
                  </Text>
                </View>
              </View>

              {/* Evolução recente */}
              {coach ? (
                <View
                  style={[
                    styles.card,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <Text style={[styles.sectionTitle, { color: colors.accent }]}>
                    Resumo dos últimos 28 dias
                  </Text>
                  <Text style={{ color: colors.ink, fontSize: 16, fontWeight: "800" }}>
                    {coach.headline}
                  </Text>
                  <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 19 }}>
                    {coach.advice}
                  </Text>
                  <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 8, marginTop: 4 }}>
                    <View style={[styles.badgePill, { backgroundColor: `${colors.success}1C` }]}>
                      <Text style={{ color: colors.success, fontSize: 11.5, fontWeight: "700" }}>
                        {coach.exercisesReadyToProgressCount}{" "}
                        {coach.exercisesReadyToProgressCount === 1
                          ? "pronto para subir carga"
                          : "prontos para subir carga"}
                      </Text>
                    </View>
                    {coach.exercisesToReduceLoadCount > 0 ? (
                      <View style={[styles.badgePill, { backgroundColor: `${colors.warning}1C` }]}>
                        <Text style={{ color: colors.warning, fontSize: 11.5, fontWeight: "700" }}>
                          {coach.exercisesToReduceLoadCount} revisar carga
                        </Text>
                      </View>
                    ) : null}
                  </View>
                </View>
              ) : null}

              {/* Gráfico Linear de Consistência Diária */}
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between" }}>
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 7 }}>
                    <TrendingUp size={15} color={colors.accent} />
                    <Text style={[styles.sectionTitle, { color: colors.ink }]}>
                      Consistência diária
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
                    Nenhum dia de treino registrado neste mês ainda.
                  </Text>
                )}
              </View>

              {/* Gráfico de Treinos por Mês */}
              {monthlyBarSvg ? (
                <View
                  style={[
                    styles.card,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 7 }}>
                    <BarChart3 size={15} color={colors.accent} />
                    <Text style={[styles.sectionTitle, { color: colors.ink }]}>
                      Treinos por mês ({selYear})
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

              {/* Evolução por Exercício */}
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.sectionTitle, { color: colors.ink }]}>
                  Seus exercícios ({progress.trackedExercises.length})
                </Text>
                {progress.trackedExercises.length === 0 ? (
                  <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
                    Registre séries nos seus treinos para acompanhar recordes e evolução de carga.
                  </Text>
                ) : (
                  progress.trackedExercises.slice(0, 15).map((ex) => (
                    <Pressable
                      key={ex.exerciseId}
                      onPress={() => void handleOpenExerciseDetail(ex.exerciseId)}
                      style={({ pressed }) => [
                        styles.exRow,
                        {
                          backgroundColor: colors.canvas,
                          borderColor: colors.border,
                          opacity: pressed ? 0.78 : 1,
                        },
                      ]}
                    >
                      <View style={{ flex: 1 }}>
                        <Text style={{ color: colors.ink, fontSize: 13.5, fontWeight: "700" }}>
                          {ex.namePt}
                        </Text>
                        <Text style={{ color: colors.inkMuted, fontSize: 11.5, marginTop: 2 }}>
                          {pluralize(ex.sessionsCount, "sessão", "sessões")} ·{" "}
                          {pluralize(ex.totalSets, "série", "séries")}
                          {ex.weightProgressionPct != null
                            ? ` · ${ex.weightProgressionPct >= 0 ? "+" : ""}${ex.weightProgressionPct.toFixed(0)}%`
                            : ""}
                        </Text>
                      </View>
                      <View style={{ alignItems: "flex-end" }}>
                        <Text style={{ color: colors.accent, fontSize: 14, fontWeight: "800" }}>
                          {ex.bestWeight ?? 0} {weightUnit.toLowerCase()}
                        </Text>
                        <Text style={{ color: colors.inkMuted, fontSize: 10.5 }}>
                          Recorde
                        </Text>
                      </View>
                    </Pressable>
                  ))
                )}
              </View>
            </>
          ) : null
        ) : subTab === "FICHA" ? (
          /* FICHA TÉCNICA */
          <View style={{ gap: 14 }}>
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.sectionTitle, { color: colors.ink }]}>
                Foto de perfil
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
                    style={[styles.primaryBtn, { backgroundColor: colors.accent, height: 42 }]}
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
              <Text style={[styles.sectionTitle, { color: colors.ink }]}>
                Seus dados
              </Text>

              <View style={{ gap: 4 }}>
                <Text style={[styles.micro, { color: colors.inkMuted }]}>Nome completo</Text>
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
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>Peso (kg)</Text>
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
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>Altura (cm)</Text>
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
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>Idade</Text>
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
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>% Gordura</Text>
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
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>Experiência (meses)</Text>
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
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>Sono (h)</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Sexo</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Nível</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Objetivo</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Dias disponíveis na semana</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Duração da sessão</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Equipamentos</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Estresse</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Recuperação</Text>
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

              <Text style={[styles.micro, { color: colors.inkMuted }]}>Atividade diária</Text>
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

              <View style={{ flexDirection: "row", justifyContent: "space-between", alignItems: "center" }}>
                <Text style={[styles.micro, { color: colors.inkMuted }]}>
                  Grupos prioritários (até {MAX_PRIORITY_MUSCLES})
                </Text>
                <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                  {priorityMuscles.length}/{MAX_PRIORITY_MUSCLES}
                </Text>
              </View>
              <View style={styles.chipWrap}>
                {PRIORITY_MUSCLE_OPTIONS.map((o) => {
                  const active = priorityMuscles.includes(o.value);
                  const blocked =
                    !active && priorityMuscles.length >= MAX_PRIORITY_MUSCLES;
                  return (
                    <Pressable
                      key={o.value}
                      onPress={() => handleTogglePriorityMuscle(o.value)}
                      style={[
                        styles.chip,
                        {
                          backgroundColor: active ? colors.accentSoft : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                          opacity: blocked ? 0.45 : 1,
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
                Lesões ou limitações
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
                      Salvar ficha técnica
                    </Text>
                  </>
                )}
              </Pressable>
            </View>
          </View>
        ) : (
          /* COMPARTILHAR PERFIL (QR CODE + CÓDIGO DE AMIZADE) */
          <View style={{ gap: 14 }}>
            <View
              style={[
                styles.card,
                {
                  backgroundColor: colors.card,
                  borderColor: colors.border,
                  alignItems: "center",
                  paddingVertical: 22,
                  gap: 14,
                },
              ]}
            >
              <View style={{ flexDirection: "row", alignItems: "center", gap: 7 }}>
                <QrCode size={16} color={colors.accent} />
                <Text style={[styles.sectionTitle, { color: colors.ink }]}>
                  Compartilhar perfil
                </Text>
              </View>

              <AvatarView
                name={user?.fullName}
                avatarUrl={user?.avatarUrl}
                size={60}
                ringColor={colors.accent}
              />
              <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}>
                {user?.fullName || "Atleta Fitraa"}
              </Text>
              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 13,
                  textAlign: "center",
                  lineHeight: 19,
                }}
              >
                Peça para seu amigo escanear este QR Code na aba Amigos ou digitar seu código abaixo.
              </Text>

              {friendCode ? (
                <View style={styles.qrFrame}>
                  <QrCodeSvg value={`FITRAA:${friendCode}`} size={196} />
                </View>
              ) : (
                <ActivityIndicator color={colors.accent} style={{ padding: 40 }} />
              )}

              <View
                style={[
                  styles.codePill,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.inkMuted, fontSize: 11.5, fontWeight: "600" }}>
                  Seu código de amizade
                </Text>
                <Text
                  style={{
                    color: colors.accent,
                    fontSize: 24,
                    fontWeight: "900",
                    letterSpacing: 2.2,
                    marginTop: 2,
                  }}
                >
                  {friendCode || "Carregando..."}
                </Text>
              </View>

              <View style={{ flexDirection: "row", gap: 10, width: "100%" }}>
                <Pressable
                  onPress={async () => {
                    if (!friendCode) return;
                    await Clipboard.setStringAsync(friendCode);
                    setCodeCopied(true);
                    if (hapticsEnabled) fitraaNative.vibrate("tap");
                    setTimeout(() => setCodeCopied(false), 2200);
                  }}
                  disabled={!friendCode}
                  style={[
                    styles.secondaryBtn,
                    { backgroundColor: colors.surfaceAlt, borderColor: colors.border, flex: 1 },
                  ]}
                >
                  <Copy size={15} color={colors.ink} />
                  <Text style={{ color: colors.ink, fontWeight: "800", fontSize: 13 }}>
                    {codeCopied ? "Copiado" : "Copiar código"}
                  </Text>
                </Pressable>

                <Pressable
                  onPress={handleShareProfileInvite}
                  disabled={!friendCode}
                  style={[styles.primaryBtn, { backgroundColor: colors.accent, flex: 1 }]}
                >
                  <Share2 size={15} color={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 13 }}>
                    Enviar convite
                  </Text>
                </Pressable>
              </View>
            </View>
          </View>
        )}
      </ScrollView>

      {/* Modal Histórico do Exercício */}
      <AppSheetModal
        visible={Boolean(exDetail) || loadingExDetail}
        onClose={() => setExDetail(null)}
        title={exDetail?.namePt || "Histórico do exercício"}
        subtitle={
          exDetail
            ? `${pluralize(exDetail.sessionsCount, "sessão", "sessões")} · ${pluralize(exDetail.totalSets, "série", "séries")}`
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
                <Text style={{ color: colors.accent, fontSize: 19, fontWeight: "800" }}>
                  {exDetail.personalRecordWeight ?? 0} {weightUnit.toLowerCase()}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11.5 }}>Recorde</Text>
              </View>
              <View
                style={[
                  styles.kpiCard,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 19, fontWeight: "800" }}>
                  {exDetail.bestEstimated1Rm
                    ? `${Math.round(exDetail.bestEstimated1Rm)} ${weightUnit.toLowerCase()}`
                    : "--"}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11.5 }}>1RM estimado</Text>
              </View>
            </View>

            {exDetail.coachRecommendation ? (
              <View
                style={[
                  styles.card,
                  {
                    backgroundColor: colors.surfaceAlt,
                    borderColor: colors.border,
                    padding: 14,
                    gap: 4,
                  },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 13.5, fontWeight: "700" }}>
                  {exDetail.coachRecommendation.headline}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12.5, lineHeight: 18 }}>
                  {exDetail.coachRecommendation.nextStep}
                </Text>
              </View>
            ) : null}

            <Text style={{ color: colors.inkSecondary, fontSize: 13, fontWeight: "700", marginTop: 2 }}>
              Últimas séries
            </Text>
            {exDetail.history.slice(0, 12).map((h) => (
              <View
                key={h.setLogId}
                style={[
                  styles.exRow,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.inkMuted, fontSize: 12 }}>{h.date}</Text>
                <Text style={{ color: colors.ink, fontSize: 13.5, fontWeight: "700" }}>
                  {h.weightUsed ?? 0} {weightUnit.toLowerCase()} × {h.repsCompleted ?? 0}
                  {h.rpe ? ` · RPE ${h.rpe}` : ""}
                </Text>
              </View>
            ))}
          </View>
        ) : null}
      </AppSheetModal>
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
  kpiRow: { flexDirection: "row", gap: 10 },
  kpiCard: {
    flex: 1,
    borderRadius: 16,
    borderWidth: 1,
    paddingVertical: 16,
    paddingHorizontal: 12,
    alignItems: "center",
    gap: 4,
  },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 10 },
  sectionTitle: { fontSize: 14, fontWeight: "700" },
  eyebrow: { fontSize: 12, fontWeight: "700" },
  micro: { fontSize: 11, fontWeight: "700", marginTop: 2 },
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
    paddingHorizontal: 14,
  },
  secondaryBtn: {
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingHorizontal: 14,
  },
  qrFrame: {
    padding: 14,
    borderRadius: 20,
    backgroundColor: "#FFFFFF",
    shadowColor: "#000",
    shadowOpacity: 0.14,
    shadowRadius: 12,
    elevation: 4,
  },
  codePill: {
    width: "100%",
    borderRadius: 14,
    borderWidth: 1,
    paddingVertical: 12,
    paddingHorizontal: 16,
    alignItems: "center",
  },
});
