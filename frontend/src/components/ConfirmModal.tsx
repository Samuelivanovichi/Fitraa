"use client";

import React, { useEffect } from "react";
import { AlertTriangle, Loader2, X } from "lucide-react";
import { ModalPortal } from "@/components/ModalPortal";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";

export interface ConfirmModalProps {
  open: boolean;
  title: string;
  message: string;
  confirmLabel?: string;
  cancelLabel?: string;
  variant?: "danger" | "primary";
  loading?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

export function ConfirmModal({
  open,
  title,
  message,
  confirmLabel = "Confirmar",
  cancelLabel = "Cancelar",
  variant = "danger",
  loading = false,
  onConfirm,
  onCancel,
}: ConfirmModalProps) {
  useBodyScrollLock(open);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape" && !loading) {
        onCancel();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, loading, onCancel]);

  if (!open) return null;

  const isDanger = variant === "danger";

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-[80] flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="confirm-modal-title"
        aria-describedby="confirm-modal-message"
        onClick={() => {
          if (!loading) onCancel();
        }}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in w-full max-w-sm overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
            <div className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>
          <div className="flex items-start justify-between gap-3 border-b border-hairline px-5 py-4">
            <div className="flex items-start gap-3">
              <span
                className={`mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border ${
                  isDanger
                    ? "border-[#EF4444]/40 bg-[#EF4444]/15 text-[#EF4444]"
                    : "border-accent-border bg-accent-soft text-accent"
                }`}
              >
                <AlertTriangle className="h-4 w-4" strokeWidth={2.2} />
              </span>
              <div className="min-w-0">
                <h2
                  id="confirm-modal-title"
                  className="lab-heading text-base leading-snug text-ink"
                >
                  {title}
                </h2>
              </div>
            </div>
            <button
              type="button"
              disabled={loading}
              onClick={onCancel}
              aria-label={cancelLabel}
              className="rounded-xl p-1 text-ink-muted hover:bg-elevated hover:text-ink disabled:opacity-40"
            >
              <X className="h-4 w-4" />
            </button>
          </div>

          <div className="px-5 py-4">
            <p
              id="confirm-modal-message"
              className="text-sm leading-relaxed text-ink-secondary"
            >
              {message}
            </p>
          </div>

          <div className="grid grid-cols-2 gap-2 border-t border-hairline bg-canvas/50 px-5 py-3.5">
            <button
              type="button"
              disabled={loading}
              onClick={onCancel}
              className="btn-secondary min-h-[42px] text-xs"
            >
              {cancelLabel}
            </button>
            <button
              type="button"
              disabled={loading}
              onClick={onConfirm}
              className={`min-h-[42px] inline-flex items-center justify-center gap-1.5 rounded-xl px-4 text-xs font-bold uppercase tracking-wider transition-colors disabled:opacity-50 ${
                isDanger
                  ? "bg-[#EF4444] text-white hover:bg-[#DC2626]"
                  : "btn-primary"
              }`}
            >
              {loading && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
              <span>{confirmLabel}</span>
            </button>
          </div>
        </div>
      </div>
    </ModalPortal>
  );
}
