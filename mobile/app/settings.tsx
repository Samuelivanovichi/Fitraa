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
import {
  ArrowLeft,
  Check,
  Download,
  LogOut,
  Mail,
  Moon,
  Send,
  Shield,
  Sun,
  Trash2,
} from "lucide-react-native";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { AppSheetModal, ConfirmDialog } from "../src/components/AppModal";
import { AppUpdateModal } from "../src/components/AppUpdateModal";
import { profileApi, supportApi } from "../src/lib/endpoints";
import { ACCENT_HEX, ACCENT_LIST } from "../src/lib/format";
import {
  checkForAppUpdate,
  getInstalledAppVersion,
  type AppUpdateInfo,
} from "../src/lib/appUpdater";
import { fitraaNative } from "../src/lib/nativeBridge";
import type { SupportTicketView } from "../src/lib/types";

export default function SettingsScreen() {
  const router = useRouter();
  const { logout } = useAuth();
  const {
    mode,
    accentColor,
    colors,
    soundEnabled,
    hapticsEnabled,
    barbellWeightKg,
    setMode,
    setAccentColor,
    setSoundEnabled,
    setHapticsEnabled,
    setBarbellWeightKg,
  } = useTheme();

  const [tickets, setTickets] = useState<SupportTicketView[]>([]);
  const [supportSubject, setSupportSubject] = useState("");
  const [supportMessage, setSupportMessage] = useState("");
  const [sendingSupport, setSendingSupport] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [logoutConfirm, setLogoutConfirm] = useState(false);
  const [deleteModalOpen, setDeleteModalOpen] = useState(false);
  const [deletePassword, setDeletePassword] = useState("");
  const [deletingAccount, setDeletingAccount] = useState(false);
  const [checkingUpdate, setCheckingUpdate] = useState(false);
  const [manualUpdate, setManualUpdate] = useState<AppUpdateInfo | null>(null);

  const handleCheckUpdate = async () => {
    setCheckingUpdate(true);
    setNotice(null);
    setError(null);
    try {
      const info = await checkForAppUpdate();
      if (info) {
        setManualUpdate(info);
      } else {
        setNotice(`Seu FITRAA (${getInstalledAppVersion()}) ja esta na versao mais recente.`);
      }
    } finally {
      setCheckingUpdate(false);
    }
  };

  useEffect(() => {
    void supportApi
      .listMyTickets()
      .then(setTickets)
      .catch(() => undefined);
  }, []);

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
      setNotice(`Chamado ${ticket.protocol} enviado para fitraa.suporte.oficial@gmail.com.`);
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

        {/* Appearance: Theme + Verified Accent Colors */}
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>APARENCIA</Text>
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

          <Text style={[styles.eyebrow, { color: colors.inkMuted, marginTop: 6 }]}>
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
        </View>

        {/* Workout Preferences */}
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
            TREINO E CRONOMETRO
          </Text>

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

          <View style={styles.toggleRow}>
            <View style={{ flex: 1 }}>
              <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "700" }}>
                Vibracao tatil
              </Text>
              <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                Feedback nas series e cronometro
              </Text>
            </View>
            <Switch
              value={hapticsEnabled}
              onValueChange={setHapticsEnabled}
              trackColor={{ false: colors.border, true: colors.accent }}
              thumbColor="#FFFFFF"
            />
          </View>

          <Text style={[styles.eyebrow, { color: colors.inkMuted, marginTop: 4 }]}>
            PESO DA BARRA (CALCULADORA DE ANILHAS)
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
            Contato direto com fitraa.suporte.oficial@gmail.com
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

        {/* Privacy / Account Session */}
        <View
          style={[
            styles.card,
            { backgroundColor: colors.card, borderColor: colors.border },
          ]}
        >
          <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
            <Shield size={16} color={colors.inkMuted} />
            <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
              CONTA E PRIVACIDADE (LGPD)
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
                <Download size={16} color={colors.accent} />
                <Text style={{ color: colors.accent, fontWeight: "800", fontSize: 14 }}>
                  Verificar atualizacoes
                </Text>
              </>
            )}
          </Pressable>

          <Pressable
            onPress={() => setLogoutConfirm(true)}
            style={[
              styles.secondaryBtn,
              { backgroundColor: colors.surfaceAlt, borderColor: colors.border },
            ]}
          >
            <LogOut size={16} color={colors.ink} />
            <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}>
              Sair da conta
            </Text>
          </Pressable>

          <Pressable
            onPress={() => setDeleteModalOpen(true)}
            style={[
              styles.secondaryBtn,
              { backgroundColor: `${colors.danger}16`, borderColor: `${colors.danger}44` },
            ]}
          >
            <Trash2 size={16} color={colors.danger} />
            <Text style={{ color: colors.danger, fontWeight: "700", fontSize: 14 }}>
              Excluir minha conta
            </Text>
          </Pressable>

          <Text style={{ color: colors.inkMuted, fontSize: 11, textAlign: "center", marginTop: 4 }}>
            FITRAA {getInstalledAppVersion()} · App Nativo
          </Text>
        </View>
      </ScrollView>

      <ConfirmDialog
        visible={logoutConfirm}
        title="Sair da conta"
        message="Voce precisara fazer login novamente para acessar seus treinos."
        confirmLabel="Sair"
        onConfirm={handleLogout}
        onCancel={() => setLogoutConfirm(false)}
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
  scroll: { padding: 16, paddingBottom: 34, gap: 14 },
  banner: { borderRadius: 14, borderWidth: 1, padding: 12 },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 12 },
  eyebrow: { fontSize: 11, fontWeight: "800", letterSpacing: 1 },
  modeBtn: {
    flex: 1,
    height: 44,
    borderRadius: 12,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  swatchGrid: { flexDirection: "row", flexWrap: "wrap", gap: 10 },
  swatchBtn: {
    width: 38,
    height: 38,
    borderRadius: 19,
    alignItems: "center",
    justifyContent: "center",
  },
  toggleRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 12,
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
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    fontSize: 14,
  },
  textArea: {
    minHeight: 84,
    borderRadius: 12,
    borderWidth: 1,
    padding: 12,
    fontSize: 14,
    textAlignVertical: "top",
  },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  secondaryBtn: {
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  ticketRow: { borderRadius: 12, borderWidth: 1, padding: 10, gap: 2 },
});
