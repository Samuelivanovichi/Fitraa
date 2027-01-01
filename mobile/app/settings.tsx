import React, { useEffect, useState } from "react";
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  Share,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from "react-native";
import * as FileSystem from "expo-file-system";
import * as Sharing from "expo-sharing";
import { SafeAreaView } from "react-native-safe-area-context";
import { useRouter } from "expo-router";
import {
  ArrowLeft,
  Building2,
  Check,
  Compass,
  Download,
  FileText,
  HeartPulse,
  Home,
  KeyRound,
  LogOut,
  Mail,
  Moon,
  Send,
  Shield,
  Sun,
  Trash2,
  Trophy,
  Volume2,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { useTutorial } from "../src/contexts/TutorialContext";
import { AppSheetModal, ConfirmDialog } from "../src/components/AppModal";
import { AppUpdateModal } from "../src/components/AppUpdateModal";
import { SectionLabel, SettingsRow } from "../src/components/MobilePrimitives";
import { authApi, profileApi, supportApi } from "../src/lib/endpoints";
import {
  normalizeInjuryCodes,
  summarizeGymMissingShort,
  summarizeHomeGearShort,
} from "../src/lib/clinicalCatalogs";
import { summarizeSportsShort } from "../src/lib/exerciseIntelligence";
import {
  ACCENT_HEX,
  ACCENT_LIST,
  SOUND_PROFILE_OPTIONS,
  THEME_PRESET_META,
} from "../src/lib/format";
import {
  checkForAppUpdate,
  getInstalledAppVersion,
  type AppUpdateInfo,
} from "../src/lib/appUpdater";
import { fitraaNative } from "../src/lib/nativeBridge";
import type { SecurityAuditEventView, SupportTicketView } from "../src/lib/types";

export default function SettingsScreen() {
  const router = useRouter();
  const { user, setUser, logout, logoutAll, deleteAccount } = useAuth();
  const { startTutorial } = useTutorial();
  const {
    mode,
    accentColor,
    themePreset,
    colors,
    soundEnabled,
    soundProfile,
    hapticsEnabled,
    keepScreenAwake,
    barbellWeightKg,
    prepareSeconds,
    defaultRestSeconds,
    weightUnit,
    setMode,
    setAccentColor,
    setThemePreset,
    setSoundEnabled,
    setSoundProfile,
    setHapticsEnabled,
    setKeepScreenAwake,
    setBarbellWeightKg,
    setPrepareSeconds,
    setDefaultRestSeconds,
    setWeightUnit,
  } = useTheme();

  const [tickets, setTickets] = useState<SupportTicketView[]>([]);
  const [secEvents, setSecEvents] = useState<SecurityAuditEventView[]>([]);
  const [showSecEvents, setShowSecEvents] = useState(false);

  const [supportSubject, setSupportSubject] = useState("");
  const [supportMessage, setSupportMessage] = useState("");
  const [sendingSupport, setSendingSupport] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  // Change password modal
  const [passModalOpen, setPassModalOpen] = useState(false);
  const [curPass, setCurPass] = useState("");
  const [newPass, setNewPass] = useState("");
  const [savingPass, setSavingPass] = useState(false);

  const [logoutConfirm, setLogoutConfirm] = useState(false);
  const [logoutAllConfirm, setLogoutAllConfirm] = useState(false);
  const [deleteModalOpen, setDeleteModalOpen] = useState(false);
  const [deletePassword, setDeletePassword] = useState("");
  const [deletingAccount, setDeletingAccount] = useState(false);

  const [checkingUpdate, setCheckingUpdate] = useState(false);
  const [manualUpdate, setManualUpdate] = useState<AppUpdateInfo | null>(null);
  const [legalModalOpen, setLegalModalOpen] = useState(false);
  const [exportingData, setExportingData] = useState(false);
  const [savingConsent, setSavingConsent] = useState(false);
  const [deleteMode, setDeleteMode] = useState<"PASSWORD" | "GOOGLE">("PASSWORD");
  const [deletePhrase, setDeletePhrase] = useState("");

  useEffect(() => {
    void supportApi.listMyTickets().then(setTickets).catch(() => undefined);
    void profileApi.getSecurityEvents().then(setSecEvents).catch(() => undefined);
  }, []);

  const missingGymCount = user?.missingGymEquipment?.length ?? 0;
  const homeGearCount = user?.homeEquipment?.length ?? 0;
  const activeInjuriesCount = normalizeInjuryCodes(user?.injuriesLimitations).length;
  const practicedSportsCount = user?.practicedSports?.length ?? 0;
  const healthConsentActive = Boolean(user?.healthDataConsentAcceptedAt);

  const handleToggleHealthConsent = async (nextVal: boolean) => {
    setSavingConsent(true);
    setError(null);
    setNotice(null);
    try {
      const updated = await profileApi.updatePrivacyConsent(true, nextVal);
      setUser(updated);
      fitraaNative.vibrate("tap");
      setNotice(
        nextVal
          ? "Consentimento para dados sensíveis de saúde ativado (LGPD Art. 11º)."
          : "Consentimento para dados sensíveis revogado (LGPD Art. 8º §5º). Novos dados físicos não serão gravados."
      );
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível atualizar seu consentimento agora."
      );
    } finally {
      setSavingConsent(false);
    }
  };

  const handleExportLgpdData = async () => {
    setExportingData(true);
    setError(null);
    setNotice(null);
    const tempUri = `${FileSystem.cacheDirectory}fitraa_meus_dados_lgpd_${Date.now()}.json`;
    try {
      const payload = await profileApi.exportData();
      const json = JSON.stringify(payload, null, 2);
      const canShareFile = await Sharing.isAvailableAsync();
      if (canShareFile) {
        await FileSystem.writeAsStringAsync(tempUri, json, {
          encoding: FileSystem.EncodingType.UTF8,
        });
        await Sharing.shareAsync(tempUri, {
          mimeType: "application/json",
          dialogTitle: "Exportar meus dados Fitraa (LGPD)",
        });
      } else {
        await Share.share({
          title: "Meus dados Fitraa (LGPD)",
          message: json.slice(0, 200_000),
        });
      }
      setNotice("Arquivo JSON dos seus dados gerado conforme a LGPD (Art. 18, V).");
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível exportar seus dados agora."
      );
    } finally {
      void FileSystem.deleteAsync(tempUri, { idempotent: true }).catch(() => undefined);
      setExportingData(false);
    }
  };

  const handleCheckUpdate = async () => {
    setCheckingUpdate(true);
    setNotice(null);
    setError(null);
    try {
      const info = await checkForAppUpdate();
      if (info) setManualUpdate(info);
      else
        setNotice(
          `Seu Fitraa (${getInstalledAppVersion()}) já está na versão mais recente.`
        );
    } finally {
      setCheckingUpdate(false);
    }
  };

  const handleChangePassword = async () => {
    setError(null);
    if (newPass.length < 8) {
      setError("A nova senha deve ter pelo menos 8 caracteres.");
      return;
    }
    setSavingPass(true);
    try {
      await authApi.changePassword({
        currentPassword: curPass,
        newPassword: newPass,
      });
      setPassModalOpen(false);
      setCurPass("");
      setNewPass("");
      await logout();
      router.replace("/(auth)/login");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao alterar senha.");
    } finally {
      setSavingPass(false);
    }
  };

  const handleSendSupport = async () => {
    setError(null);
    setNotice(null);
    if (supportSubject.trim().length < 3 || supportMessage.trim().length < 8) {
      setError("Preencha assunto e mensagem para enviar ao suporte.");
      return;
    }
    setSendingSupport(true);
    try {
      const ticket = await supportApi.createTicket({
        category: "OUTRO",
        subject: supportSubject.trim(),
        message: supportMessage.trim(),
      });
      setTickets((prev) => [ticket, ...prev]);
      setSupportSubject("");
      setSupportMessage("");
      fitraaNative.vibrate("tap");
      setNotice(
        `Chamado ${ticket.protocol} enviado para fitraa.suporte.oficial@gmail.com.`
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao enviar mensagem.");
    } finally {
      setSendingSupport(false);
    }
  };

  const handleLogout = async () => {
    setLogoutConfirm(false);
    await logout();
    router.replace("/(auth)/login");
  };

  const handleLogoutAll = async () => {
    setLogoutAllConfirm(false);
    await logoutAll();
    router.replace("/(auth)/login");
  };

  const handleDeleteAccount = async () => {
    setError(null);
    if (deleteMode === "PASSWORD") {
      if (!deletePassword) {
        setError("Digite sua senha atual para confirmar.");
        return;
      }
    } else if (deletePhrase.trim().toUpperCase() !== "EXCLUIR") {
      setError('Digite a palavra EXCLUIR em maiúsculas para confirmar.');
      return;
    }
    setDeletingAccount(true);
    try {
      await deleteAccount(
        deleteMode === "PASSWORD"
          ? { currentPassword: deletePassword }
          : {
              confirmEmail: user?.email ?? "",
              confirmationPhrase: deletePhrase.trim(),
            }
      );
      setDeleteModalOpen(false);
      setDeletePassword("");
      setDeletePhrase("");
      router.replace("/(auth)/login");
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível confirmar a exclusão."
      );
    } finally {
      setDeletingAccount(false);
    }
  };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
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
        <Text style={[styles.topTitle, { color: colors.ink }]}>
          Configurações
        </Text>
        <View style={{ width: 40 }} />
      </View>
      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === "ios" ? "padding" : undefined}
      >

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        keyboardShouldPersistTaps="handled"
      >
        {notice ? (
          <View
            style={[
              styles.banner,
              {
                backgroundColor: `${colors.success}18`,
                borderColor: `${colors.success}55`,
              },
            ]}
          >
            <Text style={{ color: colors.success, fontSize: 13, fontWeight: "700" }}>
              {notice}
            </Text>
          </View>
        ) : null}

        {error ? (
          <View
            style={[
              styles.banner,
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

        {/* EQUIPAMENTOS E CUIDADOS (Base da Ficha) */}
        <SectionLabel
          title="Equipamentos e Cuidados"
          rightText="Usado nas rotinas"
        />
        <View
          style={[
            styles.groupedCard,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <SettingsRow
            icon={<Building2 size={19} color={colors.accent} />}
            iconBg={colors.accentSoft}
            title="Configurar academia"
            subtitle={
              missingGymCount === 0
                ? "Marque aparelhos que NÃO existem na sua academia"
                : summarizeGymMissingShort(user?.missingGymEquipment)
            }
            badgeText={
              missingGymCount === 0 ? "Completa" : `${missingGymCount} ausentes`
            }
            badgeColor={missingGymCount === 0 ? colors.success : colors.warning}
            onPress={() => router.push("/gym-equipment")}
            showDivider
          />
          <SettingsRow
            icon={<Home size={19} color={colors.success} />}
            iconBg={`${colors.success}1C`}
            title="Configurar casa"
            subtitle={
              homeGearCount === 0
                ? "Selecione elásticos, halteres, barras e acessórios que você tem"
                : summarizeHomeGearShort(user?.homeEquipment)
            }
            badgeText={
              homeGearCount === 0 ? "Corporal" : `${homeGearCount} itens`
            }
            badgeColor={colors.accent}
            onPress={() => router.push("/home-equipment")}
            showDivider
          />
          <SettingsRow
            icon={<HeartPulse size={19} color={colors.warning} />}
            iconBg={`${colors.warning}1E`}
            title="Lesões e limitações"
            subtitle={
              activeInjuriesCount === 0
                ? "Marque regiões sensíveis para adaptar seus treinos"
                : `${activeInjuriesCount} cuidado(s) articular(es) ativo(s)`
            }
            badgeText={
              activeInjuriesCount === 0
                ? "Livre"
                : `${activeInjuriesCount} ativa(s)`
            }
            badgeColor={activeInjuriesCount === 0 ? colors.success : colors.warning}
            onPress={() => router.push("/injuries")}
            showDivider
          />
          <SettingsRow
            icon={<Trophy size={19} color={colors.accent} />}
            iconBg={colors.accentSoft}
            title="Esportes e foco esportivo"
            subtitle={
              practicedSportsCount === 0
                ? "Selecione esportes que pratica para adaptar seus treinos"
                : summarizeSportsShort(user?.practicedSports)
            }
            badgeText={
              practicedSportsCount === 0
                ? "Opcional"
                : `${practicedSportsCount} ativo(s)`
            }
            badgeColor={
              practicedSportsCount === 0 ? colors.inkMuted : colors.accent
            }
            onPress={() => router.push("/sports-profile")}
          />
        </View>

        {/* APARÊNCIA */}
        <SectionLabel title="Aparência" />
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={{ flexDirection: "row", gap: 8 }}>
            <Pressable
              onPress={() => {
                setMode("DARK");
                if (hapticsEnabled) fitraaNative.vibrate("tick");
              }}
              style={[
                styles.modeBtn,
                {
                  backgroundColor: mode === "DARK" ? colors.accentSoft : colors.canvas,
                  borderColor: mode === "DARK" ? colors.accent : colors.border,
                },
              ]}
            >
              <Moon size={16} color={mode === "DARK" ? colors.accent : colors.ink} />
              <Text
                style={{
                  color: mode === "DARK" ? colors.accent : colors.ink,
                  fontWeight: "800",
                  fontSize: 13.5,
                }}
              >
                Escuro
              </Text>
            </Pressable>
            <Pressable
              onPress={() => {
                setMode("LIGHT");
                if (hapticsEnabled) fitraaNative.vibrate("tick");
              }}
              style={[
                styles.modeBtn,
                {
                  backgroundColor: mode === "LIGHT" ? colors.accentSoft : colors.canvas,
                  borderColor: mode === "LIGHT" ? colors.accent : colors.border,
                },
              ]}
            >
              <Sun size={16} color={mode === "LIGHT" ? colors.accent : colors.ink} />
              <Text
                style={{
                  color: mode === "LIGHT" ? colors.accent : colors.ink,
                  fontWeight: "800",
                  fontSize: 13.5,
                }}
              >
                Claro
              </Text>
            </Pressable>
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            COR DE DESTAQUE
          </Text>
          <View style={styles.swatchGrid}>
            {ACCENT_LIST.map((key) => {
              const info = ACCENT_HEX[key];
              const selected = accentColor === key;
              return (
                <Pressable
                  key={key}
                  onPress={() => {
                    setAccentColor(key);
                    if (hapticsEnabled) fitraaNative.vibrate("tick");
                  }}
                  style={[
                    styles.swatchBtn,
                    {
                      backgroundColor: info.hex,
                      borderColor: selected ? colors.ink : colors.border,
                      borderWidth: selected ? 2.5 : 1,
                    },
                  ]}
                >
                  {selected ? <Check size={16} color={info.onAccent} /> : null}
                </Pressable>
              );
            })}
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            TEMAS VISUAIS ({THEME_PRESET_META.length})
          </Text>
          <View style={styles.presetGrid}>
            {THEME_PRESET_META.map((p) => {
              const active = themePreset === p.key;
              return (
                <Pressable
                  key={p.key}
                  onPress={() => {
                    setThemePreset(p.key);
                    setAccentColor(p.accent);
                    if (hapticsEnabled) fitraaNative.vibrate("tick");
                  }}
                  style={[
                    styles.presetChip,
                    {
                      backgroundColor: active ? colors.accentSoft : colors.canvas,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <View style={{ flexDirection: "row", gap: 3 }}>
                    {p.dots.map((hex, i) => (
                      <View
                        key={i}
                        style={{
                          width: 9,
                          height: 9,
                          borderRadius: 5,
                          backgroundColor: hex,
                        }}
                      />
                    ))}
                  </View>
                  <Text
                    style={{
                      color: active ? colors.accent : colors.ink,
                      fontSize: 11.5,
                      fontWeight: "700",
                    }}
                    numberOfLines={1}
                  >
                    {p.label}
                  </Text>
                </Pressable>
              );
            })}
          </View>
        </View>

        {/* TREINO, CRONÔMETRO E SOM */}
        <SectionLabel title="Treino, Cronômetro e Som" />
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            UNIDADE DE CARGA
          </Text>
          <View style={{ flexDirection: "row", gap: 8 }}>
            {(["KG", "LB"] as const).map((u) => {
              const active = weightUnit === u;
              return (
                <Pressable
                  key={u}
                  onPress={() => setWeightUnit(u)}
                  style={[
                    styles.barPill,
                    {
                      backgroundColor: active ? colors.accent : colors.canvas,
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
                    {u}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <View style={styles.toggleRow}>
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontSize: 14.5, fontWeight: "700" }}>
                Alertas sonoros
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                Aviso sonoro ao encerrar o descanso
              </Text>
            </View>
            <Switch
              value={soundEnabled}
              onValueChange={setSoundEnabled}
              trackColor={{ false: colors.border, true: colors.accent }}
              thumbColor="#FFFFFF"
            />
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            PERFIL DE SOM
          </Text>
          <View style={styles.chipWrap}>
            {SOUND_PROFILE_OPTIONS.map((sp) => {
              const active = soundProfile === sp.key;
              return (
                <Pressable
                  key={sp.key}
                  onPress={() => {
                    setSoundProfile(sp.key);
                    fitraaNative.playCue("rest_end", true, sp.key);
                  }}
                  style={[
                    styles.chip,
                    {
                      backgroundColor: active ? colors.accentSoft : colors.canvas,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <Volume2
                    size={12}
                    color={active ? colors.accent : colors.inkMuted}
                  />
                  <Text
                    style={{
                      color: active ? colors.accent : colors.ink,
                      fontSize: 11.5,
                      fontWeight: "700",
                    }}
                  >
                    {sp.label}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <View style={styles.toggleRow}>
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontSize: 14.5, fontWeight: "700" }}>
                Vibração tátil
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                Feedback nas séries e fim do descanso
              </Text>
            </View>
            <Switch
              value={hapticsEnabled}
              onValueChange={setHapticsEnabled}
              trackColor={{ false: colors.border, true: colors.accent }}
              thumbColor="#FFFFFF"
            />
          </View>

          <View style={styles.toggleRow}>
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontSize: 14.5, fontWeight: "700" }}>
                Manter tela acesa
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                Evita apagar a tela durante o cronômetro
              </Text>
            </View>
            <Switch
              value={keepScreenAwake}
              onValueChange={setKeepScreenAwake}
              trackColor={{ false: colors.border, true: colors.accent }}
              thumbColor="#FFFFFF"
            />
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            CONTAGEM DE PREPARO ANTES DA SÉRIE
          </Text>
          <View style={{ flexDirection: "row", gap: 8 }}>
            {([0, 3, 5, 10] as const).map((s) => {
              const active = prepareSeconds === s;
              return (
                <Pressable
                  key={s}
                  onPress={() => setPrepareSeconds(s)}
                  style={[
                    styles.barPill,
                    {
                      backgroundColor: active ? colors.accent : colors.canvas,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <Text
                    style={{
                      color: active ? colors.onAccent : colors.ink,
                      fontWeight: "800",
                      fontSize: 12.5,
                    }}
                  >
                    {s}s
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            DESCANSO PADRÃO
          </Text>
          <View style={{ flexDirection: "row", gap: 8 }}>
            {([60, 90, 120, 180] as const).map((s) => {
              const active = defaultRestSeconds === s;
              return (
                <Pressable
                  key={s}
                  onPress={() => setDefaultRestSeconds(s)}
                  style={[
                    styles.barPill,
                    {
                      backgroundColor: active ? colors.accent : colors.canvas,
                      borderColor: active ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <Text
                    style={{
                      color: active ? colors.onAccent : colors.ink,
                      fontWeight: "800",
                      fontSize: 12.5,
                    }}
                  >
                    {s}s
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            PESO DA BARRA (ANILHAS)
          </Text>
          <View style={{ flexDirection: "row", gap: 8 }}>
            {([10, 15, 20] as const).map((kg) => {
              const active = barbellWeightKg === kg;
              return (
                <Pressable
                  key={kg}
                  onPress={() => setBarbellWeightKg(kg)}
                  style={[
                    styles.barPill,
                    {
                      backgroundColor: active ? colors.accent : colors.canvas,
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
                    {kg} kg
                  </Text>
                </Pressable>
              );
            })}
          </View>
        </View>

        {/* SUPORTE */}
        <SectionLabel title="Suporte Fitraa" />
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
            <Mail size={16} color={colors.accent} />
            <Text style={{ color: colors.inkSecondary, fontSize: 12.5, fontWeight: "600" }}>
              fitraa.suporte.oficial@gmail.com
            </Text>
          </View>
          <TextInput
            value={supportSubject}
            onChangeText={setSupportSubject}
            placeholder="Assunto"
            placeholderTextColor={colors.inkMuted}
            style={[
              styles.input,
              {
                backgroundColor: colors.canvas,
                borderColor: colors.border,
                color: colors.ink,
              },
            ]}
          />
          <TextInput
            value={supportMessage}
            onChangeText={setSupportMessage}
            placeholder="Descreva sua dúvida ou sugestão..."
            placeholderTextColor={colors.inkMuted}
            multiline
            numberOfLines={3}
            style={[
              styles.textArea,
              {
                backgroundColor: colors.canvas,
                borderColor: colors.border,
                color: colors.ink,
              },
            ]}
          />
          <Pressable
            onPress={handleSendSupport}
            disabled={sendingSupport}
            style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
          >
            {sendingSupport ? (
              <ActivityIndicator size="small" color={colors.onAccent} />
            ) : (
              <>
                <Send size={15} color={colors.onAccent} />
                <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                  Enviar para o suporte
                </Text>
              </>
            )}
          </Pressable>

          {tickets.slice(0, 3).map((tk) => (
            <View
              key={tk.id}
              style={[
                styles.ticketRow,
                { backgroundColor: colors.canvas, borderColor: colors.border },
              ]}
            >
              <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                {tk.protocol} · {tk.status}
              </Text>
              <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "700" }}>
                {tk.subject}
              </Text>
            </View>
          ))}
        </View>

        {/* SEGURANÇA, CONTA E ATUALIZAÇÕES */}
        <SectionLabel title="Conta e Segurança" />
        <View
          style={[
            styles.groupedCard,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <SettingsRow
            icon={<Compass size={18} color={colors.accent} />}
            iconBg={colors.accentSoft}
            title="Rever tutorial interativo"
            subtitle="Passo a passo guiado por todas as abas do app"
            onPress={() => {
              router.replace("/(tabs)/today");
              setTimeout(() => startTutorial(true), 220);
            }}
            showDivider
          />
          <SettingsRow
            icon={
              checkingUpdate ? (
                <ActivityIndicator size="small" color={colors.accent} />
              ) : (
                <Download size={18} color={colors.accent} />
              )
            }
            iconBg={colors.accentSoft}
            title="Verificar atualizações"
            subtitle={`Versão instalada: v${getInstalledAppVersion()}`}
            onPress={() => {
              if (!checkingUpdate) void handleCheckUpdate();
            }}
            showDivider
          />
          <View
            style={{
              flexDirection: "row",
              alignItems: "center",
              justifyContent: "space-between",
              paddingHorizontal: 14,
              paddingVertical: 13,
              borderBottomWidth: StyleSheet.hairlineWidth,
              borderBottomColor: colors.border,
              gap: 12,
            }}
          >
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                Consentimento dados de saúde (LGPD)
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 11.5, marginTop: 2 }}>
                {healthConsentActive
                  ? "Ativo · Peso, altura, lesões e sono liberados para sua ficha"
                  : "Revogado · Novos dados sensíveis não são gravados"}
              </Text>
            </View>
            <Switch
              value={healthConsentActive}
              disabled={savingConsent}
              onValueChange={(v) => void handleToggleHealthConsent(v)}
              trackColor={{ false: colors.border, true: colors.accent }}
              thumbColor="#FFFFFF"
            />
          </View>
          <SettingsRow
            icon={<KeyRound size={18} color={colors.ink} />}
            title="Alterar senha"
            subtitle="Atualize sua senha de acesso"
            onPress={() => setPassModalOpen(true)}
            showDivider
          />
          {secEvents.length > 0 ? (
            <SettingsRow
              icon={<Shield size={18} color={colors.ink} />}
              title="Registro de segurança"
              subtitle={`${secEvents.length} evento(s) recentes`}
              onPress={() => setShowSecEvents((v) => !v)}
              showDivider
            />
          ) : null}
          <SettingsRow
            icon={<FileText size={18} color={colors.ink} />}
            title="Termos, LGPD e Aviso de Saúde"
            subtitle="Privacidade, direitos autorais e responsabilidade"
            onPress={() => setLegalModalOpen(true)}
            showDivider
          />
          <SettingsRow
            icon={
              exportingData ? (
                <ActivityIndicator size="small" color={colors.accent} />
              ) : (
                <Download size={18} color={colors.ink} />
              )
            }
            title="Exportar meus dados (LGPD)"
            subtitle="Baixe uma cópia completa dos seus registros"
            onPress={() => {
              if (!exportingData) void handleExportLgpdData();
            }}
            showDivider
          />
          <SettingsRow
            icon={<LogOut size={18} color={colors.ink} />}
            title="Sair de todos os dispositivos"
            subtitle="Encerra sessões ativas em outros aparelhos"
            onPress={() => setLogoutAllConfirm(true)}
            showDivider
          />
          <SettingsRow
            icon={<LogOut size={18} color={colors.ink} />}
            title="Sair desta conta"
            onPress={() => setLogoutConfirm(true)}
            showDivider
          />
          <SettingsRow
            icon={<Trash2 size={18} color={colors.danger} />}
            iconBg={`${colors.danger}1A`}
            title="Excluir minha conta"
            subtitle="Remove permanentemente seus dados (LGPD)"
            destructive
            onPress={() => setDeleteModalOpen(true)}
          />
        </View>

        {showSecEvents && secEvents.length > 0 ? (
          <View
            style={[
              styles.card,
              { backgroundColor: colors.card, borderColor: colors.border },
            ]}
          >
            {secEvents.slice(0, 6).map((ev) => (
              <View
                key={ev.id}
                style={[
                  styles.ticketRow,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "800" }}>
                  {ev.eventType} · {ev.outcome}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                  {ev.createdAt.slice(0, 16).replace("T", " ")}
                  {ev.maskedIp ? ` · ${ev.maskedIp}` : ""}
                </Text>
              </View>
            ))}
          </View>
        ) : null}
      </ScrollView>
      </KeyboardAvoidingView>

      <AppSheetModal
        visible={passModalOpen}
        onClose={() => setPassModalOpen(false)}
        title="Alterar senha"
        centered
      >
        <View style={{ gap: 12 }}>
          <TextInput
            value={curPass}
            onChangeText={setCurPass}
            placeholder="Senha atual"
            placeholderTextColor={colors.inkMuted}
            secureTextEntry
            style={[
              styles.input,
              {
                backgroundColor: colors.canvas,
                borderColor: colors.border,
                color: colors.ink,
              },
            ]}
          />
          <TextInput
            value={newPass}
            onChangeText={setNewPass}
            placeholder="Nova senha (mín. 8 caracteres)"
            placeholderTextColor={colors.inkMuted}
            secureTextEntry
            style={[
              styles.input,
              {
                backgroundColor: colors.canvas,
                borderColor: colors.border,
                color: colors.ink,
              },
            ]}
          />
          <Pressable
            onPress={handleChangePassword}
            disabled={savingPass}
            style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
          >
            {savingPass ? (
              <ActivityIndicator size="small" color={colors.onAccent} />
            ) : (
              <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                Salvar nova senha
              </Text>
            )}
          </Pressable>
        </View>
      </AppSheetModal>

      <ConfirmDialog
        visible={logoutConfirm}
        title="Sair da conta"
        message="Você precisará fazer login novamente para acessar seus treinos."
        confirmLabel="Sair"
        onConfirm={handleLogout}
        onCancel={() => setLogoutConfirm(false)}
      />

      <ConfirmDialog
        visible={logoutAllConfirm}
        title="Encerrar todas as sessões"
        message="Todos os dispositivos conectados serão desconectados imediatamente."
        confirmLabel="Encerrar"
        destructive
        onConfirm={handleLogoutAll}
        onCancel={() => setLogoutAllConfirm(false)}
      />

      <AppSheetModal
        visible={deleteModalOpen}
        onClose={() => setDeleteModalOpen(false)}
        title="Excluir conta definitivamente"
        subtitle="Todos os seus dados serão removidos permanentemente (LGPD Art. 18, VI)"
        centered
      >
        <View style={{ gap: 12 }}>
          <View style={{ flexDirection: "row", gap: 8 }}>
            <Pressable
              onPress={() => setDeleteMode("PASSWORD")}
              style={{
                flex: 1,
                paddingVertical: 9,
                borderRadius: 11,
                borderWidth: 1,
                alignItems: "center",
                backgroundColor:
                  deleteMode === "PASSWORD" ? colors.accentSoft : colors.canvas,
                borderColor:
                  deleteMode === "PASSWORD" ? colors.accent : colors.border,
              }}
            >
              <Text
                style={{
                  color: deleteMode === "PASSWORD" ? colors.accent : colors.inkSecondary,
                  fontSize: 12.5,
                  fontWeight: "800",
                }}
              >
                Com senha
              </Text>
            </Pressable>
            <Pressable
              onPress={() => setDeleteMode("GOOGLE")}
              style={{
                flex: 1,
                paddingVertical: 9,
                borderRadius: 11,
                borderWidth: 1,
                alignItems: "center",
                backgroundColor:
                  deleteMode === "GOOGLE" ? colors.accentSoft : colors.canvas,
                borderColor:
                  deleteMode === "GOOGLE" ? colors.accent : colors.border,
              }}
            >
              <Text
                style={{
                  color: deleteMode === "GOOGLE" ? colors.accent : colors.inkSecondary,
                  fontSize: 12.5,
                  fontWeight: "800",
                }}
              >
                Conta Google
              </Text>
            </Pressable>
          </View>

          {deleteMode === "PASSWORD" ? (
            <TextInput
              value={deletePassword}
              onChangeText={setDeletePassword}
              placeholder="Digite sua senha atual"
              placeholderTextColor={colors.inkMuted}
              secureTextEntry
              style={[
                styles.input,
                {
                  backgroundColor: colors.canvas,
                  borderColor: colors.border,
                  color: colors.ink,
                },
              ]}
            />
          ) : (
            <View style={{ gap: 8 }}>
              <Text style={{ color: colors.inkSecondary, fontSize: 12.5, lineHeight: 18 }}>
                Conta: <Text style={{ color: colors.ink, fontWeight: "800" }}>{user?.email}</Text>.
                {"\n"}Digite <Text style={{ color: colors.danger, fontWeight: "900" }}>EXCLUIR</Text> abaixo para confirmar a eliminação permanente.
              </Text>
              <TextInput
                value={deletePhrase}
                onChangeText={setDeletePhrase}
                placeholder="Digite EXCLUIR"
                placeholderTextColor={colors.inkMuted}
                autoCapitalize="characters"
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
          )}
          <Pressable
            onPress={handleDeleteAccount}
            disabled={deletingAccount}
            style={[styles.primaryBtn, { backgroundColor: colors.danger }]}
          >
            {deletingAccount ? (
              <ActivityIndicator size="small" color="#FFFFFF" />
            ) : (
              <Text style={{ color: "#FFFFFF", fontWeight: "800", fontSize: 14 }}>
                Confirmar exclusão
              </Text>
            )}
          </Pressable>
        </View>
      </AppSheetModal>

      <AppSheetModal
        visible={legalModalOpen}
        onClose={() => setLegalModalOpen(false)}
        title="Termos, LGPD e Aviso de Saúde"
        subtitle="Lei nº 13.709/2018 · Transparência Fitraa"
      >
        <View style={{ gap: 13 }}>
          <View style={{ gap: 4 }}>
            <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
              1. Aviso de Saúde e Responsabilidade
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 12.5, lineHeight: 18.5 }}>
              O Fitraa é uma ferramenta digital de organização e acompanhamento
              educacional de treinos físicos. As sugestões de exercícios, cargas
              e adaptações para regiões sensíveis NÃO constituem diagnóstico
              médico, tratamento fisioterapêutico ou prescrição individualizada
              de saúde, e não substituem avaliação presencial de médico,
              fisioterapeuta ou profissional de educação física habilitado.
              Interrompa imediatamente qualquer exercício se sentir dor aguda,
              tontura ou falta de ar.
            </Text>
          </View>

          <View style={{ gap: 4 }}>
            <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
              2. Privacidade, Operadores e LGPD (Lei nº 13.709/2018)
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 12.5, lineHeight: 18.5 }}>
              Seus dados corporais, lesões e equipamentos são tratados mediante
              consentimento específico e revogável a qualquer momento nesta tela.
              Para hospedagem e segurança, utilizamos operadores criptografados
              (Render, Supabase, Upstash Redis e Google para login/e-mail). Seus
              dados nunca são vendidos nem enviados para anúncios ou IAs externas.
              Stories expiram em 24h e posts do feed em 7 dias com exclusão automática.
            </Text>
          </View>

          <View style={{ gap: 4 }}>
            <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
              3. Decisões Automatizadas, Direitos e Contato (DPO)
            </Text>
            <Text style={{ color: colors.inkSecondary, fontSize: 12.5, lineHeight: 18.5 }}>
              Você pode editar manualmente qualquer treino ou carga sugerida
              (Art. 20), exportar seus dados em JSON (Art. 18, V), revogar
              consentimentos ou excluir definitivamente sua conta aqui.
              A marca, emblema e código do Fitraa são autorais. Encarregado
              de Dados (DPO) e suporte: fitraa.suporte.oficial@gmail.com.
            </Text>
          </View>
        </View>
      </AppSheetModal>

      <AppUpdateModal
        externalUpdate={manualUpdate}
        onDismissExternal={() => setManualUpdate(null)}
      />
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
  },
  iconBtn: {
    width: 40,
    height: 40,
    borderRadius: 20,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  topTitle: { fontSize: 18, fontWeight: "900" },
  scroll: { padding: 16, paddingBottom: 42, gap: 14 },
  banner: { borderRadius: 16, borderWidth: 1, padding: 13 },
  groupedCard: {
    borderRadius: 20,
    borderWidth: 1,
    overflow: "hidden",
  },
  card: { borderRadius: 20, borderWidth: 1, padding: 16, gap: 12 },
  micro: { fontSize: 10.5, fontWeight: "800", letterSpacing: 0.7, marginTop: 2 },
  modeBtn: {
    flex: 1,
    height: 44,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  swatchGrid: { flexDirection: "row", flexWrap: "wrap", gap: 10 },
  swatchBtn: {
    width: 36,
    height: 36,
    borderRadius: 18,
    alignItems: "center",
    justifyContent: "center",
  },
  presetGrid: { flexDirection: "row", flexWrap: "wrap", gap: 8 },
  presetChip: {
    width: "48.4%",
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    paddingHorizontal: 11,
    paddingVertical: 10,
    borderRadius: 13,
    borderWidth: 1,
  },
  chipWrap: { flexDirection: "row", flexWrap: "wrap", gap: 7 },
  chip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 11,
    paddingVertical: 8,
    borderRadius: 12,
    borderWidth: 1,
  },
  toggleRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 12,
    paddingVertical: 2,
  },
  barPill: {
    flex: 1,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  input: {
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    fontSize: 14.5,
  },
  textArea: {
    minHeight: 84,
    borderRadius: 14,
    borderWidth: 1,
    padding: 13,
    fontSize: 14.5,
    textAlignVertical: "top",
  },
  primaryBtn: {
    height: 48,
    borderRadius: 15,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  ticketRow: { borderRadius: 13, borderWidth: 1, padding: 11, gap: 2 },
});
