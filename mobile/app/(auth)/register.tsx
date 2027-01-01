import React, { useState } from "react";
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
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
  ArrowRight,
  Check,
  Eye,
  EyeOff,
  Lock,
  Mail,
  ShieldCheck,
  User,
} from "lucide-react-native";
import Svg, { Path } from "react-native-svg";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { AppSheetModal } from "../../src/components/AppModal";
import { fitraaNative } from "../../src/lib/nativeBridge";

function GoogleLogoSvg() {
  return (
    <Svg width={20} height={20} viewBox="0 0 24 24">
      <Path
        fill="#4285F4"
        d="M23.745 12.27c0-.79-.07-1.54-.19-2.27h-11.3v4.51h6.47c-.29 1.48-1.14 2.73-2.4 3.58v3h3.86c2.26-2.09 3.56-5.17 3.56-8.82z"
      />
      <Path
        fill="#34A853"
        d="M12.255 24c3.24 0 5.95-1.08 7.93-2.91l-3.86-3c-1.08.72-2.45 1.16-4.07 1.16-3.13 0-5.78-2.11-6.73-4.96h-3.98v3.09C3.515 21.3 7.565 24 12.255 24z"
      />
      <Path
        fill="#FBBC05"
        d="M5.525 14.29c-.25-.72-.38-1.49-.38-2.29s.14-1.57.38-2.29V6.62h-3.98a11.86 11.86 0 000 10.76l3.98-3.09z"
      />
      <Path
        fill="#EA4335"
        d="M12.255 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C18.205 1.19 15.495 0 12.255 0c-4.69 0-8.74 2.7-10.71 6.62l3.98 3.09c.95-2.85 3.6-4.96 6.73-4.96z"
      />
    </Svg>
  );
}

export default function RegisterScreen() {
  const router = useRouter();
  const { register, signInWithGoogleNative } = useAuth();
  const { colors } = useTheme();

  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPass, setShowPass] = useState(false);
  const [lgpdAccepted, setLgpdAccepted] = useState(false);
  const [healthConsentAccepted, setHealthConsentAccepted] = useState(false);
  const [lgpdModalOpen, setLgpdModalOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [slowHint, setSlowHint] = useState(false);
  const [googleBusy, setGoogleBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleRegister = async () => {
    setError(null);
    if (fullName.trim().length < 2) {
      setError("Informe seu nome completo.");
      return;
    }
    if (!email.trim().includes("@")) {
      setError("Informe um e-mail valido.");
      return;
    }
    if (password.length < 8) {
      setError("A senha precisa ter pelo menos 8 caracteres.");
      return;
    }
    if (password !== confirmPassword) {
      setError("As senhas não coincidem.");
      return;
    }
    if (!lgpdAccepted) {
      setError("Aceite a Política de Privacidade (LGPD) para criar sua conta.");
      return;
    }

    setBusy(true);
    setSlowHint(false);
    const slowTimer = setTimeout(() => setSlowHint(true), 4500);
    try {
      await register({
        fullName: fullName.trim(),
        email: email.trim().toLowerCase(),
        password,
        lgpdConsentAccepted: true,
        healthDataConsentAccepted: healthConsentAccepted,
      });
      fitraaNative.vibrate("tap");
      router.replace("/onboarding");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao criar conta.");
    } finally {
      clearTimeout(slowTimer);
      setSlowHint(false);
      setBusy(false);
    }
  };

  const handleGoogle = async () => {
    setError(null);
    if (!lgpdAccepted) {
      setError("Marque o aceite da Política de Privacidade (LGPD) antes de continuar com Google.");
      return;
    }
    setGoogleBusy(true);
    try {
      const signed = await signInWithGoogleNative(true, healthConsentAccepted);
      fitraaNative.vibrate("tap");
      router.replace(signed.onboardingCompleted ? "/(tabs)/today" : "/onboarding");
    } catch (err) {
      if (err instanceof Error && err.message === "CANCELLED") return;
      setError(err instanceof Error ? err.message : "Erro ao entrar com Google.");
    } finally {
      setGoogleBusy(false);
    }
  };

  const disabled = busy || googleBusy;

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === "ios" ? "padding" : undefined}
      >
        <ScrollView
          contentContainerStyle={styles.scroll}
          keyboardShouldPersistTaps="handled"
          showsVerticalScrollIndicator={false}
        >
          <Pressable
            onPress={() => router.back()}
            style={[
              styles.backBtn,
              { backgroundColor: colors.surface, borderColor: colors.border },
            ]}
          >
            <ArrowLeft size={18} color={colors.ink} />
          </Pressable>

          <View style={[styles.titleBlock, { borderLeftColor: colors.accent }]}>
            <Text style={[styles.title, { color: colors.ink }]}>
              Criar conta Fitraa
            </Text>
            <Text style={[styles.subtitle, { color: colors.inkSecondary }]}>
              Leva menos de 1 minuto.
            </Text>
          </View>

          <View
            style={[
              styles.card,
              { backgroundColor: colors.card, borderColor: colors.border },
            ]}
          >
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
                <Text style={[styles.errorText, { color: colors.danger }]}>
                  {error}
                </Text>
              </View>
            ) : null}

            <View style={styles.field}>
              <Text style={[styles.label, { color: colors.inkSecondary }]}>
                NOME COMPLETO
              </Text>
              <View
                style={[
                  styles.inputWrap,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <User size={16} color={colors.inkMuted} />
                <TextInput
                  value={fullName}
                  onChangeText={setFullName}
                  placeholder="Seu nome"
                  placeholderTextColor={colors.inkMuted}
                  autoCapitalize="words"
                  style={[styles.input, { color: colors.ink }]}
                />
              </View>
            </View>

            <View style={styles.field}>
              <Text style={[styles.label, { color: colors.inkSecondary }]}>
                E-MAIL
              </Text>
              <View
                style={[
                  styles.inputWrap,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Mail size={16} color={colors.inkMuted} />
                <TextInput
                  value={email}
                  onChangeText={setEmail}
                  placeholder="seu@email.com"
                  placeholderTextColor={colors.inkMuted}
                  autoCapitalize="none"
                  autoCorrect={false}
                  keyboardType="email-address"
                  style={[styles.input, { color: colors.ink }]}
                />
              </View>
            </View>

            <View style={styles.field}>
              <Text style={[styles.label, { color: colors.inkSecondary }]}>
                SENHA (MIN. 8 CARACTERES)
              </Text>
              <View
                style={[
                  styles.inputWrap,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Lock size={16} color={colors.inkMuted} />
                <TextInput
                  value={password}
                  onChangeText={setPassword}
                  placeholder="Crie uma senha forte"
                  placeholderTextColor={colors.inkMuted}
                  secureTextEntry={!showPass}
                  style={[styles.input, { color: colors.ink }]}
                />
                <Pressable onPress={() => setShowPass((v) => !v)} hitSlop={10}>
                  {showPass ? (
                    <EyeOff size={18} color={colors.inkMuted} />
                  ) : (
                    <Eye size={18} color={colors.inkMuted} />
                  )}
                </Pressable>
              </View>
            </View>

            <View style={styles.field}>
              <Text style={[styles.label, { color: colors.inkSecondary }]}>
                CONFIRMAR SENHA
              </Text>
              <View
                style={[
                  styles.inputWrap,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Lock size={16} color={colors.inkMuted} />
                <TextInput
                  value={confirmPassword}
                  onChangeText={setConfirmPassword}
                  placeholder="Repita a senha"
                  placeholderTextColor={colors.inkMuted}
                  secureTextEntry={!showPass}
                  style={[styles.input, { color: colors.ink }]}
                />
              </View>
            </View>

            {/* LGPD Art. 7º/8º: Consentimento separado obrigatório da Política de Privacidade */}
            <Pressable
              onPress={() => setLgpdAccepted((v) => !v)}
              style={[
                styles.consentBox,
                {
                  backgroundColor: colors.canvas,
                  borderColor: lgpdAccepted ? colors.accent : colors.border,
                },
              ]}
            >
              <View
                style={[
                  styles.checkbox,
                  {
                    backgroundColor: lgpdAccepted ? colors.accent : "transparent",
                    borderColor: lgpdAccepted ? colors.accent : colors.inkMuted,
                  },
                ]}
              >
                {lgpdAccepted ? <Check size={14} color={colors.onAccent} /> : null}
              </View>
              <View style={{ flex: 1 }}>
                <Text style={[styles.consentText, { color: colors.inkSecondary }]}>
                  Li e concordo com a{" "}
                  <Text
                    onPress={() => setLgpdModalOpen(true)}
                    style={{ color: colors.accent, fontWeight: "700" }}
                  >
                    Política de Privacidade e Termos (LGPD)
                  </Text>{" "}
                  (obrigatório).
                </Text>
              </View>
            </Pressable>

            {/* LGPD Art. 11º I: Consentimento específico e destacado para dados sensíveis de saúde */}
            <Pressable
              onPress={() => setHealthConsentAccepted((v) => !v)}
              style={[
                styles.consentBox,
                {
                  backgroundColor: colors.canvas,
                  borderColor: healthConsentAccepted ? colors.accent : colors.border,
                },
              ]}
            >
              <View
                style={[
                  styles.checkbox,
                  {
                    backgroundColor: healthConsentAccepted ? colors.accent : "transparent",
                    borderColor: healthConsentAccepted ? colors.accent : colors.inkMuted,
                  },
                ]}
              >
                {healthConsentAccepted ? <Check size={14} color={colors.onAccent} /> : null}
              </View>
              <View style={{ flex: 1 }}>
                <Text style={[styles.consentText, { color: colors.inkSecondary }]}>
                  <Text style={{ color: colors.ink, fontWeight: "700" }}>
                    Dados de saúde (opcional):{" "}
                  </Text>
                  autorizo o uso de peso, altura, lesões e sono para personalizar cargas e cuidados nos treinos. Pode revogar quando quiser em Configurações.
                </Text>
              </View>
            </Pressable>

            <Pressable
              onPress={handleRegister}
              disabled={disabled}
              style={[
                styles.primaryBtn,
                { backgroundColor: colors.accent, opacity: disabled ? 0.6 : 1 },
              ]}
            >
              {busy ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <>
                  <Text style={[styles.primaryText, { color: colors.onAccent }]}>
                    Criar conta
                  </Text>
                  <ArrowRight size={18} color={colors.onAccent} />
                </>
              )}
            </Pressable>

            {slowHint ? (
              <Text
                style={{
                  color: colors.inkMuted,
                  fontSize: 12,
                  textAlign: "center",
                  fontWeight: "600",
                }}
              >
                Iniciando servidor, aguarde alguns segundos...
              </Text>
            ) : null}

            <View style={styles.dividerRow}>
              <View style={[styles.dividerLine, { backgroundColor: colors.border }]} />
              <Text style={[styles.dividerLabel, { color: colors.inkMuted }]}>
                ou
              </Text>
              <View style={[styles.dividerLine, { backgroundColor: colors.border }]} />
            </View>

            <Pressable
              onPress={handleGoogle}
              disabled={disabled}
              style={[
                styles.googleBtn,
                {
                  backgroundColor: colors.mode === "DARK" ? "#FFFFFF" : "#09090B",
                  opacity: disabled ? 0.6 : 1,
                },
              ]}
            >
              {googleBusy ? (
                <ActivityIndicator
                  size="small"
                  color={colors.mode === "DARK" ? "#09090B" : "#FFFFFF"}
                />
              ) : (
                <GoogleLogoSvg />
              )}
              <Text
                style={[
                  styles.googleText,
                  { color: colors.mode === "DARK" ? "#09090B" : "#FFFFFF" },
                ]}
              >
                Cadastrar com Google
              </Text>
            </Pressable>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>

      <AppSheetModal
        visible={lgpdModalOpen}
        onClose={() => setLgpdModalOpen(false)}
        title="Privacidade e LGPD"
        subtitle="Lei 13.709/2018"
      >
        <View style={{ gap: 12 }}>
          <View style={styles.lgpdHeader}>
            <ShieldCheck size={20} color={colors.accent} />
            <Text style={[styles.lgpdHeading, { color: colors.ink }]}>
              Seus dados são somente seus
            </Text>
          </View>
          <Text style={[styles.lgpdBody, { color: colors.inkSecondary }]}>
            O Fitraa coleta peso, altura, idade, sexo e lesões exclusivamente para estruturar treinos, cargas e cuidados articulares. As sugestões têm caráter educacional e não substituem médico, fisioterapeuta, nutricionista ou profissional de educação física.
          </Text>
          <Text style={[styles.lgpdBody, { color: colors.inkSecondary }]}>
            Seu e-mail e dados de saúde nunca aparecem para outros usuários. Na aba Amigos, é estritamente proibido publicar conteúdo sexual, violento, ofensivo ou obsceno — contamos com filtro automático e denúncia direta ao suporte.
          </Text>
          <Text style={[styles.lgpdBody, { color: colors.inkSecondary }]}>
            Uso destinado a maiores de 18 anos (ou adolescentes com autorização dos responsáveis legais, conforme Art. 14 da LGPD). Você pode exportar seus dados ou excluir sua conta definitivamente a qualquer momento em Configurações.
          </Text>
        </View>
      </AppSheetModal>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  scroll: {
    flexGrow: 1,
    paddingHorizontal: 20,
    paddingVertical: 18,
  },
  backBtn: {
    width: 40,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
    marginBottom: 18,
  },
  titleBlock: {
    borderLeftWidth: 3,
    paddingLeft: 14,
    marginBottom: 20,
  },
  eyebrow: {
    fontSize: 11,
    fontWeight: "800",
    letterSpacing: 1.6,
  },
  title: {
    fontSize: 26,
    fontWeight: "900",
    marginTop: 4,
  },
  subtitle: {
    fontSize: 14,
    marginTop: 4,
  },
  card: {
    borderRadius: 22,
    borderWidth: 1,
    padding: 18,
    gap: 14,
  },
  errorBox: {
    borderWidth: 1,
    borderRadius: 12,
    padding: 12,
  },
  errorText: {
    fontSize: 13,
    fontWeight: "600",
  },
  field: { gap: 6 },
  label: {
    fontSize: 11,
    fontWeight: "800",
    letterSpacing: 1,
  },
  inputWrap: {
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  input: {
    flex: 1,
    fontSize: 15,
  },
  consentBox: {
    flexDirection: "row",
    alignItems: "flex-start",
    gap: 12,
    padding: 12,
    borderRadius: 14,
    borderWidth: 1,
  },
  checkbox: {
    width: 22,
    height: 22,
    borderRadius: 6,
    borderWidth: 1.5,
    alignItems: "center",
    justifyContent: "center",
    marginTop: 1,
  },
  consentText: {
    fontSize: 12,
    lineHeight: 18,
  },
  primaryBtn: {
    height: 50,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  primaryText: {
    fontSize: 15,
    fontWeight: "800",
  },
  dividerRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  dividerLine: { flex: 1, height: 1 },
  dividerLabel: { fontSize: 11, fontWeight: "700", textTransform: "uppercase" },
  googleBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 10,
  },
  googleText: { fontSize: 14, fontWeight: "700" },
  lgpdHeader: { flexDirection: "row", alignItems: "center", gap: 8 },
  lgpdHeading: { fontSize: 15, fontWeight: "800" },
  lgpdBody: { fontSize: 13, lineHeight: 20 },
});
