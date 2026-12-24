import React from "react";
import { View, Text, StyleSheet } from "react-native";
import Svg, { Path, Rect } from "react-native-svg";
import { useTheme } from "../contexts/ThemeContext";

export function FitraaMark({
  size = 34,
  showWordmark = true,
}: {
  size?: number;
  showWordmark?: boolean;
}) {
  const { colors } = useTheme();
  return (
    <View style={styles.row}>
      <View
        style={[
          styles.badge,
          {
            width: size,
            height: size,
            borderRadius: Math.round(size * 0.28),
            backgroundColor: colors.surface,
            borderColor: colors.border,
          },
        ]}
      >
        <Svg width={size * 0.62} height={size * 0.62} viewBox="0 0 24 24">
          <Path
            d="M5 4H19V8H9.5V11H16.5V14.8H9.5V20H5V4Z"
            fill={colors.ink}
          />
          <Rect x="14.5" y="15.5" width="4.5" height="4.5" rx="1" fill={colors.accent} />
        </Svg>
      </View>
      {showWordmark && (
        <Text style={[styles.wordmark, { color: colors.ink }]}>FITRAA</Text>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  row: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  badge: {
    alignItems: "center",
    justifyContent: "center",
    borderWidth: 1,
  },
  wordmark: {
    fontSize: 19,
    fontWeight: "900",
    letterSpacing: 1.8,
  },
});
