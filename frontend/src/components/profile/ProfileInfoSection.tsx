"use client";

import React, { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import {
  Check,
  Copy,
  Link2,
  LogOut,
  Share2,
  Trash2,
} from "lucide-react";
import { ConfirmModal } from "@/components/ConfirmModal";
import { AvatarUploader } from "@/components/profile/AvatarUploader";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { sharesApi } from "@/lib/api/endpoints";
import type { SharedWorkoutSummaryView } from "@/lib/api/types";
import {
  calculateBmi,
  formatShortDate,
  formatSplitType,
} from "@/lib/format";

export function ProfileInfoSection() {
  const router = useRouter();
  const { user, logout } = useAuth();
  const { language, t } = useLanguage();

  const [shares, setShares] = useState<SharedWorkoutSummaryView[]>([]);
  const [loadingShares, setLoadingShares] = useState(true);
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const [loggingOut, setLoggingOut] = useState(false);
  const [logoutConfirmOpen, setLogoutConfirmOpen] = useState(false);
  const [shareToDelete, setShareToDelete] =
    useState<SharedWorkoutSummaryView | null>(null);
  const [deletingShare, setDeletingShare] = useState(false);

  useEffect(() => {
    let active = true;
    sharesApi
      .listMine()
      .then((list) => {
        if (active) setShares(list);
      })
      .catch(() => {
        // Non-blocking
      })
      .finally(() => {
        if (active) setLoadingShares(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const bmi = useMemo(
    () => calculateBmi(user?.weightKg, user?.heightCm, language),
    [user?.weightKg, user?.heightCm, language]
  );

  const copyValue = async (value: string, key: string) => {
    try {
      await navigator.clipboard.writeText(value);
      setCopiedKey(key);
      setTimeout(() => {
        setCopiedKey((cur) => (cur === key ? null : cur));
      }, 2000);
    } catch {
      // Ignore clipboard failure
    }
  };

  const handleConfirmDeleteShare = async () => {
    if (!shareToDelete) return;
    setDeletingShare(true);
    try {
      await sharesApi.delete(shareToDelete.id);
      setShares((prev) => prev.filter((s) => s.id !== shareToDelete.id));
      setShareToDelete(null);
    } finally {
      setDeletingShare(false);
    }
  };

  const handleLogout = async () => {
    setLoggingOut(true);
    try {
      await logout();
      router.replace("/login");
    } finally {
      setLoggingOut(false);
      setLogoutConfirmOpen(false);
    }
  };

  return (
    <section className="space-y-4">
      <div className="border-l-[3px] border-l-accent pl-3">
        <p className="lab-eyebrow text-accent">{t("info.sectionEyebrow")}</p>
        <h2 className="lab-heading mt-0.5 text-2xl">
          {t("info.sectionTitle")}
        </h2>
      </div>

      {/* Account Summary */}
      <div className="editorial-card p-4 space-y-3">
        <div className="flex items-center gap-3">
          <AvatarUploader size="sm" showControls={false} />
          <div className="min-w-0">
            <p className="truncate text-sm font-bold text-ink">
              {user?.fullName}
            </p>
            <p className="truncate font-mono text-xs text-ink-muted">
              {user?.email}
            </p>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-2.5 border-t border-hairline pt-3 font-mono text-xs tabular-nums">
          <div className="rounded-xl border border-hairline bg-canvas p-2.5">
            <p className="lab-eyebrow">{t("info.memberSince")}</p>
            <p className="mt-0.5 font-bold text-ink">
              {user?.createdAt
                ? formatShortDate(user.createdAt, language)
                : "—"}
            </p>
          </div>
          <div className="rounded-xl border border-hairline bg-canvas p-2.5">
            <p className="lab-eyebrow">{t("info.bmiLabel")}</p>
            <p className="mt-0.5 font-bold text-ink">
              {bmi ? `${bmi.value.toFixed(1)} · ${bmi.category}` : "—"}
            </p>
          </div>
        </div>
      </div>

      {/* My Shared Workouts */}
      <div className="editorial-card p-4 space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Share2 className="h-4 w-4 text-accent" strokeWidth={2} />
            <h3 className="lab-heading text-lg">{t("info.mySharesTitle")}</h3>
          </div>
          <span className="font-mono text-xs text-ink-muted tabular-nums">
            {shares.length}
          </span>
        </div>

        {loadingShares ? (
          <div className="h-20 animate-pulse rounded-xl bg-canvas" />
        ) : shares.length === 0 ? (
          <p className="rounded-xl border border-dashed border-hairline p-4 text-center text-xs text-ink-muted">
            {t("info.mySharesEmpty")}
          </p>
        ) : (
          <ul className="space-y-2">
            {shares.map((sh) => {
              const link =
                typeof window !== "undefined"
                  ? `${window.location.origin}/share/${sh.shareCode}`
                  : `/share/${sh.shareCode}`;
              const codeKey = `code-${sh.id}`;
              const linkKey = `link-${sh.id}`;
              return (
                <li
                  key={sh.id}
                  className="rounded-xl border border-hairline bg-canvas p-3 space-y-2"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="truncate text-sm font-bold text-ink">
                        {sh.splitName}
                      </p>
                      <p className="font-mono text-[11px] text-ink-muted">
                        {formatSplitType(sh.splitType, language)} ·{" "}
                        {sh.daysPerWeek}
                        {t("common.perWeek")} ·{" "}
                        {t("info.importsCount", { count: sh.importCount })}
                      </p>
                    </div>
                    <div className="flex shrink-0 items-center gap-1.5">
                      <span className="rounded-xl border border-accent-border bg-accent-tint px-2 py-0.5 font-mono text-[11px] font-bold text-accent">
                        {sh.shareCode}
                      </span>
                      <button
                        type="button"
                        onClick={() => setShareToDelete(sh)}
                        aria-label={t("common.delete")}
                        className="rounded-lg p-1.5 text-ink-muted transition-colors hover:bg-[#EF4444]/15 hover:text-[#EF4444]"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>

                  <div className="grid grid-cols-2 gap-1.5">
                    <button
                      type="button"
                      onClick={() => void copyValue(sh.shareCode, codeKey)}
                      className="btn-secondary min-h-[36px] text-[11px]"
                    >
                      {copiedKey === codeKey ? (
                        <>
                          <Check className="h-3.5 w-3.5 text-[#22C55E]" />
                          <span>{t("common.copied")}</span>
                        </>
                      ) : (
                        <>
                          <Copy className="h-3.5 w-3.5" />
                          <span>{t("info.copyCode")}</span>
                        </>
                      )}
                    </button>
                    <button
                      type="button"
                      onClick={() => void copyValue(link, linkKey)}
                      className="btn-secondary min-h-[36px] text-[11px]"
                    >
                      {copiedKey === linkKey ? (
                        <>
                          <Check className="h-3.5 w-3.5 text-[#22C55E]" />
                          <span>{t("common.copied")}</span>
                        </>
                      ) : (
                        <>
                          <Link2 className="h-3.5 w-3.5" />
                          <span>{t("info.copyLink")}</span>
                        </>
                      )}
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </div>

      {/* Sign Out */}
      <div className="editorial-card p-4">
        <button
          type="button"
          onClick={() => setLogoutConfirmOpen(true)}
          disabled={loggingOut}
          className="btn-secondary min-h-[46px] w-full border-accent-border text-accent hover:bg-accent-soft"
        >
          <LogOut className="h-4 w-4" strokeWidth={2} />
          <span>
            {loggingOut ? t("shell.signingOut") : t("info.signOutBtn")}
          </span>
        </button>
      </div>

      {/* Delete Share Confirmation Modal */}
      <ConfirmModal
        open={Boolean(shareToDelete)}
        title={
          language === "en"
            ? "Remove shared workout"
            : "Remover treino compartilhado"
        }
        message={
          language === "en"
            ? `Remove share code "${shareToDelete?.shareCode}" (${shareToDelete?.splitName})? The link will stop working.`
            : `Remover o código "${shareToDelete?.shareCode}" (${shareToDelete?.splitName})? O link deixará de funcionar.`
        }
        confirmLabel={t("common.delete")}
        cancelLabel={t("common.cancel")}
        variant="danger"
        loading={deletingShare}
        onCancel={() => {
          if (!deletingShare) setShareToDelete(null);
        }}
        onConfirm={() => void handleConfirmDeleteShare()}
      />

      {/* Sign Out Confirmation Modal */}
      <ConfirmModal
        open={logoutConfirmOpen}
        title={language === "en" ? "Sign out" : "Sair da conta"}
        message={
          language === "en"
            ? "Do you want to sign out of your FITRAA account on this device?"
            : "Deseja sair da sua conta FITRAA neste dispositivo?"
        }
        confirmLabel={t("info.signOutBtn")}
        cancelLabel={t("common.cancel")}
        variant="danger"
        loading={loggingOut}
        onCancel={() => {
          if (!loggingOut) setLogoutConfirmOpen(false);
        }}
        onConfirm={() => void handleLogout()}
      />
    </section>
  );
}
