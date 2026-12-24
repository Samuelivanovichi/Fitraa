import React, { useEffect, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useRouter } from "expo-router";
import * as FileSystem from "expo-file-system";
import * as Sharing from "expo-sharing";
import {
  ArrowLeft,
  Check,
  Download,
  FileDown,
  KeyRound,
  LogOut,
  Mail,
  Moon,
  Send,
  Shield,
  Sun,
  Trash2,
  Volume2,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { AppSheetModal, ConfirmDialog } from "../src/components/AppModal";
import { AppUpdateModal } from "../src/components/AppUpdateModal";
import { authApi, profileApi, supportApi } from "../src/lib/endpoints";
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
  const { logout } = useAuth();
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

  useEffect(() => {
    void supportApi.listMyTickets().then(setTickets).catch(() => undefined);
    void profileApi.getSecurityEvents().then(setSecEvents).catch(() => undefined);
  }, []);

  const handleCheckUpdate = async () => {
    setCheckingUpdate(true);
    setNotice(null);
    setError(null);
    try {
      const info = await checkForAppUpdate();
      if (info) setManualUpdate(info);
      else
        setNotice(
          `Seu FITRAA (${getInstalledAppVersion()}) ja esta na versao mais recente.`
        );
    } finally {
      setCheckingUpdate(false);
    }
  };

  const handleExportLgpd = async () => {
    setError(null);
    try {
      const data = await profileApi.exportData();
      const path = `${FileSystem.cacheDirectory}fitraa_meus_dados_lgpd.json`;
      await FileSystem.writeAsStringAsync(path, JSON.stringify(data, null, 2));
      if (await Sharing.isAvailableAsync()) {
        await Sharing.shareAsync(path, { mimeType: "application/json" });
      }
      setNotice("Arquivo JSON exportado conforme a LGPD.");
    } catch {
      setError("Nao foi possivel exportar seus dados agora.");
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
        category: "APP_MOBILE",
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
    await authApi.logoutAll();
    router.replace("/(auth)/login");
  };

  const handleDeleteAccount = async () => {
    if (!deletePassword) return;
    setDeletingAccount(true);
    setError(null);
    try {
      await profileApi.deleteAccount(deletePassword);
      setDeleteModalOpen(false);
      router.replace("/(auth)/login");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Senha incorreta.");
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
          <ArrowLeft size={18} color={colors.ink} />
        </Pressable>
        <Text style={[styles.topTitle, { color: colors.ink }]}>
          Configuracoes do app
        </Text>
        <View style={{ width: 40 }} />
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        keyboardShouldPersistTaps="handled"
      >
        {notice ? (
          <View
            style={[
              styles.banner,
              { backgroundColor: `${colors.success}18`, borderColor: `${colors.success}55` },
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
              { backgroundColor: `${colors.danger}18`, borderColor: `${colors.danger}55` },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}>
              {error}
            </Text>
          </View>
        ) : null}

        {/* Appearance: Mode + 14 Presets + 11 Verified Accents */}
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <Text style={[styles.eyebrow, { color: colors.accent }]}>APARENCIA</Text>
          <View style={{ flexDirection: "row", gap: 8 }}>
            <Pressable
              onPress={() => setMode("DARK")}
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
                  fontSize: 13,
                }}
              >
                Escuro
              </Text>
            </Pressable>
            <Pressable
              onPress={() => setMode("LIGHT")}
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
                  fontSize: 13,
                }}
              >
                Claro
              </Text>
            </Pressable>
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            COR DE DESTAQUE (11 CORES)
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
                    fitraaNative.vibrate("tick");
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
                    fitraaNative.vibrate("tick");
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
                      fontSize: 11,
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

        {/* Training, Timer & Sound Preferences */}
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <Text style={[styles.eyebrow, { color: colors.accent }]}>
            TREINO, CRONOMETRO E SOM
          </Text>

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
                  <Text style={{ color: active ? colors.onAccent : colors.ink, fontWeight: "800" }}>
                    {u}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <View style={styles.toggleRow}>
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                Alertas sonoros
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                Bipe nativo ao encerrar descanso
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
                    fitraaNative.playCue("rest_end", true);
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
                      fontSize: 11,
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
              <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                Vibracao tatil
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                Feedback nas series e fim do descanso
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
              <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                Manter tela acesa
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                Evita apagar a tela durante o cronometro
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
            CONTAGEM DE PREPARO ANTES DA SERIE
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
                  <Text style={{ color: active ? colors.onAccent : colors.ink, fontWeight: "800", fontSize: 12 }}>
                    {s}s
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Text style={[styles.micro, { color: colors.inkMuted }]}>
            DESCANSO PADRAO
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
                  <Text style={{ color: active ? colors.onAccent : colors.ink, fontWeight: "800", fontSize: 12 }}>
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
                  <Text style={{ color: active ? colors.onAccent : colors.ink, fontWeight: "800" }}>
                    {kg} kg
                  </Text>
                </Pressable>
              );
            })}
          </View>
        </View>

        {/* Direct Support Channel */}
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
            <Mail size={16} color={colors.accent} />
            <Text style={[styles.eyebrow, { color: colors.ink }]}>
              SUPORTE FITRAA
            </Text>
          </View>
          <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
            Canal oficial: fitraa.suporte.oficial@gmail.com
          </Text>
          <TextInput
            value={supportSubject}
            onChangeText={setSupportSubject}
            placeholder="Assunto"
            placeholderTextColor={colors.inkMuted}
            style={[
              styles.input,
              { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
            ]}
          />
          <TextInput
            value={supportMessage}
            onChangeText={setSupportMessage}
            placeholder="Descreva sua duvida ou sugestao..."
            placeholderTextColor={colors.inkMuted}
            multiline
            numberOfLines={3}
            style={[
              styles.textArea,
              { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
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

        {/* Security, LGPD & App Updates */}
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
            <Shield size={16} color={colors.accent} />
            <Text style={[styles.eyebrow, { color: colors.ink }]}>
              SEGURANCA, LGPD E ATUALIZACOES
            </Text>
          </View>

          <Pressable
            onPress={handleCheckUpdate}
            disabled={checkingUpdate}
            style={[
              styles.secondaryBtn,
              { backgroundColor: colors.accentSoft, borderColor: colors.accent },
            ]}
          >
            {checkingUpdate ? (
              <ActivityIndicator size="small" color={colors.accent} />
            ) : (
              <>
                <Download size={15} color={colors.accent} />
                <Text style={{ color: colors.accent, fontWeight: "800", fontSize: 14 }}>
                  Verificar atualizacoes do app
                </Text>
              </>
            )}
          </Pressable>

          <Pressable
            onPress={() => setPassModalOpen(true)}
            style={[
              styles.secondaryBtn,
              { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
            ]}
          >
            <KeyRound size={15} color={colors.ink} />
            <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}>
              Alterar senha
            </Text>
          </Pressable>

          <Pressable
            onPress={handleExportLgpd}
            style={[
              styles.secondaryBtn,
              { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
            ]}
          >
            <FileDown size={15} color={colors.ink} />
            <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}>
              Exportar meus dados (LGPD)
            </Text>
          </Pressable>

          {secEvents.length > 0 ? (
            <>
              <Pressable
                onPress={() => setShowSecEvents((v) => !v)}
                style={{ paddingVertical: 4 }}
              >
                <Text style={{ color: colors.accent, fontSize: 12, fontWeight: "800" }}>
                  {showSecEvents
                    ? "Ocultar registro de acessos"
                    : `Ver registro de seguranca (${secEvents.length})`}
                </Text>
              </Pressable>
              {showSecEvents
                ? secEvents.slice(0, 6).map((ev) => (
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
                  ))
                : null}
            </>
          ) : null}

          <Pressable
            onPress={() => setLogoutAllConfirm(true)}
            style={[
              styles.secondaryBtn,
              { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
            ]}
          >
            <LogOut size={15} color={colors.ink} />
            <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}>
              Sair de todos os dispositivos
            </Text>
          </Pressable>

          <Pressable
            onPress={() => setLogoutConfirm(true)}
            style={[
              styles.secondaryBtn,
              { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
            ]}
          >
            <LogOut size={15} color={colors.ink} />
            <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}>
              Sair desta conta
            </Text>
          </Pressable>

          <Pressable
            onPress={() => setDeleteModalOpen(true)}
            style={[
              styles.secondaryBtn,
              { backgroundColor: `${colors.danger}16`, borderColor: `${colors.danger}44` },
            ]}
          >
            <Trash2 size={15} color={colors.danger} />
            <Text style={{ color: colors.danger, fontWeight: "700", fontSize: 14 }}>
              Excluir minha conta
            </Text>
          </Pressable>

          <Text style={{ color: colors.inkMuted, fontSize: 11, textAlign: "center", marginTop: 4 }}>
            FITRAA {getInstalledAppVersion()} · App Nativo
          </Text>
        </View>
      </ScrollView>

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
              { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
            ]}
          />
          <TextInput
            value={newPass}
            onChangeText={setNewPass}
            placeholder="Nova senha (min. 8 caracteres)"
            placeholderTextColor={colors.inkMuted}
            secureTextEntry
            style={[
              styles.input,
              { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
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
        message="Voce precisara fazer login novamente para acessar seus treinos."
        confirmLabel="Sair"
        onConfirm={handleLogout}
        onCancel={() => setLogoutConfirm(false)}
      />

      <ConfirmDialog
        visible={logoutAllConfirm}
        title="Encerrar todas as sessoes"
        message="Todos os dispositivos conectados serao desconectados imediatamente."
        confirmLabel="Encerrar"
        destructive
        onConfirm={handleLogoutAll}
        onCancel={() => setLogoutAllConfirm(false)}
      />

      <AppSheetModal
        visible={deleteModalOpen}
        onClose={() => setDeleteModalOpen(false)}
        title="Excluir conta definitivamente"
        subtitle="Todos os seus dados serao removidos conforme a LGPD"
        centered
      >
        <View style={{ gap: 12 }}>
          <TextInput
            value={deletePassword}
            onChangeText={setDeletePassword}
            placeholder="Digite sua senha atual"
            placeholderTextColor={colors.inkMuted}
            secureTextEntry
            style={[
              styles.input,
              { backgroundColor: colors.canvas, borderColor: colors.border, color: colors.ink },
            ]}
          />
          <Pressable
            onPress={handleDeleteAccount}
            disabled={deletingAccount}
            style={[styles.primaryBtn, { backgroundColor: colors.danger }]}
          >
            {deletingAccount ? (
              <ActivityIndicator size="small" color="#FFFFFF" />
            ) : (
              <Text style={{ color: "#FFFFFF", fontWeight: "800", fontSize: 14 }}>
                Confirmar exclusao
              </Text>
            )}
          </Pressable>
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
    paddingHorizontal: 16,
    paddingVertical: 12,
    borderBottomWidth: 1,
  },
  iconBtn: {
    width: 40,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  topTitle: { fontSize: 17, fontWeight: "900" },
  scroll: { padding: 16, paddingBottom: 36, gap: 14 },
  banner: { borderRadius: 14, borderWidth: 1, padding: 12 },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 11 },
  eyebrow: { fontSize: 11, fontWeight: "800", letterSpacing: 1 },
  micro: { fontSize: 10, fontWeight: "800", letterSpacing: 0.9, marginTop: 2 },
  modeBtn: {
    flex: 1,
    height: 42,
    borderRadius: 12,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  swatchGrid: { flexDirection: "row", flexWrap: "wrap", gap: 9 },
  swatchBtn: {
    width: 36,
    height: 36,
    borderRadius: 18,
    alignItems: "center",
    justifyContent: "center",
  },
  presetGrid: { flexDirection: "row", flexWrap: "wrap", gap: 7 },
  presetChip: {
    width: "48.5%",
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    paddingHorizontal: 10,
    paddingVertical: 9,
    borderRadius: 11,
    borderWidth: 1,
  },
  chipWrap: { flexDirection: "row", flexWrap: "wrap", gap: 7 },
  chip: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 10,
    paddingVertical: 8,
    borderRadius: 10,
    borderWidth: 1,
  },
  toggleRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 12,
  },
  barPill: {
    flex: 1,
    height: 38,
    borderRadius: 10,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  input: {
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 14,
  },
  textArea: {
    minHeight: 82,
    borderRadius: 12,
    borderWidth: 1,
    padding: 12,
    fontSize: 14,
    textAlignVertical: "top",
  },
  primaryBtn: {
    height: 46,
    borderRadius: 13,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  secondaryBtn: {
    height: 44,
    borderRadius: 13,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  ticketRow: { borderRadius: 12, borderWidth: 1, padding: 10, gap: 2 },
});
