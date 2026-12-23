"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import {
  CheckCircle2,
  Download,
  Dumbbell,
  Layers,
  LogIn,
  User,
} from "lucide-react";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ExerciseMedia } from "@/components/ExerciseMedia";
import { FitraaLogo } from "@/components/FitraaLogo";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { TechniqueBadge } from "@/components/StatusBadge";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { sharesApi } from "@/lib/api/endpoints";
import type {
  SharedWorkoutDetailView,
  WorkoutSplitDetailView,
} from "@/lib/api/types";
import {
  formatBodyPart,
  formatSeconds,
  formatSplitType,
  formatTargetMuscle,
  formatWeekdayShort,
  pickExerciseName,
} from "@/lib/format";

export default function PublicSharePage() {
  const params = useParams<{ code: string }>();
  const router = useRouter();
  const { user, isAuthenticated, isLoading: authLoading } = useAuth();
  const { language, t } = useLanguage();

  const rawCode = typeof params?.code === "string" ? params.code : "";
  const normalizedCode = decodeURIComponent(rawCode).trim().toUpperCase();

  const [shared, setShared] = useState<SharedWorkoutDetailView | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  const [activate, setActivate] = useState(true);
  const [importing, setImporting] = useState(false);
  const [importError, setImportError] = useState<unknown>(null);
  const [importedSplit, setImportedSplit] =
    useState<WorkoutSplitDetailView | null>(null);

  useEffect(() => {
    if (!normalizedCode) {
      setLoading(false);
      return;
    }
    let active = true;
    setLoading(true);
    setError(null);
    sharesApi
      .getByCode(normalizedCode)
      .then((res) => {
        if (active) setShared(res);
      })
      .catch((err) => {
        if (active) setError(err);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [normalizedCode]);

  const handleImportClick = async () => {
    if (!shared) return;
    const sharePath = `/share/${encodeURIComponent(shared.shareCode)}`;

    if (!isAuthenticated) {
      router.push(`/login?next=${encodeURIComponent(sharePath)}`);
      return;
    }
    if (user && !user.onboardingCompleted) {
      router.push(`/onboarding?next=${encodeURIComponent(sharePath)}`);
      return;
    }

    setImporting(true);
    setImportError(null);
    try {
      const imported = await sharesApi.importByCode(shared.shareCode, {
        customName: null,
        activate,
        calendarYear: activate ? new Date().getFullYear() : null,
      });
      setImportedSplit(imported);
    } catch (err) {
      setImportError(err);
    } finally {
      setImporting(false);
    }
  };

  return (
    <div className="min-h-screen bg-canvas text-ink">
      {/* Public Brand Header */}
      <header className="sticky top-0 z-20 border-b border-hairline bg-surface/95 backdrop-blur">
        <div className="mx-auto flex h-14 max-w-2xl items-center justify-between gap-2 px-4">
          <Link href="/today" aria-label="FITRAA Performance Lab">
            <FitraaLogo size="sm" showTagline />
          </Link>
          <LanguageSwitcher />
        </div>
      </header>

      <main className="mx-auto max-w-2xl space-y-5 px-4 py-6">
        {loading ? (
          <div className="space-y-3">
            <div className="h-32 animate-pulse rounded-xl border border-hairline bg-surface" />
            <div className="h-44 animate-pulse rounded-xl border border-hairline bg-surface" />
          </div>
        ) : !shared || error ? (
          <section className="lab-card-accent p-6 text-center space-y-4">
            <p className="lab-eyebrow text-accent">{t("sharePage.eyebrow")}</p>
            <h1 className="lab-heading text-2xl">
              {t("sharePage.notFoundTitle")}
            </h1>
            <p className="text-sm text-ink-secondary">
              {t("sharePage.notFoundBody")}
            </p>
            <ErrorBanner error={error} />
            <div>
              <Link href="/today" className="btn-primary">
                {t("sharePage.goHome")}
              </Link>
            </div>
          </section>
        ) : (
          <>
            {/* Hero Summary Card */}
            <section className="lab-card-accent space-y-4 p-5">
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div className="min-w-0">
                  <p className="lab-eyebrow text-accent">
                    {t("sharePage.eyebrow")} · {shared.shareCode}
                  </p>
                  <h1 className="lab-heading mt-1 text-2xl sm:text-3xl">
                    {shared.splitName}
                  </h1>
                </div>
                <span className="shrink-0 rounded-xl border border-hairline-strong bg-elevated px-2.5 py-1 font-mono text-[11px] font-bold text-ink-secondary tabular-nums">
                  {t("sharePage.importsBadge", { count: shared.importCount })}
                </span>
              </div>

              {shared.description && (
                <p className="text-sm text-ink-secondary">
                  {shared.description}
                </p>
              )}

              <div className="flex flex-wrap items-center gap-3 font-mono text-xs text-ink-muted">
                <span className="inline-flex items-center gap-1 text-ink">
                  <User className="h-3.5 w-3.5 text-accent" />
                  {t("import.creatorBy", { name: shared.creatorDisplayName })}
                </span>
                <span>·</span>
                <span>{formatSplitType(shared.splitType, language)}</span>
                <span>·</span>
                <span>
                  {shared.daysPerWeek}
                  {t("common.perWeek")}
                </span>
              </div>

              <ErrorBanner error={importError} />

              {importedSplit ? (
                <div className="space-y-3 rounded-xl border border-[#1B432C] bg-[#0E2417] p-4">
                  <div className="flex items-center gap-2 text-[#22C55E]">
                    <CheckCircle2 className="h-5 w-5" strokeWidth={2} />
                    <p className="text-sm font-bold uppercase tracking-wider">
                      {t("sharePage.importedTitle")}
                    </p>
                  </div>
                  <div className="grid grid-cols-2 gap-2">
                    <Link
                      href="/today"
                      className="btn-primary min-h-[44px] text-xs"
                    >
                      <Dumbbell className="h-4 w-4" />
                      <span>{t("sharePage.openToday")}</span>
                    </Link>
                    <Link
                      href="/calendar?tab=routines"
                      className="btn-secondary min-h-[44px] text-xs"
                    >
                      <Layers className="h-4 w-4" />
                      <span>{t("sharePage.openRoutines")}</span>
                    </Link>
                  </div>
                </div>
              ) : (
                <div className="space-y-3 border-t border-hairline pt-4">
                  {isAuthenticated && (
                    <label className="flex cursor-pointer items-center gap-2 text-xs font-semibold text-ink">
                      <input
                        type="checkbox"
                        checked={activate}
                        onChange={(e) => setActivate(e.target.checked)}
                        className="h-4 w-4 accent-accent"
                      />
                      <span>{t("sharePage.activateAndProject")}</span>
                    </label>
                  )}

                  <button
                    type="button"
                    disabled={importing || authLoading}
                    onClick={handleImportClick}
                    className="btn-primary min-h-[48px] w-full text-sm"
                  >
                    {isAuthenticated ? (
                      <>
                        <Download className="h-4 w-4" strokeWidth={2} />
                        <span>
                          {importing
                            ? t("import.importingBtn")
                            : t("sharePage.importCta")}
                        </span>
                      </>
                    ) : (
                      <>
                        <LogIn className="h-4 w-4" strokeWidth={2} />
                        <span>{t("sharePage.loginToImport")}</span>
                      </>
                    )}
                  </button>
                </div>
              )}
            </section>

            {/* Full Routine Days & Exercises Preview */}
            <section className="space-y-3">
              {shared.days
                .slice()
                .sort((a, b) => a.dayOfWeek - b.dayOfWeek)
                .map((day) => (
                  <article
                    key={day.dayOfWeek}
                    className="editorial-card overflow-hidden"
                  >
                    <div className="flex items-center justify-between gap-2 border-b border-hairline bg-canvas px-4 py-2.5">
                      <div className="flex items-center gap-2 min-w-0">
                        <span className="rounded-xl border border-accent-border bg-accent-tint px-1.5 py-0.5 font-mono text-[10px] font-bold uppercase text-accent">
                          {formatWeekdayShort(day.dayOfWeek, language)}
                        </span>
                        <h2 className="truncate text-sm font-bold text-ink">
                          {day.name}
                        </h2>
                      </div>
                      <span className="shrink-0 font-mono text-[11px] text-ink-muted">
                        {day.restDay
                          ? t("sharePage.restDay")
                          : `${day.items.length} ${t("common.exercises").toLowerCase()}`}
                      </span>
                    </div>

                    {day.restDay ? (
                      <p className="px-4 py-4 text-center text-xs text-ink-muted">
                        {t("sharePage.restDay")}
                      </p>
                    ) : (
                      <ul className="divide-y divide-hairline">
                        {day.items
                          .slice()
                          .sort((a, b) => a.orderIndex - b.orderIndex)
                          .map((item, idx) => {
                            const exName = pickExerciseName(
                              item.exercise,
                              language
                            );
                            return (
                              <li
                                key={`${item.exerciseId}-${idx}`}
                                className="flex items-center gap-3 px-4 py-3"
                              >
                                <ExerciseMedia
                                  src={item.exercise?.mediaUrl}
                                  alt={exName}
                                  size="sm"
                                />
                                <div className="min-w-0 flex-1 space-y-0.5">
                                  <p className="truncate text-sm font-bold text-ink">
                                    {exName}
                                  </p>
                                  <p className="truncate text-xs text-ink-muted">
                                    {formatBodyPart(
                                      item.exercise?.bodyPart,
                                      language
                                    )}{" "}
                                    ·{" "}
                                    {formatTargetMuscle(
                                      item.exercise?.targetMuscle,
                                      language
                                    )}
                                  </p>
                                  <div className="flex flex-wrap items-center gap-2 pt-0.5 font-mono text-[11px] text-ink-secondary tabular-nums">
                                    <span className="font-bold text-ink">
                                      {item.setsCount} × {item.repsTarget}
                                    </span>
                                    <span>
                                      {formatSeconds(item.restSeconds)}
                                    </span>
                                    {item.cadence && (
                                      <span className="rounded-xl border border-hairline bg-elevated px-1 py-0.5 text-[10px]">
                                        {item.cadence}
                                      </span>
                                    )}
                                    <TechniqueBadge
                                      technique={item.trainingTechnique}
                                      fallbackMode={item.setMode}
                                    />
                                  </div>
                                </div>
                              </li>
                            );
                          })}
                      </ul>
                    )}
                  </article>
                ))}
            </section>
          </>
        )}
      </main>
    </div>
  );
}
