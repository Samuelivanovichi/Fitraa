import React, { useId } from "react";
import { View, Text, StyleSheet } from "react-native";
import Svg, { Circle, Defs, LinearGradient, Path, Stop } from "react-native-svg";
import { useTheme } from "../contexts/ThemeContext";

/**
 * Emblema vetorial Fitraa v3 — figura humana em movimento cinético ascendente
 * formando organicamente um "F" fluido (corpo saudável, progressão, cuidado e energia).
 * As coordenadas cúbicas Bézier são idênticas 1:1 aos ícones nativos 1024px
 * (icon.png / adaptive-icon.png / splash-icon.png).
 */
export function FitraaLogoGlyph({
  size = 26,
  primaryColor,
  accentColor,
}: {
  size?: number;
  primaryColor?: string;
  accentColor?: string;
  metallicColor?: string;
}) {
  const { colors, mode } = useTheme();
  const uid = useId().replace(/[^a-zA-Z0-9]/g, "");
  const primary = primaryColor ?? (mode === "DARK" ? "#FFFFFF" : colors.ink);
  const primaryEnd = primaryColor ?? (mode === "DARK" ? "#DCE1EE" : colors.ink);
  const accent = accentColor ?? colors.accent;
  const accentGlow =
    accent.toUpperCase() === "#E11D2E" ? "#FF4F6D" : accent;

  const armGradId = `fitraaArm_${uid}`;
  const midGradId = `fitraaMid_${uid}`;
  const spineGradId = `fitraaSpine_${uid}`;
  const orbGradId = `fitraaOrb_${uid}`;

  return (
    <Svg width={size} height={size} viewBox="14 10 74 78">
      <Defs>
        <LinearGradient id={armGradId} x1="0%" y1="60%" x2="100%" y2="20%">
          <Stop offset="0%" stopColor={accent} />
          <Stop offset="100%" stopColor={accentGlow} />
        </LinearGradient>

        <LinearGradient id={midGradId} x1="0%" y1="55%" x2="100%" y2="30%">
          <Stop offset="0%" stopColor={primary} />
          <Stop offset="32%" stopColor={primary} />
          <Stop offset="100%" stopColor={accentGlow} />
        </LinearGradient>

        <LinearGradient id={spineGradId} x1="30%" y1="0%" x2="20%" y2="100%">
          <Stop offset="0%" stopColor={primary} />
          <Stop offset="100%" stopColor={primaryEnd} />
        </LinearGradient>

        <LinearGradient id={orbGradId} x1="25%" y1="0%" x2="75%" y2="100%">
          <Stop offset="0%" stopColor={accentGlow} />
          <Stop offset="100%" stopColor={accent} />
        </LinearGradient>
      </Defs>

      {/* 1. Arco superior de alcance / impulso cinético */}
      <Path
        d="M 48.2 37.6 C 58.0 42.8 68.6 40.4 77.4 29.2"
        fill="none"
        stroke={`url(#${armGradId})`}
        strokeWidth={7.1}
        strokeLinecap="round"
      />

      {/* 2. Pulso intermediário / passada frontal (fusão corpo + energia) */}
      <Path
        d="M 49.2 54.4 C 56.8 58.2 64.2 56.6 70.2 50.4"
        fill="none"
        stroke={`url(#${midGradId})`}
        strokeWidth={6.8}
        strokeLinecap="round"
      />

      {/* 3. Coluna atlética e arco fluido principal (continuidade C1) */}
      <Path
        d="M 30.4 46.8 C 35.6 34.6 50.0 34.4 51.2 42.4 C 52.4 50.4 42.6 68.0 24.2 78.2"
        fill="none"
        stroke={`url(#${spineGradId})`}
        strokeWidth={7.7}
        strokeLinecap="round"
        strokeLinejoin="round"
      />

      {/* 4. Esfera de vitalidade / foco humano */}
      <Circle cx={58.6} cy={23.6} r={6.1} fill={`url(#${orbGradId})`} />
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
  const badgeBg = mode === "DARK" ? "#12121A" : colors.surface;
  const wordSize = Math.max(18, Math.round(size * 0.56));

  return (
    <View style={styles.row}>
      <View
        style={[
          styles.badge,
          {
            width: size,
            height: size,
            borderRadius: Math.round(size * 0.3),
            backgroundColor: badgeBg,
            borderColor:
              mode === "DARK" ? "rgba(255,255,255,0.09)" : colors.border,
          },
        ]}
      >
        <FitraaLogoGlyph size={Math.round(size * 0.78)} />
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
    letterSpacing: -0.6,
  },
  brandDot: {
    width: 5.5,
    height: 5.5,
    borderRadius: 3,
    marginBottom: 1.5,
  },
});
