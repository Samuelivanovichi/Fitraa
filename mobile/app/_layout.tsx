import React, { useEffect } from "react";
import { Stack, useRouter, useSegments } from "expo-router";
import { StatusBar } from "expo-status-bar";
import { GestureHandlerRootView } from "react-native-gesture-handler";
import { SafeAreaProvider } from "react-native-safe-area-context";
import * as SplashScreen from "expo-splash-screen";
import { AuthProvider, useAuth } from "../src/contexts/AuthContext";
import { ThemeProvider, useTheme } from "../src/contexts/ThemeContext";
import { TutorialProvider } from "../src/contexts/TutorialContext";
import { AppUpdateModal } from "../src/components/AppUpdateModal";
import { InteractiveTutorialOverlay } from "../src/components/InteractiveTutorialOverlay";

void SplashScreen.preventAutoHideAsync();

function RootNavigator() {
  const { isLoading, isAuthenticated } = useAuth();
  const { colors, mode } = useTheme();
  const segments = useSegments();
  const router = useRouter();

  useEffect(() => {
    if (!isLoading) {
      void SplashScreen.hideAsync();
    }
  }, [isLoading]);

  // Global deep-link authentication guard: blocks unauthenticated access via fitraa:// deep links
  useEffect(() => {
    if (isLoading) return;
    const firstSegment = segments[0];
    const isAuthGroup = firstSegment === "(auth)";
    const isIndexGate = firstSegment === undefined || firstSegment === "index";
    if (!isAuthenticated && !isAuthGroup && !isIndexGate) {
      router.replace("/(auth)/login");
    }
  }, [isLoading, isAuthenticated, segments, router]);

  return (
    <>
      <StatusBar style={mode === "DARK" ? "light" : "dark"} />
      <Stack
        screenOptions={{
          headerShown: false,
          contentStyle: { backgroundColor: colors.canvas },
          animation: "slide_from_right",
        }}
      >
        <Stack.Screen name="index" />
        <Stack.Screen name="(auth)/login" options={{ animation: "fade" }} />
        <Stack.Screen name="(auth)/register" />
        <Stack.Screen name="(auth)/forgot-password" />
        <Stack.Screen name="onboarding" />
        <Stack.Screen name="(tabs)" options={{ animation: "fade" }} />
        <Stack.Screen name="settings" />
        <Stack.Screen name="gym-equipment" />
        <Stack.Screen name="home-equipment" />
        <Stack.Screen name="injuries" />
        <Stack.Screen name="sports-profile" />
        <Stack.Screen
          name="camera-story"
          options={{ animation: "slide_from_bottom", presentation: "fullScreenModal" }}
        />
        <Stack.Screen name="ai-builder" />
        <Stack.Screen name="routine-editor" />
      </Stack>
      <InteractiveTutorialOverlay />
      <AppUpdateModal autoCheck />
    </>
  );
}

export default function RootLayout() {
  return (
    <GestureHandlerRootView style={{ flex: 1 }}>
      <SafeAreaProvider>
        <AuthProvider>
          <ThemeProvider>
            <TutorialProvider>
              <RootNavigator />
            </TutorialProvider>
          </ThemeProvider>
        </AuthProvider>
      </SafeAreaProvider>
    </GestureHandlerRootView>
  );
}
