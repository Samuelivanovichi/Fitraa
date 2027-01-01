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
import { ArrowLeft, CheckCircle2, Mail } from "lucide-react-native";
import { authApi } from "../../src/lib/endpoints";
import { useTheme } from "../../src/contexts/ThemeContext";

export default function ForgotPasswordScreen() {
  const router = useRouter();
  const { colors } = useTheme();
  const [email, setEmail] = useState("");
  const [busy, setBusy] = useState(false);
  const [sentMessage, setSentMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const handleSend = async () => {
    setError(null);
    if (!email.trim().includes("@")) {
      setError("Informe seu e-mail cadastrado.");
      return;
    }
    setBusy(true);
    try {
      const res = await authApi.forgotPassword(email.trim().toLowerCase());
      setSentMessage(res.message);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erro ao enviar e-mail.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === "ios" ? "padding" : undefined}
      >
        <ScrollView
          contentContainerStyle={styles.container}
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

        <Text style={[styles.title, { color: colors.ink }]}>
          Recuperar senha
        </Text>
        <Text style={[styles.subtitle, { color: colors.inkSecondary }]}>
          Enviaremos um link de redefinição pelo e-mail oficial do Fitraa.
        </Text>

        {sentMessage ? (
          <View
            style={[
              styles.successCard,
              { backgroundColor: colors.card, borderColor: colors.success },
            ]}
          >
            <CheckCircle2 size={28} color={colors.success} />
            <Text style={[styles.successText, { color: colors.ink }]}>
              {sentMessage}
            </Text>
            <Pressable
              onPress={() => router.replace("/(auth)/login")}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              <Text style={[styles.primaryText, { color: colors.onAccent }]}>
                Voltar ao login
              </Text>
            </Pressable>
          </View>
        ) : (
          <View
            style={[
              styles.card,
              { backgroundColor: colors.card, borderColor: colors.border },
            ]}
          >
            {error ? (
              <Text style={[styles.errorText, { color: colors.danger }]}>
                {error}
              </Text>
            ) : null}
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
                keyboardType="email-address"
                style={[styles.input, { color: colors.ink }]}
              />
            </View>
            <Pressable
              onPress={handleSend}
              disabled={busy}
              style={[
                styles.primaryBtn,
                { backgroundColor: colors.accent, opacity: busy ? 0.6 : 1 },
              ]}
            >
              {busy ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <Text style={[styles.primaryText, { color: colors.onAccent }]}>
                  Enviar instruções
                </Text>
              )}
            </Pressable>
          </View>
        )}
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  container: { flexGrow: 1, padding: 20, paddingBottom: 40 },
  backBtn: {
    width: 40,
    height: 40,
    borderRadius: 12,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
    marginBottom: 22,
  },
  title: { fontSize: 26, fontWeight: "900" },
  subtitle: { fontSize: 14, marginTop: 6, marginBottom: 22, lineHeight: 20 },
  card: { borderRadius: 20, borderWidth: 1, padding: 18, gap: 14 },
  successCard: {
    borderRadius: 20,
    borderWidth: 1,
    padding: 20,
    gap: 14,
    alignItems: "center",
  },
  successText: { fontSize: 14, textAlign: "center", lineHeight: 20 },
  errorText: { fontSize: 13, fontWeight: "600" },
  inputWrap: {
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  input: { flex: 1, fontSize: 15 },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    alignItems: "center",
    justifyContent: "center",
    width: "100%",
  },
  primaryText: { fontSize: 15, fontWeight: "800" },
});
