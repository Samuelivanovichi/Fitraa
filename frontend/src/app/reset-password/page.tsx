"use client";

import React, { Suspense, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { ArrowLeft, CheckCircle2, KeyRound } from "lucide-react";
import { ErrorBanner } from "@/components/ErrorBanner";
import { FitraaLogo } from "@/components/FitraaLogo";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { useLanguage } from "@/contexts/LanguageContext";
import { authApi } from "@/lib/api/endpoints";

function ResetPasswordContent() {
  const searchParams = useSearchParams();
  const { t } = useLanguage();
  const token = searchParams.get("token")?.trim() ?? "";

  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(false);
  const [localError, setLocalError] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    setError(null);

    if (!token) {
      setLocalError(t("auth.resetInvalidToken"));
      return;
    }
    if (newPassword !== confirmPassword) {
      setLocalError(t("sys.passwordMismatch"));
      return;
    }

    setSubmitting(true);
    try {
      await authApi.resetPassword({ token, newPassword });
      setDone(true);
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col justify-center bg-canvas px-4 py-10">
      <div className="mx-auto w-full max-w-md space-y-6">
        <div className="flex items-center justify-between gap-3">
          <FitraaLogo size="md" showTagline />
          <LanguageSwitcher />
        </div>

        <div className="border-l-[3px] border-l-accent pl-3.5">
          <p className="lab-eyebrow text-accent">{t("auth.loginEyebrow")}</p>
          <h1 className="lab-heading mt-1 text-3xl">{t("auth.resetTitle")}</h1>
          <p className="mt-1.5 text-sm text-ink-secondary">
            {t("auth.resetSubtitle")}
          </p>
        </div>

        <div className="lab-card-accent p-5 sm:p-6">
          {done ? (
            <div className="space-y-4 text-center">
              <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full border border-[#1B432C] bg-[#0E2417] text-[#22C55E]">
                <CheckCircle2 className="h-6 w-6" strokeWidth={2} />
              </div>
              <p className="text-sm leading-relaxed text-ink">
                {t("auth.resetSuccess")}
              </p>
              <Link href="/login" className="btn-primary min-h-[44px] w-full">
                <span>{t("auth.backToLogin")}</span>
              </Link>
            </div>
          ) : !token ? (
            <div className="space-y-4 text-center">
              <p className="text-sm font-semibold text-accent">
                {t("auth.resetInvalidToken")}
              </p>
              <Link
                href="/forgot-password"
                className="btn-primary min-h-[44px] w-full"
              >
                <span>{t("auth.forgotTitle")}</span>
              </Link>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="space-y-4">
              {localError && (
                <div
                  role="alert"
                  className="rounded-xl border border-accent-border bg-accent-soft px-3.5 py-2.5 text-xs font-semibold text-accent"
                >
                  {localError}
                </div>
              )}
              <ErrorBanner error={error} />

              <div>
                <label
                  htmlFor="reset-new-pwd"
                  className="mb-1.5 block lab-eyebrow text-ink-secondary"
                >
                  {t("sys.newPassword")}
                </label>
                <input
                  id="reset-new-pwd"
                  type="password"
                  required
                  minLength={8}
                  maxLength={128}
                  autoComplete="new-password"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  className="editorial-input min-h-[44px]"
                />
              </div>

              <div>
                <label
                  htmlFor="reset-confirm-pwd"
                  className="mb-1.5 block lab-eyebrow text-ink-secondary"
                >
                  {t("sys.confirmPassword")}
                </label>
                <input
                  id="reset-confirm-pwd"
                  type="password"
                  required
                  minLength={8}
                  maxLength={128}
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  className="editorial-input min-h-[44px]"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="btn-primary min-h-[48px] w-full"
              >
                <KeyRound className="h-4 w-4" strokeWidth={2} />
                <span>
                  {submitting
                    ? t("auth.resetSubmitting")
                    : t("auth.resetSubmit")}
                </span>
              </button>
            </form>
          )}
        </div>

        <p className="text-center text-sm text-ink-secondary">
          <Link
            href="/login"
            className="inline-flex items-center gap-1.5 font-bold uppercase tracking-wide text-accent hover:text-accent-hover"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            <span>{t("auth.backToLogin")}</span>
          </Link>
        </p>
      </div>
    </div>
  );
}

export default function ResetPasswordPage() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
        </div>
      }
    >
      <ResetPasswordContent />
    </Suspense>
  );
}
