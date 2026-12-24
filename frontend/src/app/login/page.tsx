"use client";

import React, { Suspense, useEffect, useState } from "react";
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

function LoginContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { user, login, loginWithGoogle, isAuthenticated, isLoading } = useAuth();
  const { t } = useLanguage();

  const nextPath = sanitizeNextPath(searchParams.get("next"));
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const destinationFor = (onboardingCompleted: boolean) => {
    if (!onboardingCompleted) {
      return nextPath
        ? `/onboarding?next=${encodeURIComponent(nextPath)}`
        : "/onboarding";
    }
    return nextPath ?? "/today";
  };

  useEffect(() => {
    if (!isLoading && isAuthenticated && user) {
      router.replace(destinationFor(user.onboardingCompleted));
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isLoading, isAuthenticated, user, router, nextPath]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const signedIn = await login({ email: email.trim(), password });
      router.replace(destinationFor(signedIn.onboardingCompleted));
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  };

  const handleGoogleCredential = async (idToken: string) => {
    setError(null);
    setSubmitting(true);
    try {
      const signedIn = await loginWithGoogle({ idToken, lgpdConsentAccepted: true });
      router.replace(destinationFor(signedIn.onboardingCompleted));
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  };

  if (isLoading || isAuthenticated) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
        <div className="flex flex-col items-center gap-3 text-center">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
          <p className="lab-eyebrow">{t("auth.loadingSession")}</p>
        </div>
      </div>
    );
  }

  const registerHref = nextPath
    ? `/register?next=${encodeURIComponent(nextPath)}`
    : "/register";

  return (
    <div className="flex min-h-screen flex-col justify-center bg-canvas px-4 py-10">
      <div className="mx-auto w-full max-w-md space-y-6">
        <div className="flex items-center justify-between gap-3">
          <FitraaLogo size="md" showTagline />
          <LanguageSwitcher />
        </div>

        <div className="border-l-[3px] border-l-accent pl-3.5">
          <p className="lab-eyebrow">{t("auth.loginEyebrow")}</p>
          <h1 className="lab-heading mt-1 text-3xl">{t("auth.loginTitle")}</h1>
          <p className="mt-1.5 text-sm text-ink-secondary">
            {t("auth.loginSubtitle")}
          </p>
        </div>

        <div className="lab-card-accent p-5 sm:p-6">
          <form onSubmit={handleSubmit} className="space-y-4">
            <ErrorBanner error={error} />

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
                autoComplete="email"
                maxLength={255}
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder={t("auth.emailPlaceholder")}
                className="editorial-input min-h-[44px]"
              />
            </div>

            <div>
              <div className="mb-1.5 flex items-center justify-between gap-2">
                <label
                  htmlFor="password"
                  className="block lab-eyebrow text-ink-secondary"
                >
                  {t("auth.passwordLabel")}
                </label>
                <Link
                  href="/forgot-password"
                  className="text-[11px] font-semibold text-accent hover:text-accent-hover"
                >
                  {t("auth.forgotLink")}
                </Link>
              </div>
              <input
                id="password"
                type="password"
                required
                autoComplete="current-password"
                maxLength={128}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder={t("auth.passwordPlaceholder")}
                className="editorial-input min-h-[44px]"
              />
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="btn-primary min-h-[48px] w-full"
            >
              <span>
                {submitting ? t("auth.loginSubmitting") : t("auth.loginSubmit")}
              </span>
              <ArrowRight className="h-4 w-4" strokeWidth={2} />
            </button>

            <GoogleSignInButton
              onCredential={handleGoogleCredential}
              disabled={submitting}
              label="signin_with"
            />
          </form>
        </div>

        <p className="text-center text-sm text-ink-secondary">
          {t("auth.noAccount")}{" "}
          <Link
            href={registerHref}
            className="font-bold uppercase tracking-wide text-accent hover:text-accent-hover"
          >
            {t("auth.createAccountLink")}
          </Link>
        </p>
      </div>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
        </div>
      }
    >
      <LoginContent />
    </Suspense>
  );
}
