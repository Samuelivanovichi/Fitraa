import React from "react";

interface FitraaLogoProps {
  size?: "sm" | "md" | "lg";
  showTagline?: boolean;
  showWordmark?: boolean;
  className?: string;
}

const MARK_SIZES = {
  sm: "h-7 w-7",
  md: "h-8 w-8",
  lg: "h-10 w-10",
};

const WORDMARK_SIZES = {
  sm: "text-lg",
  md: "text-xl",
  lg: "text-2xl",
};

export function FitraaLogo({
  size = "md",
  showTagline = false,
  showWordmark = true,
  className = "",
}: FitraaLogoProps) {
  return (
    <span className={`inline-flex items-center gap-2.5 select-none ${className}`}>
      <svg
        xmlns="http://www.w3.org/2000/svg"
        viewBox="0 0 40 40"
        fill="none"
        aria-hidden="true"
        className={`shrink-0 ${MARK_SIZES[size]}`}
      >
        {/* Industrial framed badge */}
        <rect
          x="1"
          y="1"
          width="38"
          height="38"
          rx="2"
          fill="#111114"
          stroke="#2C2C34"
          strokeWidth="2"
        />
        {/* Angular sliced monolith F blade in stark chalk white */}
        <path
          d="M10 8H31L28.5 13.5H16V18.2H26.2L24 23.2H16V32H10V8Z"
          fill="#F5F5F7"
        />
        {/* Razor-sharp dynamic accent diagonal strike */}
        <path
          d="M25.5 23.2L31 15.5V22L22 32H17.5L25.5 23.2Z"
          fill="var(--accent)"
        />
        {/* Corner precision tick */}
        <rect x="28" y="29" width="3" height="3" fill="var(--accent)" />
      </svg>

      {showWordmark && (
        <span className="flex flex-col leading-none">
          <span
            className={`font-display font-extrabold uppercase tracking-[0.08em] text-ink ${WORDMARK_SIZES[size]}`}
          >
            FITRAA
          </span>
          {showTagline && (
            <span className="mt-0.5 text-[9px] font-bold uppercase tracking-[0.22em] text-accent">
              PERFORMANCE LAB
            </span>
          )}
        </span>
      )}
    </span>
  );
}
