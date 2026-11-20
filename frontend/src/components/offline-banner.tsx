"use client";

import { WifiOff } from "lucide-react";
import { useOnline } from "@/lib/online";

export function OfflineBanner() {
  const online = useOnline();
  if (online) return null;
  return (
    <div role="status" className="flex items-center justify-center gap-2 bg-amber-950 px-4 py-2 text-sm text-amber-200">
      <WifiOff className="size-4" aria-hidden />
      Sem conexão: mostrando o último Hoje carregado.
    </div>
  );
}
