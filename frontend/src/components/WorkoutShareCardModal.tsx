"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Download, Flame, Share2, X } from "lucide-react";
import { ModalPortal } from "@/components/ModalPortal";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { normalizeMediaUrl } from "@/components/ExerciseMedia";
import type { DailyWorkoutView, WeightUnit } from "@/lib/api/types";
import {
  formatShortDate,
  pickExerciseName,
  WEIGHT_UNIT_LABELS,
} from "@/lib/format";
import type { AppLanguage } from "@/lib/i18n/types";

type CardStyle = "DARK" | "LIGHT" | "TRANSPARENT";
type CardFormat = "STORIES" | "SQUARE";

interface WorkoutShareCardModalProps {
  open: boolean;
  workout: DailyWorkoutView | null;
  weightUnit: WeightUnit;
  onClose: () => void;
}

interface ShareExerciseRow {
  name: string;
  sets: number;
  maxWeight: number | null;
}

function getThemeAccentHex(): string {
  if (typeof window === "undefined") return "#E11D2E";
  const val = getComputedStyle(document.documentElement)
    .getPropertyValue("--accent")
    .trim();
  return val || "#E11D2E";
}

function truncateText(
  ctx: CanvasRenderingContext2D,
  text: string,
  maxWidth: number
): string {
  if (ctx.measureText(text).width <= maxWidth) return text;
  let out = text;
  while (out.length > 3 && ctx.measureText(`${out}…`).width > maxWidth) {
    out = out.slice(0, -1);
  }
  return `${out}…`;
}

function wrapTitleLines(
  ctx: CanvasRenderingContext2D,
  text: string,
  maxWidth: number,
  maxLines: number
): string[] {
  const words = text.trim().split(/\s+/);
  const lines: string[] = [];
  let current = "";

  for (const word of words) {
    const candidate = current ? `${current} ${word}` : word;
    if (ctx.measureText(candidate).width <= maxWidth) {
      current = candidate;
    } else {
      if (current) lines.push(current);
      current = word;
      if (lines.length === maxLines - 1) break;
    }
  }
  if (current && lines.length < maxLines) {
    lines.push(truncateText(ctx, current, maxWidth));
  }
  return lines.length > 0 ? lines : [truncateText(ctx, text, maxWidth)];
}

function drawRoundedRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
) {
  const radius = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + radius, y);
  ctx.arcTo(x + w, y, x + w, y + h, radius);
  ctx.arcTo(x + w, y + h, x, y + h, radius);
  ctx.arcTo(x, y + h, x, y, radius);
  ctx.arcTo(x, y, x + w, y, radius);
  ctx.closePath();
}

function drawCircularAvatar(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  radius: number,
  img: HTMLImageElement | null,
  initials: string,
  accent: string,
  ringColor: string,
  sans: string
) {
  ctx.save();
  ctx.beginPath();
  ctx.arc(cx, cy, radius, 0, Math.PI * 2);
  ctx.closePath();
  ctx.clip();

  if (img && img.naturalWidth > 0 && img.naturalHeight > 0) {
    // Center-crop object-cover math
    const iw = img.naturalWidth;
    const ih = img.naturalHeight;
    const scale = Math.max((radius * 2) / iw, (radius * 2) / ih);
    const dw = iw * scale;
    const dh = ih * scale;
    ctx.drawImage(img, cx - dw / 2, cy - dh / 2, dw, dh);
  } else {
    ctx.fillStyle = accent;
    ctx.fillRect(cx - radius, cy - radius, radius * 2, radius * 2);
    ctx.font = `700 ${Math.round(radius * 0.78)}px ${sans}`;
    ctx.fillStyle = "#FFFFFF";
    const tw = ctx.measureText(initials).width;
    ctx.fillText(initials, cx - tw / 2, cy + Math.round(radius * 0.28));
  }
  ctx.restore();

  // Crisp subtle outer ring
  ctx.save();
  ctx.strokeStyle = ringColor;
  ctx.lineWidth = 4;
  ctx.beginPath();
  ctx.arc(cx, cy, radius + 2, 0, Math.PI * 2);
  ctx.stroke();
  ctx.restore();
}

function drawFlameVector(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  scale: number
) {
  ctx.save();
  ctx.translate(cx, cy);
  ctx.scale(scale, scale);

  const outerGrad = ctx.createLinearGradient(0, -28, 0, 26);
  outerGrad.addColorStop(0, "#FF5E1A");
  outerGrad.addColorStop(1, "#FF9F1C");
  ctx.fillStyle = outerGrad;
  ctx.beginPath();
  ctx.moveTo(0, -28);
  ctx.bezierCurveTo(13, -14, 23, -3, 20, 11);
  ctx.bezierCurveTo(17, 22, 9, 26, 0, 26);
  ctx.bezierCurveTo(-11, 26, -20, 20, -20, 9);
  ctx.bezierCurveTo(-20, -2, -12, -10, -8, -17);
  ctx.bezierCurveTo(-7, -10, -4, -8, -2, -11);
  ctx.bezierCurveTo(-1, -17, -2, -23, 0, -28);
  ctx.closePath();
  ctx.fill();

  ctx.fillStyle = "#FFE680";
  ctx.beginPath();
  ctx.moveTo(1, -4);
  ctx.bezierCurveTo(7, 4, 9, 10, 8, 17);
  ctx.bezierCurveTo(6, 21, 3, 23, 0, 23);
  ctx.bezierCurveTo(-5, 23, -8, 19, -8, 14);
  ctx.bezierCurveTo(-8, 7, -4, 3, 1, -4);
  ctx.closePath();
  ctx.fill();

  ctx.restore();
}

function formatDurationPretty(minutes: number): string {
  if (minutes >= 60) {
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return m > 0 ? `${h}h ${m}m` : `${h}h`;
  }
  return `${minutes} min`;
}

function formatInitials(name?: string | null): string {
  if (!name) return "F";
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return "F";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

function formatSetsLabel(sets: number, language: AppLanguage): string {
  if (language === "en") return sets === 1 ? "1 set" : `${sets} sets`;
  if (language === "es") return sets === 1 ? "1 serie" : `${sets} series`;
  return sets === 1 ? "1 série" : `${sets} séries`;
}

function buildExerciseRows(
  workout: DailyWorkoutView,
  language: AppLanguage
): ShareExerciseRow[] {
  if (workout.itemSummaries && workout.itemSummaries.length > 0) {
    const active = workout.itemSummaries.filter((s) => s.loggedSetsCount > 0);
    if (active.length > 0) {
      return active.map((s) => ({
        name:
          language === "en"
            ? s.exerciseNameEn || s.exerciseNamePt
            : language === "es"
              ? s.exerciseNameEs || s.exerciseNamePt
              : s.exerciseNamePt || s.exerciseNameEn,
        sets: s.loggedSetsCount,
        maxWeight: s.maxWeightUsed,
      }));
    }
  }

  return workout.items
    .slice()
    .sort((a, b) => a.orderIndex - b.orderIndex)
    .map((item) => {
      const matched = workout.completedSets.filter(
        (s) =>
          s.workoutItemId === item.id ||
          (!s.workoutItemId && s.exerciseId === item.exerciseId)
      );
      const weights = matched
        .map((s) => s.weightUsed)
        .filter((w): w is number => w != null && w > 0);
      const maxWeight =
        weights.length > 0
          ? Math.max(...weights)
          : item.targetWeight != null && item.targetWeight > 0
            ? item.targetWeight
            : null;
      return {
        name: pickExerciseName(item.exercise, language),
        sets: matched.length > 0 ? matched.length : item.setsCount,
        maxWeight,
      };
    });
}

export function WorkoutShareCardModal({
  open,
  workout,
  weightUnit,
  onClose,
}: WorkoutShareCardModalProps) {
  const { user } = useAuth();
  const { language, t } = useLanguage();
  const [canvasEl, setCanvasEl] = useState<HTMLCanvasElement | null>(null);
  const [avatarImg, setAvatarImg] = useState<HTMLImageElement | null>(null);

  const [style, setStyle] = useState<CardStyle>("DARK");
  const [format, setFormat] = useState<CardFormat>("STORIES");
  const [sharing, setSharing] = useState(false);

  useBodyScrollLock(open);

  // Load the real user profile photo via fetch -> Blob -> ObjectURL (works for ALL users with zero CORS canvas taint)
  useEffect(() => {
    if (!open) return;
    const src = normalizeMediaUrl(user?.avatarUrl);
    if (!src) {
      setAvatarImg(null);
      return;
    }

    let cancelled = false;
    let objectUrl: string | null = null;

    fetch(src, { credentials: "include" })
      .then((res) => {
        if (!res.ok) throw new Error("Avatar fetch failed");
        return res.blob();
      })
      .then((blob) => {
        if (cancelled) return;
        objectUrl = URL.createObjectURL(blob);
        const img = new Image();
        img.onload = () => {
          if (!cancelled) setAvatarImg(img);
        };
        img.onerror = () => {
          if (!cancelled) setAvatarImg(null);
        };
        img.src = objectUrl;
      })
      .catch(() => {
        if (!cancelled) setAvatarImg(null);
      });

    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [open, user?.avatarUrl]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  const rows = useMemo(
    () => (workout ? buildExerciseRows(workout, language) : []),
    [workout, language]
  );

  const durationMinutes = useMemo(() => {
    if (!workout) return 0;
    const totalSets = Math.max(
      workout.completedSets.length,
      rows.reduce((a, r) => a + r.sets, 0)
    );
    const estimated = Math.max(15, Math.min(120, Math.round(totalSets * 2.8 + 8)));

    let raw: number | null = null;
    if (workout.durationMinutes != null && workout.durationMinutes > 0) {
      raw = workout.durationMinutes;
    } else if (workout.durationSeconds != null && workout.durationSeconds > 0) {
      raw = Math.max(1, Math.round(workout.durationSeconds / 60));
    }
    if (raw == null || raw > 240) {
      return estimated;
    }
    return raw;
  }, [workout, rows]);

  const totalVolume = useMemo(() => {
    if (!workout) return 0;
    if (workout.totalVolumeLifted != null && workout.totalVolumeLifted > 0) {
      return Math.round(workout.totalVolumeLifted);
    }
    let sum = 0;
    for (const s of workout.completedSets) {
      if (s.weightUsed != null && s.repsCompleted != null) {
        sum += s.weightUsed * s.repsCompleted;
      }
    }
    return Math.round(sum);
  }, [workout]);

  const drawCard = useCallback(
    (canvas: HTMLCanvasElement | null) => {
      if (!canvas || !workout) return;
      const ctx = canvas.getContext("2d");
      if (!ctx) return;

      const isStories = format === "STORIES";
      const width = 1080;
      const height = isStories ? 1920 : 1080;
      canvas.width = width;
      canvas.height = height;

      ctx.clearRect(0, 0, width, height);

      const isLight = style === "LIGHT";
      const isTransparent = style === "TRANSPARENT";
      const accent = getThemeAccentHex();
      const sans =
        "-apple-system, BlinkMacSystemFont, 'SF Pro Display', 'Inter', system-ui, sans-serif";

      const streakDays = Math.max(1, workout.currentStreakDays ?? 1);
      const unitLabel = WEIGHT_UNIT_LABELS[weightUnit];
      const totalSetsCount = Math.max(
        workout.completedSets.length,
        rows.reduce((a, r) => a + r.sets, 0)
      );
      const dateStr = formatShortDate(workout.date, language);
      const workoutTitle =
        workout.splitDayName || workout.splitName || t("today.sessionDefault");
      const streakText =
        language === "en"
          ? `${streakDays} ${streakDays === 1 ? "day" : "days"} streak`
          : language === "es"
            ? `${streakDays} ${streakDays === 1 ? "día" : "días"} de racha`
            : `${streakDays} ${streakDays === 1 ? "dia" : "dias"} de sequência`;

      const fg = isLight ? "#111114" : "#FFFFFF";
      const muted = isLight
        ? "#64748B"
        : isTransparent
          ? "rgba(255, 255, 255, 0.80)"
          : "#9898A6";
      const hairline = isLight
        ? "rgba(17, 17, 20, 0.09)"
        : isTransparent
          ? "rgba(255, 255, 255, 0.24)"
          : "rgba(255, 255, 255, 0.10)";
      const pillBg = isLight
        ? "rgba(17, 17, 20, 0.05)"
        : isTransparent
          ? "rgba(255, 255, 255, 0.16)"
          : "rgba(255, 255, 255, 0.07)";

      const setShadow = (on: boolean) => {
        if (on && isTransparent) {
          ctx.shadowColor = "rgba(0, 0, 0, 0.58)";
          ctx.shadowBlur = 14;
          ctx.shadowOffsetX = 0;
          ctx.shadowOffsetY = 3;
        } else {
          ctx.shadowColor = "transparent";
          ctx.shadowBlur = 0;
          ctx.shadowOffsetX = 0;
          ctx.shadowOffsetY = 0;
        }
      };

      // Clean solid background for Escuro & Claro (ZERO shade/glow!)
      if (!isTransparent) {
        ctx.fillStyle = isLight ? "#F8F8FA" : "#0E0E11";
        ctx.fillRect(0, 0, width, height);
      }

      const padX = 88;
      const contentW = width - padX * 2;
      const centerX = width / 2;
      const maxRows = isStories ? 6 : 4;
      const visibleRows = rows.slice(0, maxRows);

      // Compute exact total content height so the entire layout sits vertically balanced (no giant empty void!)
      ctx.font = `800 ${isStories ? 62 : 46}px ${sans}`;
      const titleLines = wrapTitleLines(ctx, workoutTitle, contentW, 2);

      const avatarRadius = isStories ? 58 : 42;
      const rowStep = isStories ? 94 : 68;
      const titleBlockH = titleLines.length * (isStories ? 74 : 56);
      const totalBlockH =
        avatarRadius * 2 +
        (isStories ? 84 : 62) + // name + date
        (isStories ? 56 : 36) + // gap
        titleBlockH +
        (isStories ? 92 : 70) + // streak pill
        (isStories ? 186 : 138) + // open-air metrics bar
        (visibleRows.length > 0 ? (isStories ? 54 : 36) + visibleRows.length * rowStep : 0) +
        (rows.length > maxRows ? 46 : 0);

      const startY = Math.max(
        isStories ? 140 : 62,
        Math.round((height - totalBlockH) / 2) - (isStories ? 32 : 14)
      );

      let y = startY;

      // 1. Centered Circular Real Profile Photo
      const ringColor = isTransparent
        ? "rgba(255, 255, 255, 0.45)"
        : isLight
          ? "rgba(17, 17, 20, 0.10)"
          : "rgba(255, 255, 255, 0.16)";

      drawCircularAvatar(
        ctx,
        centerX,
        y + avatarRadius,
        avatarRadius,
        avatarImg,
        formatInitials(user?.fullName),
        accent,
        ringColor,
        sans
      );
      y += avatarRadius * 2 + (isStories ? 38 : 30);

      // Athlete Name + Date (centered, clean & human)
      setShadow(true);
      const athleteName = user?.fullName || "Atleta FITRAA";
      ctx.font = `700 ${isStories ? 30 : 25}px ${sans}`;
      ctx.fillStyle = fg;
      const nameStr = truncateText(ctx, athleteName, contentW);
      ctx.fillText(nameStr, centerX - ctx.measureText(nameStr).width / 2, y);
      y += isStories ? 34 : 28;

      ctx.font = `500 ${isStories ? 22 : 19}px ${sans}`;
      ctx.fillStyle = muted;
      const subMeta = `${dateStr}${workout.sessionMode === "HOME_CALISTHENICS" ? " · Treino em casa" : ""}`;
      ctx.fillText(subMeta, centerX - ctx.measureText(subMeta).width / 2, y);
      y += isStories ? 76 : 52;

      // 2. Centered Expressive Workout Title
      ctx.font = `800 ${isStories ? 62 : 46}px ${sans}`;
      ctx.fillStyle = fg;
      titleLines.forEach((line) => {
        ctx.fillText(line, centerX - ctx.measureText(line).width / 2, y);
        y += isStories ? 74 : 56;
      });

      // 3. Sleek Centered Rounded Streak Pill
      y += isStories ? 6 : 2;
      ctx.font = `700 ${isStories ? 24 : 21}px ${sans}`;
      const streakW = ctx.measureText(streakText).width;
      const pillH = isStories ? 54 : 46;
      const pillW = streakW + (isStories ? 86 : 74);
      const pillX = centerX - pillW / 2;

      setShadow(false);
      ctx.fillStyle = isTransparent
        ? "rgba(255, 255, 255, 0.18)"
        : isLight
          ? "rgba(249, 115, 22, 0.10)"
          : "rgba(249, 115, 22, 0.15)";
      drawRoundedRect(ctx, pillX, y, pillW, pillH, pillH / 2);
      ctx.fill();
      if (isTransparent) {
        ctx.strokeStyle = "rgba(255, 255, 255, 0.30)";
        ctx.lineWidth = 2;
        ctx.stroke();
      }

      drawFlameVector(ctx, pillX + (isStories ? 34 : 28), y + pillH / 2, isStories ? 0.56 : 0.48);
      setShadow(true);
      ctx.fillStyle = isTransparent ? "#FFFFFF" : isLight ? "#C2410C" : "#FDBA74";
      ctx.fillText(streakText, pillX + (isStories ? 60 : 50), y + pillH / 2 + 8);
      y += pillH + (isStories ? 56 : 38);

      // 4. Open-Air Strava-Style 3-Column Metrics (Clean, No Heavy Boxes!)
      setShadow(false);
      ctx.fillStyle = hairline;
      ctx.fillRect(padX, y, contentW, 2);

      const kpis = [
        {
          label: language === "en" ? "Duration" : "Tempo",
          value: formatDurationPretty(durationMinutes),
        },
        {
          label: language === "en" ? "Volume" : "Volume",
          value:
            totalVolume > 0
              ? `${totalVolume.toLocaleString("pt-BR")} ${unitLabel}`
              : "Corporal",
        },
        {
          label: language === "en" ? "Sets" : "Séries",
          value: `${totalSetsCount}`,
        },
      ];

      const metricsH = isStories ? 148 : 112;
      const colW = contentW / 3;
      kpis.forEach((kpi, idx) => {
        const colCenter = padX + colW * idx + colW / 2;
        if (idx > 0) {
          setShadow(false);
          ctx.fillStyle = hairline;
          ctx.fillRect(padX + colW * idx, y + 26, 2, metricsH - 52);
        }

        setShadow(true);
        ctx.font = `800 ${isStories ? 46 : 36}px ${sans}`;
        ctx.fillStyle = idx === 0 && !isTransparent ? accent : fg;
        const vTxt = truncateText(ctx, kpi.value, colW - 28);
        ctx.fillText(
          vTxt,
          colCenter - ctx.measureText(vTxt).width / 2,
          y + (isStories ? 74 : 58)
        );

        ctx.font = `500 ${isStories ? 22 : 19}px ${sans}`;
        ctx.fillStyle = muted;
        ctx.fillText(
          kpi.label,
          colCenter - ctx.measureText(kpi.label).width / 2,
          y + (isStories ? 114 : 88)
        );
      });

      y += metricsH;
      setShadow(false);
      ctx.fillStyle = hairline;
      ctx.fillRect(padX, y, contentW, 2);

      // 5. Minimal Clean Exercise List
      if (visibleRows.length > 0) {
        y += isStories ? 64 : 44;
        visibleRows.forEach((row, idx) => {
          const rowY = y + idx * rowStep;

          if (idx > 0 && !isTransparent) {
            setShadow(false);
            ctx.fillStyle = hairline;
            ctx.fillRect(padX, rowY - (isStories ? 48 : 35), contentW, 1.5);
          }

          setShadow(true);
          ctx.font = `600 ${isStories ? 29 : 24}px ${sans}`;
          ctx.fillStyle = fg;
          ctx.fillText(
            truncateText(ctx, row.name, contentW - 250),
            padX,
            rowY
          );

          const statTxt =
            row.maxWeight != null && row.maxWeight > 0
              ? `${row.sets}× · ${Number(row.maxWeight.toFixed(1))} ${unitLabel}`
              : formatSetsLabel(row.sets, language);

          ctx.font = `600 ${isStories ? 23 : 20}px ${sans}`;
          const stW = ctx.measureText(statTxt).width;

          if (!isTransparent) {
            setShadow(false);
            const pW = stW + 30;
            const pH = isStories ? 42 : 36;
            const pX = width - padX - pW;
            const pY = rowY - (isStories ? 30 : 25);
            ctx.fillStyle = pillBg;
            drawRoundedRect(ctx, pX, pY, pW, pH, pH / 2);
            ctx.fill();
            ctx.fillStyle = fg;
            ctx.fillText(statTxt, pX + 15, rowY - 1);
          } else {
            ctx.fillStyle = "rgba(255, 255, 255, 0.88)";
            ctx.fillText(statTxt, width - padX - stW, rowY);
          }
        });

        if (rows.length > maxRows) {
          const moreY = y + visibleRows.length * rowStep - 10;
          setShadow(true);
          ctx.font = `500 ${isStories ? 22 : 19}px ${sans}`;
          ctx.fillStyle = muted;
          const moreTxt = `+${rows.length - maxRows} ${language === "en" ? "more exercises" : "exercícios"}`;
          ctx.fillText(moreTxt, centerX - ctx.measureText(moreTxt).width / 2, moreY);
        }
      }

      // 6. Clean Centered Bottom Signature
      const footY = height - (isStories ? 76 : 38);
      setShadow(true);
      ctx.font = `700 ${isStories ? 26 : 22}px ${sans}`;
      ctx.fillStyle = isTransparent ? "rgba(255, 255, 255, 0.90)" : muted;
      const brand = "fitraa";
      ctx.fillText(brand, centerX - ctx.measureText(brand).width / 2, footY);

      setShadow(false);
    },
    [
      workout,
      format,
      style,
      rows,
      durationMinutes,
      totalVolume,
      language,
      weightUnit,
      user?.fullName,
      avatarImg,
      t,
    ]
  );

  useEffect(() => {
    if (!open || !canvasEl) return;
    drawCard(canvasEl);
    const raf = requestAnimationFrame(() => drawCard(canvasEl));
    return () => cancelAnimationFrame(raf);
  }, [open, canvasEl, drawCard, avatarImg]);

  if (!open || !workout) return null;

  const streakDays = Math.max(1, workout.currentStreakDays ?? 1);
  const fileName = `fitraa-treino-${workout.date}${style === "TRANSPARENT" ? "-transparente" : ""}.png`;

  const handleDownload = () => {
    if (!canvasEl) return;
    drawCard(canvasEl);
    const triggerDownload = (href: string, revokeAfter: boolean) => {
      const a = document.createElement("a");
      a.href = href;
      a.download = fileName;
      document.body.appendChild(a);
      a.click();
      a.remove();
      if (revokeAfter) {
        setTimeout(() => URL.revokeObjectURL(href), 2000);
      }
    };
    if (typeof canvasEl.toBlob === "function") {
      canvasEl.toBlob((blob) => {
        if (blob) {
          const objectUrl = URL.createObjectURL(blob);
          triggerDownload(objectUrl, true);
        } else {
          try {
            triggerDownload(canvasEl.toDataURL("image/png"), false);
          } catch {
            // ignore tainted fallback
          }
        }
      }, "image/png");
      return;
    }
    try {
      triggerDownload(canvasEl.toDataURL("image/png"), false);
    } catch {
      // ignore tainted fallback
    }
  };

  const handleNativeShare = async () => {
    if (!canvasEl) return;
    drawCard(canvasEl);
    setSharing(true);
    try {
      const blob = await new Promise<Blob | null>((resolve) =>
        canvasEl.toBlob(resolve, "image/png")
      );
      if (!blob) {
        handleDownload();
        return;
      }
      const file = new File([blob], fileName, { type: "image/png" });
      if (
        typeof navigator !== "undefined" &&
        typeof navigator.share === "function" &&
        typeof navigator.canShare === "function" &&
        navigator.canShare({ files: [file] })
      ) {
        await navigator.share({
          title: workout.splitDayName || "FITRAA",
          files: [file],
        });
      } else {
        handleDownload();
      }
    } catch {
      // User cancelled native share sheet
    } finally {
      setSharing(false);
    }
  };

  const styleOptions: { id: CardStyle; label: string }[] = [
    { id: "DARK", label: language === "en" ? "Dark" : "Escuro" },
    { id: "LIGHT", label: language === "en" ? "Light" : "Claro" },
    {
      id: "TRANSPARENT",
      label: language === "en" ? "Transparent" : "Transparente",
    },
  ];

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 sm:items-center sm:p-4 backdrop-blur-sm"
        role="dialog"
        aria-modal="true"
        aria-label={t("shareCard.title")}
        onClick={onClose}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in flex max-h-[92dvh] w-full max-w-md flex-col overflow-hidden rounded-t-3xl sm:rounded-3xl border border-hairline bg-surface shadow-2xl"
          onClick={(e) => e.stopPropagation()}
        >
          {/* Mobile Drag Handle */}
          <div className="flex justify-center pt-2.5 sm:hidden">
            <span className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>

          {/* Header */}
          <header className="flex items-center justify-between border-b border-hairline px-5 py-3.5">
            <div>
              <p className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#F97316]">
                <Flame className="h-3.5 w-3.5 fill-current" />
                <span>
                  {language === "en"
                    ? `${streakDays} ${streakDays === 1 ? "day" : "days"} streak`
                    : `${streakDays} ${streakDays === 1 ? "dia" : "dias"} de sequência`}
                </span>
              </p>
              <h2 className="mt-0.5 text-base font-bold text-ink">
                {language === "en" ? "Share workout" : "Compartilhar treino"}
              </h2>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label={t("common.close")}
              className="flex h-9 w-9 items-center justify-center rounded-full border border-hairline text-ink-muted hover:bg-elevated hover:text-ink"
            >
              <X className="h-4 w-4" />
            </button>
          </header>

          {/* Controls + Live Canvas Preview */}
          <div className="flex-1 space-y-3 overflow-y-auto p-4">
            {/* 3 Clean Pill Styles: Escuro / Claro / Transparente */}
            <div className="grid grid-cols-3 gap-1.5 rounded-2xl bg-canvas p-1">
              {styleOptions.map((opt) => (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => setStyle(opt.id)}
                  className={`min-h-[36px] rounded-xl px-2 text-xs font-semibold transition-all ${
                    style === opt.id
                      ? "bg-accent text-accent-fg shadow-sm"
                      : "text-ink-secondary hover:text-ink"
                  }`}
                >
                  {opt.label}
                </button>
              ))}
            </div>

            <div className="grid grid-cols-2 gap-1.5">
              {(
                [
                  { id: "STORIES" as CardFormat, label: "Stories 9:16" },
                  { id: "SQUARE" as CardFormat, label: "Feed 1:1" },
                ] as const
              ).map((opt) => (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => setFormat(opt.id)}
                  className={`min-h-[34px] rounded-xl border text-xs font-semibold transition-colors ${
                    format === opt.id
                      ? "border-accent bg-accent-soft text-accent"
                      : "border-hairline bg-canvas text-ink-muted hover:text-ink"
                  }`}
                >
                  {opt.label}
                </button>
              ))}
            </div>

            {/* Canvas Preview Box */}
            <div
              className="flex items-center justify-center overflow-hidden rounded-2xl border border-hairline bg-canvas p-3"
              style={
                style === "TRANSPARENT"
                  ? {
                      backgroundImage:
                        "linear-gradient(45deg, #27272a 25%, transparent 25%), linear-gradient(-45deg, #27272a 25%, transparent 25%), linear-gradient(45deg, transparent 75%, #27272a 75%), linear-gradient(-45deg, transparent 75%, #27272a 75%)",
                      backgroundSize: "16px 16px",
                      backgroundPosition: "0 0, 0 8px, 8px -8px, -8px 0px",
                      backgroundColor: "#18181b",
                    }
                  : undefined
              }
            >
              <canvas
                ref={setCanvasEl}
                className={`max-h-[46vh] w-auto rounded-2xl shadow-lg ${
                  format === "STORIES" ? "aspect-[9/16]" : "aspect-square"
                }`}
              />
            </div>

            <p className="text-center text-xs text-ink-muted">
              {style === "TRANSPARENT"
                ? language === "en"
                  ? "Transparent PNG — place directly over any photo on Instagram Stories."
                  : "PNG transparente — aplique por cima da sua foto no story do Instagram."
                : language === "en"
                  ? "Rest days & holidays keep your streak safe."
                  : "Dias de descanso e feriados preservam sua sequência de dias."}
            </p>
          </div>

          {/* Footer Actions */}
          <footer className="grid grid-cols-2 gap-2.5 border-t border-hairline p-4 pb-[calc(1rem+env(safe-area-inset-bottom))] sm:pb-4">
            <button
              type="button"
              onClick={handleDownload}
              className="btn-secondary min-h-[44px] rounded-2xl text-xs"
            >
              <Download className="h-4 w-4 text-accent" />
              <span>{t("shareCard.download")}</span>
            </button>
            <button
              type="button"
              disabled={sharing}
              onClick={() => void handleNativeShare()}
              className="btn-primary min-h-[44px] rounded-2xl text-xs"
            >
              <Share2 className="h-4 w-4" />
              <span>{t("shareCard.shareNative")}</span>
            </button>
          </footer>
        </div>
      </div>
    </ModalPortal>
  );
}
