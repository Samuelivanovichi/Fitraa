"use client";

import { useEffect, useMemo, useState } from "react";
import { Dumbbell } from "lucide-react";

interface ExerciseMediaProps {
  src: string | null | undefined;
  alt: string;
  className?: string;
  size?: "sm" | "md" | "lg";
}

const SIZE_CLASSES: Record<"sm" | "md" | "lg", string> = {
  sm: "h-12 w-12",
  md: "h-16 w-16",
  lg: "h-56 w-full sm:h-64",
};

/**
 * Normalizes backend media URLs to same-origin `/media/...` so GIFs and avatars
 * load reliably on localhost, mobile devices over LAN, and behind proxies
 * without cross-origin opaque Service Worker cache issues.
 */
export function normalizeMediaUrl(src: string | null | undefined): string | null {
  if (!src) return null;
  const trimmed = src.trim();
  if (!trimmed) return null;

  if (trimmed.startsWith("/media/")) {
    return trimmed;
  }
  if (trimmed.startsWith("/api/v1/media/")) {
    return trimmed.replace("/api/v1/media/", "/media/");
  }

  const marker = "/exercise-media/";
  const idx = trimmed.indexOf(marker);
  if (idx !== -1) {
    const key = trimmed.slice(idx + marker.length).split("?")[0];
    if (key.startsWith("exercises/") || key.startsWith("avatars/")) {
      return `/media/${key}`;
    }
  }

  const apiMediaMarker = "/api/v1/media/";
  const apiIdx = trimmed.indexOf(apiMediaMarker);
  if (apiIdx !== -1) {
    return `/media/${trimmed.slice(apiIdx + apiMediaMarker.length)}`;
  }

  return trimmed;
}

export function ExerciseMedia({
  src,
  alt,
  className = "",
  size = "md",
}: ExerciseMediaProps) {
  const normalizedSrc = useMemo(() => normalizeMediaUrl(src), [src]);
  const [retryCount, setRetryCount] = useState(0);
  const [loaded, setLoaded] = useState(false);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    setRetryCount(0);
    setLoaded(false);
    setFailed(false);
  }, [normalizedSrc]);

  const activeSrc = useMemo(() => {
    if (!normalizedSrc) return null;
    if (retryCount === 0) return normalizedSrc;
    const sep = normalizedSrc.includes("?") ? "&" : "?";
    return `${normalizedSrc}${sep}retry=${retryCount}`;
  }, [normalizedSrc, retryCount]);

  if (!activeSrc || failed) {
    return (
      <div
        aria-label={alt}
        className={`flex shrink-0 items-center justify-center rounded-xl border border-hairline bg-elevated text-ink-muted ${SIZE_CLASSES[size]} ${className}`}
      >
        <Dumbbell
          className={size === "lg" ? "h-10 w-10" : "h-5 w-5"}
          strokeWidth={1.5}
        />
      </div>
    );
  }

  return (
    <div
      className={`relative shrink-0 overflow-hidden rounded-xl border border-hairline-strong bg-[#FFFFFF] ${SIZE_CLASSES[size]} ${className}`}
    >
      {!loaded && (
        <div
          aria-hidden="true"
          className="absolute inset-0 flex items-center justify-center bg-elevated/80 animate-pulse"
        >
          <Dumbbell
            className={`${size === "lg" ? "h-8 w-8" : "h-4 w-4"} text-ink-muted/50`}
            strokeWidth={1.5}
          />
        </div>
      )}
      <img
        src={activeSrc}
        alt={alt}
        loading={size === "lg" ? "eager" : "lazy"}
        decoding="async"
        onLoad={() => setLoaded(true)}
        onError={() => {
          if (retryCount < 1) {
            setRetryCount(1);
          } else {
            setFailed(true);
          }
        }}
        className={`h-full w-full object-contain p-1 transition-opacity duration-200 ${
          loaded ? "opacity-100" : "opacity-0"
        }`}
      />
    </div>
  );
}
