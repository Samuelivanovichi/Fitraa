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
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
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
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

class FitraaNativeModule(private val ctx: ReactApplicationContext) :
    ReactContextBaseJavaModule(ctx) {

    private val audioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioLock = Any()
    @Volatile
    private var activeTrack: AudioTrack? = null

    override fun getName(): String = "FitraaNative"

    override fun invalidate() {
        super.invalidate()
        synchronized(audioLock) {
            try {
                activeTrack?.stop()
                activeTrack?.release()
            } catch (_: Exception) {
            }
            activeTrack = null
        }
    }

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
    fun playGymCue(kind: String, profile: String?) {
        val resolvedProfile = (profile ?: "TACTICAL_BEEP").trim().uppercase()
        audioExecutor.execute {
            try {
                val sampleRate = 44100
                val pcm = synthesizeCue(kind, resolvedProfile, sampleRate)
                if (pcm.isEmpty()) return@execute
                val bufferBytes = pcm.size * 2
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    track.release()
                    return@execute
                }

                track.write(pcm, 0, pcm.size)

                synchronized(audioLock) {
                    val prev = activeTrack
                    activeTrack = track
                    if (prev != null) {
                        try { prev.stop() } catch (_: Exception) {}
                        try { prev.release() } catch (_: Exception) {}
                    }
                }

                track.play()

                val durationMs = (pcm.size * 1000L) / sampleRate
                mainHandler.postDelayed({
                    synchronized(audioLock) {
                        if (activeTrack === track) {
                            activeTrack = null
                        }
                    }
                    try { track.stop() } catch (_: Exception) {}
                    try { track.release() } catch (_: Exception) {}
                }, durationMs + 260L)
            } catch (_: Exception) {
            }
        }
    }

    private fun mixSegment(
        buf: DoubleArray,
        sr: Int,
        startMs: Int,
        durMs: Int,
        gain: Double,
        fadeInMs: Double = 4.0,
        fadeOutMs: Double = 8.0,
        gen: (t: Double, progress: Double) -> Double
    ) {
        val startIdx = max(0, (startMs * sr) / 1000)
        val totalSamples = max(1, (durMs * sr) / 1000)
        val endIdx = min(buf.size, startIdx + totalSamples)
        val fadeInSamples = max(1.0, fadeInMs * sr / 1000.0)
        val fadeOutSamples = max(1.0, fadeOutMs * sr / 1000.0)
        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val t = local.toDouble() / sr.toDouble()
            val progress = local.toDouble() / totalSamples.toDouble()
            var env = 1.0
            if (local < fadeInSamples) {
                env *= local.toDouble() / fadeInSamples
            }
            val rem = totalSamples - 1 - local
            if (rem < fadeOutSamples) {
                env *= max(0.0, rem.toDouble() / fadeOutSamples)
            }
            buf[i] += gen(t, progress) * env * gain
        }
    }

    private fun synthesizeCue(kind: String, profile: String, sr: Int): ShortArray {
        val totalMs = when (profile) {
            "BOXING_BELL" -> when (kind) {
                "workout_done" -> 1180
                "rest_end" -> 940
                "countdown" -> 260
                else -> 540
            }
            "ZEN_GONG" -> when (kind) {
                "workout_done" -> 1360
                "rest_end" -> 1080
                "countdown" -> 260
                else -> 620
            }
            "SOFT_CHIME" -> when (kind) {
                "workout_done" -> 980
                "rest_end" -> 820
                "countdown" -> 180
                else -> 460
            }
            "GYM_WHISTLE" -> when (kind) {
                "workout_done" -> 660
                "rest_end" -> 380
                "countdown" -> 130
                else -> 210
            }
            "CYBER_SYNTH" -> when (kind) {
                "workout_done" -> 680
                "rest_end" -> 520
                "countdown" -> 120
                else -> 240
            }
            "CLEAN_DIGITAL" -> when (kind) {
                "workout_done" -> 760
                "rest_end" -> 540
                "countdown" -> 110
                else -> 320
            }
            "DEEP_PULSE" -> when (kind) {
                "workout_done" -> 740
                "rest_end" -> 520
                "countdown" -> 170
                else -> 240
            }
            else -> when (kind) { // TACTICAL_BEEP
                "workout_done" -> 520
                "rest_end" -> 300
                "countdown" -> 90
                else -> 120
            }
        }

        val buf = DoubleArray((totalMs * sr) / 1000)
        val twoPi = 2.0 * PI

        when (profile) {
            "BOXING_BELL" -> {
                fun strike(startMs: Int, durMs: Int, amp: Double) {
                    var seed = 1337L + startMs * 31L
                    mixSegment(buf, sr, startMs, durMs, amp, 1.5, 45.0) { t, _ ->
                        seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
                        val noise = ((seed.toDouble() / 0x7fffffff.toDouble()) * 2.0 - 1.0)
                        val strikeTransient = noise * exp(-t * 140.0) * 0.45
                        val p1 = sin(twoPi * 685.0 * t) * exp(-t * 3.2) * 0.48
                        val p2 = sin(twoPi * 1380.0 * t) * exp(-t * 4.5) * 0.30
                        val p3 = sin(twoPi * 2115.0 * t) * exp(-t * 6.4) * 0.22
                        val p4 = sin(twoPi * 2945.0 * t) * exp(-t * 8.5) * 0.14
                        val p5 = sin(twoPi * 3880.0 * t) * exp(-t * 11.5) * 0.08
                        strikeTransient + p1 + p2 + p3 + p4 + p5
                    }
                }
                when (kind) {
                    "countdown" -> strike(0, 240, 0.72)
                    "workout_done" -> {
                        strike(0, 560, 0.85)
                        strike(185, 560, 0.88)
                        strike(370, 780, 0.92)
                    }
                    "prompt" -> strike(0, 500, 0.80)
                    else -> {
                        strike(0, 520, 0.86)
                        strike(210, 710, 0.90)
                    }
                }
            }

            "CLEAN_DIGITAL" -> {
                fun note(startMs: Int, durMs: Int, freq: Double, amp: Double) {
                    mixSegment(buf, sr, startMs, durMs, amp, 5.0, 28.0) { t, _ ->
                        val decay = exp(-t * 6.5)
                        (sin(twoPi * freq * t) * 0.82 + sin(twoPi * freq * 2.0 * t) * 0.18) * decay
                    }
                }
                when (kind) {
                    "countdown" -> note(0, 95, 880.0, 0.68)
                    "workout_done" -> {
                        note(0, 220, 1046.5, 0.72)
                        note(95, 220, 1318.5, 0.74)
                        note(190, 240, 1568.0, 0.76)
                        note(295, 440, 2093.0, 0.82)
                    }
                    "prompt" -> {
                        note(0, 160, 880.0, 0.70)
                        note(105, 195, 1108.7, 0.74)
                    }
                    else -> {
                        note(0, 210, 1046.5, 0.72)
                        note(95, 220, 1318.5, 0.75)
                        note(190, 330, 1568.0, 0.80)
                    }
                }
            }

            "DEEP_PULSE" -> {
                fun pulse(startMs: Int, durMs: Int, fStart: Double, fEnd: Double, amp: Double) {
                    var phase1 = 0.0
                    var phase2 = 0.0
                    var phase3 = 0.0
                    mixSegment(buf, sr, startMs, durMs, amp, 5.0, 24.0) { t, p ->
                        val freq = fEnd + (fStart - fEnd) * exp(-t * 16.0)
                        phase1 += twoPi * freq / sr
                        phase2 += twoPi * (freq * 2.0) / sr
                        phase3 += twoPi * (freq * 3.0) / sr
                        val body = exp(-t * 7.2) * (1.0 - 0.15 * p)
                        (sin(phase1) * 0.56 + sin(phase2) * 0.30 + sin(phase3) * 0.14) * body
                    }
                }
                when (kind) {
                    "countdown" -> pulse(0, 155, 150.0, 82.0, 0.85)
                    "workout_done" -> {
                        pulse(0, 210, 155.0, 78.0, 0.88)
                        pulse(185, 210, 185.0, 98.0, 0.90)
                        pulse(370, 340, 225.0, 118.0, 0.94)
                    }
                    "prompt" -> pulse(0, 220, 165.0, 88.0, 0.85)
                    else -> {
                        pulse(0, 220, 160.0, 76.0, 0.90)
                        pulse(210, 285, 185.0, 88.0, 0.94)
                    }
                }
            }

            "SOFT_CHIME" -> {
                fun chime(startMs: Int, durMs: Int, freq: Double, amp: Double) {
                    mixSegment(buf, sr, startMs, durMs, amp, 14.0, 40.0) { t, _ ->
                        val env = exp(-t * 4.2)
                        (sin(twoPi * freq * t) * 0.90 + sin(twoPi * freq * 3.0 * t) * 0.10 * exp(-t * 12.0)) * env
                    }
                }
                when (kind) {
                    "countdown" -> chime(0, 165, 587.33, 0.62)
                    "workout_done" -> {
                        chime(0, 360, 523.25, 0.52)
                        chime(85, 380, 659.25, 0.52)
                        chime(170, 420, 783.99, 0.54)
                        chime(255, 480, 987.77, 0.54)
                        chime(345, 610, 1046.50, 0.60)
                    }
                    "prompt" -> {
                        chime(0, 240, 659.25, 0.58)
                        chime(110, 320, 783.99, 0.60)
                    }
                    else -> {
                        chime(0, 420, 523.25, 0.50)
                        chime(75, 460, 659.25, 0.50)
                        chime(150, 500, 783.99, 0.52)
                        chime(225, 560, 987.77, 0.52)
                    }
                }
            }

            "GYM_WHISTLE" -> {
                fun blast(startMs: Int, durMs: Int, baseFreq: Double, amp: Double) {
                    var phase = 0.0
                    var phase2 = 0.0
                    var seed = 9001L + startMs * 17L
                    mixSegment(buf, sr, startMs, durMs, amp, 8.0, 16.0) { t, _ ->
                        seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
                        val air = ((seed.toDouble() / 0x7fffffff.toDouble()) * 2.0 - 1.0) * 0.07
                        val pea = sin(twoPi * 34.0 * t)
                        val f = baseFreq + 75.0 * pea
                        phase += twoPi * f / sr
                        phase2 += twoPi * (f * 2.0) / sr
                        val am = 0.68 + 0.32 * pea
                        (sin(phase) * 0.78 + sin(phase2) * 0.16) * am + air
                    }
                }
                when (kind) {
                    "countdown" -> blast(0, 115, 2760.0, 0.68)
                    "workout_done" -> {
                        blast(0, 155, 2820.0, 0.76)
                        blast(240, 395, 2900.0, 0.80)
                    }
                    "prompt" -> blast(0, 185, 2800.0, 0.72)
                    else -> blast(0, 355, 2840.0, 0.78)
                }
            }

            "CYBER_SYNTH" -> {
                fun synthStep(startMs: Int, durMs: Int, freq: Double, amp: Double) {
                    mixSegment(buf, sr, startMs, durMs, amp, 3.0, 16.0) { t, _ ->
                        val f2 = freq * 1.007
                        val bright = exp(-t * 5.0)
                        val s1 = sin(twoPi * freq * t) * 0.55 +
                            sin(twoPi * freq * 2.0 * t) * 0.25 * bright +
                            sin(twoPi * freq * 3.0 * t) * 0.14 * bright +
                            sin(twoPi * freq * 4.0 * t) * 0.08 * bright
                        val s2 = sin(twoPi * f2 * t) * 0.45 +
                            sin(twoPi * f2 * 2.0 * t) * 0.20 * bright
                        tanh((s1 + s2) * 1.15) * exp(-t * 3.8)
                    }
                }
                when (kind) {
                    "countdown" -> synthStep(0, 105, 659.25, 0.68)
                    "workout_done" -> {
                        synthStep(0, 100, 440.0, 0.68)
                        synthStep(75, 100, 554.37, 0.70)
                        synthStep(150, 100, 659.25, 0.72)
                        synthStep(225, 130, 880.0, 0.74)
                        synthStep(320, 340, 1108.73, 0.78)
                    }
                    "prompt" -> {
                        synthStep(0, 110, 523.25, 0.68)
                        synthStep(90, 135, 783.99, 0.72)
                    }
                    else -> {
                        synthStep(0, 95, 440.0, 0.68)
                        synthStep(70, 95, 554.37, 0.70)
                        synthStep(140, 95, 659.25, 0.72)
                        synthStep(210, 290, 880.0, 0.76)
                    }
                }
            }

            "ZEN_GONG" -> {
                fun gong(startMs: Int, durMs: Int, baseFreq: Double, amp: Double) {
                    mixSegment(buf, sr, startMs, durMs, amp, 32.0, 85.0) { t, _ ->
                        val shimmer = 0.84 + 0.16 * sin(twoPi * 3.5 * t)
                        val h1 = sin(twoPi * baseFreq * t) * exp(-t * 2.2) * 0.50
                        val h2 = sin(twoPi * baseFreq * 2.0 * t) * exp(-t * 2.9) * 0.26
                        val h3 = sin(twoPi * baseFreq * 2.78 * t) * exp(-t * 3.8) * 0.16
                        val h4 = sin(twoPi * baseFreq * 4.02 * t) * exp(-t * 5.2) * 0.10
                        (h1 + h2 + h3 + h4) * shimmer
                    }
                }
                when (kind) {
                    "countdown" -> gong(0, 240, 293.66, 0.72)
                    "workout_done" -> {
                        gong(0, 900, 196.0, 0.78)
                        gong(320, 1020, 293.66, 0.80)
                    }
                    "prompt" -> gong(0, 580, 246.94, 0.76)
                    else -> gong(0, 1040, 220.0, 0.86)
                }
            }

            else -> { // TACTICAL_BEEP
                fun pip(startMs: Int, durMs: Int, freq: Double, amp: Double) {
                    mixSegment(buf, sr, startMs, durMs, amp, 3.0, 5.0) { t, _ ->
                        tanh(sin(twoPi * freq * t) * 2.1) * 0.82
                    }
                }
                when (kind) {
                    "countdown" -> pip(0, 72, 2100.0, 0.68)
                    "workout_done" -> {
                        pip(0, 85, 2000.0, 0.72)
                        pip(125, 85, 2480.0, 0.75)
                        pip(255, 235, 2960.0, 0.80)
                    }
                    "prompt" -> pip(0, 95, 2250.0, 0.70)
                    else -> {
                        pip(0, 80, 2480.0, 0.75)
                        pip(135, 145, 2480.0, 0.80)
                    }
                }
            }
        }

        val out = ShortArray(buf.size)
        for (i in buf.indices) {
            val clamped = max(-0.95, min(0.95, buf[i]))
            out[i] = (clamped * 32767.0).toInt().toShort()
        }
        return out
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
