import Constants from "expo-constants";
import * as FileSystem from "expo-file-system";
import { Linking, Platform } from "react-native";
import { fitraaNative } from "./nativeBridge";

const GITHUB_LATEST_RELEASE_URL =
  "https://api.github.com/repos/Samuelivanovichi/Fitraa/releases/latest";

export interface AppUpdateInfo {
  currentVersion: string;
  latestVersion: string;
  releaseTitle: string;
  releaseNotes: string;
  downloadUrl: string;
  sizeBytes: number;
  htmlUrl: string;
}

export function getInstalledAppVersion(): string {
  return (Constants.expoConfig?.version || "3.5.0").trim();
}

export function compareSemver(a: string, b: string): number {
  const parse = (v: string) =>
    v
      .replace(/^v/i, "")
      .split("-")[0]
      .split(".")
      .map((n) => parseInt(n, 10) || 0);
  const pa = parse(a);
  const pb = parse(b);
  const len = Math.max(pa.length, pb.length, 3);
  for (let i = 0; i < len; i++) {
    const da = pa[i] ?? 0;
    const db = pb[i] ?? 0;
    if (da > db) return 1;
    if (da < db) return -1;
  }
  return 0;
}

function sanitizeReleaseNotes(raw: string | undefined, version: string): string {
  const lines = (raw || "")
    .replace(/\r\n/g, "\n")
    .split("\n")
    .map((line) =>
      line
        .replace(/\(?\s*app\s*100%\s*nativo\s*android\s*\)?\.?/gi, "")
        .replace(/atualiza[cç][aã]o\s+autom[aá]tica\s+fitraa\s+[\d.]+/gi, "")
        .replace(/[ \t]{2,}/g, " ")
        .trim()
    )
    .filter((line) => line.length > 0);

  if (lines.length === 0) {
    return `- Melhoria geral: desempenho e estabilidade na versão ${version}.`;
  }
  return lines.join("\n");
}

interface GitHubReleaseResponse {
  tag_name?: string;
  name?: string;
  body?: string;
  html_url?: string;
  assets?: {
    name?: string;
    browser_download_url?: string;
    size?: number;
  }[];
}

export async function checkForAppUpdate(): Promise<AppUpdateInfo | null> {
  if (Platform.OS !== "android") return null;

  const currentVersion = getInstalledAppVersion();
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 8000);

  try {
    const res = await fetch(GITHUB_LATEST_RELEASE_URL, {
      headers: {
        Accept: "application/vnd.github+json",
        "User-Agent": `FITRAA-Android/${currentVersion}`,
      },
      signal: controller.signal,
    });
    if (!res.ok) return null;

    const data = (await res.json()) as GitHubReleaseResponse;
    const rawTag = (data.tag_name || "").trim();
    const latestVersion = rawTag.replace(/^v/i, "");
    if (!latestVersion || compareSemver(latestVersion, currentVersion) <= 0) {
      return null;
    }

    const apkAsset = (data.assets || []).find(
      (a) =>
        a.name?.toLowerCase().endsWith(".apk") &&
        Boolean(a.browser_download_url)
    );
    if (!apkAsset?.browser_download_url) return null;

    return {
      currentVersion,
      latestVersion,
      releaseTitle: data.name?.trim() || `Fitraa ${latestVersion}`,
      releaseNotes: sanitizeReleaseNotes(data.body, latestVersion),
      downloadUrl: apkAsset.browser_download_url,
      sizeBytes: apkAsset.size || 0,
      htmlUrl:
        data.html_url ||
        "https://github.com/Samuelivanovichi/Fitraa/releases/latest",
    };
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

export interface ActiveDownloadHandle {
  promise: Promise<{
    status: "STARTED" | "NEEDS_PERMISSION" | "FALLBACK_BROWSER";
    localUri?: string;
  }>;
  cancel: () => Promise<void>;
}

export function startUpdateDownload(
  update: AppUpdateInfo,
  onProgress: (pct: number, downloadedMb: number, totalMb: number) => void
): ActiveDownloadHandle {
  const targetUri = `${FileSystem.cacheDirectory}fitraa-v${update.latestVersion}.apk`;

  let lastEmitAt = 0;
  let lastPct = -1;

  const downloadResumable = FileSystem.createDownloadResumable(
    update.downloadUrl,
    targetUri,
    {},
    (progress) => {
      const total = progress.totalBytesExpectedToWrite || update.sizeBytes || 1;
      const written = progress.totalBytesWritten || 0;
      const pct = Math.min(100, Math.max(0, Math.round((written / total) * 100)));
      const now = Date.now();
      if (pct === 100 || pct - lastPct >= 2 || now - lastEmitAt >= 180) {
        lastEmitAt = now;
        lastPct = pct;
        onProgress(
          pct,
          Math.round((written / 1048576) * 10) / 10,
          Math.round((total / 1048576) * 10) / 10
        );
      }
    }
  );

  const promise = (async () => {
    try {
      const existing = await FileSystem.getInfoAsync(targetUri);
      if (existing.exists) {
        await FileSystem.deleteAsync(targetUri, { idempotent: true });
      }
    } catch {
      /* ignore cleanup failure */
    }

    const result = await downloadResumable.downloadAsync();
    if (!result?.uri) {
      throw new Error("Falha ao baixar a atualização.");
    }

    const installResult = await fitraaNative.installApk(result.uri);
    if (installResult === "UNSUPPORTED") {
      await Linking.openURL(update.downloadUrl);
      return { status: "FALLBACK_BROWSER" as const, localUri: result.uri };
    }
    return { status: installResult, localUri: result.uri };
  })();

  return {
    promise,
    cancel: async () => {
      try {
        await downloadResumable.cancelAsync();
      } catch {
        /* ignore */
      }
    },
  };
}
