import type { AppLanguage } from "../i18n/types";
import { DEFAULT_LANGUAGE, normalizeLanguage } from "../i18n/types";
import { translate } from "../i18n/translations";
import type { AuthResponse, ProblemDetail } from "./types";

function resolveApiBaseUrl(): string {
  // Always use same-origin relative `/api/...` in the browser so the app works
  // seamlessly on localhost, mobile devices on LAN Wi-Fi, and public tunnels
  // with HttpOnly SameSite=Strict cookies and zero CORS errors.
  if (typeof window !== "undefined") {
    const envUrl = (process.env.NEXT_PUBLIC_API_URL || "").trim().replace(/\/+$/, "");
    if (!envUrl) return "";
    try {
      const parsed = new URL(envUrl);
      if (parsed.hostname === "localhost" || parsed.hostname === "127.0.0.1") {
        return "";
      }
      return envUrl;
    } catch {
      return "";
    }
  }
  return (
    process.env.BACKEND_INTERNAL_URL ||
    process.env.NEXT_PUBLIC_API_URL ||
    "http://localhost:8080"
  ).replace(/\/+$/, "");
}

// In-memory JWT access token ONLY (never persisted to localStorage or sessionStorage).
let memoryAccessToken: string | null = null;
let sessionGeneration = 0;
let refreshInFlight: Promise<AuthResponse | null> | null = null;
let onSessionInvalidated: (() => void) | null = null;
let apiLanguage: AppLanguage = DEFAULT_LANGUAGE;

export function setApiLanguage(lang: AppLanguage): void {
  apiLanguage = normalizeLanguage(lang);
}

export function getApiLanguage(): AppLanguage {
  return apiLanguage;
}

export function getAccessToken(): string | null {
  return memoryAccessToken;
}

export function getSessionGeneration(): number {
  return sessionGeneration;
}

export function bumpSessionGeneration(): number {
  sessionGeneration += 1;
  return sessionGeneration;
}

export function setAccessToken(
  token: string | null,
  options?: { bumpGeneration?: boolean }
): void {
  if (options?.bumpGeneration !== false) {
    sessionGeneration += 1;
  }
  memoryAccessToken = token;
}

export function registerSessionInvalidatedHandler(
  handler: (() => void) | null
): void {
  onSessionInvalidated = handler;
}

export class ApiError extends Error {
  readonly status: number;
  readonly title: string;
  readonly detail: string;
  readonly errors: Record<string, string>;
  readonly retryAfterSeconds: number | null;
  readonly type: string | null;

  constructor(params: {
    status: number;
    title: string;
    detail: string;
    errors?: Record<string, string>;
    retryAfterSeconds?: number | null;
    type?: string | null;
  }) {
    super(params.detail || params.title);
    this.name = "ApiError";
    this.status = params.status;
    this.title = params.title;
    this.detail = params.detail;
    this.errors = params.errors ?? {};
    this.retryAfterSeconds = params.retryAfterSeconds ?? null;
    this.type = params.type ?? null;
  }
}

async function parseErrorResponse(response: Response): Promise<ApiError> {
  const retryAfterHeader = response.headers.get("Retry-After");
  const headerRetrySeconds = retryAfterHeader
    ? Number.parseInt(retryAfterHeader, 10)
    : null;

  try {
    const body = (await response.json()) as ProblemDetail;
    const retryAfterSeconds =
      typeof body.retryAfterSeconds === "number"
        ? body.retryAfterSeconds
        : Number.isFinite(headerRetrySeconds)
          ? headerRetrySeconds
          : null;

    return new ApiError({
      status: body.status ?? response.status,
      title: body.title || `HTTP ${response.status}`,
      detail:
        body.detail ||
        body.title ||
        translate(apiLanguage, "common.errorUnexpected"),
      errors: body.errors ?? {},
      retryAfterSeconds,
      type: body.type ?? null,
    });
  } catch {
    return new ApiError({
      status: response.status,
      title: `HTTP ${response.status}`,
      detail: translate(apiLanguage, "common.errorParseDetail"),
      retryAfterSeconds: Number.isFinite(headerRetrySeconds)
        ? headerRetrySeconds
        : null,
    });
  }
}

export async function refreshSessionToken(): Promise<AuthResponse | null> {
  if (refreshInFlight) {
    return refreshInFlight;
  }

  const startGen = sessionGeneration;

  refreshInFlight = (async () => {
    try {
      const base = resolveApiBaseUrl();
      const response = await fetch(`${base}/api/v1/auth/refresh`, {
        method: "POST",
        credentials: "include",
        headers: {
          Accept: "application/json",
          "Accept-Language": apiLanguage,
        },
      });

      // If an explicit login/register/logout occurred while refresh was in-flight,
      // discard this stale refresh result so it never overwrites the newer session.
      if (sessionGeneration !== startGen) {
        return null;
      }

      if (!response.ok) {
        memoryAccessToken = null;
        return null;
      }

      const data = (await response.json()) as AuthResponse;
      if (sessionGeneration !== startGen) {
        return null;
      }
      memoryAccessToken = data.accessToken;
      return data;
    } catch {
      return null;
    } finally {
      refreshInFlight = null;
    }
  })();

  return refreshInFlight;
}

export interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  query?: Record<string, string | number | boolean | null | undefined>;
  auth?: boolean;
  retryOnUnauthorized?: boolean;
  signal?: AbortSignal;
}

function buildUrl(
  path: string,
  query?: Record<string, string | number | boolean | null | undefined>
): string {
  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  const base = resolveApiBaseUrl();
  const origin =
    base ||
    (typeof window !== "undefined"
      ? window.location.origin
      : "http://localhost:3000");
  const url = new URL(`${base ? base : origin}${normalizedPath}`);

  if (query) {
    for (const [key, value] of Object.entries(query)) {
      if (value !== undefined && value !== null && value !== "") {
        url.searchParams.set(key, String(value));
      }
    }
  }

  return base ? url.toString() : `${url.pathname}${url.search}`;
}

export async function apiRequest<T>(
  path: string,
  options: RequestOptions = {}
): Promise<T> {
  const {
    method = "GET",
    body,
    query,
    auth = true,
    retryOnUnauthorized = true,
    signal,
  } = options;

  const execute = async (): Promise<Response> => {
    const headers: Record<string, string> = {
      Accept: "application/json",
      "Accept-Language": apiLanguage,
    };

    if (body !== undefined && !(body instanceof FormData)) {
      headers["Content-Type"] = "application/json";
    }

    if (auth && memoryAccessToken) {
      headers["Authorization"] = `Bearer ${memoryAccessToken}`;
    }

    const requestBody =
      body === undefined
        ? undefined
        : body instanceof FormData
          ? body
          : JSON.stringify(body);

    try {
      return await fetch(buildUrl(path, query), {
        method,
        headers,
        credentials: "include",
        body: requestBody,
        signal,
      });
    } catch (err) {
      if (err instanceof DOMException && err.name === "AbortError") {
        throw err;
      }
      throw new ApiError({
        status: 0,
        title: translate(apiLanguage, "common.errorConnectionTitle"),
        detail: translate(apiLanguage, "common.errorConnectionDetail"),
      });
    }
  };

  const requestGen = sessionGeneration;
  let response = await execute();

  if (response.status === 401 && auth && retryOnUnauthorized) {
    const refreshed = await refreshSessionToken();
    if (refreshed?.accessToken && sessionGeneration === requestGen) {
      response = await execute();
    } else if (sessionGeneration === requestGen) {
      setAccessToken(null);
      onSessionInvalidated?.();
    }
  }

  if (!response.ok) {
    if (response.status === 401 && auth && sessionGeneration === requestGen) {
      setAccessToken(null);
      onSessionInvalidated?.();
    }
    throw await parseErrorResponse(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  if (!text) {
    return undefined as T;
  }

  return JSON.parse(text) as T;
}
