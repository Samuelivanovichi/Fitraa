"use client";

import { useLanguage } from "@/contexts/LanguageContext";
import type {
  SetMode,
  TrainingLogStatus,
  TrainingTechnique,
} from "@/lib/api/types";
import {
  formatSetMode,
  formatStatus,
  formatTechniqueShort,
} from "@/lib/format";

interface StatusBadgeProps {
  status: TrainingLogStatus;
  className?: string;
}

const STATUS_CLASSES: Record<TrainingLogStatus, string> = {
  COMPLETED:
    "bg-[#ECFDF3] text-[#15803D] border border-[#86EFAC] dark:bg-[#0E2417] dark:text-[#22C55E] dark:border-[#1B432C]",
  PLANNED:
    "bg-[#E4E4E7] text-[#09090B] border border-[#D4D4D8] dark:bg-[#1C1C22] dark:text-[#F5F5F7] dark:border-[#32323D]",
  SKIPPED:
    "bg-[#FEF2F2] text-[#B91C1C] border border-[#FCA5A5] dark:bg-[#2A1215] dark:text-[#F87171] dark:border-[#591D23]",
  REST:
    "bg-transparent text-[#71717A] border border-[#D4D4D8] dark:text-[#71717A] dark:border-[#232329]",
};

export function StatusBadge({ status, className = "" }: StatusBadgeProps) {
  const { language } = useLanguage();
  return (
    <span
      className={`inline-flex items-center rounded-full px-2 py-0.5 text-[10px] font-bold uppercase tracking-[0.12em] ${STATUS_CLASSES[status]} ${className}`}
    >
      {formatStatus(status, language)}
    </span>
  );
}

interface SetModeBadgeProps {
  mode: SetMode;
  className?: string;
}

export function SetModeBadge({ mode, className = "" }: SetModeBadgeProps) {
  const { language } = useLanguage();
  const isAdvanced = mode !== "STANDARD";
  return (
    <span
      className={`inline-flex items-center rounded-full px-2 py-0.5 text-[10px] font-bold uppercase tracking-[0.1em] ${
        isAdvanced
          ? "border border-accent-border bg-accent-tint text-accent"
          : "border border-hairline-strong bg-elevated text-ink-secondary"
      } ${className}`}
    >
      {formatSetMode(mode, language)}
    </span>
  );
}

interface TechniqueBadgeProps {
  technique?: TrainingTechnique | null;
  fallbackMode?: SetMode;
  className?: string;
}

export function TechniqueBadge({
  technique,
  fallbackMode,
  className = "",
}: TechniqueBadgeProps) {
  const { language } = useLanguage();
  if (!technique) {
    return fallbackMode ? (
      <SetModeBadge mode={fallbackMode} className={className} />
    ) : null;
  }

  const isSpecial = technique !== "STRAIGHT_SETS";
  return (
    <span
      className={`inline-flex items-center rounded-full px-2 py-0.5 text-[10px] font-bold uppercase tracking-[0.1em] ${
        isSpecial
          ? "border border-accent-border bg-accent-tint text-accent"
          : "border border-hairline-strong bg-elevated text-ink-secondary"
      } ${className}`}
    >
      {formatTechniqueShort(technique, language)}
    </span>
  );
}
