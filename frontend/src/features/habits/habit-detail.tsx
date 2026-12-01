"use client";

import { useState } from "react";
import type { DayCellDto, WeekStart } from "@/api/types";
import { useHabit, useHistory, useMe, useStats, useToday } from "@/api/queries";
import { Skeleton } from "@/shared/ui/skeleton";
import { monthOf } from "@/shared/lib/dates";
import { loadErrorMessage } from "@/shared/lib/error-messages";
import { DaySheet } from "@/features/entries/day-sheet";
import { HabitHeader } from "@/features/habits/habit-header";
import { HabitTodayBlock } from "@/features/habits/habit-today-block";
import { MonthCalendar } from "@/features/calendar/month-calendar";
import { StatTiles } from "@/features/habits/stat-tiles";

/** Detalhe de um hábito: cabeçalho, registro de hoje, números e o calendário do mês. */
export function HabitDetail({ id, disabled = false }: { id: string; disabled?: boolean }) {
  const habit = useHabit(id);
  const todayQuery = useToday();
  const stats = useStats(id);
  const me = useMe();
  const date = todayQuery.data?.date;
  const [month, setMonth] = useState<string | null>(null);
  const ym = month ?? (date ? monthOf(date) : null);
  const history = useHistory(ym ? id : null, ym ?? "");
  const [fixing, setFixing] = useState<DayCellDto | null>(null);

  if (habit.isError) return <p className="p-6 text-muted-foreground">{loadErrorMessage(habit.error)}</p>;
  if (!habit.data || !date || !ym) return <Skeleton className="m-4 h-96 rounded-xl" />;

  const item = todayQuery.data?.items.find((i) => i.habit.id === id);
  const weekStart = (me.data?.weekStart ?? "MONDAY") as WeekStart;

  return (
    <div className="flex flex-col gap-3 animate-in fade-in slide-in-from-bottom-2 duration-300">
      <HabitHeader habit={habit.data} />
      {item && <HabitTodayBlock item={item} date={date} disabled={disabled} />}
      {stats.data && <StatTiles stats={stats.data} color={habit.data.color} />}
      {stats.data && (
        <MonthCalendar
          habit={habit.data}
          ym={ym}
          cells={history.data}
          weekStart={weekStart}
          startedAt={stats.data.startedAt}
          today={date}
          onMonthChange={setMonth}
          onDayClick={disabled ? () => {} : setFixing}
        />
      )}
      {fixing && <DaySheet habit={habit.data} cell={fixing} open disabled={disabled} onOpenChange={(o) => !o && setFixing(null)} />}
    </div>
  );
}
