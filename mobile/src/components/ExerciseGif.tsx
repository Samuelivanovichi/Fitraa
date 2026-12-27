import React, { useMemo, useState } from "react";
import { StyleSheet, View, type ViewStyle } from "react-native";
import { Image } from "expo-image";
import { Dumbbell } from "lucide-react-native";
import { resolveExerciseGifUrls } from "../lib/apiClient";
import { useTheme } from "../contexts/ThemeContext";

interface ExerciseGifProps {
  externalId?: string | null;
  mediaUrl?: string | null;
  style?: ViewStyle;
  size?: number;
}

export const ExerciseGif = React.memo(function ExerciseGif({
  externalId,
  mediaUrl,
  style,
  size = 64,
}: ExerciseGifProps) {
  const { colors } = useTheme();
  const sources = useMemo(
    () => resolveExerciseGifUrls(externalId, mediaUrl),
    [externalId, mediaUrl]
  );
  const [idx, setIdx] = useState(0);

  const uri = sources[idx];

  if (!uri) {
    return (
      <View
        style={[
          styles.fallback,
          {
            width: size,
            height: size,
            backgroundColor: colors.surfaceAlt,
            borderColor: colors.border,
          },
          style,
        ]}
      >
        <Dumbbell size={Math.round(size * 0.36)} color={colors.inkMuted} />
      </View>
    );
  }

  return (
    <View
      style={[
        styles.frame,
        {
          width: size,
          height: size,
          backgroundColor: "#FFFFFF",
          borderColor: colors.border,
        },
        style,
      ]}
    >
      <Image
        source={{ uri }}
        recyclingKey={uri}
        style={StyleSheet.absoluteFill}
        contentFit="contain"
        cachePolicy="memory-disk"
        autoplay={size >= 120}
        transition={size >= 120 ? 80 : 0}
        onError={() => {
          if (idx + 1 < sources.length) {
            setIdx((n) => n + 1);
          } else {
            setIdx(sources.length);
          }
        }}
      />
    </View>
  );
});

const styles = StyleSheet.create({
  frame: {
    borderRadius: 14,
    overflow: "hidden",
    borderWidth: 1,
  },
  fallback: {
    borderRadius: 14,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
});
