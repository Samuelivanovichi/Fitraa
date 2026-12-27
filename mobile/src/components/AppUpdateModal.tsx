import React, { useEffect, useRef, useState } from "react";
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  View,
} from "react-native";
import { Download, RefreshCw, ShieldCheck } from "lucide-react-native";
import { useTheme } from "../contexts/ThemeContext";
import { AppSheetModal } from "./AppModal";
import {
  checkForAppUpdate,
  startUpdateDownload,
  type ActiveDownloadHandle,
  type AppUpdateInfo,
} from "../lib/appUpdater";
import { fitraaNative } from "../lib/nativeBridge";

interface AppUpdateModalProps {
  externalUpdate?: AppUpdateInfo | null;
  onDismissExternal?: () => void;
  autoCheck?: boolean;
}

export function AppUpdateModal({
  externalUpdate = null,
  onDismissExternal,
  autoCheck = false,
}: AppUpdateModalProps) {
  const { colors } = useTheme();
  const [autoUpdate, setAutoUpdate] = useState<AppUpdateInfo | null>(null);
  const [downloading, setDownloading] = useState(false);
  const [progressPct, setProgressPct] = useState(0);
  const [downloadedMb, setDownloadedMb] = useState(0);
  const [totalMb, setTotalMb] = useState(0);
  const [pendingApkUri, setPendingApkUri] = useState<string | null>(null);
  const [needsPermission, setNeedsPermission] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const downloadHandleRef = useRef<ActiveDownloadHandle | null>(null);

  useEffect(() => {
    if (!autoCheck) return;
    let active = true;
    const timer = setTimeout(() => {
      void checkForAppUpdate().then((info) => {
        if (active && info) setAutoUpdate(info);
      });
    }, 1500);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [autoCheck]);

  const activeUpdate = externalUpdate ?? autoUpdate;

  const handleClose = () => {
    if (downloading) return;
    setError(null);
    setNeedsPermission(false);
    setPendingApkUri(null);
    if (externalUpdate && onDismissExternal) {
      onDismissExternal();
    } else {
      setAutoUpdate(null);
    }
  };

  const handleCancelDownload = async () => {
    if (downloadHandleRef.current) {
      await downloadHandleRef.current.cancel();
      downloadHandleRef.current = null;
    }
    setDownloading(false);
    setProgressPct(0);
  };

  const handleStartUpdate = async () => {
    if (!activeUpdate) return;
    setError(null);
    setNeedsPermission(false);

    if (pendingApkUri) {
      try {
        const res = await fitraaNative.installApk(pendingApkUri);
        if (res === "NEEDS_PERMISSION") {
          setNeedsPermission(true);
        } else {
          fitraaNative.vibrate("tap");
        }
      } catch (err) {
        setError(
          err instanceof Error
            ? err.message
            : "Não foi possível iniciar o instalador."
        );
      }
      return;
    }

    setDownloading(true);
    setProgressPct(0);
    setDownloadedMb(0);
    setTotalMb(
      activeUpdate.sizeBytes
        ? Math.round((activeUpdate.sizeBytes / 1048576) * 10) / 10
        : 0
    );

    const handle = startUpdateDownload(activeUpdate, (pct, dl, tot) => {
      setProgressPct(pct);
      setDownloadedMb(dl);
      setTotalMb(tot);
    });
    downloadHandleRef.current = handle;

    try {
      const res = await handle.promise;
      if (res.localUri) setPendingApkUri(res.localUri);
      if (res.status === "NEEDS_PERMISSION") {
        setNeedsPermission(true);
      } else {
        fitraaNative.vibrate("workout_done");
      }
    } catch (err) {
      if (downloadHandleRef.current) {
        setError(
          err instanceof Error
            ? err.message
            : "Erro ao baixar atualização. Tente novamente."
        );
      }
    } finally {
      downloadHandleRef.current = null;
      setDownloading(false);
    }
  };

  if (!activeUpdate) return null;

  const sizeLabel =
    activeUpdate.sizeBytes > 0
      ? `${(activeUpdate.sizeBytes / 1048576).toFixed(1)} MB`
      : "";

  return (
    <AppSheetModal
      visible={Boolean(activeUpdate)}
      onClose={handleClose}
      title="Nova versão disponível"
      subtitle={`Versão ${activeUpdate.currentVersion} → ${activeUpdate.latestVersion}${sizeLabel ? ` · ${sizeLabel}` : ""}`}
      centered
    >
      <View style={{ gap: 14 }}>
        <View
          style={[
            styles.notesBox,
            { backgroundColor: colors.canvas, borderColor: colors.border },
          ]}
        >
          <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
            {activeUpdate.releaseTitle}
          </Text>
          <View style={{ gap: 5, marginTop: 6 }}>
            {activeUpdate.releaseNotes
              .split("\n")
              .map((line) => line.trim())
              .filter(Boolean)
              .map((line, idx) => (
                <Text
                  key={idx}
                  style={{
                    color: colors.inkSecondary,
                    fontSize: 13,
                    lineHeight: 19,
                  }}
                >
                  {line}
                </Text>
              ))}
          </View>
        </View>

        {needsPermission ? (
          <View
            style={[
              styles.infoBox,
              {
                backgroundColor: `${colors.warning}1A`,
                borderColor: `${colors.warning}66`,
              },
            ]}
          >
            <ShieldCheck size={18} color={colors.warning} />
            <Text
              style={{
                color: colors.ink,
                fontSize: 12,
                lineHeight: 18,
                flex: 1,
              }}
            >
              Ative "Permitir desta fonte" nas configurações do Android e volte para tocar em Instalar agora.
            </Text>
          </View>
        ) : null}

        {error ? (
          <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700" }}>
            {error}
          </Text>
        ) : null}

        {downloading ? (
          <View style={{ gap: 10 }}>
            <View style={styles.progressRow}>
              <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                Baixando... {progressPct}%
              </Text>
              {totalMb > 0 ? (
                <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                  {downloadedMb} / {totalMb} MB
                </Text>
              ) : null}
            </View>
            <View
              style={[styles.track, { backgroundColor: colors.surfaceAlt }]}
            >
              <View
                style={[
                  styles.fill,
                  { backgroundColor: colors.accent, width: `${progressPct}%` },
                ]}
              />
            </View>
            <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between" }}>
              <ActivityIndicator size="small" color={colors.accent} />
              <Pressable onPress={handleCancelDownload} hitSlop={8}>
                <Text style={{ color: colors.inkMuted, fontSize: 12, fontWeight: "700" }}>
                  Cancelar download
                </Text>
              </Pressable>
            </View>
          </View>
        ) : (
          <View style={{ gap: 8 }}>
            <Pressable
              onPress={handleStartUpdate}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              {pendingApkUri ? (
                <>
                  <RefreshCw size={16} color={colors.onAccent} />
                  <Text
                    style={{
                      color: colors.onAccent,
                      fontWeight: "800",
                      fontSize: 14,
                    }}
                  >
                    Instalar agora
                  </Text>
                </>
              ) : (
                <>
                  <Download size={16} color={colors.onAccent} />
                  <Text
                    style={{
                      color: colors.onAccent,
                      fontWeight: "800",
                      fontSize: 14,
                    }}
                  >
                    Atualizar agora
                  </Text>
                </>
              )}
            </Pressable>

            <Pressable
              onPress={handleClose}
              style={[
                styles.secondaryBtn,
                {
                  backgroundColor: colors.surfaceAlt,
                  borderColor: colors.border,
                },
              ]}
            >
              <Text
                style={{ color: colors.ink, fontWeight: "700", fontSize: 14 }}
              >
                Agora não
              </Text>
            </Pressable>
          </View>
        )}
      </View>
    </AppSheetModal>
  );
}

const styles = StyleSheet.create({
  notesBox: {
    borderRadius: 14,
    borderWidth: 1,
    padding: 14,
  },
  infoBox: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    borderRadius: 14,
    borderWidth: 1,
    padding: 12,
  },
  progressRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  track: {
    height: 8,
    borderRadius: 4,
    overflow: "hidden",
  },
  fill: {
    height: "100%",
    borderRadius: 4,
  },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  secondaryBtn: {
    height: 44,
    borderRadius: 14,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
});
