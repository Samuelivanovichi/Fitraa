import { NativeModules, Platform } from "react-native";
import * as Haptics from "expo-haptics";

interface FitraaNativeInterface {
  vibratePattern(kind: "tick" | "rest_end" | "workout_done" | "tap"): void;
  playGymCue(kind: "countdown" | "rest_end" | "workout_done" | "prompt"): void;
  saveImageToGallery(localFileUri: string, filename: string): Promise<string>;
  canInstallPackages(): Promise<boolean>;
  installApk(localFileUri: string): Promise<"STARTED" | "NEEDS_PERMISSION">;
  getDeviceTier(): Promise<{
    totalRamGb: number;
    sdkInt: number;
    lowRam: boolean;
  }>;
}

const nativeMod = NativeModules.FitraaNative as FitraaNativeInterface | undefined;

export const fitraaNative = {
  vibrate(kind: "tick" | "rest_end" | "workout_done" | "tap" = "tap") {
    if (Platform.OS === "android" && nativeMod?.vibratePattern) {
      try {
        nativeMod.vibratePattern(kind);
        return;
      } catch {
        /* fallback to expo-haptics */
      }
    }
    if (kind === "workout_done") {
      void Haptics.notificationAsync(Haptics.NotificationFeedbackType.Success);
    } else if (kind === "rest_end") {
      void Haptics.notificationAsync(Haptics.NotificationFeedbackType.Warning);
    } else if (kind === "tick") {
      void Haptics.selectionAsync();
    } else {
      void Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light);
    }
  },

  playCue(
    kind: "countdown" | "rest_end" | "workout_done" | "prompt",
    enabled = true
  ) {
    if (!enabled) return;
    if (Platform.OS === "android" && nativeMod?.playGymCue) {
      try {
        nativeMod.playGymCue(kind);
      } catch {
        /* ignore audio error */
      }
    }
  },

  async saveImageToGallery(
    localFileUri: string,
    filename: string
  ): Promise<string | null> {
    if (Platform.OS === "android" && nativeMod?.saveImageToGallery) {
      return nativeMod.saveImageToGallery(localFileUri, filename);
    }
    return null;
  },

  async canInstallPackages(): Promise<boolean> {
    if (Platform.OS === "android" && nativeMod?.canInstallPackages) {
      return nativeMod.canInstallPackages();
    }
    return false;
  },

  async installApk(
    localFileUri: string
  ): Promise<"STARTED" | "NEEDS_PERMISSION" | "UNSUPPORTED"> {
    if (Platform.OS === "android" && nativeMod?.installApk) {
      return nativeMod.installApk(localFileUri);
    }
    return "UNSUPPORTED";
  },

  async getDeviceTier() {
    if (Platform.OS === "android" && nativeMod?.getDeviceTier) {
      try {
        return await nativeMod.getDeviceTier();
      } catch {
        return null;
      }
    }
    return null;
  },
};
