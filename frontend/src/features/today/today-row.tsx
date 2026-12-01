"use client";

import { Flame } from "lucide-react";
import type { AgendaRowDto, DayCellDto, TodayItemDto } from "@/api/types";
import { useTodayDate } from "@/api/queries";
import { amountLabel } from "@/features/habits/habit-labels";
import { HabitBlock, HabitIconTile } from "@/features/habits/habit-block";
import { DayChip } from "@/features/calendar/day-chip";
import { StepTapButton } from "@/features/entries/step-tap-button";
import { TapButton } from "@/features/entries/tap-button";
import { habitInk } from "@/shared/lib/colors";
import { formatDuration } from "@/shared/lib/dates";

type Props = {
  item: TodayItemDto;
  date: string;
  onOpen: (habitId: string) => void;
  onDayClick?: (item: TodayItemDto, cell: DayCellDto) => void;
  selected?: boolean;
  disabled?: boolean;
  /** Posição na lista, para a entrada em cascata. */
  index?: number;
  /** A linha da agenda: com `stepId`, é uma etapa do checklist; com `durationMinutes`, mostra até quando vai. */
  row?: AgendaRowDto;
};

/** Uma linha do Hoje: nome, sequência, os 7 dias, o texto do dia e o botão de toque. */
export function TodayRow({ item, date, onOpen, onDayClick, selected = false, disabled = false, index = 0, row }: Props) {
  const { habit } = item;
  const stepId = row?.stepId ?? null;
  const step = stepId ? habit.checklist?.steps.find((s) => s.id === stepId) : undefined;
  const name = step ? `${habit.name} · ${step.title}` : habit.name;
  // "Hoje" segundo a API; sem saber ainda, o texto não afirma que foi hoje.
  const todayDate = useTodayDate();
  const label = amountLabel(item, date === todayDate);
  const until = row?.durationMinutes != null && row.end ? `até ${row.end} · ${formatDuration(row.durationMinutes)}` : null;
  return (
    <HabitBlock
      color={habit.color}
      muted={!item.due}
      selected={selected}
      onOpen={() => onOpen(habit.id)}
      className="flex items-center gap-3 py-3 pr-3 transition-colors animate-in fade-in slide-in-from-bottom-2 fill-mode-both duration-300"
      style={{ animationDelay: `${index * 40}ms` }}
    >
      <HabitIconTile icon={habit.icon} color={habit.color} />
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <div className="flex items-baseline gap-2">
          <button type="button" onClick={() => onOpen(habit.id)} className="truncate text-left text-base font-semibold hover:underline">
            {name}
          </button>
          <span className="flex items-center gap-0.5 text-[13px] font-semibold text-muted-foreground" aria-label={`Sequência de ${item.currentStreak} dias`}>
            <Flame className="size-3.5" style={{ color: habitInk(habit.color) }} aria-hidden />
            <span key={item.currentStreak} className="inline-block animate-in zoom-in-50 duration-300">
              {item.currentStreak}
            </span>
          </span>
        </div>
        <div className="flex gap-1">
          {item.week.map((c) => (
            <DayChip
              key={c.date}
              cell={c}
              color={habit.color}
              habitName={habit.name}
              isToday={c.date === date}
              onClick={c.date !== date && onDayClick && !disabled ? () => onDayClick(item, c) : undefined}
            />
          ))}
        </div>
        <span key={label} className="text-[13px] text-muted-foreground animate-in fade-in duration-300">
          {label}
          {until && <span className="whitespace-nowrap">{" · "}<span>{until}</span></span>}
        </span>
      </div>
      {stepId ? (
        <StepTapButton item={item} stepId={stepId} done={item.cell.checkedSteps.includes(stepId)} date={date} disabled={disabled} />
      ) : (
        <TapButton item={item} date={date} disabled={disabled} />
      )}
    </HabitBlock>
  );
}
