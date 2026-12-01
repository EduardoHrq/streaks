"use client";

import { Plus, SlidersHorizontal } from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState, type ReactNode } from "react";
import { setUnauthorizedHandler } from "@/api/client";
import { Button } from "@/shared/ui/button";
import { cn } from "@/shared/lib/utils";
import { NewHabitDialog } from "@/features/habits/new-habit-dialog";
import { OfflineBanner } from "@/shared/components/offline-banner";
import { GlassNav, NAV, isActive } from "@/shared/components/glass-nav";

/** Barra no topo (desktop) e barra inferior (celular) em volta das telas do app. */
export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const [creating, setCreating] = useState(false);

  useEffect(() => {
    setUnauthorizedHandler(() => router.replace("/login"));
    return () => setUnauthorizedHandler(() => {});
  }, [router]);

  return (
    <div className="flex min-h-dvh flex-col">
      <OfflineBanner />
      <header className="hidden border-b bg-background md:block">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-3 px-6 py-3">
          <div className="flex items-center gap-6">
            <span className="text-lg font-extrabold tracking-tight">streaks</span>
            <nav aria-label="Navegação principal" className="flex gap-1">
              {NAV.slice(0, 2).map((n) => (
                <Link
                  key={n.href}
                  href={n.href}
                  aria-current={isActive(pathname, n.href) ? "page" : undefined}
                  className={cn(
                    "rounded-full px-4 py-2 text-sm font-semibold text-muted-foreground transition-colors hover:text-foreground",
                    isActive(pathname, n.href) && "bg-secondary text-foreground",
                  )}
                >
                  {n.label}
                </Link>
              ))}
            </nav>
          </div>
          <div className="flex items-center gap-2">
            <Button className="rounded-full" onClick={() => setCreating(true)}>
              <Plus /> Novo hábito
            </Button>
            <Button variant="outline" size="icon" className="rounded-full" asChild>
              <Link href="/ajustes" aria-label="Ajustes">
                <SlidersHorizontal />
              </Link>
            </Button>
          </div>
        </div>
      </header>

      <div className="flex-1 pb-28 md:pb-0">{children}</div>
      {creating && <NewHabitDialog onClose={() => setCreating(false)} />}

      <GlassNav />
    </div>
  );
}
