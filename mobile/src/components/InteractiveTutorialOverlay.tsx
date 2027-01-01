import React, { useEffect, useRef, useState } from "react";
import {
  Animated,
  Easing,
  Pressable,
  StyleSheet,
  Text,
  useWindowDimensions,
  View,
} from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { ArrowRight, Check, Hand } from "lucide-react-native";
import { useTutorial } from "../contexts/TutorialContext";
import { useTheme } from "../contexts/ThemeContext";

const READ_UNLOCK_SECONDS = 5;
const AUTO_ADVANCE_SECONDS = 15;
const SPOTLIGHT_PAD = 6;

export function InteractiveTutorialOverlay() {
  const {
    isActive,
    stepIndex,
    totalSteps,
    currentStep,
    phase,
    targetRect,
    skipTutorial,
    onTargetTapped,
    advanceStep,
  } = useTutorial();
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  const { width: winW, height: winH } = useWindowDimensions();

  const [elapsedSec, setElapsedSec] = useState(0);
  const pulseAnim = useRef(new Animated.Value(0)).current;
  const autoBarAnim = useRef(new Animated.Value(1)).current;
  const advanceRef = useRef(advanceStep);
  advanceRef.current = advanceStep;

  // Pulse glow ring while waiting for the user to tap the highlighted button
  useEffect(() => {
    if (!isActive || phase !== "TAP_TARGET") return;
    pulseAnim.setValue(0);
    const loop = Animated.loop(
      Animated.sequence([
        Animated.timing(pulseAnim, {
          toValue: 1,
          duration: 750,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
        Animated.timing(pulseAnim, {
          toValue: 0,
          duration: 750,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
      ])
    );
    loop.start();
    return () => loop.stop();
  }, [isActive, phase, stepIndex, pulseAnim]);

  // 5s read unlock + 15s automatic advance timer in EXPLAINING phase
  useEffect(() => {
    if (!isActive || phase !== "EXPLAINING") {
      setElapsedSec(0);
      autoBarAnim.setValue(1);
      return;
    }

    setElapsedSec(0);
    autoBarAnim.setValue(1);
    const barAnim = Animated.timing(autoBarAnim, {
      toValue: 0,
      duration: AUTO_ADVANCE_SECONDS * 1000,
      easing: Easing.linear,
      useNativeDriver: false,
    });
    barAnim.start();

    const interval = setInterval(() => {
      setElapsedSec((prev) => {
        const next = prev + 1;
        if (next >= AUTO_ADVANCE_SECONDS) {
          clearInterval(interval);
          setTimeout(() => advanceRef.current(), 0);
          return AUTO_ADVANCE_SECONDS;
        }
        return next;
      });
    }, 1000);

    return () => {
      clearInterval(interval);
      barAnim.stop();
    };
  }, [isActive, phase, stepIndex, autoBarAnim]);

  if (!isActive || !currentStep) {
    return null;
  }

  const hasRect = Boolean(targetRect && targetRect.width > 4 && targetRect.height > 4);
  const spotX = hasRect ? Math.max(4, targetRect!.x - SPOTLIGHT_PAD) : winW * 0.25;
  const spotY = hasRect ? Math.max(insets.top + 4, targetRect!.y - SPOTLIGHT_PAD) : winH * 0.35;
  const spotW = hasRect
    ? Math.min(winW - spotX - 4, targetRect!.width + SPOTLIGHT_PAD * 2)
    : winW * 0.5;
  const spotH = hasRect
    ? Math.min(winH - spotY - 4, targetRect!.height + SPOTLIGHT_PAD * 2)
    : 48;

  const isTargetInUpperHalf = spotY + spotH / 2 < winH * 0.48;
  const unlockRemaining = Math.max(0, READ_UNLOCK_SECONDS - elapsedSec);
  const autoRemaining = Math.max(0, AUTO_ADVANCE_SECONDS - elapsedSec);
  const canClickNext = unlockRemaining === 0;
  const isLastStep = stepIndex === totalSteps - 1;

  // Card placement: always opposite half from spotlight so the button stays 100% visible
  const cardTopPosition = isTargetInUpperHalf
    ? Math.min(winH - insets.bottom - 220, spotY + spotH + 22)
    : Math.max(insets.top + 56, spotY - (phase === "EXPLAINING" ? 210 : 120));

  return (
    <View style={styles.root} pointerEvents="box-none">
      {/* 4-quadrant dimmed scrim forming an illuminated cutout window around target button */}
      {hasRect ? (
        <>
          <View
            style={[styles.scrim, { top: 0, left: 0, right: 0, height: spotY }]}
            pointerEvents="auto"
          />
          <View
            style={[
              styles.scrim,
              { top: spotY, left: 0, width: spotX, height: spotH },
            ]}
            pointerEvents="auto"
          />
          <View
            style={[
              styles.scrim,
              { top: spotY, left: spotX + spotW, right: 0, height: spotH },
            ]}
            pointerEvents="auto"
          />
          <View
            style={[
              styles.scrim,
              { top: spotY + spotH, left: 0, right: 0, bottom: 0 },
            ]}
            pointerEvents="auto"
          />
        </>
      ) : (
        <View style={[styles.scrim, StyleSheet.absoluteFill]} pointerEvents="auto" />
      )}

      {/* Illuminated interactive target cutout */}
      {hasRect ? (
        <Pressable
          onPress={onTargetTapped}
          style={[
            styles.cutoutTouch,
            {
              left: spotX,
              top: spotY,
              width: spotW,
              height: spotH,
              borderRadius: Math.min(20, Math.max(12, spotH / 2)),
              borderColor: colors.accent,
            },
          ]}
        >
          {phase === "TAP_TARGET" ? (
            <Animated.View
              pointerEvents="none"
              style={[
                StyleSheet.absoluteFillObject,
                styles.pulseRing,
                {
                  borderColor: colors.accent,
                  borderRadius: Math.min(22, Math.max(12, spotH / 2)),
                  opacity: pulseAnim.interpolate({
                    inputRange: [0, 1],
                    outputRange: [0.95, 0.2],
                  }),
                  transform: [
                    {
                      scale: pulseAnim.interpolate({
                        inputRange: [0, 1],
                        outputRange: [1, 1.12],
                      }),
                    },
                  ],
                },
              ]}
            />
          ) : null}
        </Pressable>
      ) : null}

      {/* Transparent "pular" button strictly in top-right corner */}
      <Pressable
        onPress={skipTutorial}
        hitSlop={16}
        style={[
          styles.skipBtn,
          { top: Math.max(insets.top + 8, 28) },
        ]}
      >
        <Text style={styles.skipText}>pular</Text>
      </Pressable>

      {/* Step Prompt (Phase 1: Tap Target) OR Explanation Card (Phase 2: 5s Next / 15s Auto) */}
      <View
        style={[
          styles.cardWrap,
          { top: cardTopPosition },
        ]}
        pointerEvents="box-none"
      >
        {phase === "TAP_TARGET" ? (
          <Pressable
            onPress={!hasRect ? onTargetTapped : undefined}
            style={[
              styles.promptCard,
              {
                backgroundColor: colors.surface,
                borderColor: colors.accent,
              },
            ]}
          >
            <View style={styles.stepTopRow}>
              <View
                style={[
                  styles.stepPill,
                  { backgroundColor: colors.accentSoft },
                ]}
              >
                <Hand size={13} color={colors.accent} />
                <Text
                  style={{
                    color: colors.accent,
                    fontSize: 11.5,
                    fontWeight: "800",
                  }}
                >
                  Passo {stepIndex + 1} de {totalSteps}
                </Text>
              </View>
            </View>
            <Text style={[styles.promptTitle, { color: colors.ink }]}>
              {currentStep.tapPrompt}
            </Text>
            <Text style={[styles.promptHint, { color: colors.inkSecondary }]}>
              {hasRect
                ? "Toque no botão destacado para ver como funciona."
                : "Toque aqui para ver o que esta função faz."}
            </Text>
          </Pressable>
        ) : (
          <View
            style={[
              styles.explainCard,
              {
                backgroundColor: colors.surface,
                borderColor: colors.border,
              },
            ]}
          >
            <View style={styles.stepTopRow}>
              <View
                style={[
                  styles.stepPill,
                  { backgroundColor: colors.accentSoft },
                ]}
              >
                <Text
                  style={{
                    color: colors.accent,
                    fontSize: 11.5,
                    fontWeight: "800",
                  }}
                >
                  {stepIndex + 1}/{totalSteps}
                </Text>
              </View>
              <Text style={{ color: colors.inkMuted, fontSize: 11.5, fontWeight: "700" }}>
                Avança em {autoRemaining}s
              </Text>
            </View>

            <Text style={[styles.explainTitle, { color: colors.ink }]}>
              {currentStep.title}
            </Text>
            <Text style={[styles.explainDesc, { color: colors.inkSecondary }]}>
              {currentStep.description}
            </Text>

            {/* 15-second visual countdown bar */}
            <View
              style={[
                styles.progressTrack,
                { backgroundColor: colors.surfaceAlt },
              ]}
            >
              <Animated.View
                style={[
                  styles.progressFill,
                  {
                    backgroundColor: colors.accent,
                    width: autoBarAnim.interpolate({
                      inputRange: [0, 1],
                      outputRange: ["0%", "100%"],
                    }),
                  },
                ]}
              />
            </View>

            <Pressable
              onPress={advanceStep}
              disabled={!canClickNext}
              style={[
                styles.nextBtn,
                {
                  backgroundColor: canClickNext ? colors.accent : colors.surfaceAlt,
                  borderColor: canClickNext ? colors.accent : colors.border,
                  opacity: canClickNext ? 1 : 0.78,
                },
              ]}
            >
              {canClickNext ? (
                <>
                  <Text
                    style={{
                      color: colors.onAccent,
                      fontSize: 14,
                      fontWeight: "800",
                    }}
                  >
                    {isLastStep ? "Concluir tutorial" : "Próximo"}
                  </Text>
                  {isLastStep ? (
                    <Check size={16} color={colors.onAccent} />
                  ) : (
                    <ArrowRight size={16} color={colors.onAccent} />
                  )}
                </>
              ) : (
                <Text
                  style={{
                    color: colors.inkSecondary,
                    fontSize: 13.5,
                    fontWeight: "700",
                  }}
                >
                  Próximo em {unlockRemaining}s...
                </Text>
              )}
            </Pressable>
          </View>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  root: {
    ...StyleSheet.absoluteFillObject,
    zIndex: 9999,
    elevation: 999,
  },
  scrim: {
    position: "absolute",
    backgroundColor: "rgba(0, 0, 0, 0.74)",
  },
  cutoutTouch: {
    position: "absolute",
    borderWidth: 2.5,
    backgroundColor: "transparent",
  },
  pulseRing: {
    borderWidth: 3,
  },
  skipBtn: {
    position: "absolute",
    right: 18,
    paddingHorizontal: 10,
    paddingVertical: 6,
    backgroundColor: "transparent",
    zIndex: 10,
  },
  skipText: {
    color: "rgba(255, 255, 255, 0.88)",
    fontSize: 14.5,
    fontWeight: "700",
    letterSpacing: 0.3,
    textShadowColor: "rgba(0, 0, 0, 0.65)",
    textShadowOffset: { width: 0, height: 1 },
    textShadowRadius: 3,
  },
  cardWrap: {
    position: "absolute",
    left: 18,
    right: 18,
  },
  promptCard: {
    borderRadius: 20,
    borderWidth: 1.5,
    padding: 16,
    gap: 6,
    shadowColor: "#000",
    shadowOpacity: 0.35,
    shadowRadius: 14,
    shadowOffset: { width: 0, height: 6 },
    elevation: 10,
  },
  explainCard: {
    borderRadius: 22,
    borderWidth: 1,
    padding: 17,
    gap: 10,
    shadowColor: "#000",
    shadowOpacity: 0.38,
    shadowRadius: 16,
    shadowOffset: { width: 0, height: 6 },
    elevation: 10,
  },
  stepTopRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
  },
  stepPill: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 999,
  },
  promptTitle: {
    fontSize: 16.5,
    fontWeight: "900",
    marginTop: 2,
  },
  promptHint: {
    fontSize: 13,
    lineHeight: 18,
  },
  explainTitle: {
    fontSize: 17,
    fontWeight: "900",
  },
  explainDesc: {
    fontSize: 13.5,
    lineHeight: 19.5,
  },
  progressTrack: {
    height: 4,
    borderRadius: 999,
    overflow: "hidden",
    marginTop: 2,
  },
  progressFill: {
    height: "100%",
    borderRadius: 999,
  },
  nextBtn: {
    height: 44,
    borderRadius: 13,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    marginTop: 2,
  },
});
