"use client";

import { WifiOff } from "lucide-react";
import { usePathname } from "next/navigation";
import { useOnline } from "@/shared/lib/online";

export function OfflineBanner() {
  const online = useOnline();
  const pathname = usePathname();
  if (online) return null;
  return (
    <div role="status" className="flex items-center justify-center gap-2 bg-amber-950 px-4 py-2 text-sm text-amber-200">
      <WifiOff className="size-4" aria-hidden />
      {pathname === "/" ? "Sem conexão: mostrando o último Hoje carregado." : "Sem conexão. As ações ficam bloqueadas até a rede voltar."}
    </div>
  );
}
