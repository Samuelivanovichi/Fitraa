import React, { useEffect, useRef, useState } from "react";
import {
  ActivityIndicator,
  Keyboard,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  useWindowDimensions,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useLocalSearchParams, useRouter } from "expo-router";
import { CameraView, useCameraPermissions, type CameraType } from "expo-camera";
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import { Image } from "expo-image";
import {
  Camera,
  Image as ImageIcon,
  RotateCcw,
  Send,
  SwitchCamera,
  X,
  Zap,
  ZapOff,
} from "lucide-react-native";
import { useTheme } from "../src/contexts/ThemeContext";
import { socialApi } from "../src/lib/endpoints";
import { invalidateCachePrefix } from "../src/lib/sqliteCache";
import { fitraaNative } from "../src/lib/nativeBridge";
import type { WorkoutPostType } from "../src/lib/types";

export default function CameraStoryScreen() {
  const router = useRouter();
  const params = useLocalSearchParams<{ mode?: string }>();
  const { colors } = useTheme();

  const [permission, requestPermission] = useCameraPermissions();
  const cameraRef = useRef<CameraView | null>(null);

  const [postType, setPostType] = useState<WorkoutPostType>(
    params.mode === "FEED" ? "FEED" : "STORY"
  );
  const [facing, setFacing] = useState<CameraType>("back");
  const [flash, setFlash] = useState<"off" | "on">("off");
  const [capturedUri, setCapturedUri] = useState<string | null>(null);
  const [caption, setCaption] = useState("");
  const [capturing, setCapturing] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const { height: windowHeight } = useWindowDimensions();
  const [previewRootHeight, setPreviewRootHeight] = useState(0);
  const [keyboardHeight, setKeyboardHeight] = useState(0);

  useEffect(() => {
    const showEvent = Platform.OS === "ios" ? "keyboardWillShow" : "keyboardDidShow";
    const hideEvent = Platform.OS === "ios" ? "keyboardWillHide" : "keyboardDidHide";
    const showSub = Keyboard.addListener(showEvent, (e) => {
      setKeyboardHeight(e.endCoordinates?.height ?? 0);
    });
    const hideSub = Keyboard.addListener(hideEvent, () => {
      setKeyboardHeight(0);
    });
    return () => {
      showSub.remove();
      hideSub.remove();
    };
  }, []);

  // On Android fullScreenModal, only apply extra bottom padding if Android did not resize the window natively.
  const androidNativeResize =
    Platform.OS === "android" &&
    previewRootHeight > 0 &&
    windowHeight - previewRootHeight >= 80;
  const androidExtraKbPadding =
    Platform.OS === "android" && keyboardHeight > 0 && !androidNativeResize
      ? keyboardHeight
      : 0;

  const prepareCompressedUri = async (rawUri: string): Promise<string> => {
    try {
      const manipulated = await ImageManipulator.manipulateAsync(
        rawUri,
        [{ resize: { width: 1200 } }],
        { compress: 0.82, format: ImageManipulator.SaveFormat.JPEG }
      );
      return manipulated.uri;
    } catch {
      return rawUri;
    }
  };

  const handleCapture = async () => {
    if (!cameraRef.current || capturing) return;
    setCapturing(true);
    setError(null);
    try {
      const photo = await cameraRef.current.takePictureAsync({
        quality: 0.85,
        skipProcessing: false,
      });
      if (photo?.uri) {
        fitraaNative.vibrate("tap");
        setCapturedUri(photo.uri);
      }
    } catch {
      setError("Não foi possível tirar a foto. Tente novamente.");
    } finally {
      setCapturing(false);
    }
  };

  const handlePickGallery = async () => {
    setError(null);
    const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!perm.granted) {
      setError("Permita acesso a galeria para escolher uma foto.");
      return;
    }
    const result = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ["images"],
      allowsEditing: true,
      aspect: postType === "STORY" ? [9, 16] : [4, 5],
      quality: 0.88,
    });
    if (!result.canceled && result.assets[0]?.uri) {
      setCapturedUri(result.assets[0].uri);
    }
  };

  const handlePublish = async () => {
    if (!capturedUri || uploading) return;
    setUploading(true);
    setError(null);
    try {
      const compressed = await prepareCompressedUri(capturedUri);
      await socialApi.createPost(compressed, postType, caption.trim() || undefined);
      await invalidateCachePrefix("social_");
      fitraaNative.vibrate("workout_done");
      router.back();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Erro ao publicar foto. Verifique sua conexão."
      );
    } finally {
      setUploading(false);
    }
  };

  // Preview + Caption Screen after capture or gallery pick
  if (capturedUri) {
    return (
      <SafeAreaView
        style={styles.blackSafe}
        onLayout={(e) => {
          const h = e.nativeEvent.layout.height;
          if (h > 0 && Math.abs(h - previewRootHeight) > 4) {
            setPreviewRootHeight(h);
          }
        }}
      >
        <KeyboardAvoidingView
          style={{ flex: 1 }}
          behavior={Platform.OS === "ios" ? "padding" : undefined}
        >
          <View style={styles.previewTopBar}>
            <Pressable
              onPress={() => setCapturedUri(null)}
              style={styles.darkCircle}
            >
              <RotateCcw size={18} color="#FFFFFF" />
            </Pressable>

            <View style={styles.modePills}>
              {(["STORY", "FEED"] as WorkoutPostType[]).map((t) => {
                const active = postType === t;
                return (
                  <Pressable
                    key={t}
                    onPress={() => setPostType(t)}
                    style={[
                      styles.modePill,
                      active && { backgroundColor: colors.accent },
                    ]}
                  >
                    <Text
                      style={{
                        color: active ? colors.onAccent : "#D4D4D8",
                        fontSize: 12,
                        fontWeight: "800",
                      }}
                    >
                      {t === "STORY" ? "Story 24h" : "Feed 7d"}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <Pressable onPress={() => router.back()} style={styles.darkCircle}>
              <X size={18} color="#FFFFFF" />
            </Pressable>
          </View>

          <View style={styles.previewImageWrap}>
            <Image
              source={{ uri: capturedUri }}
              style={StyleSheet.absoluteFill}
              contentFit="cover"
            />
          </View>

          <View
            style={[
              styles.captionDock,
              androidExtraKbPadding > 0 && {
                paddingBottom: 16 + androidExtraKbPadding,
              },
            ]}
          >
            {error ? (
              <Text style={styles.errorBanner}>{error}</Text>
            ) : null}
            <View style={styles.captionRow}>
              <TextInput
                value={caption}
                onChangeText={setCaption}
                placeholder="Legenda do treino (opcional)..."
                placeholderTextColor="#A1A1AA"
                maxLength={220}
                style={styles.captionInput}
              />
              <Pressable
                onPress={handlePublish}
                disabled={uploading}
                style={[
                  styles.publishBtn,
                  { backgroundColor: colors.accent, opacity: uploading ? 0.6 : 1 },
                ]}
              >
                {uploading ? (
                  <ActivityIndicator size="small" color={colors.onAccent} />
                ) : (
                  <>
                    <Send size={16} color={colors.onAccent} />
                    <Text
                      style={{
                        color: colors.onAccent,
                        fontWeight: "800",
                        fontSize: 14,
                      }}
                    >
                      Publicar
                    </Text>
                  </>
                )}
              </Pressable>
            </View>
          </View>
        </KeyboardAvoidingView>
      </SafeAreaView>
    );
  }

  // Permission Prompt Screen
  if (!permission) {
    return (
      <View style={[styles.blackSafe, styles.centered]}>
        <ActivityIndicator color={colors.accent} />
      </View>
    );
  }

  if (!permission.granted) {
    return (
      <SafeAreaView style={[styles.blackSafe, styles.centered, { padding: 24 }]}>
        <Camera size={42} color={colors.accent} />
        <Text style={styles.permTitle}>Câmera para registrar seu treino</Text>
        <Text style={styles.permSub}>
          Tire fotos rápidas para seus Stories (24h) e Feed (7 dias) ou escolha da galeria.
        </Text>
        <Pressable
          onPress={requestPermission}
          style={[styles.permBtn, { backgroundColor: colors.accent }]}
        >
          <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 15 }}>
            Permitir câmera
          </Text>
        </Pressable>
        <Pressable onPress={handlePickGallery} style={styles.permSecondary}>
          <ImageIcon size={16} color="#FFFFFF" />
          <Text style={{ color: "#FFFFFF", fontWeight: "700", fontSize: 14 }}>
            Escolher da galeria
          </Text>
        </Pressable>
        <Pressable onPress={() => router.back()} style={{ marginTop: 14 }}>
          <Text style={{ color: "#A1A1AA", fontSize: 13 }}>Cancelar</Text>
        </Pressable>
      </SafeAreaView>
    );
  }

  return (
    <View style={styles.blackSafe}>
      <CameraView
        ref={cameraRef}
        style={StyleSheet.absoluteFill}
        facing={facing}
        flash={flash}
      />

      <SafeAreaView style={styles.overlaySafe} pointerEvents="box-none">
        {/* Top Controls */}
        <View style={styles.cameraTop}>
          <Pressable onPress={() => router.back()} style={styles.darkCircle}>
            <X size={20} color="#FFFFFF" />
          </Pressable>

          <View style={styles.modePills}>
            {(["STORY", "FEED"] as WorkoutPostType[]).map((t) => {
              const active = postType === t;
              return (
                <Pressable
                  key={t}
                  onPress={() => setPostType(t)}
                  style={[
                    styles.modePill,
                    active && { backgroundColor: colors.accent },
                  ]}
                >
                  <Text
                    style={{
                      color: active ? colors.onAccent : "#E4E4E7",
                      fontSize: 12,
                      fontWeight: "800",
                    }}
                  >
                    {t === "STORY" ? "Story 24h" : "Feed"}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Pressable
            onPress={() => setFlash((f) => (f === "off" ? "on" : "off"))}
            style={styles.darkCircle}
          >
            {flash === "on" ? (
              <Zap size={19} color="#FACC15" />
            ) : (
              <ZapOff size={19} color="#FFFFFF" />
            )}
          </Pressable>
        </View>

        {error ? <Text style={styles.cameraError}>{error}</Text> : null}

        {/* Bottom Shutter Row */}
        <View style={styles.shutterBar}>
          <Pressable onPress={handlePickGallery} style={styles.galleryBtn}>
            <ImageIcon size={22} color="#FFFFFF" />
            <Text style={styles.galleryLabel}>Galeria</Text>
          </Pressable>

          <Pressable
            onPress={handleCapture}
            disabled={capturing}
            style={styles.shutterOuter}
          >
            <View
              style={[
                styles.shutterInner,
                capturing && { transform: [{ scale: 0.85 }] },
              ]}
            />
          </Pressable>

          <Pressable
            onPress={() => setFacing((f) => (f === "back" ? "front" : "back"))}
            style={styles.galleryBtn}
          >
            <SwitchCamera size={22} color="#FFFFFF" />
            <Text style={styles.galleryLabel}>Virar</Text>
          </Pressable>
        </View>
      </SafeAreaView>
    </View>
  );
}

const styles = StyleSheet.create({
  blackSafe: { flex: 1, backgroundColor: "#000000" },
  centered: { alignItems: "center", justifyContent: "center", gap: 14 },
  overlaySafe: {
    flex: 1,
    justifyContent: "space-between",
    paddingHorizontal: 18,
    paddingBottom: 20,
  },
  cameraTop: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingTop: 8,
  },
  darkCircle: {
    width: 42,
    height: 42,
    borderRadius: 21,
    backgroundColor: "rgba(0,0,0,0.55)",
    alignItems: "center",
    justifyContent: "center",
  },
  modePills: {
    flexDirection: "row",
    backgroundColor: "rgba(0,0,0,0.58)",
    borderRadius: 999,
    padding: 4,
    gap: 4,
  },
  modePill: {
    paddingHorizontal: 14,
    paddingVertical: 7,
    borderRadius: 999,
  },
  cameraError: {
    color: "#FCA5A5",
    backgroundColor: "rgba(0,0,0,0.7)",
    padding: 10,
    borderRadius: 12,
    textAlign: "center",
    fontSize: 13,
    fontWeight: "600",
  },
  shutterBar: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 14,
    paddingBottom: 10,
  },
  galleryBtn: {
    width: 68,
    alignItems: "center",
    gap: 4,
  },
  galleryLabel: { color: "#FFFFFF", fontSize: 11, fontWeight: "700" },
  shutterOuter: {
    width: 78,
    height: 78,
    borderRadius: 39,
    borderWidth: 4,
    borderColor: "#FFFFFF",
    alignItems: "center",
    justifyContent: "center",
  },
  shutterInner: {
    width: 62,
    height: 62,
    borderRadius: 31,
    backgroundColor: "#FFFFFF",
  },
  previewTopBar: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 16,
    paddingVertical: 10,
  },
  previewImageWrap: {
    flex: 1,
    marginHorizontal: 14,
    borderRadius: 22,
    overflow: "hidden",
    backgroundColor: "#111114",
  },
  captionDock: {
    padding: 16,
    gap: 10,
  },
  errorBanner: {
    color: "#FCA5A5",
    fontSize: 13,
    fontWeight: "700",
    textAlign: "center",
  },
  captionRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  captionInput: {
    flex: 1,
    height: 48,
    borderRadius: 14,
    backgroundColor: "#18181D",
    borderWidth: 1,
    borderColor: "#27272F",
    paddingHorizontal: 14,
    color: "#FFFFFF",
    fontSize: 14,
  },
  publishBtn: {
    height: 48,
    paddingHorizontal: 18,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
  },
  permTitle: {
    color: "#FFFFFF",
    fontSize: 20,
    fontWeight: "900",
    textAlign: "center",
  },
  permSub: {
    color: "#A1A1AA",
    fontSize: 14,
    textAlign: "center",
    lineHeight: 20,
  },
  permBtn: {
    width: "100%",
    height: 50,
    borderRadius: 14,
    alignItems: "center",
    justifyContent: "center",
    marginTop: 8,
  },
  permSecondary: {
    width: "100%",
    height: 46,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: "#3F3F46",
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
});
