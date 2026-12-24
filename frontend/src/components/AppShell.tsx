"use client";

import React, { useEffect } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import {
  CalendarDays,
  Dumbbell,
  Settings,
  User,
  Users,
} from "lucide-react";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import type { TranslationKey } from "@/lib/i18n/translations";
import { FitraaLogo } from "./FitraaLogo";

interface NavTab {
  href: string;
  labelKey: TranslationKey;
  icon: React.ComponentType<{ className?: string; strokeWidth?: number }>;
  matches: (pathname: string) => boolean;
}

const NAV_TABS: NavTab[] = [
  {
    href: "/today",
    labelKey: "nav.workout",
    icon: Dumbbell,
    matches: (p) => p === "/today" || p.startsWith("/today/"),
  },
  {
    href: "/calendar",
    labelKey: "nav.calendar",
    icon: CalendarDays,
    matches: (p) =>
      p === "/calendar" ||
      p.startsWith("/calendar/") ||
      p === "/routines" ||
      p === "/generator",
  },
  {
    href: "/friends",
    labelKey: "nav.friends",
    icon: Users,
    matches: (p) => p === "/friends" || p.startsWith("/friends/"),
  },
  {
    href: "/profile",
    labelKey: "nav.profile",
    icon: User,
    matches: (p) =>
      p === "/profile" ||
      p.startsWith("/profile/") ||
      p === "/progress",
  },
];

export function AppShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { user, isLoading, isAuthenticated } = useAuth();
  const { t } = useLanguage();

  useEffect(() => {
    if (isLoading) return;
    if (!isAuthenticated) {
      router.replace("/login");
      return;
    }
    if (user && !user.onboardingCompleted) {
      router.replace("/onboarding");
      return;
    }
    // Prefetch all main tabs so bottom-dock navigation feels instant like a native app
    router.prefetch("/today");
    router.prefetch("/calendar");
    router.prefetch("/friends");
    router.prefetch("/profile");
    router.prefetch("/settings");
  }, [isLoading, isAuthenticated, user, router]);

  if (isLoading || !isAuthenticated || (user && !user.onboardingCompleted)) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
        <div className="flex flex-col items-center gap-3 text-center">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
          <p className="text-xs font-medium text-ink-muted">
            {isAuthenticated && user && !user.onboardingCompleted
              ? t("shell.loadingOnboarding")
              : t("shell.loadingSession")}
          </p>
        </div>
      </div>
    );
  }

  const isSettingsPage =
    pathname === "/settings" || pathname.startsWith("/settings/");
  const activeTab = NAV_TABS.find((tab) => tab.matches(pathname));

  const handleSettingsToggle = () => {
    if (isSettingsPage) {
      if (typeof window !== "undefined" && window.history.length > 1) {
        router.back();
      } else {
        router.push("/today");
      }
    } else {
      router.push("/settings");
    }
  };

  return (
    <div className="min-h-dvh bg-canvas text-ink">
      <div className="mx-auto flex min-h-dvh w-full max-w-lg flex-col sm:border-x sm:border-hairline/60 sm:shadow-[0_0_48px_-24px_rgba(0,0,0,0.45)]">
        {/* Native-Style Sticky Mobile App Bar */}
        <header className="sticky top-0 z-30 border-b border-hairline/70 bg-surface/92 backdrop-blur-xl">
          <div className="flex h-14 items-center justify-between px-4">
            <div className="flex min-w-0 items-center gap-2.5">
              <Link href="/today" aria-label="FITRAA" className="active:scale-95 transition-transform">
                <FitraaLogo size="sm" showWordmark />
              </Link>
              {(activeTab || isSettingsPage) && (
                <span className="border-l border-hairline pl-2.5 text-xs font-semibold text-ink-muted">
                  {isSettingsPage ? t("sys.title") : activeTab ? t(activeTab.labelKey) : ""}
                </span>
              )}
            </div>

            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={handleSettingsToggle}
                aria-label={t("shell.systemSettings")}
                aria-pressed={isSettingsPage}
                title={t("shell.systemSettings")}
                className={`flex h-9 w-9 items-center justify-center rounded-full border transition-all active:scale-95 ${
                  isSettingsPage
                    ? "border-accent bg-accent text-accent-fg shadow-sm"
                    : "border-hairline bg-elevated/80 text-ink-secondary hover:border-hairline-strong hover:bg-elevated hover:text-accent"
                }`}
              >
                <Settings className="h-4 w-4" strokeWidth={1.9} />
              </button>
            </div>
          </div>
        </header>

        {/* Focused Mobile-App Main Viewport */}
        <main className="flex-1 pb-[calc(5.75rem+env(safe-area-inset-bottom))]">
          <div key={pathname} className="animate-fade-up px-4 py-4">
            {children}
          </div>
        </main>

        {/* Native-Style Bottom Tab Dock */}
        <nav
          aria-label={t("nav.mainAria")}
          className="fixed inset-x-0 bottom-0 z-30 select-none pointer-events-none"
        >
          <div className="pointer-events-auto mx-auto w-full max-w-lg border-t border-hairline/80 bg-surface/95 px-3 pt-1.5 pb-[calc(0.45rem+env(safe-area-inset-bottom))] backdrop-blur-xl sm:border-x sm:border-hairline/60">
            <div className="grid grid-cols-4 gap-1">
              {NAV_TABS.map((tab) => {
                const Icon = tab.icon;
                const active = tab.matches(pathname);
                return (
                  <Link
                    key={tab.href}
                    href={tab.href}
                    aria-current={active ? "page" : undefined}
                    className={`relative flex min-h-[52px] flex-col items-center justify-center gap-1 rounded-2xl px-2 py-1.5 text-[11px] font-semibold transition-all active:scale-95 ${
                      active
                        ? "bg-accent-soft text-accent"
                        : "text-ink-muted hover:bg-elevated/50 hover:text-ink-secondary"
                    }`}
                  >
                    <Icon
                      className={`h-[21px] w-[21px] transition-transform ${
                        active ? "scale-105" : ""
                      }`}
                      strokeWidth={active ? 2.25 : 1.75}
                    />
                    <span className="leading-none">{t(tab.labelKey)}</span>
                  </Link>
                );
              })}
            </div>
          </div>
        </nav>
      </div>
    </div>
  );
}
