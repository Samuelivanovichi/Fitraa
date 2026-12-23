"use client";

import React, { useEffect, useState } from "react";
import { createPortal } from "react-dom";

/**
 * Mounts modal overlays directly into document.body so CSS transforms or
 * scroll positions on ancestor layout wrappers can never shift or clip
 * fixed-position modals off-center.
 */
export function ModalPortal({ children }: { children: React.ReactNode }) {
  const [mounted, setMounted] = useState(false);

  useEffect(() => {
    setMounted(true);
  }, []);

  if (!mounted || typeof document === "undefined") {
    return null;
  }

  return createPortal(children, document.body);
}
