"use client";

import { useEffect } from "react";

/** Registra o service worker no build de produção (no dev ele atrapalharia o recarregamento). */
export function ServiceWorker() {
  useEffect(() => {
    if (process.env.NODE_ENV === "production" && "serviceWorker" in navigator) {
      void navigator.serviceWorker.register("/sw.js");
    }
  }, []);
  return null;
}
