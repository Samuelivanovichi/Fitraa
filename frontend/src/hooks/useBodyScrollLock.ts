"use client";

import { useEffect } from "react";

let activeLockCount = 0;
let previousOverflow: string | null = null;

/**
 * Locks document.body scroll while a modal or drawer is open.
 * Reference-counted so nested/chained modals never prematurely unlock scroll.
 */
export function useBodyScrollLock(locked: boolean): void {
  useEffect(() => {
    if (!locked || typeof document === "undefined") {
      return;
    }

    if (activeLockCount === 0) {
      previousOverflow = document.body.style.overflow;
      document.body.style.overflow = "hidden";
    }
    activeLockCount += 1;

    return () => {
      activeLockCount = Math.max(0, activeLockCount - 1);
      if (activeLockCount === 0) {
        document.body.style.overflow = previousOverflow ?? "";
        previousOverflow = null;
      }
    };
  }, [locked]);
}
