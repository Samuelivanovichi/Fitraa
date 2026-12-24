"use client";

import React, { useEffect, useRef, useState } from "react";

interface GoogleSignInButtonProps {
  onCredential: (idToken: string) => Promise<void> | void;
  disabled?: boolean;
  label?: "signin_with" | "signup_with" | "continue_with";
}

interface GoogleAccountsId {
  initialize: (config: {
    client_id: string;
    callback: (response: { credential?: string }) => void;
    auto_select?: boolean;
    cancel_on_tap_outside?: boolean;
  }) => void;
  renderButton: (
    parent: HTMLElement,
    options: {
      theme?: "outline" | "filled_blue" | "filled_black";
      size?: "large" | "medium" | "small";
      type?: "standard" | "icon";
      shape?: "rectangular" | "pill" | "circle" | "square";
      text?: "signin_with" | "signup_with" | "continue_with";
      width?: number;
      locale?: string;
    }
  ) => void;
}

declare global {
  interface Window {
    google?: {
      accounts?: {
        id?: GoogleAccountsId;
      };
    };
  }
}

const GOOGLE_CLIENT_ID = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID?.trim() || "";

export function GoogleSignInButton({
  onCredential,
  disabled = false,
  label = "continue_with",
}: GoogleSignInButtonProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const callbackRef = useRef(onCredential);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    callbackRef.current = onCredential;
  }, [onCredential]);

  useEffect(() => {
    if (!GOOGLE_CLIENT_ID || typeof window === "undefined") return;

    let cancelled = false;

    const initButton = () => {
      const gsi = window.google?.accounts?.id;
      if (cancelled || !gsi || !containerRef.current) return;

      gsi.initialize({
        client_id: GOOGLE_CLIENT_ID,
        callback: (res) => {
          if (res.credential) {
            void callbackRef.current(res.credential);
          }
        },
        auto_select: false,
        cancel_on_tap_outside: true,
        use_fedcm_for_prompt: false,
      } as Parameters<GoogleAccountsId["initialize"]>[0]);

      containerRef.current.innerHTML = "";
      const width = Math.min(360, Math.max(240, containerRef.current.offsetWidth || 320));
      gsi.renderButton(containerRef.current, {
        theme: "filled_black",
        size: "large",
        shape: "pill",
        text: label,
        width,
        locale: "pt-BR",
      });
      setReady(true);
    };

    if (window.google?.accounts?.id) {
      initButton();
      return () => {
        cancelled = true;
      };
    }

    const existing = document.querySelector<HTMLScriptElement>(
      'script[src="https://accounts.google.com/gsi/client"]'
    );
    if (existing) {
      existing.addEventListener("load", initButton, { once: true });
      return () => {
        cancelled = true;
      };
    }

    const script = document.createElement("script");
    script.src = "https://accounts.google.com/gsi/client";
    script.async = true;
    script.defer = true;
    script.onload = initButton;
    document.head.appendChild(script);

    return () => {
      cancelled = true;
    };
  }, [label]);

  if (!GOOGLE_CLIENT_ID) {
    return null;
  }

  return (
    <div className="space-y-3">
      <div className="relative flex items-center gap-3">
        <div className="h-px flex-1 bg-hairline" />
        <span className="text-[11px] font-semibold uppercase tracking-wider text-ink-muted">
          ou continue com
        </span>
        <div className="h-px flex-1 bg-hairline" />
      </div>

      <div
        className={`flex min-h-[44px] items-center justify-center transition-opacity ${
          disabled ? "pointer-events-none opacity-50" : "opacity-100"
        }`}
      >
        <div ref={containerRef} className="flex w-full justify-center" />
        {!ready && (
          <span className="text-xs text-ink-muted">Carregando Google...</span>
        )}
      </div>
    </div>
  );
}
