"use client";

import { ChevronLeft, ChevronRight } from "lucide-react";
import type { DayCellDto, HabitDto, WeekStart } from "@/api/types";
import { Button } from "@/shared/ui/button";
import { withAlpha } from "@/shared/lib/colors";
import { addMonths, formatFullDate, formatMonthYear, monthGrid, monthOf, parseLocalDate, weekdayHeader } from "@/shared/lib/dates";
import { formatAmount, habitType, isQuantity } from "@/features/habits/habit-labels";
import { DayChip } from "@/features/calendar/day-chip";

type Props = {
  habit: HabitDto;
  ym: string;
  cells: DayCellDto[] | undefined;
  weekStart: WeekStart;
  startedAt: string;
  today: string;
  onMonthChange: (ym: string) => void;
  onDayClick: (cell: DayCellDto) => void;
};

/** O mês em quadradinhos pintados pelo estado de cada dia, do mês de início até o mês atual. */
export function MonthCalendar({ habit, ym, cells, weekStart, startedAt, today, onMonthChange, onDayClick }: Props) {
  const byDate = new Map((cells ?? []).map((c) => [c.date, c]));
  const canGoBack = ym > monthOf(startedAt);
  const canGoForward = ym < monthOf(today);
  const quantity = isQuantity(habitType(habit));
  const unit = habit.goal.unit ? ` ${habit.goal.unit}` : "";

  return (
    <div className="flex flex-col gap-3 rounded-xl border bg-card p-3.5">
      <div className="flex items-center justify-between">
        <Button variant="outline" size="icon" className="rounded-full" aria-label="Mês anterior" disabled={!canGoBack} onClick={() => onMonthChange(addMonths(ym, -1))}>
          <ChevronLeft />
        </Button>
        <h3 className="text-base font-bold">{formatMonthYear(ym)}</h3>
        <Button variant="outline" size="icon" className="rounded-full" aria-label="Próximo mês" disabled={!canGoForward} onClick={() => onMonthChange(addMonths(ym, 1))}>
          <ChevronRight />
        </Button>
      </div>
      <div key={ym} className="mx-auto grid w-full max-w-[360px] grid-cols-7 gap-1.5 animate-in fade-in duration-300">
        {weekdayHeader(weekStart).map((w, i) => (
          <span key={i} className="text-center text-[11px] font-semibold text-muted-foreground" aria-hidden>
            {w}
          </span>
        ))}
        {monthGrid(ym, weekStart).map((date, i) => {
          if (!date) return <span key={`blank-${i}`} aria-hidden />;
          const c = byDate.get(date);
          const day = String(parseLocalDate(date).d);
          if (!c) {
            return (
              <span key={date} className="flex aspect-square items-center justify-center rounded-full border text-[11px] text-muted-foreground" aria-hidden>
                {day}
              </span>
            );
          }
          return (
            <DayChip
              key={date}
              cell={c}
              color={habit.color}
              habitName={habit.name}
              isToday={date === today}
              text={day}
              onClick={date === today ? undefined : () => onDayClick(c)}
              className="aspect-square h-auto w-full text-[11px]"
            />
          );
        })}
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
        <span>{`Desde ${formatFullDate(startedAt)}${quantity ? ` · +${formatAmount(habit.goal.increment ?? 1)}${unit} por toque` : ""}`}</span>
        <span className="flex items-center gap-1" aria-hidden>
          menos
          {["var(--secondary)", withAlpha(habit.color, "4d"), withAlpha(habit.color, "99"), habit.color].map((bg) => (
            <span key={bg} className="size-3 rounded-full" style={{ background: bg }} />
          ))}
          mais
        </span>
      </div>
    </div>
  );
}
