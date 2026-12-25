import React from "react";
import { View, Text, StyleSheet } from "react-native";
import Svg, { Polygon } from "react-native-svg";
import { useTheme } from "../contexts/ThemeContext";

/**
 * Emblema vetorial Fitraa — letra "F" atlética fundida a uma barra olímpica com anilhas.
 * As coordenadas são exatamente as mesmas do ícone nativo 1024px (icon.png / adaptive-icon.png).
 */
export function FitraaLogoGlyph({
  size = 24,
  primaryColor,
  accentColor,
  metallicColor,
}: {
  size?: number;
  primaryColor?: string;
  accentColor?: string;
  metallicColor?: string;
}) {
  const { colors } = useTheme();
  const primary = primaryColor ?? colors.ink;
  const accent = accentColor ?? colors.accent;
  const metal = metallicColor ?? "#B4BCC8";

  // Helper de inclinação atlética idêntica aos PNGs (SL = 0.112 em torno de v = 48)
  const pts = (coords: [number, number][]) =>
    coords
      .map(([u, v]) => `${(u + (48 - v) * 0.112).toFixed(1)},${v.toFixed(1)}`)
      .join(" ");

  return (
    <Svg width={size} height={size} viewBox="4 2 98 92">
      {/* Haste vertical atlética do F */}
      <Polygon
        points={pts([
          [10, 16],
          [29.5, 16],
          [29.5, 88],
          [10, 88],
        ])}
        fill={primary}
      />
      {/* Barra superior (eixo da barra olímpica) */}
      <Polygon
        points={pts([
          [10, 16],
          [58.5, 16],
          [58.5, 31.5],
          [10, 31.5],
        ])}
        fill={primary}
      />
      {/* Barra central do F */}
      <Polygon
        points={pts([
          [10, 49],
          [54.5, 49],
          [50.5, 63.5],
          [10, 63.5],
        ])}
        fill={primary}
      />
      {/* Presilha metálica antes das anilhas */}
      <Polygon
        points={pts([
          [60.8, 12.5],
          [65.8, 12.5],
          [65.8, 35],
          [60.8, 35],
        ])}
        fill={metal}
      />
      {/* Anilha olímpica principal */}
      <Polygon
        points={pts([
          [68, 4.5],
          [80.5, 4.5],
          [80.5, 43],
          [68, 43],
        ])}
        fill={accent}
      />
      {/* Anilha secundária */}
      <Polygon
        points={pts([
          [83, 10.5],
          [91.8, 10.5],
          [91.8, 37],
          [83, 37],
        ])}
        fill={accent}
        opacity={0.82}
      />
      {/* Ponta da manga da barra */}
      <Polygon
        points={pts([
          [94, 19.2],
          [99, 19.2],
          [99, 28.3],
          [94, 28.3],
        ])}
        fill={metal}
      />
    </Svg>
  );
}

export function FitraaMark({
  size = 34,
  showWordmark = true,
}: {
  size?: number;
  showWordmark?: boolean;
}) {
  const { colors, mode } = useTheme();
  const badgeBg = mode === "DARK" ? "#14141B" : colors.surface;
  const wordSize = Math.max(18, Math.round(size * 0.56));

  return (
    <View style={styles.row}>
      <View
        style={[
          styles.badge,
          {
            width: size,
            height: size,
            borderRadius: Math.round(size * 0.28),
            backgroundColor: badgeBg,
            borderColor: colors.border,
          },
        ]}
      >
        <FitraaLogoGlyph size={Math.round(size * 0.68)} />
      </View>
      {showWordmark ? (
        <View style={styles.wordWrap}>
          <Text
            style={[
              styles.wordmark,
              { color: colors.ink, fontSize: wordSize },
            ]}
          >
            Fitraa
          </Text>
          <View style={[styles.brandDot, { backgroundColor: colors.accent }]} />
        </View>
      ) : null}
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
  wordWrap: {
    flexDirection: "row",
    alignItems: "baseline",
    gap: 2,
  },
  wordmark: {
    fontWeight: "900",
    letterSpacing: -0.5,
  },
  brandDot: {
    width: 5,
    height: 5,
    borderRadius: 2.5,
    marginBottom: 1,
  },
});
