import React, { useEffect, useRef } from "react";
import { Platform, Pressable, StyleSheet, View } from "react-native";
import { Tabs } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import type { BottomTabBarButtonProps } from "@react-navigation/bottom-tabs";
import { CalendarDays, Dumbbell, User, Users } from "lucide-react-native";
import { useTheme } from "../../src/contexts/ThemeContext";
import { useTutorial, type MainTabKey } from "../../src/contexts/TutorialContext";
import { TutorialTarget } from "../../src/components/TutorialTarget";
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

function makeTutorialTabButton(targetId: string) {
  return function TutorialTabBarButton(props: BottomTabBarButtonProps) {
    return (
      <TutorialTarget id={targetId} style={{ flex: 1 }}>
        <Pressable
          onPress={props.onPress}
          onLongPress={props.onLongPress}
          accessibilityRole="button"
          accessibilityState={props.accessibilityState}
          accessibilityLabel={props.accessibilityLabel}
          testID={props.testID}
          style={[props.style, { flex: 1 }]}
        >
          {props.children}
        </Pressable>
      </TutorialTarget>
    );
  };
}

const TodayTabButton = makeTutorialTabButton("tab-btn-today");
const CalendarTabButton = makeTutorialTabButton("tab-btn-calendar");
const FriendsTabButton = makeTutorialTabButton("tab-btn-friends");
const ProfileTabButton = makeTutorialTabButton("tab-btn-profile");

export default function TabsLayout() {
  const { colors, hapticsEnabled } = useTheme();
  const { registerTabNavigator } = useTutorial();
  const tabsNavRef = useRef<{ navigate: (name: string) => void } | null>(null);
  const insets = useSafeAreaInsets();

  // Registra o navegador nativo das abas (BottomTabNavigationProp) para troca instantânea no tutorial
  useEffect(() => {
    registerTabNavigator((tab: MainTabKey) => {
      tabsNavRef.current?.navigate(tab);
    });
    return () => registerTabNavigator(null);
  }, [registerTabNavigator]);

  const onTabPress = () => {
    if (hapticsEnabled) fitraaNative.vibrate("tick");
  };

  return (
    <Tabs
      detachInactiveScreens={false}
      screenOptions={({ navigation }) => {
        tabsNavRef.current = navigation as unknown as {
          navigate: (name: string) => void;
        };
        return {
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
        };
      }}
    >
      <Tabs.Screen
        name="today"
        listeners={{ tabPress: onTabPress }}
        options={{
          title: "Treino",
          tabBarButton: TodayTabButton,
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
          tabBarButton: CalendarTabButton,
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
          tabBarButton: FriendsTabButton,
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
          tabBarButton: ProfileTabButton,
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
