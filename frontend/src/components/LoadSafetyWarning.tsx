"use client";

import React from "react";
import { AlertTriangle, ShieldAlert } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import type { LoadSafetyProfile } from "@/lib/api/types";

interface LoadSafetyWarningProps {
  weight: number | null;
  loadSafety: LoadSafetyProfile | null | undefined;
  lastWeight?: number | null;
  bestWeight?: number | null;
  unitLabel: string;
}

export function LoadSafetyWarning({
  weight,
  loadSafety,
  lastWeight,
  bestWeight,
  unitLabel,
}: LoadSafetyWarningProps) {
  const { t } = useLanguage();

  if (
    weight == null ||
    !Number.isFinite(weight) ||
    weight <= 0 ||
    !loadSafety
  ) {
    return null;
  }

  const refWeight = Math.max(lastWeight ?? 0, bestWeight ?? 0);
  const hasHistoryRef = refWeight > 0 && weight > refWeight;
  const jumpPct = hasHistoryRef
    ? Math.round(((weight - refWeight) / refWeight) * 100)
    : null;

  if (weight >= loadSafety.highRiskThresholdWeight) {
    return (
      <div
        role="alert"
        className="mt-2 rounded-xl border border-[#FCA5A5] border-l-[3px] border-l-[#EF4444] bg-[#FEF2F2] p-3 text-xs text-[#991B1B] dark:border-[#7F1D1D] dark:border-l-[#EF4444] dark:bg-[#2A1215] dark:text-[#FCA5A5]"
      >
        <div className="flex items-start gap-2">
          <ShieldAlert
            className="mt-0.5 h-4 w-4 shrink-0 text-[#DC2626] dark:text-[#F87171]"
            strokeWidth={2.25}
          />
          <div className="min-w-0 space-y-1">
            <p className="font-bold uppercase tracking-wider text-[#B91C1C] dark:text-[#F87171]">
              {t("safety.highRiskTitle")}
            </p>
            <p className="leading-relaxed">
              {hasHistoryRef && jumpPct != null
                ? t("safety.highRiskJumpBody", {
                    weight,
                    unit: unitLabel,
                    pct: jumpPct,
                    ref: refWeight,
                  })
                : t("safety.highRiskProfileBody", {
                    weight,
                    unit: unitLabel,
                    limit: loadSafety.recommendedMaxWeight,
                  })}
            </p>
            <p className="font-semibold opacity-90">
              {t("safety.highRiskContinue")}
            </p>
          </div>
        </div>
      </div>
    );
  }

  if (weight >= loadSafety.cautionThresholdWeight) {
    return (
      <div
        role="status"
        className="mt-2 rounded-xl border border-[#FCD34D] border-l-[3px] border-l-[#F59E0B] bg-[#FFFBEB] p-2.5 text-xs text-[#92400E] dark:border-[#78350F] dark:border-l-[#F59E0B] dark:bg-[#271B0C] dark:text-[#FDE68A]"
      >
        <div className="flex items-start gap-2">
          <AlertTriangle
            className="mt-0.5 h-4 w-4 shrink-0 text-[#D97706] dark:text-[#FBBF24]"
            strokeWidth={2}
          />
          <div className="min-w-0 space-y-0.5">
            <p className="font-bold uppercase tracking-wider text-[#B45309] dark:text-[#FBBF24]">
              {t("safety.cautionTitle")}
            </p>
            <p className="leading-relaxed">
              {hasHistoryRef && jumpPct != null
                ? t("safety.cautionJumpBody", {
                    pct: jumpPct,
                    ref: refWeight,
                    unit: unitLabel,
                  })
                : t("safety.cautionProfileBody", {
                    limit: loadSafety.recommendedMaxWeight,
                    unit: unitLabel,
                  })}
            </p>
          </div>
        </div>
      </div>
    );
  }

  return null;
}
