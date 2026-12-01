import { useCallback, useSyncExternalStore } from "react";

export const NAV_LABELS_KEY = "streaks.navLabels";

const listeners = new Set<() => void>();

function subscribe(cb: () => void) {
  listeners.add(cb);
  window.addEventListener("storage", cb);
  return () => {
    listeners.delete(cb);
    window.removeEventListener("storage", cb);
  };
}

function read(): boolean {
  try {
    return localStorage.getItem(NAV_LABELS_KEY) === "1";
  } catch {
    return false;
  }
}

/** Preferência só do aparelho (nunca vai para a API): mostrar os nomes na navegação inferior. */
export function useNavLabels(): [show: boolean, setShow: (v: boolean) => void] {
  const show = useSyncExternalStore(subscribe, read, () => false);
  const setShow = useCallback((v: boolean) => {
    try {
      localStorage.setItem(NAV_LABELS_KEY, v ? "1" : "0");
    } catch {
      // sem armazenamento: a preferência não persiste
    }
    listeners.forEach((l) => l());
  }, []);
  return [show, setShow];
}
