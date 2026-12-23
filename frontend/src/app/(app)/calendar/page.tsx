"use client";

import React, { Suspense } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { CalendarDays, Layers, SlidersHorizontal } from "lucide-react";
import { AiGeneratorSection } from "@/components/calendar/AiGeneratorSection";
import { CalendarAgendaSection } from "@/components/calendar/CalendarAgendaSection";
import { RoutinesSection } from "@/components/calendar/RoutinesSection";
import { useLanguage } from "@/contexts/LanguageContext";
import type { TranslationKey } from "@/lib/i18n/translations";

type CalendarTab = "agenda" | "routines" | "ai";

const TABS: {
  id: CalendarTab;
  labelKey: TranslationKey;
  icon: React.ComponentType<{ className?: string; strokeWidth?: number }>;
}[] = [
  { id: "agenda", labelKey: "calendar.tabAgenda", icon: CalendarDays },
  { id: "routines", labelKey: "calendar.tabRoutines", icon: Layers },
  { id: "ai", labelKey: "calendar.tabAi", icon: SlidersHorizontal },
];

function CalendarHubContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { t } = useLanguage();

  const rawTab = searchParams.get("tab");
  const activeTab: CalendarTab =
    rawTab === "routines" || rawTab === "ai" ? rawTab : "agenda";

  const switchTab = (next: CalendarTab) => {
    if (next === "agenda") {
      router.replace("/calendar");
    } else {
      router.replace(`/calendar?tab=${next}`);
    }
  };

  return (
    <div className="space-y-4">
      {/* Compact Header + 3-Segment Top Switcher */}
      <header className="space-y-3">
        <div className="border-l-[3px] border-l-accent pl-3">
          <p className="lab-eyebrow text-accent">{t("calendar.hubEyebrow")}</p>
          <h1 className="lab-heading mt-0.5 text-2xl">
            {t("calendar.hubTitle")}
          </h1>
        </div>

        <div
          role="tablist"
          aria-label={t("calendar.hubTitle")}
          className="grid grid-cols-3 gap-1 rounded-xl border border-hairline-strong bg-surface p-1"
        >
          {TABS.map((tab) => {
            const Icon = tab.icon;
            const selected = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                role="tab"
                type="button"
                aria-selected={selected}
                onClick={() => switchTab(tab.id)}
                className={`flex min-h-[42px] items-center justify-center gap-1.5 rounded-xl px-2 text-xs font-bold uppercase tracking-wider transition-colors ${
                  selected
                    ? "bg-accent text-accent-fg"
                    : "text-ink-secondary hover:bg-elevated hover:text-ink"
                }`}
              >
                <Icon className="h-3.5 w-3.5 shrink-0" strokeWidth={2} />
                <span className="truncate">{t(tab.labelKey)}</span>
              </button>
            );
          })}
        </div>
      </header>

      {/* Active Segment */}
      {activeTab === "agenda" && (
        <CalendarAgendaSection onSwitchTab={switchTab} />
      )}
      {activeTab === "routines" && (
        <RoutinesSection onSwitchToAgenda={() => switchTab("agenda")} />
      )}
      {activeTab === "ai" && (
        <AiGeneratorSection onSwitchToAgenda={() => switchTab("agenda")} />
      )}
    </div>
  );
}

export default function CalendarPage() {
  return (
    <Suspense
      fallback={
        <div className="space-y-3">
          <div className="h-12 w-48 animate-pulse rounded-xl bg-elevated" />
          <div className="h-12 animate-pulse rounded-xl bg-surface" />
          <div className="h-64 animate-pulse rounded-xl bg-surface" />
        </div>
      }
    >
      <CalendarHubContent />
    </Suspense>
  );
}
