const {
  withAndroidManifest,
  withMainApplication,
  withDangerousMod,
} = require("@expo/config-plugins");
const fs = require("fs");
const path = require("path");

const FILE_PROVIDER_PATHS_XML = `<?xml version="1.0" encoding="utf-8"?>
<paths xmlns:android="http://schemas.android.com/apk/res/android">
    <cache-path name="apk_cache" path="." />
    <files-path name="apk_files" path="." />
</paths>
`;

const KOTLIN_MODULE_SOURCE = `package com.fitraa.app.nativebridge

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import java.io.File
import java.io.FileInputStream

class FitraaNativeModule(private val ctx: ReactApplicationContext) :
    ReactContextBaseJavaModule(ctx) {

    override fun getName(): String = "FitraaNative"

    @ReactMethod
    fun vibratePattern(kind: String) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            val timings = when (kind) {
                "rest_end" -> longArrayOf(0, 110, 70, 150)
                "workout_done" -> longArrayOf(0, 90, 60, 90, 60, 220)
                "tick" -> longArrayOf(0, 35)
                else -> longArrayOf(0, 65)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        } catch (_: Exception) {
        }
    }

    @ReactMethod
    fun playGymCue(kind: String) {
        try {
            val tone = when (kind) {
                "rest_end" -> ToneGenerator.TONE_PROP_ACK
                "workout_done" -> ToneGenerator.TONE_PROP_BEEP2
                "countdown" -> ToneGenerator.TONE_PROP_BEEP
                else -> ToneGenerator.TONE_PROP_PROMPT
            }
            val durationMs = when (kind) {
                "workout_done" -> 260
                "rest_end" -> 180
                else -> 110
            }
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            tg.startTone(tone, durationMs)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try { tg.release() } catch (_: Exception) {}
            }, durationMs.toLong() + 180L)
        } catch (_: Exception) {
        }
    }

    @ReactMethod
    fun saveImageToGallery(localFileUri: String, filename: String, promise: Promise) {
        try {
            val cleanPath = localFileUri.removePrefix("file://")
            val source = File(cleanPath)
            if (!source.exists()) {
                promise.reject("FILE_NOT_FOUND", "Arquivo nao encontrado")
                return
            }

            val resolver = ctx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/FITRAA"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Falha ao criar entrada na galeria")

            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(source).use { input ->
                    input.copyTo(out)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }

            promise.resolve(uri.toString())
        } catch (e: Exception) {
            promise.reject("GALLERY_SAVE_ERROR", e.message, e)
        }
    }

    @ReactMethod
    fun canInstallPackages(promise: Promise) {
        try {
            val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                ctx.packageManager.canRequestPackageInstalls()
            promise.resolve(allowed)
        } catch (e: Exception) {
            promise.reject("INSTALL_CHECK_ERROR", e.message, e)
        }
    }

    @ReactMethod
    fun installApk(localFileUri: String, promise: Promise) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !ctx.packageManager.canRequestPackageInstalls()
            ) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + ctx.packageName)
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(settingsIntent)
                promise.resolve("NEEDS_PERMISSION")
                return
            }

            val cleanPath = Uri.parse(localFileUri).path ?: localFileUri.removePrefix("file://")
            val apkFile = File(cleanPath)
            if (!apkFile.exists()) {
                promise.reject("APK_NOT_FOUND", "Arquivo APK nao encontrado no cache.")
                return
            }

            val contentUri = FileProvider.getUriForFile(
                ctx,
                ctx.packageName + ".fitraaupdater",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(installIntent)
            promise.resolve("STARTED")
        } catch (e: Exception) {
            promise.reject("APK_INSTALL_ERROR", e.message, e)
        }
    }

    @ReactMethod
    fun getDeviceTier(promise: Promise) {
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            val totalGb = memInfo.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)
            val map = Arguments.createMap().apply {
                putDouble("totalRamGb", Math.round(totalGb * 10.0) / 10.0)
                putInt("sdkInt", Build.VERSION.SDK_INT)
                putBoolean("lowRam", am?.isLowRamDevice == true)
            }
            promise.resolve(map)
        } catch (e: Exception) {
            promise.reject("DEVICE_INFO_ERROR", e.message, e)
        }
    }
}
`;

const KOTLIN_PACKAGE_SOURCE = `package com.fitraa.app.nativebridge

import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.uimanager.ViewManager

class FitraaNativePackage : ReactPackage {
    override fun createNativeModules(reactContext: ReactApplicationContext): List<NativeModule> {
        return listOf(FitraaNativeModule(reactContext))
    }

    override fun createViewManagers(reactContext: ReactApplicationContext): List<ViewManager<*, *>> {
        return emptyList()
    }
}
`;

function withFitraaNative(config) {
  config = withDangerousMod(config, [
    "android",
    async (modConfig) => {
      const platformRoot = modConfig.modRequest.platformProjectRoot;
      const targetDir = path.join(
        platformRoot,
        "app/src/main/java/com/fitraa/app/nativebridge"
      );
      fs.mkdirSync(targetDir, { recursive: true });
      fs.writeFileSync(
        path.join(targetDir, "FitraaNativeModule.kt"),
        KOTLIN_MODULE_SOURCE
      );
      fs.writeFileSync(
        path.join(targetDir, "FitraaNativePackage.kt"),
        KOTLIN_PACKAGE_SOURCE
      );

      const xmlDir = path.join(platformRoot, "app/src/main/res/xml");
      fs.mkdirSync(xmlDir, { recursive: true });
      fs.writeFileSync(
        path.join(xmlDir, "fitraa_updater_paths.xml"),
        FILE_PROVIDER_PATHS_XML
      );
      return modConfig;
    },
  ]);

  config = withAndroidManifest(config, (modConfig) => {
    const manifest = modConfig.modResults;
    const app = manifest.manifest.application?.[0];
    if (app) {
      if (!app.provider) app.provider = [];
      const authority = "${applicationId}.fitraaupdater";
      const alreadyExists = app.provider.some(
        (p) => p.$?.["android:authorities"] === authority
      );
      if (!alreadyExists) {
        app.provider.push({
          $: {
            "android:name": "androidx.core.content.FileProvider",
            "android:authorities": authority,
            "android:exported": "false",
            "android:grantUriPermissions": "true",
          },
          "meta-data": [
            {
              $: {
                "android:name": "android.support.FILE_PROVIDER_PATHS",
                "android:resource": "@xml/fitraa_updater_paths",
              },
            },
          ],
        });
      }
    }
    return modConfig;
  });

  config = withMainApplication(config, (modConfig) => {
    let src = modConfig.modResults.contents;
    if (!src.includes("import com.fitraa.app.nativebridge.FitraaNativePackage")) {
      src = src.replace(
        "package com.fitraa.app",
        "package com.fitraa.app\n\nimport com.fitraa.app.nativebridge.FitraaNativePackage"
      );
    }
    if (!src.includes("FitraaNativePackage()")) {
      if (src.includes("val packages = PackageList(this).packages")) {
        src = src.replace(
          "val packages = PackageList(this).packages",
          "val packages = PackageList(this).packages\n            packages.add(FitraaNativePackage())"
        );
      } else {
        src = src.replace(
          /PackageList\(this\)\.packages\.apply\s*\{/,
          "PackageList(this).packages.apply {\n              add(FitraaNativePackage())"
        );
      }
    }
    modConfig.modResults.contents = src;
    return modConfig;
  });

  return config;
}

module.exports = withFitraaNative;
