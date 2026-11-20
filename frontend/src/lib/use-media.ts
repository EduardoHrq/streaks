"use client";

import { useSyncExternalStore } from "react";

function subscribe(query: string) {
  return (onChange: () => void) => {
    const list = window.matchMedia(query);
    list.addEventListener("change", onChange);
    return () => list.removeEventListener("change", onChange);
  };
}

/** Se a tela casa com a media query (ex.: "(min-width: 768px)"). No build estático, começa como falso. */
export function useMediaQuery(query: string): boolean {
  return useSyncExternalStore(subscribe(query), () => window.matchMedia(query).matches, () => false);
}

export const DESKTOP = "(min-width: 768px)";
export const WIDE = "(min-width: 1024px)";
