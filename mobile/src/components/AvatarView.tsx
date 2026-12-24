import React from "react";
import { StyleSheet, Text, View } from "react-native";
import { Image } from "expo-image";
import { resolveMediaUrl } from "../lib/apiClient";
import { useTheme } from "../contexts/ThemeContext";

interface AvatarViewProps {
  name?: string | null;
  avatarUrl?: string | null;
  size?: number;
  ringColor?: string;
}

export function AvatarView({
  name,
  avatarUrl,
  size = 42,
  ringColor,
}: AvatarViewProps) {
  const { colors } = useTheme();
  const resolved = resolveMediaUrl(avatarUrl);
  const initials = (name || "A")
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() || "")
    .join("");

  return (
    <View
      style={[
        styles.wrap,
        {
          width: size,
          height: size,
          borderRadius: size / 2,
          backgroundColor: colors.surfaceAlt,
          borderColor: ringColor || colors.border,
          borderWidth: ringColor ? 2 : 1,
        },
      ]}
    >
      {resolved ? (
        <Image
          source={{ uri: resolved }}
          style={{ width: size - 4, height: size - 4, borderRadius: (size - 4) / 2 }}
          contentFit="cover"
          cachePolicy="memory-disk"
          transition={120}
        />
      ) : (
        <Text
          style={{
            color: colors.ink,
            fontSize: Math.round(size * 0.36),
            fontWeight: "800",
          }}
        >
          {initials || "F"}
        </Text>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: {
    alignItems: "center",
    justifyContent: "center",
    overflow: "hidden",
  },
});
