"use client";

import React, { Suspense, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { ArrowRight } from "lucide-react";
import { ErrorBanner } from "@/components/ErrorBanner";
import { FitraaLogo } from "@/components/FitraaLogo";
import { GoogleSignInButton } from "@/components/GoogleSignInButton";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { sanitizeNextPath } from "@/lib/format";

function RegisterContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { user, register, loginWithGoogle, isAuthenticated, isLoading } = useAuth();
  const { t } = useLanguage();

  const nextPath = sanitizeNextPath(searchParams.get("next"));
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [lgpdConsent, setLgpdConsent] = useState(false);
  const [localError, setLocalError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const justRegisteredRef = useRef(false);

  const onboardingHref = nextPath
    ? `/onboarding?next=${encodeURIComponent(nextPath)}`
    : "/onboarding";

  useEffect(() => {
    if (!isLoading && isAuthenticated && user && !justRegisteredRef.current) {
      router.replace(
        user.onboardingCompleted ? (nextPath ?? "/today") : onboardingHref
      );
    }
  }, [isLoading, isAuthenticated, user, router, nextPath, onboardingHref]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLocalError(null);
    setError(null);

    if (fullName.trim().length < 2) {
      setLocalError(t("auth.errFullNameMin"));
      return;
    }

    if (password.length < 8) {
      setLocalError(t("auth.errPasswordMin"));
      return;
    }

    if (password !== confirmPassword) {
      setLocalError(t("auth.errPasswordMismatch"));
      return;
    }

    if (!lgpdConsent) {
      setLocalError(
        "Aceite a Política de Privacidade e o uso dos dados de treino/saúde (LGPD) para continuar."
      );
      return;
    }

    setSubmitting(true);
    justRegisteredRef.current = true;
    try {
      await register({
        fullName: fullName.trim(),
        email: email.trim(),
        password,
        lgpdConsentAccepted: true,
        healthDataConsentAccepted: true,
      });
      router.replace(onboardingHref);
    } catch (err) {
      justRegisteredRef.current = false;
      setError(err);
    } finally {
      setSubmitting(false);
    }
  };

  const handleGoogleCredential = async (idToken: string) => {
    setLocalError(null);
    setError(null);
    if (!lgpdConsent) {
      setLocalError(
        "Marque o aceite da Política de Privacidade (LGPD) acima antes de continuar com Google."
      );
      return;
    }
    setSubmitting(true);
    justRegisteredRef.current = true;
    try {
      const signedIn = await loginWithGoogle({ idToken, lgpdConsentAccepted: true });
      router.replace(signedIn.onboardingCompleted ? (nextPath ?? "/today") : onboardingHref);
    } catch (err) {
      justRegisteredRef.current = false;
      setError(err);
    } finally {
      setSubmitting(false);
    }
  };

  if (isLoading || (isAuthenticated && !justRegisteredRef.current)) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
        <div className="flex flex-col items-center gap-3 text-center">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
          <p className="lab-eyebrow">{t("auth.loadingSession")}</p>
        </div>
      </div>
    );
  }

  const loginHref = nextPath
    ? `/login?next=${encodeURIComponent(nextPath)}`
    : "/login";

  return (
    <div className="flex min-h-screen flex-col justify-center bg-canvas px-4 py-10">
      <div className="mx-auto w-full max-w-md space-y-6">
        <div className="flex items-center justify-between gap-3">
          <FitraaLogo size="md" showTagline />
          <LanguageSwitcher />
        </div>

        <div className="border-l-[3px] border-l-accent pl-3.5">
          <p className="lab-eyebrow">{t("auth.registerEyebrow")}</p>
          <h1 className="lab-heading mt-1 text-3xl">
            {t("auth.registerTitle")}
          </h1>
          <p className="mt-1.5 text-sm text-ink-secondary">
            {t("auth.registerSubtitle")}
          </p>
        </div>

        <div className="lab-card-accent p-5 sm:p-6">
          <form onSubmit={handleSubmit} className="space-y-4">
            {localError && (
              <div
                role="alert"
                className="rounded-xl border border-[#FCA5A5] border-l-[3px] border-l-accent bg-[#FEF2F2] px-3.5 py-2.5 text-xs font-semibold text-[#991B1B] dark:border-[#591D23] dark:border-l-accent dark:bg-[#2A1215] dark:text-[#FCA5A5]"
              >
                {localError}
              </div>
            )}
            <ErrorBanner error={error} />

            <div>
              <label
                htmlFor="fullName"
                className="mb-1.5 block lab-eyebrow text-ink-secondary"
              >
                {t("auth.fullNameLabel")}
              </label>
              <input
                id="fullName"
                type="text"
                required
                minLength={2}
                maxLength={120}
                autoComplete="name"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder={t("auth.fullNamePlaceholder")}
                className="editorial-input min-h-[44px]"
              />
            </div>

            <div>
              <label
                htmlFor="email"
                className="mb-1.5 block lab-eyebrow text-ink-secondary"
              >
                {t("auth.emailLabel")}
              </label>
              <input
                id="email"
                type="email"
                required
                maxLength={255}
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder={t("auth.emailPlaceholder")}
                className="editorial-input min-h-[44px]"
              />
            </div>

            <div>
              <label
                htmlFor="password"
                className="mb-1.5 block lab-eyebrow text-ink-secondary"
              >
                {t("auth.passwordMinLabel")}
              </label>
              <input
                id="password"
                type="password"
                required
                minLength={8}
                maxLength={128}
                autoComplete="new-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder={t("auth.passwordCreatePlaceholder")}
                className="editorial-input min-h-[44px]"
              />
            </div>

            <div>
              <label
                htmlFor="confirmPassword"
                className="mb-1.5 block lab-eyebrow text-ink-secondary"
              >
                {t("auth.confirmPasswordLabel")}
              </label>
              <input
                id="confirmPassword"
                type="password"
                required
                minLength={8}
                maxLength={128}
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                placeholder={t("auth.confirmPasswordPlaceholder")}
                className="editorial-input min-h-[44px]"
              />
            </div>

            <label className="flex cursor-pointer items-start gap-2.5 rounded-xl border border-hairline bg-canvas p-3 text-xs leading-relaxed text-ink-secondary">
              <input
                type="checkbox"
                checked={lgpdConsent}
                onChange={(e) => setLgpdConsent(e.target.checked)}
                className="mt-0.5 h-4 w-4 shrink-0 accent-accent"
              />
              <span>
                Li e aceito a{" "}
                <Link
                  href="/privacy"
                  className="font-semibold text-accent underline underline-offset-2 hover:text-accent-hover"
                >
                  Política de Privacidade (LGPD)
                </Link>{" "}
                e autorizo o uso dos meus dados biométricos e de saúde (peso, altura e lesões) exclusivamente para personalizar meus treinos.
              </span>
            </label>

            <button
              type="submit"
              disabled={submitting}
              className="btn-primary min-h-[48px] w-full"
            >
              <span>
                {submitting
                  ? t("auth.registerSubmitting")
                  : t("auth.registerSubmit")}
              </span>
              <ArrowRight className="h-4 w-4" strokeWidth={2} />
            </button>

            <GoogleSignInButton
              onCredential={handleGoogleCredential}
              disabled={submitting}
              label="signup_with"
            />
          </form>
        </div>

        <p className="text-center text-sm text-ink-secondary">
          {t("auth.hasAccount")}{" "}
          <Link
            href={loginHref}
            className="font-bold uppercase tracking-wide text-accent hover:text-accent-hover"
          >
            {t("auth.loginLink")}
          </Link>
        </p>
      </div>
    </div>
  );
}

export default function RegisterPage() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
        </div>
      }
    >
      <RegisterContent />
    </Suspense>
  );
}
