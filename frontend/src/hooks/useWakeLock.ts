"use client";

import { useEffect, useRef, useState } from "react";

export interface UseWakeLockResult {
  supported: boolean;
  active: boolean;
}

export function useWakeLock(enabled: boolean): UseWakeLockResult {
  const [supported, setSupported] = useState(false);
  const [active, setActive] = useState(false);
  const sentinelRef = useRef<WakeLockSentinel | null>(null);

  useEffect(() => {
    const isSupported =
      typeof navigator !== "undefined" &&
      "wakeLock" in navigator &&
      typeof navigator.wakeLock?.request === "function";
    setSupported(isSupported);
  }, []);

  useEffect(() => {
    if (typeof navigator === "undefined" || typeof document === "undefined") {
      return;
    }

    const wakeLockApi = navigator.wakeLock;
    if (!wakeLockApi || typeof wakeLockApi.request !== "function") {
      setActive(false);
      return;
    }

    let cancelled = false;

    const releaseCurrent = async () => {
      const current = sentinelRef.current;
      sentinelRef.current = null;
      if (current && !current.released) {
        try {
          await current.release();
        } catch {
          // Ignore release failures when tab already dropped the lock
        }
      }
      if (!cancelled) {
        setActive(false);
      }
    };

    const handleRelease = () => {
      sentinelRef.current = null;
      if (!cancelled) {
        setActive(false);
      }
    };

    const acquire = async () => {
      if (cancelled || !enabled || document.visibilityState !== "visible") {
        return;
      }
      if (sentinelRef.current && !sentinelRef.current.released) {
        setActive(true);
        return;
      }
      try {
        const sentinel = await wakeLockApi.request("screen");
        if (cancelled) {
          await sentinel.release().catch(() => {});
          return;
        }
        sentinel.addEventListener("release", handleRelease);
        sentinelRef.current = sentinel;
        setActive(true);
      } catch {
        if (!cancelled) {
          setActive(false);
        }
      }
    };

    if (enabled) {
      void acquire();
    } else {
      void releaseCurrent();
    }

    const onVisibilityChange = () => {
      if (document.visibilityState === "visible" && enabled) {
        void acquire();
      }
    };

    document.addEventListener("visibilitychange", onVisibilityChange);

    return () => {
      cancelled = true;
      document.removeEventListener("visibilitychange", onVisibilityChange);
      const current = sentinelRef.current;
      sentinelRef.current = null;
      if (current) {
        current.removeEventListener("release", handleRelease);
        if (!current.released) {
          void current.release().catch(() => {});
        }
      }
      setActive(false);
    };
  }, [enabled]);

  return { supported, active };
}
