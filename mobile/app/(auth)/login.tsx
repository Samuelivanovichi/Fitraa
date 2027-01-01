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
import { ArrowRight, Check, Eye, EyeOff, Lock, Mail, ShieldCheck } from "lucide-react-native";
import Svg, { Path } from "react-native-svg";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { FitraaMark } from "../../src/components/FitraaMark";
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

export default function LoginScreen() {
  const router = useRouter();
  const { login, signInWithGoogleNative } = useAuth();
  const { colors } = useTheme();

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPass, setShowPass] = useState(false);
  const [busy, setBusy] = useState(false);
  const [slowHint, setSlowHint] = useState(false);
  const [googleBusy, setGoogleBusy] = useState(false);
  const [googleConsentOpen, setGoogleConsentOpen] = useState(false);
  const [googleLgpdAccepted, setGoogleLgpdAccepted] = useState(false);
  const [googleHealthAccepted, setGoogleHealthAccepted] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const navigatePostAuth = (onboardingCompleted: boolean) => {
    router.replace(onboardingCompleted ? "/(tabs)/today" : "/onboarding");
  };

  const handleLogin = async () => {
    setError(null);
    const trimmed = email.trim().toLowerCase();
    if (!trimmed || !password) {
      setError("Preencha e-mail e senha para entrar.");
      return;
    }
    setBusy(true);
    setSlowHint(false);
    const slowTimer = setTimeout(() => setSlowHint(true), 4500);
    try {
      const signed = await login({ email: trimmed, password });
      fitraaNative.vibrate("tap");
      navigatePostAuth(signed.onboardingCompleted);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao entrar.");
    } finally {
      clearTimeout(slowTimer);
      setSlowHint(false);
      setBusy(false);
    }
  };

  const handleGoogle = async () => {
    setError(null);
    setGoogleBusy(true);
    try {
      // Existing Google accounts log in seamlessly in 1 tap.
      // Brand-new Google accounts trigger LGPD explicit opt-in modal (Art. 7º I & Art. 11º I).
      const signed = await signInWithGoogleNative(false, false);
      fitraaNative.vibrate("tap");
      navigatePostAuth(signed.onboardingCompleted);
    } catch (err) {
      if (err instanceof Error && err.message === "CANCELLED") {
        return;
      }
      const msg =
        err instanceof Error
          ? err.message
          : "Não foi possível entrar com Google.";
      if (
        msg.toLowerCase().includes("lgpd") ||
        msg.toLowerCase().includes("privacidade")
      ) {
        setGoogleLgpdAccepted(false);
        setGoogleHealthAccepted(false);
        setGoogleConsentOpen(true);
        return;
      }
      setError(msg);
    } finally {
      setGoogleBusy(false);
    }
  };

  const handleConfirmGoogleConsent = async () => {
    if (!googleLgpdAccepted) {
      setError("Marque o aceite da Política de Privacidade (LGPD) para criar sua conta.");
      return;
    }
    setGoogleConsentOpen(false);
    setError(null);
    setGoogleBusy(true);
    try {
      const signed = await signInWithGoogleNative(true, googleHealthAccepted);
      fitraaNative.vibrate("tap");
      navigatePostAuth(signed.onboardingCompleted);
    } catch (err) {
      if (err instanceof Error && err.message === "CANCELLED") {
        return;
      }
      setError(
        err instanceof Error
          ? err.message
          : "Não foi possível criar sua conta com Google."
      );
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
          <View style={styles.brandHeader}>
            <FitraaMark size={44} showWordmark />
          </View>

          <View style={[styles.titleBlock, { borderLeftColor: colors.accent }]}>
            <Text style={[styles.title, { color: colors.ink }]}>
              Entrar na sua conta
            </Text>
            <Text style={[styles.subtitle, { color: colors.inkSecondary }]}>
              Seus treinos, cargas e amigos sincronizados.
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
                E-mail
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
                  textContentType="emailAddress"
                  style={[styles.input, { color: colors.ink }]}
                />
              </View>
            </View>

            <View style={styles.field}>
              <View style={styles.labelRow}>
                <Text style={[styles.label, { color: colors.inkSecondary }]}>
                  Senha
                </Text>
                <Pressable
                  onPress={() => router.push("/(auth)/forgot-password")}
                  hitSlop={8}
                >
                  <Text style={[styles.forgotLink, { color: colors.accent }]}>
                    Esqueci minha senha
                  </Text>
                </Pressable>
              </View>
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
                  placeholder="Sua senha"
                  placeholderTextColor={colors.inkMuted}
                  secureTextEntry={!showPass}
                  textContentType="password"
                  style={[styles.input, { color: colors.ink }]}
                  onSubmitEditing={handleLogin}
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

            <Pressable
              onPress={handleLogin}
              disabled={disabled}
              style={[
                styles.primaryBtn,
                {
                  backgroundColor: colors.accent,
                  opacity: disabled ? 0.6 : 1,
                },
              ]}
            >
              {busy ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <>
                  <Text style={[styles.primaryText, { color: colors.onAccent }]}>
                    Entrar
                  </Text>
                  <ArrowRight size={18} color={colors.onAccent} />
                </>
              )}
            </Pressable>

            {slowHint ? (
              <Text style={[styles.slowHintText, { color: colors.inkMuted }]}>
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
                {googleBusy ? "Conectando Google..." : "Continuar com Google"}
              </Text>
            </Pressable>
          </View>

          <View style={styles.footerRow}>
            <Text style={[styles.footerText, { color: colors.inkSecondary }]}>
              Ainda não tem conta?
            </Text>
            <Pressable
              onPress={() => router.push("/(auth)/register")}
              hitSlop={10}
            >
              <Text style={[styles.footerLink, { color: colors.accent }]}>
                Criar conta
              </Text>
            </Pressable>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>

      {/* Modal de consentimento LGPD para contas novas via Google */}
      <AppSheetModal
        visible={googleConsentOpen}
        onClose={() => setGoogleConsentOpen(false)}
        title="Privacidade e LGPD"
        subtitle="Primeiro acesso com esta conta Google"
      >
        <View style={{ gap: 14 }}>
          <View
            style={{
              flexDirection: "row",
              alignItems: "center",
              gap: 8,
              padding: 12,
              borderRadius: 12,
              backgroundColor: colors.surfaceAlt,
              borderWidth: 1,
              borderColor: colors.border,
            }}
          >
            <ShieldCheck size={18} color={colors.accent} />
            <Text
              style={{
                flex: 1,
                color: colors.inkSecondary,
                fontSize: 12.5,
                lineHeight: 18,
              }}
            >
              Antes de criar sua conta no Fitraa, confirme seus termos de
              privacidade conforme a Lei nº 13.709/2018 (LGPD).
            </Text>
          </View>

          <Pressable
            onPress={() => setGoogleLgpdAccepted((v) => !v)}
            style={{ flexDirection: "row", alignItems: "flex-start", gap: 10 }}
          >
            <View
              style={{
                width: 22,
                height: 22,
                borderRadius: 6,
                borderWidth: 1.5,
                borderColor: googleLgpdAccepted ? colors.accent : colors.border,
                backgroundColor: googleLgpdAccepted
                  ? colors.accent
                  : colors.canvas,
                alignItems: "center",
                justifyContent: "center",
                marginTop: 1,
              }}
            >
              {googleLgpdAccepted ? (
                <Check size={14} color={colors.onAccent} strokeWidth={3} />
              ) : null}
            </View>
            <Text
              style={{
                flex: 1,
                color: colors.ink,
                fontSize: 13,
                lineHeight: 19,
                fontWeight: "600",
              }}
            >
              Li e aceito a Política de Privacidade e os Termos de Uso do Fitraa
              (obrigatório · LGPD Art. 7º I).
            </Text>
          </Pressable>

          <Pressable
            onPress={() => setGoogleHealthAccepted((v) => !v)}
            style={{ flexDirection: "row", alignItems: "flex-start", gap: 10 }}
          >
            <View
              style={{
                width: 22,
                height: 22,
                borderRadius: 6,
                borderWidth: 1.5,
                borderColor: googleHealthAccepted
                  ? colors.accent
                  : colors.border,
                backgroundColor: googleHealthAccepted
                  ? colors.accent
                  : colors.canvas,
                alignItems: "center",
                justifyContent: "center",
                marginTop: 1,
              }}
            >
              {googleHealthAccepted ? (
                <Check size={14} color={colors.onAccent} strokeWidth={3} />
              ) : null}
            </View>
            <Text
              style={{
                flex: 1,
                color: colors.inkSecondary,
                fontSize: 12.5,
                lineHeight: 18,
              }}
            >
              Autorizo o uso dos meus dados de saúde e biometria (peso, altura,
              lesões e sono) para adaptar meus treinos (opcional · LGPD Art. 11º
              I — revogável a qualquer momento em Configurações).
            </Text>
          </Pressable>

          <Pressable
            onPress={handleConfirmGoogleConsent}
            disabled={!googleLgpdAccepted || googleBusy}
            style={[
              styles.primaryBtn,
              {
                backgroundColor: googleLgpdAccepted
                  ? colors.accent
                  : colors.surfaceAlt,
                opacity: googleBusy ? 0.65 : 1,
              },
            ]}
          >
            <Text
              style={[
                styles.primaryText,
                {
                  color: googleLgpdAccepted ? colors.onAccent : colors.inkMuted,
                },
              ]}
            >
              Aceitar e continuar com Google
            </Text>
          </Pressable>
        </View>
      </AppSheetModal>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  scroll: {
    flexGrow: 1,
    justifyContent: "center",
    paddingHorizontal: 20,
    paddingVertical: 28,
  },
  brandHeader: {
    marginBottom: 28,
  },
  titleBlock: {
    borderLeftWidth: 3,
    paddingLeft: 14,
    marginBottom: 22,
  },
  eyebrow: {
    fontSize: 11,
    fontWeight: "800",
    letterSpacing: 1.6,
  },
  title: {
    fontSize: 28,
    fontWeight: "900",
    marginTop: 4,
  },
  subtitle: {
    fontSize: 14,
    marginTop: 6,
  },
  card: {
    borderRadius: 22,
    borderWidth: 1,
    padding: 20,
    gap: 16,
  },
  errorBox: {
    borderWidth: 1,
    borderRadius: 12,
    padding: 12,
  },
  errorText: {
    fontSize: 13,
    fontWeight: "600",
    lineHeight: 18,
  },
  googleBtn: {
    height: 50,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 10,
  },
  googleText: {
    fontSize: 15,
    fontWeight: "700",
  },
  dividerRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  dividerLine: {
    flex: 1,
    height: 1,
  },
  dividerLabel: {
    fontSize: 11,
    fontWeight: "700",
    textTransform: "uppercase",
    letterSpacing: 1,
  },
  field: {
    gap: 6,
  },
  labelRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  label: {
    fontSize: 11,
    fontWeight: "800",
    letterSpacing: 1.1,
  },
  forgotLink: {
    fontSize: 12,
    fontWeight: "700",
  },
  inputWrap: {
    height: 50,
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
    fontWeight: "500",
  },
  primaryBtn: {
    height: 52,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    marginTop: 4,
  },
  primaryText: {
    fontSize: 15,
    fontWeight: "800",
  },
  slowHintText: {
    fontSize: 12,
    textAlign: "center",
    fontWeight: "600",
  },
  footerRow: {
    flexDirection: "row",
    justifyContent: "center",
    alignItems: "center",
    gap: 6,
    marginTop: 24,
  },
  footerText: {
    fontSize: 14,
  },
  footerLink: {
    fontSize: 14,
    fontWeight: "800",
  },
});
