import React, { useEffect } from "react";
import { ActivityIndicator, StyleSheet, View } from "react-native";
import { useRouter } from "expo-router";
import { useAuth } from "../src/contexts/AuthContext";
import { useTheme } from "../src/contexts/ThemeContext";
import { FitraaMark } from "../src/components/FitraaMark";

export default function IndexGate() {
  const router = useRouter();
  const { isLoading, isAuthenticated, user } = useAuth();
  const { colors } = useTheme();

  useEffect(() => {
    if (isLoading) return;
    if (!isAuthenticated || !user) {
      router.replace("/(auth)/login");
    } else if (!user.onboardingCompleted) {
      router.replace("/onboarding");
    } else {
      router.replace("/(tabs)/today");
    }
  }, [isLoading, isAuthenticated, user, router]);

  return (
    <View style={[styles.container, { backgroundColor: colors.canvas }]}>
      <FitraaMark size={52} showWordmark />
      <ActivityIndicator
        size="small"
        color={colors.accent}
        style={{ marginTop: 22 }}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
  },
});
