import { NativeModules, Platform } from "react-native";
import * as Haptics from "expo-haptics";
import type { SoundProfile } from "./types";

interface FitraaNativeInterface {
  vibratePattern(kind: "tick" | "rest_end" | "workout_done" | "tap"): void;
  playGymCue(
    kind: "countdown" | "rest_end" | "workout_done" | "prompt",
    profile?: SoundProfile
  ): void;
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
let currentSoundProfile: SoundProfile = "TACTICAL_BEEP";

export const fitraaNative = {
  setSoundProfile(profile: SoundProfile) {
    currentSoundProfile = profile;
  },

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
    enabled = true,
    profile?: SoundProfile
  ) {
    if (!enabled) return;
    if (Platform.OS === "android" && nativeMod?.playGymCue) {
      try {
        nativeMod.playGymCue(kind, profile ?? currentSoundProfile);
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
