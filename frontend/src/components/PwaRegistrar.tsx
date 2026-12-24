"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { RefreshCw, X } from "lucide-react";

const CURRENT_BUILD_ID = process.env.NEXT_PUBLIC_APP_BUILD_ID || "";
const CHECK_INTERVAL_MS = 20 * 60 * 1000; // 20 min

export function PwaRegistrar() {
  const [updateAvailable, setUpdateAvailable] = useState(false);
  const [dismissed, setDismissed] = useState(false);
  const [updating, setUpdating] = useState(false);
  const registrationRef = useRef<ServiceWorkerRegistration | null>(null);
  const lastCheckAtRef = useRef<number>(0);

  const checkRemoteVersion = useCallback(async () => {
    if (!CURRENT_BUILD_ID || CURRENT_BUILD_ID === "dev") return;
    const now = Date.now();
    if (now - lastCheckAtRef.current < 30_000) return;
    lastCheckAtRef.current = now;

    try {
      const res = await fetch("/app-version", {
        cache: "no-store",
        headers: { "Cache-Control": "no-cache" },
      });
      if (!res.ok) return;
      const data = (await res.json()) as { version?: string };
      if (data.version && data.version !== "dev" && data.version !== CURRENT_BUILD_ID) {
        setUpdateAvailable(true);
      }
    } catch {
      // Offline or transient network error — ignore silently
    }
  }, []);

  useEffect(() => {
    if (typeof window === "undefined" || process.env.NODE_ENV !== "production") {
      return;
    }

    const register = () => {
      if (!("serviceWorker" in navigator)) return;
      navigator.serviceWorker
        .register("/sw.js", { scope: "/" })
        .then((reg) => {
          registrationRef.current = reg;

          if (reg.waiting && navigator.serviceWorker.controller) {
            setUpdateAvailable(true);
          }

          reg.addEventListener("updatefound", () => {
            const installing = reg.installing;
            if (!installing) return;
            installing.addEventListener("statechange", () => {
              if (
                installing.state === "installed" &&
                navigator.serviceWorker.controller
              ) {
                setUpdateAvailable(true);
              }
            });
          });
        })
        .catch(() => {
          // Non-blocking on restricted browsers
        });
    };

    if (document.readyState === "complete") {
      register();
    } else {
      window.addEventListener("load", register, { once: true });
    }

    const handleVisibility = () => {
      if (document.visibilityState === "visible") {
        void registrationRef.current?.update().catch(() => {});
        void checkRemoteVersion();
      }
    };

    document.addEventListener("visibilitychange", handleVisibility);
    const intervalId = window.setInterval(() => {
      if (document.visibilityState === "visible") {
        void registrationRef.current?.update().catch(() => {});
        void checkRemoteVersion();
      }
    }, CHECK_INTERVAL_MS);

    return () => {
      window.removeEventListener("load", register);
      document.removeEventListener("visibilitychange", handleVisibility);
      window.clearInterval(intervalId);
    };
  }, [checkRemoteVersion]);

  const handleApplyUpdate = async () => {
    setUpdating(true);
    try {
      const reg = registrationRef.current;
      if (reg?.waiting) {
        reg.waiting.postMessage({ type: "SKIP_WAITING" });
      }
      if ("caches" in window) {
        const keys = await caches.keys();
        await Promise.all(
          keys
            .filter((k) => k.startsWith("fitraa-static-"))
            .map((k) => caches.delete(k))
        );
      }
    } catch {
      // Proceed to reload regardless
    }
    window.location.reload();
  };

  if (!updateAvailable || dismissed) {
    return null;
  }

  return (
    <div
      role="status"
      aria-live="polite"
      className="fixed inset-x-3 bottom-[calc(4.75rem+env(safe-area-inset-bottom))] z-50 mx-auto flex max-w-md items-center justify-between gap-2.5 rounded-2xl border border-accent-border bg-surface/95 px-3.5 py-2.5 shadow-xl backdrop-blur-md"
    >
      <div className="min-w-0">
        <p className="text-xs font-bold text-ink">Nova atualização disponível</p>
        <p className="text-[11px] text-ink-secondary">
          Toque para carregar a versão mais recente.
        </p>
      </div>
      <div className="flex shrink-0 items-center gap-1.5">
        <button
          type="button"
          disabled={updating}
          onClick={() => void handleApplyUpdate()}
          className="btn-primary min-h-[34px] px-3 py-1 text-xs"
        >
          <RefreshCw
            className={`h-3.5 w-3.5 ${updating ? "animate-spin" : ""}`}
          />
          <span>{updating ? "Atualizando..." : "Atualizar"}</span>
        </button>
        <button
          type="button"
          onClick={() => setDismissed(true)}
          aria-label="Fechar aviso"
          className="flex h-8 w-8 items-center justify-center rounded-xl text-ink-muted hover:text-ink"
        >
          <X className="h-4 w-4" />
        </button>
      </div>
    </div>
  );
}
