"use client";

import React, { useState } from "react";
import Link from "next/link";
import { ArrowLeft, CheckCircle2, Mail } from "lucide-react";
import { ErrorBanner } from "@/components/ErrorBanner";
import { FitraaLogo } from "@/components/FitraaLogo";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { useLanguage } from "@/contexts/LanguageContext";
import { authApi } from "@/lib/api/endpoints";

export default function ForgotPasswordPage() {
  const { t } = useLanguage();
  const [email, setEmail] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await authApi.forgotPassword(email.trim());
      setSent(true);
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
          <h1 className="lab-heading mt-1 text-3xl">{t("auth.forgotTitle")}</h1>
          <p className="mt-1.5 text-sm text-ink-secondary">
            {t("auth.forgotSubtitle")}
          </p>
        </div>

        <div className="lab-card-accent p-5 sm:p-6">
          {sent ? (
            <div className="space-y-4 text-center">
              <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full border border-[#1B432C] bg-[#0E2417] text-[#22C55E]">
                <CheckCircle2 className="h-6 w-6" strokeWidth={2} />
              </div>
              <p className="text-sm leading-relaxed text-ink">
                {t("auth.forgotSent")}
              </p>
              <Link href="/login" className="btn-primary min-h-[44px] w-full">
                <ArrowLeft className="h-4 w-4" />
                <span>{t("auth.backToLogin")}</span>
              </Link>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="space-y-4">
              <ErrorBanner error={error} />

              <div>
                <label
                  htmlFor="forgot-email"
                  className="mb-1.5 block lab-eyebrow text-ink-secondary"
                >
                  {t("auth.emailLabel")}
                </label>
                <input
                  id="forgot-email"
                  type="email"
                  required
                  autoComplete="email"
                  maxLength={255}
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder={t("auth.emailPlaceholder")}
                  className="editorial-input min-h-[44px]"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="btn-primary min-h-[48px] w-full"
              >
                <Mail className="h-4 w-4" strokeWidth={2} />
                <span>
                  {submitting
                    ? t("auth.forgotSubmitting")
                    : t("auth.forgotSubmit")}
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
