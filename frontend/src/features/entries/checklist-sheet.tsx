"use client";

import { Check } from "lucide-react";
import type { TodayItemDto } from "@/api/types";
import { Button } from "@/shared/ui/button";
import { formatTime } from "@/shared/lib/dates";
import { cn } from "@/shared/lib/utils";
import { ResponsivePanel } from "@/shared/components/responsive-panel";

type Props = {
  item: TodayItemDto;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  busy: boolean;
  onSave: (steps: string[]) => void;
};

/** As etapas de hoje. Cada marcação manda a lista completa das etapas marcadas. */
export function ChecklistSheet({ item, open, onOpenChange, busy, onSave }: Props) {
  const steps = item.habit.checklist?.steps ?? [];
  const checked = new Set(item.cell.checkedSteps);
  const required = item.habit.checklist?.required ?? steps.length;

  function toggle(id: string) {
    const next = steps.map((s) => s.id).filter((s) => (s === id ? !checked.has(s) : checked.has(s)));
    onSave(next);
  }

  return (
    <ResponsivePanel open={open} onOpenChange={onOpenChange} title={item.habit.name} description={`Marque o que fez. O dia fecha com ${required} de ${steps.length}.`}>
      <div className="flex flex-col gap-2">
        {steps.map((s) => {
          const on = checked.has(s.id);
          return (
            <button
              key={s.id}
              type="button"
              role="checkbox"
              aria-checked={on}
              disabled={busy}
              onClick={() => toggle(s.id)}
              className={cn("flex min-h-12 items-center gap-3 rounded-xl border px-3 text-left text-[15px] font-medium transition-colors", on && "bg-secondary")}
            >
              <span
                className="flex size-6 items-center justify-center rounded-md border-2"
                style={{ borderColor: item.habit.color, background: on ? item.habit.color : "transparent" }}
                aria-hidden
              >
                {on && <Check className="size-3.5 text-[color:var(--on-habit)]" strokeWidth={3} />}
              </span>
              {s.title}
              {/* O espaço separa título e horário no nome acessível ("Alongar 07:00"). */}
              {s.time && <> <span className="ml-auto text-sm font-normal text-muted-foreground tabular-nums">{formatTime(s.time.start)}</span></>}
            </button>
          );
        })}
        <Button className="mt-2 h-11" onClick={() => onOpenChange(false)}>
          Pronto
        </Button>
      </div>
    </ResponsivePanel>
  );
}
