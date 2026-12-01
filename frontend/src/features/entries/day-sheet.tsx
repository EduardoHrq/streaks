"use client";

import { Check } from "lucide-react";
import { useState } from "react";
import type { DayCellDto, HabitDto } from "@/api/types";
import { Button } from "@/shared/ui/button";
import { Input } from "@/shared/ui/input";
import { Label } from "@/shared/ui/label";
import { formatDayMonth, formatTime } from "@/shared/lib/dates";
import { habitType, isQuantity } from "@/features/habits/habit-labels";
import { cn } from "@/shared/lib/utils";
import { ResponsivePanel } from "@/shared/components/responsive-panel";
import { useEntryActions } from "@/features/entries/use-entry-actions";

type Props = { habit: HabitDto; cell: DayCellDto; open: boolean; onOpenChange: (open: boolean) => void; disabled?: boolean };

/** Corrigir um dia que passou. Depois de salvar, a API recalcula a sequência e o Hoje recarrega. */
export function DaySheet({ habit, cell, open, onOpenChange, disabled = false }: Props) {
  if (cell.state === "FUTURE" || cell.state === "BEFORE_START") return null;
  return (
    <ResponsivePanel open={open} onOpenChange={onOpenChange} title={`${habit.name} · ${formatDayMonth(cell.date)}`} description="Corrigir um dia que passou.">
      {/* key: reabrir o painel em outro dia recomeça o formulário com os valores daquele dia */}
      <DayForm key={`${habit.id}-${cell.date}`} habit={habit} cell={cell} onDone={() => onOpenChange(false)} disabled={disabled} />
    </ResponsivePanel>
  );
}

function DayForm({ habit, cell, onDone, disabled }: { habit: HabitDto; cell: DayCellDto; onDone: () => void; disabled: boolean }) {
  const type = habitType(habit);
  const [error, setError] = useState<string | null>(null);
  const actions = useEntryActions(habit.id, cell.date, { onRuleError: setError });
  const [value, setValue] = useState(String(cell.value ?? 0));
  const [steps, setSteps] = useState<string[]>(cell.checkedSteps);
  const busy = actions.busy || disabled || actions.offline;

  const finish = (saved: Promise<boolean>) =>
    void saved.then((ok) => {
      if (ok) onDone();
    });

  const clearButton = (
    <Button variant="outline" className="h-11 flex-1" disabled={busy} onClick={() => finish(actions.clear())}>
      Limpar o dia
    </Button>
  );

  let body;
  if (type === "yesno" || type === "avoid") {
    body = (
      <div className="flex gap-2">
        {clearButton}
        <Button className="h-11 flex-1" disabled={busy} onClick={() => finish(actions.set(1))}>
          {type === "avoid" ? "Registrar recaída" : "Marcar como feito"}
        </Button>
      </div>
    );
  } else if (isQuantity(type)) {
    const unit = habit.goal.unit ? ` (${habit.goal.unit})` : "";
    body = (
      <form
        className="flex flex-col gap-3"
        onSubmit={(e) => {
          e.preventDefault();
          setError(null);
          finish(actions.set(Number(value.replace(",", ".")) || 0));
        }}
      >
        <div className="flex flex-col gap-2">
          <Label htmlFor="day-value">{`Valor do dia${unit}`}</Label>
          <Input id="day-value" type="number" inputMode="decimal" min={0} step="any" value={value} onChange={(e) => setValue(e.target.value)} className="h-11" />
        </div>
        <div className="flex gap-2">
          {clearButton}
          <Button type="submit" className="h-11 flex-1" disabled={busy}>
            Salvar
          </Button>
        </div>
      </form>
    );
  } else {
    const all = habit.checklist?.steps ?? [];
    const toggle = (id: string) => setSteps((cur) => all.map((s) => s.id).filter((s) => (s === id ? !cur.includes(s) : cur.includes(s))));
    body = (
      <div className="flex flex-col gap-2">
        {all.map((s) => {
          const on = steps.includes(s.id);
          return (
            <button
              key={s.id}
              type="button"
              role="checkbox"
              aria-checked={on}
              onClick={() => toggle(s.id)}
              className={cn("flex min-h-12 items-center gap-3 rounded-xl border px-3 text-left text-[15px] font-medium transition-colors", on && "bg-secondary")}
            >
              <span className="flex size-6 items-center justify-center rounded-md border-2" style={{ borderColor: habit.color, background: on ? habit.color : "transparent" }} aria-hidden>
                {on && <Check className="size-3.5 text-[color:var(--on-habit)]" strokeWidth={3} />}
              </span>
              {s.title}
              {/* O espaço separa título e horário no nome acessível ("Alongar 07:00"). */}
              {s.time && <> <span className="ml-auto text-sm font-normal text-muted-foreground tabular-nums">{formatTime(s.time.start)}</span></>}
            </button>
          );
        })}
        <div className="mt-2 flex gap-2">
          {clearButton}
          <Button className="h-11 flex-1" disabled={busy} onClick={() => finish(actions.set(0, steps))}>
            Salvar
          </Button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-3">
      {body}
      {error && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}
    </div>
  );
}
