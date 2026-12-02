"use client";

import { useTheme } from "next-themes";
import { useRouter } from "next/navigation";
import { useLogout, useLogoutEverywhere, useMe, useUpdateSettings } from "@/api/queries";
import type { WeekStart } from "@/api/types";
import { Button } from "@/shared/ui/button";
import { Label } from "@/shared/ui/label";
import { Skeleton } from "@/shared/ui/skeleton";
import { Switch } from "@/shared/ui/switch";
import { useNavLabels } from "@/shared/lib/nav-labels";
import { cn } from "@/shared/lib/utils";

const WEEK_STARTS: { value: WeekStart; label: string }[] = [
  { value: "MONDAY", label: "Segunda" },
  { value: "SATURDAY", label: "Sábado" },
  { value: "SUNDAY", label: "Domingo" },
];

const THEMES = [
  { value: "dark", label: "Escuro" },
  { value: "light", label: "Claro" },
  { value: "system", label: "Sistema" },
];

const zones = () => (typeof Intl.supportedValuesOf === "function" ? Intl.supportedValuesOf("timeZone") : ["America/Sao_Paulo"]);

function Segmented<T extends string>({ options, value, onChange, label }: { options: { value: T; label: string }[]; value: T | undefined; onChange: (v: T) => void; label: string }) {
  return (
    <div role="group" aria-label={label} className="flex gap-1 rounded-xl border bg-card p-1">
      {options.map((o) => (
        <button
          key={o.value}
          type="button"
          aria-pressed={value === o.value}
          onClick={() => onChange(o.value)}
          className={cn("h-9 flex-1 rounded-lg px-3 text-sm font-semibold text-muted-foreground transition-colors", value === o.value && "bg-secondary text-foreground")}
        >
          {o.label}
        </button>
      ))}
    </div>
  );
}

/** Fuso, início da semana (na API), tema (no aparelho) e sair. */
export function SettingsScreen() {
  const router = useRouter();
  const me = useMe();
  const update = useUpdateSettings();
  const logout = useLogout();
  const logoutEverywhere = useLogoutEverywhere();
  const { theme, setTheme } = useTheme();
  const [showNavLabels, setShowNavLabels] = useNavLabels();

  if (!me.data) return <Skeleton className="m-4 h-64 rounded-xl" />;
  const tzs = zones();
  const options = tzs.includes(me.data.timezone) ? tzs : [me.data.timezone, ...tzs];

  return (
    <main className="mx-auto flex w-full max-w-xl flex-col gap-6 p-4 md:pt-8">
      <h1 className="text-2xl font-extrabold tracking-tight">Ajustes</h1>
      <div className="flex flex-col gap-2">
        <Label htmlFor="timezone">Fuso horário</Label>
        <select
          id="timezone"
          value={me.data.timezone}
          onChange={(e) => update.mutate({ timezone: e.target.value })}
          className="h-11 rounded-xl border bg-transparent px-3 text-[15px] dark:bg-input/30"
        >
          {options.map((z) => (
            <option key={z} value={z}>
              {z}
            </option>
          ))}
        </select>
        <p className="text-xs text-muted-foreground">O &quot;hoje&quot; de cada hábito segue este fuso.</p>
      </div>
      <div className="flex flex-col gap-2">
        <span className="text-sm font-medium">A semana começa</span>
        <Segmented label="A semana começa" options={WEEK_STARTS} value={me.data.weekStart as WeekStart} onChange={(weekStart) => update.mutate({ weekStart })} />
      </div>
      <div className="flex flex-col gap-2">
        <span className="text-sm font-medium">Tema</span>
        <Segmented label="Tema" options={THEMES} value={theme} onChange={setTheme} />
        <div className="flex items-center justify-between gap-3 pt-1">
          <Label htmlFor="nav-labels">Mostrar nomes na navegação</Label>
          <Switch id="nav-labels" checked={showNavLabels} onCheckedChange={setShowNavLabels} />
        </div>
      </div>
      <div className="flex flex-col gap-1 border-t pt-4">
        <span className="text-sm text-muted-foreground">{me.data.email}</span>
        <Button variant="outline" className="h-11 rounded-xl" onClick={() => logout.mutate(undefined, { onSettled: () => router.replace("/login") })}>
          Sair
        </Button>
        <Button
          variant="ghost"
          className="h-11 rounded-xl text-destructive"
          disabled={logoutEverywhere.isPending}
          onClick={() => logoutEverywhere.mutate(undefined, { onSuccess: () => router.replace("/login") })}
        >
          Sair de todos os aparelhos
        </Button>
        {logoutEverywhere.isError && (
          <p role="alert" className="text-sm text-destructive">
            Não foi possível sair dos outros aparelhos. Tente de novo.
          </p>
        )}
      </div>
    </main>
  );
}
