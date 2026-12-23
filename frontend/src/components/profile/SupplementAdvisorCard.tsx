"use client";

import React, { useEffect, useState } from "react";
import { Droplets, Pill, ShieldAlert, Utensils } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { aiLocalApi } from "@/lib/api/endpoints";
import type { SupplementPlanView } from "@/lib/api/types";

export function SupplementAdvisorCard() {
  const { language } = useLanguage();
  const [plan, setPlan] = useState<SupplementPlanView | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    aiLocalApi
      .getSupplements(language)
      .then((res) => {
        if (active) setPlan(res);
      })
      .catch(() => {
        if (active) setPlan(null);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [language]);

  if (loading) {
    return (
      <section className="editorial-card p-4 space-y-3">
        <div className="h-5 w-40 animate-pulse rounded-lg bg-elevated" />
        <div className="h-16 animate-pulse rounded-xl bg-elevated" />
        <div className="h-16 animate-pulse rounded-xl bg-elevated" />
      </section>
    );
  }

  if (!plan) return null;

  return (
    <section className="editorial-card p-4 space-y-3.5">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Pill className="h-4 w-4 text-accent" strokeWidth={2} />
          <h3 className="lab-heading text-lg">
            {language === "en"
              ? "Supplementation"
              : language === "es"
                ? "Suplementación"
                : "Suplementação"}
          </h3>
        </div>
        <span className="rounded-full border border-hairline bg-canvas px-2.5 py-0.5 text-[10px] font-semibold text-ink-muted">
          {language === "en" ? "By your profile" : "Para seu perfil"}
        </span>
      </div>

      {/* Daily Protein & Hydration Targets */}
      <div className="grid grid-cols-2 gap-2">
        <div className="rounded-2xl border border-hairline bg-canvas px-3.5 py-2.5">
          <div className="flex items-center gap-1.5 text-[11px] font-medium text-ink-muted">
            <Utensils className="h-3.5 w-3.5 text-accent" />
            <span>{language === "en" ? "Daily protein" : "Proteína / dia"}</span>
          </div>
          <p className="mt-1 font-mono text-lg font-bold text-ink tabular-nums">
            ~{plan.dailyProteinGrams}g
          </p>
          <p className="text-[11px] text-ink-muted">
            {plan.proteinGramsPerKg} g/kg
          </p>
        </div>

        <div className="rounded-2xl border border-hairline bg-canvas px-3.5 py-2.5">
          <div className="flex items-center gap-1.5 text-[11px] font-medium text-ink-muted">
            <Droplets className="h-3.5 w-3.5 text-accent" />
            <span>{language === "en" ? "Hydration" : "Água / dia"}</span>
          </div>
          <p className="mt-1 font-mono text-lg font-bold text-ink tabular-nums">
            {plan.dailyWaterLiters.toFixed(1)} L
          </p>
          <p className="text-[11px] text-ink-muted">
            {language === "en" ? "Baseline target" : "Meta diária"}
          </p>
        </div>
      </div>

      {/* Supplement Stack */}
      <ul className="space-y-2">
        {plan.items.map((item) => (
          <li
            key={item.code}
            className="rounded-2xl border border-hairline bg-canvas px-3.5 py-3 space-y-1"
          >
            <div className="flex items-center justify-between gap-2">
              <p className="text-sm font-bold text-ink">{item.name}</p>
              <span className="shrink-0 rounded-full bg-accent-soft px-2 py-0.5 text-[10px] font-semibold text-accent">
                {item.priority}
              </span>
            </div>
            <p className="font-mono text-xs font-semibold text-ink-secondary">
              {item.dosage} · {item.timing}
            </p>
            <p className="text-xs leading-snug text-ink-muted">{item.benefit}</p>
          </li>
        ))}
      </ul>

      {plan.physiologyNotes.length > 0 && (
        <div className="space-y-1 rounded-2xl border border-hairline bg-elevated/40 px-3.5 py-2.5 text-xs text-ink-secondary">
          {plan.physiologyNotes.map((note, idx) => (
            <p key={idx} className="leading-snug">
              • {note}
            </p>
          ))}
        </div>
      )}

      <p className="flex items-start gap-1.5 text-[11px] leading-snug text-ink-muted">
        <ShieldAlert className="mt-0.5 h-3.5 w-3.5 shrink-0 text-ink-muted" />
        <span>{plan.disclaimer}</span>
      </p>
    </section>
  );
}
