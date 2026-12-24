"use client";

import React, { useEffect, useState } from "react";
import { Check, Copy, Link2, Share2, ShieldCheck, X } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { sharesApi } from "@/lib/api/endpoints";
import type { SharedWorkoutDetailView } from "@/lib/api/types";
import { formatSplitType } from "@/lib/format";
import { ErrorBanner } from "./ErrorBanner";
import { ModalPortal } from "./ModalPortal";

interface ShareRoutineModalProps {
  open: boolean;
  splitId: string | null;
  splitName?: string | null;
  onClose: () => void;
}

export function ShareRoutineModal({
  open,
  splitId,
  splitName,
  onClose,
}: ShareRoutineModalProps) {
  const { language, t } = useLanguage();
  const [shared, setShared] = useState<SharedWorkoutDetailView | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [copiedField, setCopiedField] = useState<"code" | "link" | null>(null);

  useBodyScrollLock(open);

  useEffect(() => {
    if (!open || !splitId) return;
    let active = true;
    setShared(null);
    setError(null);
    setLoading(true);
    setCopiedField(null);

    sharesApi
      .create(splitId)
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
  }, [open, splitId]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  if (!open || !splitId) return null;

  const shareUrl =
    shared && typeof window !== "undefined"
      ? `${window.location.origin}/share/${shared.shareCode}`
      : shared
        ? `/share/${shared.shareCode}`
        : "";

  const canNativeShare =
    typeof navigator !== "undefined" && typeof navigator.share === "function";

  const copyText = async (value: string, field: "code" | "link") => {
    let copied = false;
    try {
      if (navigator.clipboard && typeof navigator.clipboard.writeText === "function") {
        await navigator.clipboard.writeText(value);
        copied = true;
      }
    } catch {
      copied = false;
    }
    if (!copied && typeof document !== "undefined") {
      try {
        const ta = document.createElement("textarea");
        ta.value = value;
        ta.setAttribute("readonly", "");
        ta.style.position = "fixed";
        ta.style.opacity = "0";
        document.body.appendChild(ta);
        ta.select();
        ta.setSelectionRange(0, value.length);
        copied = document.execCommand("copy");
        ta.remove();
      } catch {
        copied = false;
      }
    }
    if (copied) {
      setCopiedField(field);
      setTimeout(() => {
        setCopiedField((cur) => (cur === field ? null : cur));
      }, 2000);
    }
  };

  const handleNativeShare = async () => {
    if (!shared || !canNativeShare) return;
    try {
      await navigator.share({
        title: `FITRAA — ${shared.splitName}`,
        text: t("share.nativeText", {
          name: shared.splitName,
          code: shared.shareCode,
        }),
        url: shareUrl,
      });
    } catch {
      // User dismissed share sheet
    }
  };

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={t("share.modalTitle")}
        onClick={onClose}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-md flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
            <div className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>
        <div className="flex items-center justify-between border-b border-hairline px-5 py-4">
          <div className="min-w-0">
            <p className="lab-eyebrow text-accent">{t("share.modalEyebrow")}</p>
            <h2 className="lab-heading mt-0.5 truncate text-xl">
              {shared?.splitName ?? splitName ?? t("share.modalTitle")}
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label={t("common.close")}
            className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink"
          >
            <X className="h-5 w-5" strokeWidth={1.75} />
          </button>
        </div>

        <div className="flex-1 space-y-4 overflow-y-auto px-5 py-5">
          <ErrorBanner error={error} />

          {loading ? (
            <div className="flex flex-col items-center gap-3 py-10 text-center">
              <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
              <p className="lab-eyebrow">{t("share.generating")}</p>
            </div>
          ) : shared ? (
            <>
              <div className="rounded-xl border border-accent-border bg-accent-tint p-4 text-center">
                <p className="lab-eyebrow text-accent">{t("share.codeLabel")}</p>
                <p className="mt-2 select-all font-mono text-2xl font-extrabold tracking-[0.14em] text-ink sm:text-3xl">
                  {shared.shareCode}
                </p>
                <p className="mt-1.5 font-mono text-[11px] text-ink-secondary">
                  {formatSplitType(shared.splitType, language)} ·{" "}
                  {shared.daysPerWeek}
                  {t("common.perWeek")}
                </p>
              </div>

              <div className="space-y-1.5">
                <p className="lab-eyebrow">{t("share.linkLabel")}</p>
                <div className="flex items-center gap-2 rounded-xl border border-hairline-strong bg-canvas px-3 py-2">
                  <Link2 className="h-4 w-4 shrink-0 text-ink-muted" />
                  <span className="min-w-0 flex-1 truncate font-mono text-xs text-ink">
                    {shareUrl}
                  </span>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-2.5">
                <button
                  type="button"
                  onClick={() => void copyText(shared.shareCode, "code")}
                  className="btn-secondary min-h-[44px] w-full text-xs"
                >
                  {copiedField === "code" ? (
                    <>
                      <Check className="h-4 w-4 text-[#22C55E]" strokeWidth={2.5} />
                      <span>{t("common.copied")}</span>
                    </>
                  ) : (
                    <>
                      <Copy className="h-4 w-4" strokeWidth={2} />
                      <span>{t("share.copyCode")}</span>
                    </>
                  )}
                </button>
                <button
                  type="button"
                  onClick={() => void copyText(shareUrl, "link")}
                  className="btn-secondary min-h-[44px] w-full text-xs"
                >
                  {copiedField === "link" ? (
                    <>
                      <Check className="h-4 w-4 text-[#22C55E]" strokeWidth={2.5} />
                      <span>{t("common.copied")}</span>
                    </>
                  ) : (
                    <>
                      <Link2 className="h-4 w-4" strokeWidth={2} />
                      <span>{t("share.copyLink")}</span>
                    </>
                  )}
                </button>
              </div>

              {canNativeShare && (
                <button
                  type="button"
                  onClick={() => void handleNativeShare()}
                  className="btn-primary min-h-[46px] w-full"
                >
                  <Share2 className="h-4 w-4" strokeWidth={2} />
                  <span>{t("share.nativeShare")}</span>
                </button>
              )}

              <div className="flex items-start gap-2 rounded-xl border border-hairline bg-canvas p-3 text-xs text-ink-muted">
                <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-[#22C55E]" />
                <span>{t("share.privacyNote")}</span>
              </div>
            </>
          ) : null}
        </div>
      </div>
    </div>
    </ModalPortal>
  );
}
