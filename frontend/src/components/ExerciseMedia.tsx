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

const EXERCISEDB_ID_PATTERN = /^\/media\/exercises\/([A-Za-z0-9]{7})\.(gif|svg)$/i;

/**
 * Normalizes backend media URLs to same-origin `/media/...` so GIFs, avatars,
 * and social workout photos load reliably on mobile and behind proxies.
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
    if (
      key.startsWith("exercises/") ||
      key.startsWith("avatars/") ||
      key.startsWith("social/")
    ) {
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

function buildExerciseMediaCandidates(normalizedSrc: string | null): string[] {
  if (!normalizedSrc) return [];
  const match = normalizedSrc.match(EXERCISEDB_ID_PATTERN);
  if (match) {
    const externalId = match[1];
    // 1. Direct edge CDN animated GIF (~40ms, zero load on backend)
    // 2. Same-origin Supabase Storage animated GIF backup
    // 3. Original URL fallback
    const candidates = [
      `https://static.exercisedb.dev/media/${externalId}.gif`,
      `/media/exercises/${externalId}.gif`,
    ];
    if (!candidates.includes(normalizedSrc)) {
      candidates.push(normalizedSrc);
    }
    return candidates;
  }
  return [normalizedSrc];
}

export function ExerciseMedia({
  src,
  alt,
  className = "",
  size = "md",
}: ExerciseMediaProps) {
  const normalizedSrc = useMemo(() => normalizeMediaUrl(src), [src]);
  const candidates = useMemo(
    () => buildExerciseMediaCandidates(normalizedSrc),
    [normalizedSrc]
  );
  const [candidateIdx, setCandidateIdx] = useState(0);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    setCandidateIdx(0);
    setLoaded(false);
  }, [normalizedSrc]);

  const activeSrc = candidates[candidateIdx] ?? null;

  if (!activeSrc) {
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
      className={`relative shrink-0 overflow-hidden rounded-xl border border-hairline-strong transition-colors ${
        loaded ? "bg-[#FFFFFF]" : "bg-elevated"
      } ${SIZE_CLASSES[size]} ${className}`}
    >
      {!loaded && (
        <div
          aria-hidden="true"
          className="absolute inset-0 flex items-center justify-center bg-elevated animate-pulse"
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
          setLoaded(false);
          setCandidateIdx((prev) => prev + 1);
        }}
        className={`h-full w-full object-contain p-1 transition-opacity duration-150 ${
          loaded ? "opacity-100" : "opacity-0"
        }`}
      />
    </div>
  );
}
