import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  Animated,
  Keyboard,
  Modal,
  PanResponder,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  useWindowDimensions,
  View,
} from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { X } from "lucide-react-native";
import { useTheme } from "../contexts/ThemeContext";
import { fitraaNative } from "../lib/nativeBridge";

const DISMISS_OFFSET = 90;
const DISMISS_VELOCITY = 0.65;

interface AppSheetModalProps {
  visible: boolean;
  onClose: () => void;
  title: string;
  subtitle?: string;
  children: React.ReactNode;
  centered?: boolean;
}

export function AppSheetModal({
  visible,
  onClose,
  title,
  subtitle,
  children,
  centered = false,
}: AppSheetModalProps) {
  const { colors, hapticsEnabled } = useTheme();
  const { height: windowHeight } = useWindowDimensions();
  const insets = useSafeAreaInsets();
  const [mounted, setMounted] = useState(visible);
  const [headerHeight, setHeaderHeight] = useState(76);
  const [keyboardHeight, setKeyboardHeight] = useState(0);
  const [rootLayoutHeight, setRootLayoutHeight] = useState(0);
  const fullWindowHeightRef = useRef(windowHeight);
  if (keyboardHeight === 0 && windowHeight > 0) {
    fullWindowHeightRef.current = Math.max(windowHeight, rootLayoutHeight || 0);
  }
  const scrollRef = useRef<ScrollView | null>(null);
  const translateY = useRef(new Animated.Value(centered ? 0 : 420)).current;
  const backdropOpacity = useRef(new Animated.Value(0)).current;
  const onCloseRef = useRef(onClose);
  const hapticsRef = useRef(hapticsEnabled);
  onCloseRef.current = onClose;
  hapticsRef.current = hapticsEnabled;

  useEffect(() => {
    if (!visible) {
      setKeyboardHeight(0);
      return;
    }
    const showEvent = Platform.OS === "ios" ? "keyboardWillShow" : "keyboardDidShow";
    const hideEvent = Platform.OS === "ios" ? "keyboardWillHide" : "keyboardDidHide";
    const showSub = Keyboard.addListener(showEvent, (e) => {
      setKeyboardHeight(Math.max(0, e.endCoordinates?.height ?? 0));
    });
    const hideSub = Keyboard.addListener(hideEvent, () => {
      setKeyboardHeight(0);
    });
    return () => {
      showSub.remove();
      hideSub.remove();
    };
  }, [visible]);

  useEffect(() => {
    if (visible) {
      scrollRef.current?.scrollTo({ y: 0, animated: false });
    }
  }, [visible, title]);

  useEffect(() => {
    if (visible) {
      setMounted(true);
      if (centered) {
        translateY.setValue(18);
        backdropOpacity.setValue(0);
        Animated.parallel([
          Animated.timing(backdropOpacity, {
            toValue: 1,
            duration: 150,
            useNativeDriver: true,
          }),
          Animated.spring(translateY, {
            toValue: 0,
            speed: 24,
            bounciness: 3,
            useNativeDriver: true,
          }),
        ]).start();
      } else {
        translateY.setValue(320);
        backdropOpacity.setValue(0);
        Animated.parallel([
          Animated.timing(backdropOpacity, {
            toValue: 1,
            duration: 160,
            useNativeDriver: true,
          }),
          Animated.spring(translateY, {
            toValue: 0,
            damping: 26,
            stiffness: 290,
            mass: 0.8,
            useNativeDriver: true,
          }),
        ]).start();
      }
    } else {
      setMounted(false);
    }
  }, [visible, centered, translateY, backdropOpacity]);

  const animateClose = () => {
    Animated.parallel([
      Animated.timing(backdropOpacity, {
        toValue: 0,
        duration: 150,
        useNativeDriver: true,
      }),
      Animated.timing(translateY, {
        toValue: centered ? 24 : 460,
        duration: 165,
        useNativeDriver: true,
      }),
    ]).start(() => {
      onCloseRef.current();
    });
  };

  const panResponder = useMemo(
    () =>
      PanResponder.create({
        onStartShouldSetPanResponder: () => false,
        onMoveShouldSetPanResponder: (_, g) =>
          !centered && Math.abs(g.dy) > 6 && Math.abs(g.dy) > Math.abs(g.dx) * 1.1,
        onPanResponderMove: (_, g) => {
          if (g.dy >= 0) {
            translateY.setValue(g.dy);
            const nextOpacity = Math.max(0.2, 1 - g.dy / 380);
            backdropOpacity.setValue(nextOpacity);
          } else {
            // Leve resistência elástica ao puxar para cima
            translateY.setValue(Math.max(-18, g.dy * 0.14));
          }
        },
        onPanResponderRelease: (_, g) => {
          if (g.dy > DISMISS_OFFSET || g.vy > DISMISS_VELOCITY) {
            if (hapticsRef.current) fitraaNative.vibrate("tick");
            Animated.parallel([
              Animated.timing(backdropOpacity, {
                toValue: 0,
                duration: 145,
                useNativeDriver: true,
              }),
              Animated.timing(translateY, {
                toValue: 520,
                duration: 160,
                useNativeDriver: true,
              }),
            ]).start(() => {
              onCloseRef.current();
            });
          } else {
            Animated.parallel([
              Animated.spring(translateY, {
                toValue: 0,
                damping: 22,
                stiffness: 260,
                useNativeDriver: true,
              }),
              Animated.timing(backdropOpacity, {
                toValue: 1,
                duration: 140,
                useNativeDriver: true,
              }),
            ]).start();
          }
        },
        onPanResponderTerminate: () => {
          Animated.parallel([
            Animated.spring(translateY, {
              toValue: 0,
              damping: 22,
              stiffness: 260,
              useNativeDriver: true,
            }),
            Animated.timing(backdropOpacity, {
              toValue: 1,
              duration: 140,
              useNativeDriver: true,
            }),
          ]).start();
        },
      }),
    [centered, translateY, backdropOpacity]
  );

  if (!mounted && !visible) {
    return null;
  }

  // Exact pixel sizing using REAL DialogRootViewGroup onLayout height + safe-area + keyboard.
  // Fixes Android double-shift bug where RN Modal natively shrinks via SOFT_INPUT_ADJUST_RESIZE
  // while useWindowDimensions().height stays unchanged, previously shoving inputs off-top.
  const safeTop = Math.max(insets.top, 28);
  const safeBottom = Math.max(insets.bottom, 22);
  const fullH = Math.max(fullWindowHeightRef.current, windowHeight);
  const dialogShrankNatively =
    Platform.OS === "android" &&
    keyboardHeight > 0 &&
    rootLayoutHeight > 0 &&
    fullH - rootLayoutHeight > 40;
  const windowResizedForKeyboard =
    dialogShrankNatively ||
    (keyboardHeight > 0 && fullH - windowHeight > 40);
  const keyboardPad =
    keyboardHeight > 0 && !windowResizedForKeyboard ? keyboardHeight + 8 : 0;
  const visibleHeight =
    keyboardHeight > 0
      ? dialogShrankNatively
        ? rootLayoutHeight
        : Math.min(windowHeight, fullH - keyboardHeight)
      : rootLayoutHeight > 0
        ? Math.min(windowHeight, rootLayoutHeight)
        : windowHeight;
  const usableHeight = Math.max(
    220,
    visibleHeight - safeTop - (centered ? safeBottom : 10)
  );
  const maxCardHeight = centered
    ? Math.max(220, Math.floor(usableHeight * 0.92))
    : Math.max(230, Math.floor(usableHeight * 0.94));
  const maxScrollHeight = Math.max(120, maxCardHeight - headerHeight - 4);

  return (
    <Modal
      visible={visible}
      transparent
      animationType="none"
      statusBarTranslucent
      onRequestClose={animateClose}
    >
      <View
        onLayout={(e) => {
          const h = Math.round(e.nativeEvent.layout.height);
          if (h > 0 && Math.abs(h - rootLayoutHeight) > 2) {
            setRootLayoutHeight(h);
          }
        }}
        style={[
          styles.root,
          centered ? styles.centeredBackdrop : styles.sheetBackdrop,
          {
            paddingTop: safeTop,
            paddingBottom: centered
              ? Math.max(safeBottom, keyboardPad)
              : keyboardPad,
          },
        ]}
      >
        <Animated.View
          style={[
            StyleSheet.absoluteFill,
            styles.backdropBg,
            { opacity: backdropOpacity },
          ]}
        >
          <Pressable style={StyleSheet.absoluteFill} onPress={animateClose} />
        </Animated.View>

        <Animated.View
          style={[
            centered ? styles.centerCard : styles.sheetCard,
            {
              maxHeight: maxCardHeight,
              backgroundColor: colors.surface,
              borderColor: colors.border,
              transform: [{ translateY }],
            },
          ]}
        >
          <View
            onLayout={(e) => {
              const h = Math.ceil(e.nativeEvent.layout.height);
              if (h > 0 && Math.abs(h - headerHeight) > 1) {
                setHeaderHeight(h);
              }
            }}
            {...(!centered ? panResponder.panHandlers : {})}
          >
            {!centered ? (
              <View style={styles.handleHitArea}>
                <View style={[styles.handle, { backgroundColor: colors.inkMuted }]} />
              </View>
            ) : null}
            <View style={[styles.header, { borderBottomColor: colors.border }]}>
              <View style={{ flex: 1 }}>
                <Text style={[styles.title, { color: colors.ink }]} numberOfLines={2}>
                  {title}
                </Text>
                {subtitle ? (
                  <Text
                    style={[styles.subtitle, { color: colors.inkMuted }]}
                    numberOfLines={2}
                  >
                    {subtitle}
                  </Text>
                ) : null}
              </View>
              <Pressable
                onPress={animateClose}
                hitSlop={12}
                style={({ pressed }) => [
                  styles.closeBtn,
                  {
                    backgroundColor: colors.surfaceAlt,
                    borderColor: colors.border,
                    opacity: pressed ? 0.7 : 1,
                  },
                ]}
              >
                <X size={18} color={colors.inkSecondary} />
              </Pressable>
            </View>
          </View>

          <ScrollView
            ref={scrollRef}
            style={{ flexGrow: 0, flexShrink: 1, maxHeight: maxScrollHeight }}
            contentContainerStyle={[
              styles.body,
              {
                paddingBottom: centered
                  ? 26
                  : Math.max(28, safeBottom + 10),
              },
            ]}
            showsVerticalScrollIndicator
            nestedScrollEnabled
            overScrollMode="always"
            keyboardShouldPersistTaps="handled"
          >
            {children}
          </ScrollView>
        </Animated.View>
      </View>
    </Modal>
  );
}

interface ConfirmDialogProps {
  visible: boolean;
  title: string;
  message: string;
  confirmLabel?: string;
  cancelLabel?: string;
  destructive?: boolean;
  busy?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

export function ConfirmDialog({
  visible,
  title,
  message,
  confirmLabel = "Confirmar",
  cancelLabel = "Cancelar",
  destructive = false,
  busy = false,
  onConfirm,
  onCancel,
}: ConfirmDialogProps) {
  const { colors } = useTheme();
  return (
    <AppSheetModal visible={visible} onClose={onCancel} title={title} centered>
      <Text style={[styles.confirmMsg, { color: colors.inkSecondary }]}>
        {message}
      </Text>
      <View style={styles.confirmRow}>
        <Pressable
          onPress={onCancel}
          disabled={busy}
          style={({ pressed }) => [
            styles.btnSecondary,
            {
              backgroundColor: colors.surfaceAlt,
              borderColor: colors.border,
              opacity: pressed ? 0.78 : 1,
            },
          ]}
        >
          <Text style={[styles.btnText, { color: colors.ink }]}>
            {cancelLabel}
          </Text>
        </Pressable>
        <Pressable
          onPress={onConfirm}
          disabled={busy}
          style={({ pressed }) => [
            styles.btnPrimary,
            {
              backgroundColor: destructive ? colors.danger : colors.accent,
              opacity: busy ? 0.6 : pressed ? 0.82 : 1,
            },
          ]}
        >
          <Text
            style={[
              styles.btnText,
              { color: destructive ? "#FFFFFF" : colors.onAccent },
            ]}
          >
            {busy ? "Aguarde..." : confirmLabel}
          </Text>
        </Pressable>
      </View>
    </AppSheetModal>
  );
}

const styles = StyleSheet.create({
  root: {
    flex: 1,
  },
  backdropBg: {
    backgroundColor: "rgba(0,0,0,0.72)",
  },
  sheetBackdrop: {
    justifyContent: "flex-end",
  },
  centeredBackdrop: {
    justifyContent: "center",
    paddingHorizontal: 18,
  },
  sheetCard: {
    borderTopLeftRadius: 24,
    borderTopRightRadius: 24,
    borderTopWidth: 1,
    borderLeftWidth: 1,
    borderRightWidth: 1,
    overflow: "hidden",
  },
  centerCard: {
    borderRadius: 22,
    borderWidth: 1,
    overflow: "hidden",
  },
  handleHitArea: {
    paddingTop: 12,
    paddingBottom: 6,
    alignItems: "center",
    justifyContent: "center",
  },
  handle: {
    width: 44,
    height: 4.5,
    borderRadius: 3,
    opacity: 0.45,
  },
  header: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 12,
    paddingHorizontal: 18,
    paddingTop: 8,
    paddingBottom: 14,
    borderBottomWidth: 1,
  },
  title: {
    fontSize: 17,
    fontWeight: "800",
  },
  subtitle: {
    fontSize: 12,
    marginTop: 2,
  },
  closeBtn: {
    width: 34,
    height: 34,
    borderRadius: 17,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  body: {
    paddingHorizontal: 18,
    paddingTop: 16,
    paddingBottom: 18,
  },
  confirmMsg: {
    fontSize: 14,
    lineHeight: 20,
    marginBottom: 18,
  },
  confirmRow: {
    flexDirection: "row",
    gap: 10,
  },
  btnSecondary: {
    flex: 1,
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  btnPrimary: {
    flex: 1,
    height: 46,
    borderRadius: 14,
    alignItems: "center",
    justifyContent: "center",
  },
  btnText: {
    fontSize: 14,
    fontWeight: "700",
  },
});
