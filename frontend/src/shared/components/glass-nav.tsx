"use client";

import { House, ListChecks, SlidersHorizontal } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useNavLabels } from "@/shared/lib/nav-labels";
import { cn } from "@/shared/lib/utils";

export const NAV = [
  { href: "/", label: "Hoje", icon: House },
  { href: "/habitos", label: "Hábitos", icon: ListChecks },
  { href: "/ajustes", label: "Ajustes", icon: SlidersHorizontal },
];

export const isActive = (pathname: string, href: string) => (href === "/" ? pathname === "/" : pathname.startsWith(href));

/** Navegação inferior flutuante de vidro (celular). */
export function GlassNav() {
  const pathname = usePathname();
  const [show] = useNavLabels();
  return (
    <nav aria-label="Navegação inferior" className="glass-nav z-40 flex gap-1 md:hidden">
      {NAV.map((n) => {
        const active = isActive(pathname, n.href);
        return (
          <Link
            key={n.href}
            href={n.href}
            aria-label={n.label}
            aria-current={active ? "page" : undefined}
            className={cn(
              "glass-nav-item flex flex-col items-center justify-center gap-0.5 rounded-full text-foreground/60",
              show ? "h-[50px] w-[66px]" : "h-11 w-[50px]",
              active && "text-foreground",
            )}
          >
            <n.icon className="size-[21px]" aria-hidden />
            {show && <span className="text-[10px] leading-none font-semibold">{n.label}</span>}
          </Link>
        );
      })}
    </nav>
  );
}
