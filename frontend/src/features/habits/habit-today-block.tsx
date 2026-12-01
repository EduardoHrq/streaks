"use client";

import { Minus, Plus } from "lucide-react";
import type { TodayItemDto } from "@/api/types";
import { Button } from "@/shared/ui/button";
import { formatAmount, habitType, isQuantity } from "@/features/habits/habit-labels";
import { habitTint } from "@/features/habits/habit-block";
import { TapButton } from "@/features/entries/tap-button";
import { useEntryActions } from "@/features/entries/use-entry-actions";

/** Valor do pedido do "−": arredondado a 3 casas (0,3 − 0,1 em ponto flutuante vira 0,1999…) e nunca negativo. */
function minusOne(value: number, increment: number): number {
  return Math.max(0, Math.round((value - increment) * 1000) / 1000);
}

/** Registrar o dia de hoje sem voltar à lista. Valores e barra vêm do que a API mandou. */
export function HabitTodayBlock({ item, date, disabled: disabledProp = false }: { item: TodayItemDto; date: string; disabled?: boolean }) {
  const { habit, cell } = item;
  const type = habitType(habit);
  const actions = useEntryActions(habit.id, date);
  const disabled = disabledProp || actions.offline;

  if (!isQuantity(type)) {
    return (
      <div className="flex items-center justify-between gap-3 rounded-xl border bg-card p-4" style={habitTint(habit.color)}>
        <span className="text-sm text-muted-foreground">Hoje</span>
        <TapButton item={item} date={date} disabled={disabled} />
      </div>
    );
  }

  const value = cell.value ?? 0;
  const increment = habit.goal.increment ?? 1;
  const unit = habit.goal.unit ?? "";
  const step = `${formatAmount(increment)}${unit ? ` ${unit}` : ""}`;
  const bar = cell.state === "DONE" ? 100 : cell.state === "PARTIAL" ? Math.round((cell.fraction ?? 0) * 100) : 0;
  const target = type === "any" ? null : `/ ${formatAmount(habit.goal.target)}${unit ? ` ${unit}` : ""}`;

  return (
    <div className="flex flex-col gap-3 rounded-xl border bg-card p-4" style={habitTint(habit.color)}>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-col gap-0.5">
          <span className="text-sm text-muted-foreground">Hoje</span>
          <span className="flex items-baseline gap-1.5">
            <span key={value} className="text-3xl font-bold tracking-tight animate-in fade-in slide-in-from-bottom-1 duration-300">{formatAmount(value)}</span>
            {target && <span className="text-[15px] text-muted-foreground">{target}</span>}
          </span>
        </div>
        <div className="flex gap-2">
          <Button
            variant="outline"
            size="icon"
            className="size-11 rounded-full transition-transform active:scale-90"
            aria-label={`Tirar ${step}`}
            aria-busy={actions.busy}
            disabled={disabled || actions.busy || value <= 0}
            onClick={() => void actions.set(minusOne(value, increment))}
          >
            <Minus />
          </Button>
          <Button
            className="h-11 rounded-full px-4 font-bold text-[color:var(--on-habit)] transition-transform active:scale-95"
            style={{ background: habit.color }}
            aria-label={`Somar ${step}`}
            aria-busy={actions.busy}
            disabled={disabled || actions.busy || !item.canIncrement}
            onClick={() => void actions.increment()}
          >
            <Plus /> {formatAmount(increment)}
          </Button>
        </div>
      </div>
      {type !== "any" && (
        <div className="h-2 overflow-hidden rounded-full bg-secondary" aria-hidden>
          <div className="h-2 rounded-full transition-[width] duration-500 ease-out" style={{ width: `${bar}%`, background: habit.color }} />
        </div>
      )}
    </div>
  );
}
