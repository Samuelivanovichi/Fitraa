import React from "react";
import { Platform } from "react-native";
import { Tabs } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { CalendarDays, Dumbbell, User, Users } from "lucide-react-native";
import { useTheme } from "../../src/contexts/ThemeContext";
import { fitraaNative } from "../../src/lib/nativeBridge";

export default function TabsLayout() {
  const { colors, hapticsEnabled } = useTheme();
  const insets = useSafeAreaInsets();

  const onTabPress = () => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
  };

  return (
    <Tabs
      detachInactiveScreens={false}
      screenOptions={{
        headerShown: false,
        lazy: true,
        animation: "none",
        tabBarActiveTintColor: colors.accent,
        tabBarInactiveTintColor: colors.inkMuted,
        tabBarStyle: {
          backgroundColor: colors.surface,
          borderTopColor: colors.border,
          borderTopWidth: 1,
          height: (Platform.OS === "ios" ? 56 : 60) + Math.max(insets.bottom, 6),
          paddingTop: 6,
          paddingBottom: Math.max(insets.bottom, 8),
        },
        tabBarLabelStyle: {
          fontSize: 11,
          fontWeight: "700",
        },
      }}
    >
      <Tabs.Screen
        name="today"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Treino",
          tabBarIcon: ({ color, size }) => (
            <Dumbbell size={size - 2} color={color} strokeWidth={2.2} />
          ),
        }}
      />
      <Tabs.Screen
        name="calendar"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Calendário",
          tabBarIcon: ({ color, size }) => (
            <CalendarDays size={size - 2} color={color} strokeWidth={2.2} />
          ),
        }}
      />
      <Tabs.Screen
        name="friends"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Amigos",
          tabBarIcon: ({ color, size }) => (
            <Users size={size - 2} color={color} strokeWidth={2.2} />
          ),
        }}
      />
      <Tabs.Screen
        name="profile"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Perfil",
          tabBarIcon: ({ color, size }) => (
            <User size={size - 2} color={color} strokeWidth={2.2} />
          ),
        }}
      />
    </Tabs>
  );
}
