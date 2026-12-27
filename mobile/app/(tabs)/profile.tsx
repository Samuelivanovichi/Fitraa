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
import { useFocusEffect, useLocalSearchParams, useRouter } from "expo-router";
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import * as Clipboard from "expo-clipboard";
import Svg, { Circle, Line, Polyline, Rect, Text as SvgText } from "react-native-svg";
import {
  Activity,
  AlertTriangle,
  BarChart3,
  Building2,
  Camera,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  Copy,
  Flame,
  HeartPulse,
  Home,
  QrCode,
  Settings,
  Share2,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  TrendingUp,
} from "lucide-react-native";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { AvatarView } from "../../src/components/AvatarView";
import { AppSheetModal } from "../../src/components/AppModal";
import { AiCoachModal } from "../../src/components/AiCoachModal";
import {
  SectionLabel,
  SettingsRow,
  TactilePressable,
} from "../../src/components/MobilePrimitives";
import { QrCodeSvg } from "../../src/components/QrCodeSvg";
import { profileApi, progressApi, socialApi } from "../../src/lib/endpoints";
import {
  INJURY_PROTOCOL_CATALOG,
  normalizeInjuryCodes,
  summarizeGymMissingShort,
  summarizeHomeGearShort,
} from "../../src/lib/clinicalCatalogs";
import {
  ACTIVITY_OPTIONS,
  calculateBmi,
  EQUIPMENT_OPTIONS,
  formatMonthName,
  GOAL_OPTIONS,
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
  invalidateCachePrefix,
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
  InjuryProtocolView,
  ProgressOverviewResponse,
  RecoveryCapacity,
  Sex,
  SocialOverviewView,
  StressLevel,
  SystemicCoachOverview,
  TrainingGoal,
} from "../../src/lib/types";

type ProfileSubTab = "PROGRESS" | "FICHA" | "INJURIES" | "SHARES";

export default function ProfileScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ tab?: string }>();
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

  // Detalhe do exercício & Coach IA
  const [exDetail, setExDetail] =
    useState<ExerciseProgressDetailResponse | null>(null);
  const [loadingExDetail, setLoadingExDetail] = useState(false);
  const [coachModalOpen, setCoachModalOpen] = useState(false);
  const [coachInitialPrompt, setCoachInitialPrompt] = useState<
    string | undefined
  >(undefined);

  // Ficha técnica completa
  const [fullName, setFullName] = useState(user?.fullName ?? "");
  const [weightKg, setWeightKg] = useState(
    user?.weightKg ? String(user.weightKg) : ""
  );
  const [heightCm, setHeightCm] = useState(
    user?.heightCm ? String(user.heightCm) : ""
  );
  const [age, setAge] = useState(user?.age ? String(user.age) : "");
  const [bodyFat, setBodyFat] = useState(
    user?.bodyFatPercentage ? String(user.bodyFatPercentage) : ""
  );
  const [sex, setSex] = useState<Sex>(user?.sex ?? "MALE");
  const [level, setLevel] = useState<FitnessLevel>(
    user?.fitnessLevel ?? "INTERMEDIATE"
  );
  const [expMonths, setExpMonths] = useState(
    user?.trainingExperienceMonths != null
      ? String(user.trainingExperienceMonths)
      : ""
  );
  const [goal, setGoal] = useState<TrainingGoal>(
    user?.primaryGoal ?? "HYPERTROPHY"
  );
  const [daysPerWeek, setDaysPerWeek] = useState<number>(
    user?.daysPerWeekAvailable ?? 4
  );
  const [duration, setDuration] = useState<number>(
    user?.sessionDurationMinutes ?? 60
  );
  const [equipment, setEquipment] = useState<EquipmentAccess>(
    user?.equipmentAccess ?? "FULL_GYM"
  );
  const [sleepHours, setSleepHours] = useState(
    user?.sleepHoursAvg != null ? String(user.sleepHoursAvg) : "7"
  );
  const [stress, setStress] = useState<StressLevel>(
    user?.stressLevel ?? "MODERATE"
  );
  const [recovery, setRecovery] = useState<RecoveryCapacity>(
    user?.recoveryCapacity ?? "MODERATE"
  );
  const [activity, setActivity] = useState<ActivityLevel>(
    user?.activityLevel ?? "MODERATE"
  );
  const [injuries, setInjuries] = useState<string[]>(() =>
    normalizeInjuryCodes(user?.injuriesLimitations)
  );
  const [expandedInjuryCode, setExpandedInjuryCode] = useState<string | null>(
    null
  );
  const [priorityMuscles, setPriorityMuscles] = useState<string[]>(
    (user?.priorityMuscleGroups ?? []).slice(0, MAX_PRIORITY_MUSCLES)
  );
  const [savingFicha, setSavingFicha] = useState(false);
  const [savingInjuries, setSavingInjuries] = useState(false);
  const [avatarBusy, setAvatarBusy] = useState(false);
  const [codeCopied, setCodeCopied] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    const requested = params.tab?.toUpperCase();
    if (
      requested === "PROGRESS" ||
      requested === "FICHA" ||
      requested === "INJURIES" ||
      requested === "SHARES"
    ) {
      setSubTab(requested);
    }
  }, [params.tab]);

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
    setInjuries(normalizeInjuryCodes(user.injuriesLimitations));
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
        const freshProg = await progressApi.getOverview({
          year: selYear,
          month: selMonth,
        });
        setProgress(freshProg);
        await setCached(progKey, freshProg);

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

  const bmiGaugePct = useMemo(() => {
    if (!bmi) return 50;
    const clamped = Math.max(15, Math.min(36, bmi.value));
    return Math.round(((clamped - 15) / (36 - 15)) * 100);
  }, [bmi]);

  const groupedInjuries = useMemo(() => {
    const map = new Map<string, InjuryProtocolView[]>();
    for (const proto of INJURY_PROTOCOL_CATALOG) {
      const arr = map.get(proto.regionLabel) ?? [];
      arr.push(proto);
      map.set(proto.regionLabel, arr);
    }
    return Array.from(map.entries()).map(([regionLabel, items]) => ({
      regionLabel,
      items,
    }));
  }, []);

  const savedInjuriesNormalized = useMemo(
    () => normalizeInjuryCodes(user?.injuriesLimitations),
    [user?.injuriesLimitations]
  );

  const injuriesDirty = useMemo(() => {
    const a = [...injuries].sort().join("|");
    const b = [...savedInjuriesNormalized].sort().join("|");
    return a !== b;
  }, [injuries, savedInjuriesNormalized]);

  const missingGymCount = user?.missingGymEquipment?.length ?? 0;
  const homeGearCount = user?.homeEquipment?.length ?? 0;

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

  const handleToggleInjury = (code: string) => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
    setStatusMsg(null);
    setErrorMsg(null);
    setInjuries((prev) => {
      const exists = prev.includes(code);
      if (exists) {
        return prev.filter((x) => x !== code);
      }
      setExpandedInjuryCode(code);
      return [...prev, code];
    });
  };

  const handleSaveInjuries = async () => {
    setSavingInjuries(true);
    setStatusMsg(null);
    setErrorMsg(null);
    try {
      const updated = await profileApi.updateMe({
        injuriesLimitations: injuries,
      });
      setUser(updated);
      await invalidateCachePrefix("athlete_intel");
      if (hapticsEnabled) fitraaNative.vibrate("workout_done");
      setStatusMsg(
        injuries.length === 0
          ? "Lesões atualizadas: nenhuma limitação ativa."
          : `${injuries.length} protocolo(s) de fisioterapia ativo(s) salvos na ficha.`
      );
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : "Erro ao salvar lesões na ficha."
      );
    } finally {
      setSavingInjuries(false);
    }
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
        bodyFatPercentage: bodyFat
          ? Number(bodyFat.replace(",", "."))
          : undefined,
        sex,
        fitnessLevel: level,
        trainingExperienceMonths: expMonths ? Number(expMonths) : undefined,
        primaryGoal: goal,
        daysPerWeekAvailable: daysPerWeek,
        sessionDurationMinutes: duration,
        equipmentAccess: equipment,
        sleepHoursAvg: sleepHours
          ? Number(sleepHours.replace(",", "."))
          : undefined,
        stressLevel: stress,
        recoveryCapacity: recovery,
        activityLevel: activity,
        injuriesLimitations: injuries,
        priorityMuscleGroups: priorityMuscles.slice(0, MAX_PRIORITY_MUSCLES),
      });
      setUser(updated);
      await invalidateCachePrefix("athlete_intel");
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
    const cached =
      getCachedSync<ExerciseProgressDetailResponse>(key) ??
      (await getCached<ExerciseProgressDetailResponse>(key));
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
          err instanceof Error
            ? err.message
            : "Erro ao abrir histórico do exercício."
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

  // Gráfico Linear de Consistência Diária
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
            ? Math.max(
                1,
                d.exercisesExecuted ?? Math.ceil((d.setsCompleted || 3) / 3)
              )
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
    const poly = coords
      .map((c) => `${c.x.toFixed(1)},${c.y.toFixed(1)}`)
      .join(" ");
    return { W, H, padX, padY, coords, poly };
  }, [progress]);

  // Gráfico de Barras Mensais
  const monthlyBarSvg = useMemo(() => {
    const months = progress?.monthlyWorkouts ?? [];
    if (months.length === 0) return null;
    const W = 310;
    const H = 115;
    const maxC = Math.max(4, ...months.map((m) => m.completedCount));
    const barW = 16;
    const gap =
      (W - 24 - months.length * barW) / Math.max(1, months.length - 1);
    return { W, H, months, maxC, barW, gap };
  }, [progress]);

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* Cabeçalho Mobile do Perfil */}
      <View style={[styles.header, { borderBottomColor: colors.border }]}>
        <View
          style={{
            flexDirection: "row",
            alignItems: "center",
            justifyContent: "space-between",
          }}
        >
          <View
            style={{
              flexDirection: "row",
              alignItems: "center",
              gap: 12,
              flex: 1,
            }}
          >
            <Pressable onPress={handleChangeAvatar} disabled={avatarBusy}>
              <AvatarView
                name={user?.fullName}
                avatarUrl={user?.avatarUrl}
                size={50}
                ringColor={colors.accent}
              />
              <View
                style={[
                  styles.miniCam,
                  {
                    backgroundColor: colors.accent,
                    borderColor: colors.canvas,
                  },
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
                {user?.fullName || "Meu Perfil"}
              </Text>
              <Text
                style={{ color: colors.inkMuted, fontSize: 11.5 }}
                numberOfLines={1}
              >
                {user?.email}
              </Text>
            </View>
          </View>

          <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
            <TactilePressable
              haptic="tick"
              onPress={() => {
                setCoachInitialPrompt(undefined);
                setCoachModalOpen(true);
              }}
              style={[
                styles.iconCircle,
                {
                  backgroundColor: colors.accentSoft,
                  borderColor: `${colors.accent}44`,
                },
              ]}
            >
              <Sparkles size={17} color={colors.accent} />
            </TactilePressable>

            <TactilePressable
              haptic="tick"
              onPress={() => router.push("/settings")}
              style={[
                styles.iconCircle,
                {
                  backgroundColor: colors.surface,
                  borderColor: colors.border,
                },
              ]}
            >
              <Settings size={18} color={colors.ink} />
            </TactilePressable>
          </View>
        </View>

        {/* Segmented Control de 4 Abas */}
        <View
          style={[
            styles.segmentWrap,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          {(
            [
              { key: "PROGRESS", label: "Evolução" },
              { key: "FICHA", label: "Ficha" },
              {
                key: "INJURIES",
                label: "Lesões",
                badge: injuries.length > 0 ? injuries.length : undefined,
              },
              { key: "SHARES", label: "Convite" },
            ] as { key: ProfileSubTab; label: string; badge?: number }[]
          ).map((item) => {
            const active = subTab === item.key;
            return (
              <Pressable
                key={item.key}
                onPress={() => {
                  if (hapticsEnabled) fitraaNative.vibrate("tick");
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
                  numberOfLines={1}
                >
                  {item.label}
                </Text>
                {item.badge != null ? (
                  <View
                    style={[
                      styles.tabCountBadge,
                      {
                        backgroundColor: active
                          ? "rgba(255,255,255,0.28)"
                          : `${colors.warning}28`,
                      },
                    ]}
                  >
                    <Text
                      style={{
                        color: active ? colors.onAccent : colors.warning,
                        fontSize: 10,
                        fontWeight: "900",
                      }}
                    >
                      {item.badge}
                    </Text>
                  </View>
                ) : null}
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
              {
                backgroundColor: `${colors.success}18`,
                borderColor: `${colors.success}55`,
              },
            ]}
          >
            <Text
              style={{ color: colors.success, fontSize: 13, fontWeight: "700" }}
            >
              {statusMsg}
            </Text>
          </View>
        ) : null}

        {errorMsg ? (
          <View
            style={[
              styles.notice,
              {
                backgroundColor: `${colors.danger}18`,
                borderColor: `${colors.danger}55`,
              },
            ]}
          >
            <Text
              style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}
            >
              {errorMsg}
            </Text>
          </View>
        ) : null}

        {subTab === "PROGRESS" ? (
          loading && !progress ? (
            <ActivityIndicator color={colors.accent} style={{ padding: 48 }} />
          ) : progress ? (
            <>
              <View style={styles.kpiRow}>
                <View
                  style={[
                    styles.kpiCard,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <View
                    style={{
                      flexDirection: "row",
                      alignItems: "center",
                      gap: 5,
                    }}
                  >
                    <Flame size={17} color={colors.accent} />
                    <Text
                      style={{
                        color: colors.accent,
                        fontSize: 26,
                        fontWeight: "900",
                      }}
                    >
                      {progress.currentStreakDays}
                    </Text>
                  </View>
                  <Text
                    style={{
                      color: colors.inkMuted,
                      fontSize: 12,
                      fontWeight: "600",
                    }}
                  >
                    Sequência de dias
                  </Text>
                </View>

                <View
                  style={[
                    styles.kpiCard,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <Text
                    style={{
                      color: colors.ink,
                      fontSize: 26,
                      fontWeight: "900",
                    }}
                  >
                    {progress.totalWorkoutsCompleted}
                  </Text>
                  <Text
                    style={{
                      color: colors.inkMuted,
                      fontSize: 12,
                      fontWeight: "600",
                    }}
                  >
                    Treinos feitos
                  </Text>
                </View>
              </View>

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
                  <Text
                    style={{
                      color: colors.ink,
                      fontSize: 16,
                      fontWeight: "800",
                    }}
                  >
                    {coach.headline}
                  </Text>
                  <Text
                    style={{
                      color: colors.inkSecondary,
                      fontSize: 13,
                      lineHeight: 19,
                    }}
                  >
                    {coach.advice}
                  </Text>
                  <View
                    style={{
                      flexDirection: "row",
                      flexWrap: "wrap",
                      gap: 8,
                      marginTop: 4,
                    }}
                  >
                    <View
                      style={[
                        styles.badgePill,
                        { backgroundColor: `${colors.success}1C` },
                      ]}
                    >
                      <Text
                        style={{
                          color: colors.success,
                          fontSize: 11.5,
                          fontWeight: "700",
                        }}
                      >
                        {coach.exercisesReadyToProgressCount}{" "}
                        {coach.exercisesReadyToProgressCount === 1
                          ? "pronto para subir carga"
                          : "prontos para subir carga"}
                      </Text>
                    </View>
                    {coach.exercisesToReduceLoadCount > 0 ? (
                      <View
                        style={[
                          styles.badgePill,
                          { backgroundColor: `${colors.warning}1C` },
                        ]}
                      >
                        <Text
                          style={{
                            color: colors.warning,
                            fontSize: 11.5,
                            fontWeight: "700",
                          }}
                        >
                          {coach.exercisesToReduceLoadCount} revisar carga
                        </Text>
                      </View>
                    ) : null}
                  </View>
                </View>
              ) : null}

              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <View
                  style={{
                    flexDirection: "row",
                    alignItems: "center",
                    justifyContent: "space-between",
                  }}
                >
                  <View
                    style={{
                      flexDirection: "row",
                      alignItems: "center",
                      gap: 7,
                    }}
                  >
                    <TrendingUp size={15} color={colors.accent} />
                    <Text style={[styles.sectionTitle, { color: colors.ink }]}>
                      Consistência diária
                    </Text>
                  </View>
                  <View
                    style={{
                      flexDirection: "row",
                      alignItems: "center",
                      gap: 6,
                    }}
                  >
                    <Pressable onPress={() => changeMonth(-1)} hitSlop={8}>
                      <ChevronLeft size={16} color={colors.ink} />
                    </Pressable>
                    <Text
                      style={{
                        color: colors.inkSecondary,
                        fontSize: 12,
                        fontWeight: "800",
                      }}
                    >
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
                        {idx % 2 === 0 ||
                        idx === dailyLineSvg.coords.length - 1 ? (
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

              {monthlyBarSvg ? (
                <View
                  style={[
                    styles.card,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <View
                    style={{
                      flexDirection: "row",
                      alignItems: "center",
                      gap: 7,
                    }}
                  >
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
                      const x =
                        12 + idx * (monthlyBarSvg.barW + monthlyBarSvg.gap);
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
                    Registre séries nos seus treinos para acompanhar recordes e
                    evolução de carga.
                  </Text>
                ) : (
                  progress.trackedExercises.slice(0, 15).map((ex) => (
                    <TactilePressable
                      key={ex.exerciseId}
                      haptic="tick"
                      onPress={() =>
                        void handleOpenExerciseDetail(ex.exerciseId)
                      }
                      style={[
                        styles.exRow,
                        {
                          backgroundColor: colors.canvas,
                          borderColor: colors.border,
                        },
                      ]}
                    >
                      <View style={{ flex: 1 }}>
                        <Text
                          style={{
                            color: colors.ink,
                            fontSize: 13.5,
                            fontWeight: "700",
                          }}
                        >
                          {ex.namePt}
                        </Text>
                        <Text
                          style={{
                            color: colors.inkMuted,
                            fontSize: 11.5,
                            marginTop: 2,
                          }}
                        >
                          {pluralize(ex.sessionsCount, "sessão", "sessões")} ·{" "}
                          {pluralize(ex.totalSets, "série", "séries")}
                          {ex.weightProgressionPct != null
                            ? ` · ${ex.weightProgressionPct >= 0 ? "+" : ""}${ex.weightProgressionPct.toFixed(0)}%`
                            : ""}
                        </Text>
                      </View>
                      <View style={{ alignItems: "flex-end" }}>
                        <Text
                          style={{
                            color: colors.accent,
                            fontSize: 14,
                            fontWeight: "800",
                          }}
                        >
                          {ex.bestWeight ?? 0} {weightUnit.toLowerCase()}
                        </Text>
                        <Text style={{ color: colors.inkMuted, fontSize: 10.5 }}>
                          Recorde
                        </Text>
                      </View>
                    </TactilePressable>
                  ))
                )}
              </View>
            </>
          ) : null
        ) : subTab === "FICHA" ? (
          /* FICHA TÉCNICA MODERNA & ESTRUTURADA */
          <View style={{ gap: 14 }}>
            {/* Resumo Biométrico com Barra de IMC */}
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View
                style={{
                  flexDirection: "row",
                  justifyContent: "space-between",
                  alignItems: "center",
                }}
              >
                <View style={{ flexDirection: "row", alignItems: "center", gap: 7 }}>
                  <Activity size={16} color={colors.accent} />
                  <Text style={[styles.sectionTitle, { color: colors.ink }]}>
                    Resumo Biométrico
                  </Text>
                </View>
                {bmi ? (
                  <View
                    style={[
                      styles.badgePill,
                      { backgroundColor: colors.accentSoft },
                    ]}
                  >
                    <Text
                      style={{
                        color: colors.accent,
                        fontSize: 11.5,
                        fontWeight: "800",
                      }}
                    >
                      IMC {bmi.value} · {bmi.category}
                    </Text>
                  </View>
                ) : null}
              </View>

              <View style={styles.bioHeroRow}>
                <View
                  style={[
                    styles.bioStat,
                    { backgroundColor: colors.canvas, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}>
                    {weightKg || "--"}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "700" }}>
                    kg
                  </Text>
                </View>
                <View
                  style={[
                    styles.bioStat,
                    { backgroundColor: colors.canvas, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}>
                    {heightCm || "--"}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "700" }}>
                    cm
                  </Text>
                </View>
                <View
                  style={[
                    styles.bioStat,
                    { backgroundColor: colors.canvas, borderColor: colors.border },
                  ]}
                >
                  <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}>
                    {age || "--"}
                  </Text>
                  <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "700" }}>
                    anos
                  </Text>
                </View>
              </View>

              {bmi ? (
                <View style={{ gap: 5, marginTop: 2 }}>
                  <View style={styles.bmiTrack}>
                    <View style={[styles.bmiZone, { flex: 1.8, backgroundColor: "#38BDF8" }]} />
                    <View style={[styles.bmiZone, { flex: 3.1, backgroundColor: "#22C55E" }]} />
                    <View style={[styles.bmiZone, { flex: 2.4, backgroundColor: "#F59E0B" }]} />
                    <View style={[styles.bmiZone, { flex: 2.7, backgroundColor: "#EF4444" }]} />
                    <View
                      style={[
                        styles.bmiDot,
                        {
                          left: `${bmiGaugePct}%`,
                          backgroundColor: colors.ink,
                          borderColor: colors.card,
                        },
                      ]}
                    />
                  </View>
                  <View
                    style={{
                      flexDirection: "row",
                      justifyContent: "space-between",
                    }}
                  >
                    <Text style={{ color: colors.inkMuted, fontSize: 10 }}>Abaixo</Text>
                    <Text style={{ color: colors.inkMuted, fontSize: 10 }}>Ideal</Text>
                    <Text style={{ color: colors.inkMuted, fontSize: 10 }}>Sobrepeso</Text>
                    <Text style={{ color: colors.inkMuted, fontSize: 10 }}>Obesidade</Text>
                  </View>
                </View>
              ) : null}
            </View>

            {/* Atalhos de Equipamentos e Lesões (Base direta da IA) */}
            <SectionLabel
              title="Base Clínica e Equipamentos da IA"
              rightText="Ativo nas rotinas"
            />
            <View
              style={[
                styles.groupedCard,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <SettingsRow
                icon={<Building2 size={18} color={colors.accent} />}
                iconBg={colors.accentSoft}
                title="Configurar academia"
                subtitle={summarizeGymMissingShort(user?.missingGymEquipment)}
                badgeText={
                  missingGymCount === 0
                    ? "Completa"
                    : `${missingGymCount} ausentes`
                }
                badgeColor={
                  missingGymCount === 0 ? colors.success : colors.warning
                }
                onPress={() => router.push("/gym-equipment")}
                showDivider
              />
              <SettingsRow
                icon={<Home size={18} color={colors.success} />}
                iconBg={`${colors.success}1C`}
                title="Configurar casa"
                subtitle={summarizeHomeGearShort(user?.homeEquipment)}
                badgeText={
                  homeGearCount === 0 ? "Corporal" : `${homeGearCount} itens`
                }
                badgeColor={colors.accent}
                onPress={() => router.push("/home-equipment")}
                showDivider
              />
              <SettingsRow
                icon={<HeartPulse size={18} color={colors.warning} />}
                iconBg={`${colors.warning}1E`}
                title="Lesões e Fisioterapia"
                subtitle={
                  injuries.length === 0
                    ? "Configure lesões para ativar proteção articular e reabilitação"
                    : `${injuries.length} protocolo(s) fisioterapêutico(s) ativo(s)`
                }
                badgeText={
                  injuries.length === 0 ? "Livre" : `${injuries.length} ativa(s)`
                }
                badgeColor={
                  injuries.length === 0 ? colors.success : colors.warning
                }
                onPress={() => setSubTab("INJURIES")}
              />
            </View>

            {/* Corpo & Biometria */}
            <SectionLabel title="Corpo e Biometria" />
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View
                style={{
                  flexDirection: "row",
                  alignItems: "center",
                  gap: 12,
                  marginBottom: 4,
                }}
              >
                <AvatarView
                  name={user?.fullName}
                  avatarUrl={user?.avatarUrl}
                  size={54}
                  ringColor={colors.accent}
                />
                <View style={{ flex: 1, gap: 6 }}>
                  <TactilePressable
                    haptic="tick"
                    onPress={handleChangeAvatar}
                    disabled={avatarBusy}
                    style={[
                      styles.compactBtn,
                      { backgroundColor: colors.accentSoft },
                    ]}
                  >
                    <Camera size={13} color={colors.accent} />
                    <Text
                      style={{
                        color: colors.accent,
                        fontWeight: "800",
                        fontSize: 12,
                      }}
                    >
                      {avatarBusy ? "Enviando..." : "Alterar foto"}
                    </Text>
                  </TactilePressable>
                  {user?.avatarUrl ? (
                    <Pressable onPress={handleRemoveAvatar}>
                      <Text
                        style={{
                          color: colors.danger,
                          fontSize: 11.5,
                          fontWeight: "700",
                        }}
                      >
                        Remover foto
                      </Text>
                    </Pressable>
                  ) : null}
                </View>
              </View>

              <View style={{ gap: 4 }}>
                <Text style={[styles.micro, { color: colors.inkMuted }]}>
                  Nome completo
                </Text>
                <TextInput
                  value={fullName}
                  onChangeText={setFullName}
                  style={[
                    styles.input,
                    {
                      backgroundColor: colors.canvas,
                      borderColor: colors.border,
                      color: colors.ink,
                    },
                  ]}
                />
              </View>

              <View style={{ flexDirection: "row", gap: 8 }}>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>
                    Peso (kg)
                  </Text>
                  <TextInput
                    value={weightKg}
                    onChangeText={setWeightKg}
                    keyboardType="decimal-pad"
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>
                    Altura (cm)
                  </Text>
                  <TextInput
                    value={heightCm}
                    onChangeText={setHeightCm}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>
                    Idade
                  </Text>
                  <TextInput
                    value={age}
                    onChangeText={setAge}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
              </View>

              <View style={{ flexDirection: "row", gap: 8 }}>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>
                    % Gordura
                  </Text>
                  <TextInput
                    value={bodyFat}
                    onChangeText={setBodyFat}
                    keyboardType="decimal-pad"
                    placeholder="Ex: 16"
                    placeholderTextColor={colors.inkMuted}
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>
                    Experiência (meses)
                  </Text>
                  <TextInput
                    value={expMonths}
                    onChangeText={setExpMonths}
                    keyboardType="number-pad"
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
                <View style={{ flex: 1, gap: 4 }}>
                  <Text style={[styles.micro, { color: colors.inkMuted }]}>
                    Sono (h)
                  </Text>
                  <TextInput
                    value={sleepHours}
                    onChangeText={setSleepHours}
                    keyboardType="decimal-pad"
                    style={[
                      styles.input,
                      {
                        backgroundColor: colors.canvas,
                        borderColor: colors.border,
                        color: colors.ink,
                        textAlign: "center",
                      },
                    ]}
                  />
                </View>
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Sexo biológico
              </Text>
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
                          backgroundColor: active
                            ? colors.accentSoft
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.ink,
                          fontSize: 12,
                          fontWeight: "700",
                        }}
                      >
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
            </View>

            {/* Perfil de Treino */}
            <SectionLabel title="Perfil de Treino" />
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Nível
              </Text>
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
                          backgroundColor: active
                            ? colors.accentSoft
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.ink,
                          fontSize: 12,
                          fontWeight: "700",
                        }}
                      >
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Objetivo principal
              </Text>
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
                          backgroundColor: active
                            ? colors.accentSoft
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.ink,
                          fontSize: 12,
                          fontWeight: "700",
                        }}
                      >
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Dias disponíveis na semana
              </Text>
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
                          backgroundColor: active
                            ? colors.accent
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.onAccent : colors.ink,
                          fontWeight: "800",
                        }}
                      >
                        {d}x
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Duração da sessão
              </Text>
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
                          backgroundColor: active
                            ? colors.accent
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.onAccent : colors.ink,
                          fontWeight: "800",
                          fontSize: 12,
                        }}
                      >
                        {m}m
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Ambiente principal
              </Text>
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
                          backgroundColor: active
                            ? colors.accentSoft
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.ink,
                          fontSize: 12,
                          fontWeight: "700",
                        }}
                      >
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
            </View>

            {/* Recuperação e Grupos Prioritários */}
            <SectionLabel title="Recuperação e Prioridades" />
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Estresse diário
              </Text>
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
                          backgroundColor: active
                            ? colors.accentSoft
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.ink,
                          fontSize: 12,
                          fontWeight: "700",
                        }}
                      >
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Capacidade de recuperação
              </Text>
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
                          backgroundColor: active
                            ? colors.accentSoft
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.ink,
                          fontSize: 12,
                          fontWeight: "700",
                        }}
                      >
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <Text style={[styles.micro, { color: colors.inkMuted }]}>
                Atividade diária fora da academia
              </Text>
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
                          backgroundColor: active
                            ? colors.accentSoft
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.ink,
                          fontSize: 12,
                          fontWeight: "700",
                        }}
                      >
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <View
                style={{
                  flexDirection: "row",
                  justifyContent: "space-between",
                  alignItems: "center",
                }}
              >
                <Text style={[styles.micro, { color: colors.inkMuted }]}>
                  Grupos prioritários (até {MAX_PRIORITY_MUSCLES})
                </Text>
                <Text
                  style={{
                    color: colors.accent,
                    fontSize: 11,
                    fontWeight: "800",
                  }}
                >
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
                          backgroundColor: active
                            ? colors.accentSoft
                            : colors.canvas,
                          borderColor: active ? colors.accent : colors.border,
                          opacity: blocked ? 0.45 : 1,
                        },
                      ]}
                    >
                      <Text
                        style={{
                          color: active ? colors.accent : colors.ink,
                          fontSize: 12,
                          fontWeight: "700",
                        }}
                      >
                        {o.label}
                      </Text>
                    </Pressable>
                  );
                })}
              </View>

              <TactilePressable
                haptic="tap"
                onPress={handleSaveFicha}
                disabled={savingFicha}
                style={[
                  styles.primaryBtn,
                  { backgroundColor: colors.accent, marginTop: 6 },
                ]}
              >
                {savingFicha ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <>
                    <Check size={16} color={colors.onAccent} />
                    <Text
                      style={{
                        color: colors.onAccent,
                        fontWeight: "800",
                        fontSize: 14,
                      }}
                    >
                      Salvar ficha técnica
                    </Text>
                  </>
                )}
              </TactilePressable>
            </View>
          </View>
        ) : subTab === "INJURIES" ? (
          /* ABA DEDICADA DE LESÕES E FISIOTERAPIA CLÍNICA */
          <View style={{ gap: 14 }}>
            {/* Banner Clínico */}
            <View
              style={[
                styles.rehabHero,
                {
                  backgroundColor: colors.card,
                  borderColor:
                    injuries.length > 0
                      ? `${colors.warning}70`
                      : colors.border,
                },
              ]}
            >
              <View
                style={{
                  flexDirection: "row",
                  alignItems: "center",
                  justifyContent: "space-between",
                  gap: 10,
                }}
              >
                <View
                  style={{
                    flexDirection: "row",
                    alignItems: "center",
                    gap: 8,
                    flex: 1,
                  }}
                >
                  <View
                    style={[
                      styles.rehabIconBox,
                      {
                        backgroundColor:
                          injuries.length > 0
                            ? `${colors.warning}22`
                            : `${colors.success}1C`,
                      },
                    ]}
                  >
                    {injuries.length > 0 ? (
                      <ShieldAlert size={20} color={colors.warning} />
                    ) : (
                      <ShieldCheck size={20} color={colors.success} />
                    )}
                  </View>
                  <View style={{ flex: 1 }}>
                    <Text
                      style={{
                        color: colors.ink,
                        fontSize: 15.5,
                        fontWeight: "900",
                      }}
                    >
                      Fisioterapia e Proteção Articular
                    </Text>
                    <Text
                      style={{
                        color:
                          injuries.length > 0
                            ? colors.warning
                            : colors.success,
                        fontSize: 12,
                        fontWeight: "700",
                      }}
                    >
                      {injuries.length === 0
                        ? "Nenhuma lesão marcada no momento"
                        : `${injuries.length} protocolo(s) clínico(s) selecionado(s)`}
                    </Text>
                  </View>
                </View>

                <TactilePressable
                  haptic="tick"
                  onPress={() => {
                    setCoachInitialPrompt(
                      injuries.length > 0
                        ? "Como a fisioterapia adapta meus treinos para minhas lesões atuais?"
                        : undefined
                    );
                    setCoachModalOpen(true);
                  }}
                  style={[
                    styles.coachMiniBtn,
                    {
                      backgroundColor: colors.accentSoft,
                      borderColor: `${colors.accent}44`,
                    },
                  ]}
                >
                  <Sparkles size={13} color={colors.accent} />
                  <Text
                    style={{
                      color: colors.accent,
                      fontSize: 11.5,
                      fontWeight: "800",
                    }}
                  >
                    Coach IA
                  </Text>
                </TactilePressable>
              </View>

              <Text
                style={{
                  color: colors.inkSecondary,
                  fontSize: 12.5,
                  lineHeight: 18.5,
                }}
              >
                Marque qualquer dor, sensibilidade ou histórico de lesão abaixo.
                A IA bloqueia movimentos contraindicados, injeta aquecimento de
                mobilidade específico e fortalece os músculos que protegem cada
                articulação (ex.: glúteo, posterior e panturrilha para joelho;
                mobilidade + sóleo lento para tornozelo).
              </Text>
            </View>

            {/* Barra de Salvar quando houver alterações */}
            {injuriesDirty ? (
              <TactilePressable
                haptic="tap"
                onPress={handleSaveInjuries}
                disabled={savingInjuries}
                style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
              >
                {savingInjuries ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <>
                    <Check size={16} color={colors.onAccent} />
                    <Text
                      style={{
                        color: colors.onAccent,
                        fontWeight: "800",
                        fontSize: 14,
                      }}
                    >
                      Salvar alterações ({injuries.length} selecionada(s))
                    </Text>
                  </>
                )}
              </TactilePressable>
            ) : null}

            {/* Lista agrupada por região anatômica */}
            {groupedInjuries.map((group) => (
              <View key={group.regionLabel} style={{ gap: 8 }}>
                <SectionLabel
                  title={group.regionLabel}
                  rightText={`${group.items.filter((i) => injuries.includes(i.code)).length}/${group.items.length}`}
                />
                {group.items.map((proto) => {
                  const active = injuries.includes(proto.code);
                  const expanded = active || expandedInjuryCode === proto.code;
                  return (
                    <View
                      key={proto.code}
                      style={[
                        styles.injuryCard,
                        {
                          backgroundColor: active
                            ? `${colors.warning}10`
                            : colors.card,
                          borderColor: active ? colors.warning : colors.border,
                        },
                      ]}
                    >
                      <Pressable
                        onPress={() => handleToggleInjury(proto.code)}
                        style={styles.injuryHeaderRow}
                      >
                        <View
                          style={[
                            styles.checkSquare,
                            {
                              backgroundColor: active
                                ? colors.warning
                                : "transparent",
                              borderColor: active
                                ? colors.warning
                                : colors.border,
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
                            setExpandedInjuryCode((cur) =>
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
                            <View
                              style={{
                                flexDirection: "row",
                                alignItems: "flex-start",
                                gap: 6,
                              }}
                            >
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
                                <Text
                                  style={{
                                    color: colors.danger,
                                    fontWeight: "800",
                                  }}
                                >
                                  Evita:{" "}
                                </Text>
                                {proto.avoidSummary}
                              </Text>
                            </View>

                            <View
                              style={{
                                flexDirection: "row",
                                alignItems: "flex-start",
                                gap: 6,
                              }}
                            >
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
                                <Text
                                  style={{
                                    color: colors.success,
                                    fontWeight: "800",
                                  }}
                                >
                                  Fisioterapia IA:{" "}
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
                              Cadência terapêutica: {proto.prescribedTempo}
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

            {/* Botões finais da aba Lesões */}
            <View style={{ gap: 10, marginTop: 4 }}>
              <TactilePressable
                haptic="tap"
                onPress={handleSaveInjuries}
                disabled={savingInjuries}
                style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
              >
                {savingInjuries ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <>
                    <Check size={16} color={colors.onAccent} />
                    <Text
                      style={{
                        color: colors.onAccent,
                        fontWeight: "800",
                        fontSize: 14,
                      }}
                    >
                      Salvar lesões na ficha
                    </Text>
                  </>
                )}
              </TactilePressable>

              {injuries.length > 0 ? (
                <TactilePressable
                  haptic="tick"
                  onPress={() => router.push("/ai-builder")}
                  style={[
                    styles.secondaryBtn,
                    {
                      backgroundColor: colors.card,
                      borderColor: colors.accent,
                    },
                  ]}
                >
                  <Sparkles size={15} color={colors.accent} />
                  <Text
                    style={{
                      color: colors.accent,
                      fontWeight: "800",
                      fontSize: 13.5,
                    }}
                  >
                    Gerar rotina adaptada às minhas lesões
                  </Text>
                </TactilePressable>
              ) : null}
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
              <View
                style={{ flexDirection: "row", alignItems: "center", gap: 7 }}
              >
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
              <Text
                style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}
              >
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
                Peça para seu amigo escanear este QR Code na aba Amigos ou
                digitar seu código abaixo.
              </Text>

              {friendCode ? (
                <View style={styles.qrFrame}>
                  <QrCodeSvg value={`FITRAA:${friendCode}`} size={196} />
                </View>
              ) : (
                <ActivityIndicator
                  color={colors.accent}
                  style={{ padding: 40 }}
                />
              )}

              <View
                style={[
                  styles.codePill,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text
                  style={{
                    color: colors.inkMuted,
                    fontSize: 11.5,
                    fontWeight: "600",
                  }}
                >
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
                    {
                      backgroundColor: colors.surfaceAlt,
                      borderColor: colors.border,
                      flex: 1,
                    },
                  ]}
                >
                  <Copy size={15} color={colors.ink} />
                  <Text
                    style={{
                      color: colors.ink,
                      fontWeight: "800",
                      fontSize: 13,
                    }}
                  >
                    {codeCopied ? "Copiado" : "Copiar código"}
                  </Text>
                </Pressable>

                <Pressable
                  onPress={handleShareProfileInvite}
                  disabled={!friendCode}
                  style={[
                    styles.primaryBtn,
                    { backgroundColor: colors.accent, flex: 1 },
                  ]}
                >
                  <Share2 size={15} color={colors.onAccent} />
                  <Text
                    style={{
                      color: colors.onAccent,
                      fontWeight: "800",
                      fontSize: 13,
                    }}
                  >
                    Enviar convite
                  </Text>
                </Pressable>
              </View>
            </View>
          </View>
        )}
      </ScrollView>

      {/* Modal Coach IA */}
      <AiCoachModal
        visible={coachModalOpen}
        onClose={() => setCoachModalOpen(false)}
        initialPrompt={coachInitialPrompt}
      />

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
                <Text
                  style={{
                    color: colors.accent,
                    fontSize: 19,
                    fontWeight: "800",
                  }}
                >
                  {exDetail.personalRecordWeight ?? 0}{" "}
                  {weightUnit.toLowerCase()}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11.5 }}>
                  Recorde
                </Text>
              </View>
              <View
                style={[
                  styles.kpiCard,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text
                  style={{ color: colors.ink, fontSize: 19, fontWeight: "800" }}
                >
                  {exDetail.bestEstimated1Rm
                    ? `${Math.round(exDetail.bestEstimated1Rm)} ${weightUnit.toLowerCase()}`
                    : "--"}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11.5 }}>
                  1RM estimado
                </Text>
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
                <Text
                  style={{
                    color: colors.ink,
                    fontSize: 13.5,
                    fontWeight: "700",
                  }}
                >
                  {exDetail.coachRecommendation.headline}
                </Text>
                <Text
                  style={{
                    color: colors.inkSecondary,
                    fontSize: 12.5,
                    lineHeight: 18,
                  }}
                >
                  {exDetail.coachRecommendation.nextStep}
                </Text>
              </View>
            ) : null}

            <Text
              style={{
                color: colors.inkSecondary,
                fontSize: 13,
                fontWeight: "700",
                marginTop: 2,
              }}
            >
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
                <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                  {h.date}
                </Text>
                <Text
                  style={{
                    color: colors.ink,
                    fontSize: 13.5,
                    fontWeight: "700",
                  }}
                >
                  {h.weightUsed ?? 0} {weightUnit.toLowerCase()} ×{" "}
                  {h.repsCompleted ?? 0}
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
    paddingTop: 10,
    paddingBottom: 12,
    borderBottomWidth: StyleSheet.hairlineWidth,
    gap: 11,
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
    padding: 3.5,
    gap: 3,
  },
  segmentBtn: {
    flex: 1,
    height: 36,
    borderRadius: 11,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 4,
    paddingHorizontal: 4,
  },
  tabCountBadge: {
    minWidth: 16,
    height: 16,
    borderRadius: 8,
    paddingHorizontal: 4,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: { padding: 16, paddingBottom: 42, gap: 14 },
  notice: { borderRadius: 14, borderWidth: 1, padding: 12 },
  kpiRow: { flexDirection: "row", gap: 10 },
  kpiCard: {
    flex: 1,
    borderRadius: 20,
    borderWidth: 1,
    paddingVertical: 16,
    paddingHorizontal: 12,
    alignItems: "center",
    gap: 4,
  },
  card: { borderRadius: 20, borderWidth: 1, padding: 16, gap: 10 },
  groupedCard: {
    borderRadius: 20,
    borderWidth: 1,
    overflow: "hidden",
  },
  bioHeroRow: {
    flexDirection: "row",
    gap: 8,
  },
  bioStat: {
    flex: 1,
    borderRadius: 14,
    borderWidth: 1,
    paddingVertical: 10,
    alignItems: "center",
    justifyContent: "center",
    gap: 1,
  },
  bmiTrack: {
    height: 9,
    borderRadius: 999,
    flexDirection: "row",
    overflow: "visible",
    position: "relative",
    gap: 2,
  },
  bmiZone: {
    height: "100%",
    borderRadius: 999,
  },
  bmiDot: {
    position: "absolute",
    top: -3.5,
    marginLeft: -8,
    width: 16,
    height: 16,
    borderRadius: 8,
    borderWidth: 2.5,
  },
  compactBtn: {
    alignSelf: "flex-start",
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 12,
  },
  sectionTitle: { fontSize: 14.5, fontWeight: "800" },
  micro: { fontSize: 11, fontWeight: "700", marginTop: 2 },
  badgePill: { paddingHorizontal: 10, paddingVertical: 5, borderRadius: 999 },
  exRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 13,
    borderRadius: 14,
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
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 12,
    borderWidth: 1,
  },
  dayPill: {
    flex: 1,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  rehabHero: {
    borderRadius: 20,
    borderWidth: 1.2,
    padding: 16,
    gap: 10,
  },
  rehabIconBox: {
    width: 40,
    height: 40,
    borderRadius: 13,
    alignItems: "center",
    justifyContent: "center",
  },
  coachMiniBtn: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 11,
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
  muscleTag: {
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 999,
  },
  primaryBtn: {
    height: 50,
    borderRadius: 16,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingHorizontal: 16,
  },
  secondaryBtn: {
    height: 48,
    borderRadius: 16,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    paddingHorizontal: 14,
  },
  qrFrame: {
    backgroundColor: "#FFFFFF",
    padding: 14,
    borderRadius: 18,
  },
  codePill: {
    width: "100%",
    borderRadius: 14,
    borderWidth: 1,
    paddingVertical: 12,
    paddingHorizontal: 14,
    alignItems: "center",
  },
});
