import React, { useRef } from "react";
import {
  Animated,
  Pressable,
  StyleSheet,
  Text,
  View,
  type PressableProps,
  type StyleProp,
  type ViewStyle,
} from "react-native";
import { ChevronRight } from "lucide-react-native";
import { useTheme } from "../contexts/ThemeContext";
import { fitraaNative } from "../lib/nativeBridge";

interface TactilePressableProps extends Omit<PressableProps, "style"> {
  style?: StyleProp<ViewStyle>;
  scaleTo?: number;
  haptic?: "tick" | "tap" | "none";
  children: React.ReactNode;
}

/**
 * Native-mobile tactile button with spring press-scale animation (60fps native driver)
 * and optional subtle haptic feedback.
 */
export const TactilePressable = React.memo(function TactilePressable({
  style,
  scaleTo = 0.975,
  haptic = "none",
  onPress,
  disabled,
  children,
  ...rest
}: TactilePressableProps) {
  const { hapticsEnabled } = useTheme();
  const scale = useRef(new Animated.Value(1)).current;

  const animateTo = (val: number) => {
    Animated.spring(scale, {
      toValue: val,
      speed: 38,
      bounciness: 2,
      useNativeDriver: true,
    }).start();
  };

  return (
    <Pressable
      {...rest}
      disabled={disabled}
      onPressIn={() => {
        if (!disabled) animateTo(scaleTo);
      }}
      onPressOut={() => animateTo(1)}
      onPress={(e) => {
        if (hapticsEnabled && haptic !== "none") {
          fitraaNative.vibrate(haptic);
        }
        onPress?.(e);
      }}
    >
      <Animated.View style={[style, { transform: [{ scale }] }]}>
        {children}
      </Animated.View>
    </Pressable>
  );
});

interface SettingsRowProps {
  icon: React.ReactNode;
  iconBg?: string;
  title: string;
  subtitle?: string;
  badgeText?: string;
  badgeColor?: string;
  onPress: () => void;
  showDivider?: boolean;
  destructive?: boolean;
}

/**
 * Native iOS/Android grouped settings list row with icon capsule, title,
 * subtitle, optional status pill, and right chevron.
 */
export const SettingsRow = React.memo(function SettingsRow({
  icon,
  iconBg,
  title,
  subtitle,
  badgeText,
  badgeColor,
  onPress,
  showDivider = false,
  destructive = false,
}: SettingsRowProps) {
  const { colors, hapticsEnabled } = useTheme();
  return (
    <Pressable
      onPress={() => {
        if (hapticsEnabled) fitraaNative.vibrate("tick");
        onPress();
      }}
      style={({ pressed }) => [
        styles.row,
        {
          backgroundColor: pressed ? colors.surfaceAlt : "transparent",
          borderBottomColor: colors.border,
          borderBottomWidth: showDivider ? StyleSheet.hairlineWidth : 0,
        },
      ]}
    >
      <View
        style={[
          styles.iconCapsule,
          { backgroundColor: iconBg ?? colors.surfaceAlt },
        ]}
      >
        {icon}
      </View>
      <View style={styles.rowTextCol}>
        <Text
          style={[
            styles.rowTitle,
            { color: destructive ? colors.danger : colors.ink },
          ]}
          numberOfLines={1}
        >
          {title}
        </Text>
        {subtitle ? (
          <Text
            style={[styles.rowSub, { color: colors.inkMuted }]}
            numberOfLines={2}
          >
            {subtitle}
          </Text>
        ) : null}
      </View>
      {badgeText ? (
        <View
          style={[
            styles.badgePill,
            {
              backgroundColor: badgeColor
                ? `${badgeColor}1F`
                : colors.accentSoft,
            },
          ]}
        >
          <Text
            style={[
              styles.badgeText,
              { color: badgeColor ?? colors.accent },
            ]}
            numberOfLines={1}
          >
            {badgeText}
          </Text>
        </View>
      ) : null}
      <ChevronRight size={17} color={colors.inkMuted} />
    </Pressable>
  );
});

export const SectionLabel = React.memo(function SectionLabel({
  title,
  rightText,
}: {
  title: string;
  rightText?: string;
}) {
  const { colors } = useTheme();
  return (
    <View style={styles.sectionHeader}>
      <Text style={[styles.sectionTitle, { color: colors.inkMuted }]}>
        {title}
      </Text>
      {rightText ? (
        <Text style={[styles.sectionRight, { color: colors.accent }]}>
          {rightText}
        </Text>
      ) : null}
    </View>
  );
});

const styles = StyleSheet.create({
  row: {
    flexDirection: "row",
    alignItems: "center",
    paddingHorizontal: 14,
    paddingVertical: 13,
    gap: 12,
  },
  iconCapsule: {
    width: 38,
    height: 38,
    borderRadius: 12,
    alignItems: "center",
    justifyContent: "center",
  },
  rowTextCol: {
    flex: 1,
    gap: 2,
  },
  rowTitle: {
    fontSize: 15,
    fontWeight: "700",
  },
  rowSub: {
    fontSize: 12,
    lineHeight: 16,
  },
  badgePill: {
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 999,
    maxWidth: 112,
  },
  badgeText: {
    fontSize: 11,
    fontWeight: "800",
  },
  sectionHeader: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 4,
    marginTop: 4,
    marginBottom: -4,
  },
  sectionTitle: {
    fontSize: 12,
    fontWeight: "800",
    letterSpacing: 0.6,
    textTransform: "uppercase",
  },
  sectionRight: {
    fontSize: 12,
    fontWeight: "700",
  },
});
