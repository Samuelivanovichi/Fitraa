"use client";

import { AlertCircle } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { ApiError } from "@/lib/api/client";

interface ErrorBannerProps {
  error: unknown;
  className?: string;
}

export function ErrorBanner({ error, className = "" }: ErrorBannerProps) {
  const { t } = useLanguage();
  if (!error) return null;

  const isApi = error instanceof ApiError;
  const title = isApi ? error.title : t("common.errorTitle");
  const detail = isApi
    ? error.detail
    : error instanceof Error
      ? error.message
      : t("common.errorUnexpected");
  const fieldErrors = isApi ? Object.entries(error.errors) : [];
  const retryAfter = isApi ? error.retryAfterSeconds : null;

  return (
    <div
      role="alert"
      className={`rounded-xl border border-[#FCA5A5] border-l-[3px] border-l-accent bg-[#FEF2F2] px-4 py-3 text-sm text-[#991B1B] dark:border-[#591D23] dark:border-l-accent dark:bg-[#2A1215] dark:text-[#FCA5A5] ${className}`}
    >
      <div className="flex items-start gap-2.5">
        <AlertCircle
          className="mt-0.5 h-4 w-4 shrink-0 text-accent"
          strokeWidth={2}
        />
        <div className="min-w-0 flex-1 space-y-1">
          <p className="font-semibold tracking-tight">{title}</p>
          {detail && detail !== title && (
            <p className="text-xs leading-relaxed opacity-90">{detail}</p>
          )}
          {retryAfter !== null && retryAfter > 0 && (
            <p className="font-mono text-xs font-medium tabular-nums">
              {t("common.retryIn", { seconds: retryAfter })}
            </p>
          )}
          {fieldErrors.length > 0 && (
            <ul className="mt-1.5 list-disc space-y-0.5 pl-4 text-xs">
              {fieldErrors.map(([field, message]) => (
                <li key={field}>
                  <span className="font-mono font-medium">{field}:</span>{" "}
                  {message}
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}
