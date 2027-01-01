import React from "react";
import { Platform, StyleSheet, View } from "react-native";
import { Tabs } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { CalendarDays, Dumbbell, User, Users } from "lucide-react-native";
import { useTheme } from "../../src/contexts/ThemeContext";
import { fitraaNative } from "../../src/lib/nativeBridge";

function TabIconPill({
  focused,
  accentSoft,
  children,
}: {
  focused: boolean;
  accentSoft: string;
  children: React.ReactNode;
}) {
  return (
    <View
      style={[
        styles.pill,
        focused && { backgroundColor: accentSoft },
      ]}
    >
      {children}
    </View>
  );
}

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
        lazy: false,
        animation: "none",
        tabBarHideOnKeyboard: true,
        tabBarActiveTintColor: colors.accent,
        tabBarInactiveTintColor: colors.inkMuted,
        tabBarStyle: {
          backgroundColor: colors.surface,
          borderTopColor: colors.border,
          borderTopWidth: StyleSheet.hairlineWidth,
          height: (Platform.OS === "ios" ? 60 : 64) + Math.max(insets.bottom, 6),
          paddingTop: 6,
          paddingBottom: Math.max(insets.bottom, 8),
          elevation: 8,
        },
        tabBarLabelStyle: {
          fontSize: 11,
          fontWeight: "800",
          marginTop: 2,
        },
      }}
    >
      <Tabs.Screen
        name="today"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Treino",
          tabBarIcon: ({ color, size, focused }) => (
            <TabIconPill focused={focused} accentSoft={colors.accentSoft}>
              <Dumbbell
                size={size - 3}
                color={color}
                strokeWidth={focused ? 2.5 : 2}
              />
            </TabIconPill>
          ),
        }}
      />
      <Tabs.Screen
        name="calendar"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Calendário",
          tabBarIcon: ({ color, size, focused }) => (
            <TabIconPill focused={focused} accentSoft={colors.accentSoft}>
              <CalendarDays
                size={size - 3}
                color={color}
                strokeWidth={focused ? 2.5 : 2}
              />
            </TabIconPill>
          ),
        }}
      />
      <Tabs.Screen
        name="friends"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Amigos",
          tabBarIcon: ({ color, size, focused }) => (
            <TabIconPill focused={focused} accentSoft={colors.accentSoft}>
              <Users
                size={size - 3}
                color={color}
                strokeWidth={focused ? 2.5 : 2}
              />
            </TabIconPill>
          ),
        }}
      />
      <Tabs.Screen
        name="profile"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Perfil",
          tabBarIcon: ({ color, size, focused }) => (
            <TabIconPill focused={focused} accentSoft={colors.accentSoft}>
              <User
                size={size - 3}
                color={color}
                strokeWidth={focused ? 2.5 : 2}
              />
            </TabIconPill>
          ),
        }}
      />
    </Tabs>
  );
}

const styles = StyleSheet.create({
  pill: {
    width: 48,
    height: 30,
    borderRadius: 15,
    alignItems: "center",
    justifyContent: "center",
  },
});
