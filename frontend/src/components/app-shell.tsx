"use client";

import { House, ListChecks, Plus, SlidersHorizontal } from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { setUnauthorizedHandler } from "@/api/client";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

const NAV = [
  { href: "/", label: "Hoje", icon: House },
  { href: "/habitos", label: "Hábitos", icon: ListChecks },
  { href: "/ajustes", label: "Ajustes", icon: SlidersHorizontal },
];

const isActive = (pathname: string, href: string) => (href === "/" ? pathname === "/" : pathname.startsWith(href));

/** Barra no topo (desktop) e barra inferior (celular) em volta das telas do app. */
export function AppShell({ children, onNewHabit }: { children: ReactNode; onNewHabit?: () => void }) {
  const pathname = usePathname();
  const router = useRouter();

  useEffect(() => {
    setUnauthorizedHandler(() => router.replace("/login"));
    return () => setUnauthorizedHandler(() => {});
  }, [router]);

  return (
    <div className="flex min-h-dvh flex-col">
      <header className="hidden border-b md:block">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-3 px-6 py-3">
          <div className="flex items-center gap-6">
            <span className="text-lg font-bold tracking-tight">streaks</span>
            <nav aria-label="Navegação principal" className="flex gap-1">
              {NAV.slice(0, 2).map((n) => (
                <Link
                  key={n.href}
                  href={n.href}
                  aria-current={isActive(pathname, n.href) ? "page" : undefined}
                  className={cn(
                    "rounded-md px-3 py-2 text-sm font-medium text-muted-foreground hover:text-foreground",
                    isActive(pathname, n.href) && "bg-secondary text-foreground",
                  )}
                >
                  {n.label}
                </Link>
              ))}
            </nav>
          </div>
          <div className="flex items-center gap-2">
            {onNewHabit ? (
              <Button onClick={onNewHabit}>
                <Plus /> Novo hábito
              </Button>
            ) : (
              <Button asChild>
                <Link href="/habito/novo">
                  <Plus /> Novo hábito
                </Link>
              </Button>
            )}
            <Button variant="outline" size="icon" asChild>
              <Link href="/ajustes" aria-label="Ajustes">
                <SlidersHorizontal />
              </Link>
            </Button>
          </div>
        </div>
      </header>

      <div className="flex-1 pb-20 md:pb-0">{children}</div>

      <nav aria-label="Navegação inferior" className="fixed inset-x-0 bottom-0 z-40 border-t bg-background/95 backdrop-blur md:hidden">
        <div className="grid grid-cols-3">
          {NAV.map((n) => (
            <Link
              key={n.href}
              href={n.href}
              aria-current={isActive(pathname, n.href) ? "page" : undefined}
              className={cn(
                "flex min-h-14 flex-col items-center justify-center gap-1 text-xs text-muted-foreground",
                isActive(pathname, n.href) && "text-foreground",
              )}
            >
              <n.icon className="size-5" aria-hidden />
              {n.label}
            </Link>
          ))}
        </div>
      </nav>
    </div>
  );
}
