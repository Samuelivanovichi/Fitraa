import Constants from "expo-constants";
import * as SecureStore from "expo-secure-store";
import AsyncStorage from "@react-native-async-storage/async-storage";
import { Image } from "expo-image";
import type { AuthResponse, ProblemDetail, UserProfile } from "./types";
import { clearAllCache, setCacheOwner } from "./sqliteCache";
import { clearLocalWorkoutMemory } from "./localWorkoutStore";

const extra = (Constants.expoConfig?.extra ?? {}) as {
  apiUrl?: string;
  googleWebClientId?: string;
};

export const API_BASE_URL = (
  extra.apiUrl || "https://fitraa-backend-dzrg.onrender.com"
).replace(/\/+$/, "");

export const GOOGLE_WEB_CLIENT_ID = (
  extra.googleWebClientId ||
  "761733851958-3gbea1anmiojck7rq8eqqj6p76gh5tpp.apps.googleusercontent.com"
).trim();

const REFRESH_TOKEN_STORE_KEY = "fitraa_native_refresh_token_v1";
const ACCESS_TOKEN_STORE_KEY = "fitraa_native_access_token_v1";
const CACHED_USER_STORE_KEY = "fitraa_cached_user_v1";

let accessToken: string | null = null;
let sessionGeneration = 0;
let refreshPromise: Promise<RefreshOutcome> | null = null;
let onSessionInvalidated: (() => void) | null = null;

export type RefreshOutcome =
  | { status: "OK"; session: AuthResponse }
  | { status: "REVOKED" }
  | { status: "OFFLINE" };

export class ApiError extends Error {
  readonly status: number;
  readonly detail: string;
  readonly fieldErrors?: Record<string, string>;

  constructor(
    status: number,
    message: string,
    fieldErrors?: Record<string, string>
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.detail = message;
    this.fieldErrors = fieldErrors;
  }
}

export function getAccessToken(): string | null {
  return accessToken;
}

export function getSessionGeneration(): number {
  return sessionGeneration;
}

export function bumpSessionGeneration(): number {
  sessionGeneration += 1;
  return sessionGeneration;
}

export function registerSessionInvalidatedHandler(fn: (() => void) | null) {
  onSessionInvalidated = fn;
}

const SECURE_STORE_OPTS: SecureStore.SecureStoreOptions = {
  keychainAccessible: SecureStore.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
};

async function saveSecure(key: string, value: string | null | undefined) {
  try {
    if (value && value.trim()) {
      await SecureStore.setItemAsync(key, value.trim(), SECURE_STORE_OPTS);
    } else {
      await SecureStore.deleteItemAsync(key, SECURE_STORE_OPTS);
    }
  } catch {
    try {
      if (!value || !value.trim()) {
        await SecureStore.deleteItemAsync(key);
      }
    } catch {
      /* ignore secure store fallback */
    }
  }
}

async function readSecure(key: string): Promise<string | null> {
  try {
    return await SecureStore.getItemAsync(key, SECURE_STORE_OPTS);
  } catch {
    try {
      return await SecureStore.getItemAsync(key);
    } catch {
      return null;
    }
  }
}

export async function saveRefreshToken(token: string | null | undefined) {
  await saveSecure(REFRESH_TOKEN_STORE_KEY, token);
}

export async function readRefreshToken(): Promise<string | null> {
  return readSecure(REFRESH_TOKEN_STORE_KEY);
}

export async function saveCachedUser(user: UserProfile | null) {
  try {
    // Always wipe legacy plaintext AsyncStorage copy (LGPD Art. 46 health data minimization)
    void AsyncStorage.removeItem(CACHED_USER_STORE_KEY).catch(() => undefined);
    if (user) {
      const json = JSON.stringify(user);
      if (json.length <= 1900) {
        await saveSecure(CACHED_USER_STORE_KEY, json);
      } else {
        // Store compact identity-only snapshot inside hardware-backed SecureStore
        const minimal: Partial<UserProfile> = {
          id: user.id,
          email: user.email,
          fullName: user.fullName,
          onboardingCompleted: user.onboardingCompleted,
          weightUnit: user.weightUnit,
          soundEnabled: user.soundEnabled,
          soundProfile: user.soundProfile,
          accentColor: user.accentColor,
          themeMode: user.themeMode,
          themePreset: user.themePreset,
          language: user.language,
          avatarUrl: user.avatarUrl,
        };
        await saveSecure(CACHED_USER_STORE_KEY, JSON.stringify(minimal));
      }
    } else {
      await saveSecure(CACHED_USER_STORE_KEY, null);
    }
  } catch {
    /* ignore */
  }
}

export async function hydrateStoredSession(): Promise<{
  user: UserProfile;
  accessToken: string | null;
  refreshToken: string;
} | null> {
  try {
    const [storedRefresh, storedAccess, secureUser, legacyUser] = await Promise.all([
      readSecure(REFRESH_TOKEN_STORE_KEY),
      readSecure(ACCESS_TOKEN_STORE_KEY),
      readSecure(CACHED_USER_STORE_KEY),
      AsyncStorage.getItem(CACHED_USER_STORE_KEY),
    ]);
    const rawUser = secureUser || legacyUser;
    if (!storedRefresh || !rawUser) {
      return null;
    }
    const parsedUser = JSON.parse(rawUser) as UserProfile;
    if (!parsedUser?.id) return null;
    if (legacyUser && !secureUser) {
      // Migrate legacy user safely into SecureStore BEFORE removing AsyncStorage copy
      await saveCachedUser(parsedUser);
    } else if (legacyUser) {
      void AsyncStorage.removeItem(CACHED_USER_STORE_KEY).catch(() => undefined);
    }
    accessToken = storedAccess;
    setCacheOwner(parsedUser.id);
    return {
      user: parsedUser,
      accessToken: storedAccess,
      refreshToken: storedRefresh,
    };
  } catch {
    return null;
  }
}

export async function applySession(
  session: AuthResponse | null,
  options?: { bumpGeneration?: boolean }
) {
  if (options?.bumpGeneration !== false) {
    sessionGeneration += 1;
  }
  accessToken = session?.accessToken ?? null;
  if (session?.user?.id) {
    setCacheOwner(session.user.id);
  } else {
    setCacheOwner(null);
  }
  if (session === null) {
    clearLocalWorkoutMemory();
    await Promise.all([
      saveSecure(REFRESH_TOKEN_STORE_KEY, null),
      saveSecure(ACCESS_TOKEN_STORE_KEY, null),
      saveCachedUser(null),
      clearAllCache(),
      AsyncStorage.removeItem("fitraa_seen_story_ids_v1").catch(() => undefined),
      Image.clearMemoryCache().catch(() => undefined),
      Image.clearDiskCache().catch(() => undefined),
    ]);
  } else {
    await Promise.all([
      session.refreshToken
        ? saveSecure(REFRESH_TOKEN_STORE_KEY, session.refreshToken)
        : Promise.resolve(),
      session.accessToken
        ? saveSecure(ACCESS_TOKEN_STORE_KEY, session.accessToken)
        : Promise.resolve(),
      session.user ? saveCachedUser(session.user) : Promise.resolve(),
    ]);
  }
}

export function resolveMediaUrl(rawUrl: string | null | undefined): string | null {
  if (!rawUrl || !rawUrl.trim()) return null;
  const trimmed = rawUrl.trim();
  if (/^https:\/\//i.test(trimmed)) return trimmed;
  if (/^http:\/\//i.test(trimmed)) {
    // Enforce HTTPS for all non-localhost URLs (cleartext transport protection)
    if (/^http:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)(:|\/|$)/i.test(trimmed)) {
      return trimmed;
    }
    return trimmed.replace(/^http:\/\//i, "https://");
  }
  if (trimmed.startsWith("/api/")) return `${API_BASE_URL}${trimmed}`;
  if (trimmed.startsWith("/media/")) {
    return `${API_BASE_URL}/api/v1/media/${trimmed.slice("/media/".length)}`;
  }
  return `${API_BASE_URL}${trimmed.startsWith("/") ? "" : "/"}${trimmed}`;
}

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const MEDIA_EXERCISE_CODE_RE = /\/exercises\/([^/?#.]+)\.(?:gif|png|webp|jpg|jpeg)(?:$|\?)/i;

// Verified live HTTP 200 Cloudflare ExerciseDB GIF fallbacks for all 18 curated mobility drills
const MOBILITY_GIF_CODE_MAP: Record<string, string> = {
  "mob-ankle-wall": "m0tCHqc",
  "mob-hip-9090": "bWlZvXh",
  "mob-worlds-greatest": "DFGXwZr",
  "mob-thoracic-open-book": "2jl9K55",
  "mob-cat-cow": "JbC2iaV",
  "mob-shoulder-dislocates": "3uj0Ozg",
  "mob-scapular-wall-slide": "jV65tKx",
  "mob-cossack-shift": "GWoKnIm",
  "mob-frog-stretch": "2Dk4xQV",
  "mob-pigeon-glute": "QY39eBr",
  "mob-couch-hip-flexor": "tFGKm99",
  "mob-deep-squat-pry": "QChZi3x",
  "mob-hamstring-floss": "sU5BrfP",
  "mob-wrist-prep": "2zNKRUB",
  "mob-dead-bug-core": "iny3m5y",
  "mob-bird-dog": "NKJ8o6x",
  "mob-ankle-tibialis": "DEEqoI2",
  "mob-copenhagen-adductor": "VO2qeJg",
};

export function resolveExerciseGifUrls(
  externalId: string | null | undefined,
  mediaUrl: string | null | undefined
): string[] {
  const urls: string[] = [];
  const pushUnique = (u: string | null | undefined) => {
    if (u && !urls.includes(u)) urls.push(u);
  };

  let ext = externalId ? externalId.trim() : "";
  const extLow = ext.toLowerCase();
  if (extLow.startsWith("mob-")) {
    const mappedCode = MOBILITY_GIF_CODE_MAP[extLow];
    const resolvedMobMedia = resolveMediaUrl(mediaUrl);
    if (resolvedMobMedia && !resolvedMobMedia.toLowerCase().includes("/mob-")) {
      pushUnique(resolvedMobMedia);
    }
    if (mappedCode) {
      pushUnique(`https://static.exercisedb.dev/media/${mappedCode}.gif`);
    }
    return urls;
  }
  if (ext && UUID_RE.test(ext)) {
    ext = "";
  }

  // Extract real ExerciseDB code from mediaUrl if externalId was missing or UUID
  if (!ext && mediaUrl) {
    const m = mediaUrl.match(MEDIA_EXERCISE_CODE_RE);
    if (m && m[1] && !UUID_RE.test(m[1]) && !m[1].toLowerCase().startsWith("mob-")) {
      ext = m[1].trim();
    }
  }

  // 1. Cloudflare ExerciseDB edge CDN (~40ms, zero Render proxy overhead)
  if (ext) {
    pushUnique(`https://static.exercisedb.dev/media/${encodeURIComponent(ext)}.gif`);
  }

  // 2. Explicit mediaUrl (external CDN or backend storage proxy)
  const resolved = resolveMediaUrl(mediaUrl);
  if (resolved && !resolved.toLowerCase().includes("/mob-")) {
    pushUnique(resolved);
  }

  // 3. Backend proxy fallback only if we have a valid non-UUID externalId
  if (ext) {
    pushUnique(
      `${API_BASE_URL}/api/v1/media/exercises/${encodeURIComponent(ext)}.gif`
    );
  }

  return urls;
}

function buildUrl(
  path: string,
  query?: Record<string, string | number | boolean | null | undefined>
): string {
  const base = `${API_BASE_URL}${path.startsWith("/") ? path : `/${path}`}`;
  if (!query) return base;
  const params = new URLSearchParams();
  for (const [k, v] of Object.entries(query)) {
    if (v !== undefined && v !== null && String(v) !== "") {
      params.append(k, String(v));
    }
  }
  const qs = params.toString();
  return qs ? `${base}?${qs}` : base;
}

async function fetchWithTimeout(
  url: string,
  init: RequestInit,
  timeoutMs = 20000
): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...init, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

export function warmUpBackend() {
  void fetchWithTimeout(
    `${API_BASE_URL}/api/v1/health/live`,
    { method: "GET", headers: { Accept: "application/json" } },
    60000
  ).catch(() => undefined);
}

export async function refreshSessionDetailed(): Promise<RefreshOutcome> {
  if (refreshPromise) return refreshPromise;
  const startGen = sessionGeneration;

  refreshPromise = (async (): Promise<RefreshOutcome> => {
    const storedRefresh = await readRefreshToken();
    if (!storedRefresh) {
      return { status: "REVOKED" };
    }
    try {
      const res = await fetchWithTimeout(
        `${API_BASE_URL}/api/v1/auth/refresh`,
        {
          method: "POST",
          headers: {
            Accept: "application/json",
            "X-Fitraa-Client": "mobile",
            "X-Refresh-Token": storedRefresh,
          },
        },
        45000
      );

      if (!res.ok) {
        if (res.status === 401) {
          // Only treat explicit 401 from /auth/refresh as revoked session
          if (sessionGeneration === startGen) {
            await applySession(null, { bumpGeneration: false });
          }
          return { status: "REVOKED" };
        }
        // 5xx / 429 / 403 gateway / Render waking up -> NEVER log the user out!
        return { status: "OFFLINE" };
      }

      const data = (await res.json()) as AuthResponse;
      if (sessionGeneration !== startGen) {
        return { status: "OFFLINE" };
      }
      await applySession(data, { bumpGeneration: false });
      return { status: "OK", session: data };
    } catch {
      // Timeout / network drop -> NEVER log the user out!
      return { status: "OFFLINE" };
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

export async function refreshSessionToken(): Promise<AuthResponse | null> {
  const outcome = await refreshSessionDetailed();
  return outcome.status === "OK" ? outcome.session : null;
}

export interface ApiRequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  query?: Record<string, string | number | boolean | null | undefined>;
  auth?: boolean;
  retryOnUnauthorized?: boolean;
  timeoutMs?: number;
  extraHeaders?: Record<string, string>;
}

const inFlightGets = new Map<string, Promise<unknown>>();

export async function apiRequest<T>(
  path: string,
  options: ApiRequestOptions = {}
): Promise<T> {
  const {
    method = "GET",
    body,
    query,
    auth = true,
    retryOnUnauthorized = true,
    timeoutMs = 20000,
    extraHeaders,
  } = options;

  const url = buildUrl(path, query);
  const canDedupe = method === "GET" && body === undefined && !extraHeaders;
  const dedupeKey = canDedupe ? `${sessionGeneration}:${auth ? 1 : 0}:${url}` : "";
  if (canDedupe) {
    const existing = inFlightGets.get(dedupeKey);
    if (existing) {
      return existing as Promise<T>;
    }
  }

  const runPromise = (async (): Promise<T> => {
  const isFormData = body instanceof FormData;

  const buildHeaders = (token: string | null): Record<string, string> => {
    const h: Record<string, string> = {
      Accept: "application/json",
      "X-Fitraa-Client": "mobile",
      ...(extraHeaders ?? {}),
    };
    if (!isFormData && body !== undefined) {
      h["Content-Type"] = "application/json";
    }
    if (auth && token) {
      h.Authorization = `Bearer ${token}`;
    }
    return h;
  };

  const execute = async (token: string | null): Promise<Response> => {
    const init: RequestInit = {
      method,
      headers: buildHeaders(token),
      body:
        body === undefined
          ? undefined
          : isFormData
            ? body
            : JSON.stringify(body),
    };
    try {
      const first = await fetchWithTimeout(url, init, timeoutMs);
      // Auto-retry once on transient Render gateway 502/503/504 (before backend processed request)
      if (first.status === 502 || first.status === 503 || first.status === 504) {
        await new Promise((r) => setTimeout(r, 1200));
        return fetchWithTimeout(url, init, Math.max(timeoutMs, 30000));
      }
      return first;
    } catch (err) {
      if (method === "GET") {
        await new Promise((r) => setTimeout(r, 600));
        return fetchWithTimeout(url, init, Math.max(timeoutMs, 30000));
      }
      throw err;
    }
  };

  let res: Response;
  try {
    res = await execute(accessToken);
  } catch (err) {
    const isAbort = err instanceof Error && err.name === "AbortError";
    throw new ApiError(
      0,
      isAbort
        ? "Servidor demorou para responder. Verifique sua conexão e tente novamente."
        : "Sem conexão com o servidor. Tente novamente em instantes."
    );
  }

  if (res.status === 401 && auth && retryOnUnauthorized) {
    const outcome = await refreshSessionDetailed();
    if (outcome.status === "OK" && outcome.session.accessToken) {
      res = await execute(outcome.session.accessToken);
    } else if (outcome.status === "REVOKED") {
      await applySession(null);
      onSessionInvalidated?.();
      throw new ApiError(401, "Sua sessão foi encerrada. Faça login novamente.");
    } else {
      // Temporary offline / Render wake-up: keep session intact, just surface network error
      throw new ApiError(
        0,
        "Reconectando ao servidor. Tente novamente em alguns segundos."
      );
    }
  }

  if (res.status === 204) {
    return undefined as T;
  }

  const text = await res.text();
  let json: unknown = null;
  if (text) {
    try {
      json = JSON.parse(text);
    } catch {
      json = null;
    }
  }

  if (!res.ok) {
    const pd = (json && typeof json === "object" ? json : {}) as ProblemDetail;
    const msg =
      pd.detail ||
      pd.title ||
      (res.status >= 500
        ? "Servidor temporariamente indisponível. Tente novamente."
        : "Não foi possível concluir a solicitação.");
    throw new ApiError(res.status, msg, pd.errors);
  }

  return json as T;
  })();

  if (canDedupe) {
    inFlightGets.set(dedupeKey, runPromise);
    runPromise.finally(() => {
      if (inFlightGets.get(dedupeKey) === runPromise) {
        inFlightGets.delete(dedupeKey);
      }
    });
  }
  return runPromise;
}
