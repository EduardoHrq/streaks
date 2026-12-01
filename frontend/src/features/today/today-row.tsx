"use client";

import { Flame } from "lucide-react";
import type { DayCellDto, TodayItemDto } from "@/api/types";
import { amountLabel } from "@/features/habits/habit-labels";
import { isBlockClick } from "@/shared/lib/block-click";
import { cn } from "@/shared/lib/utils";
import { DayChip } from "@/features/calendar/day-chip";
import { TapButton } from "@/features/entries/tap-button";

type Props = {
  item: TodayItemDto;
  date: string;
  onOpen: (habitId: string) => void;
  onDayClick?: (item: TodayItemDto, cell: DayCellDto) => void;
  selected?: boolean;
  disabled?: boolean;
  /** Posição na lista, para a entrada em cascata. */
  index?: number;
};

/** Uma linha do Hoje: nome, sequência, os 7 dias, o texto do dia e o botão de toque. */
export function TodayRow({ item, date, onOpen, onDayClick, selected = false, disabled = false, index = 0 }: Props) {
  const { habit } = item;
  return (
    <li
      className={cn(
        "flex cursor-pointer items-center gap-3 rounded-xl border bg-card py-3 pr-3 pl-3.5 transition-colors duration-300 animate-in fade-in slide-in-from-bottom-2 fill-mode-both duration-300",
        !item.due && "border-dashed bg-transparent",
        selected && "border-muted-foreground",
      )}
      style={{ animationDelay: `${index * 40}ms` }}
      onClick={(e) => isBlockClick(e) && onOpen(habit.id)}
    >
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <div className="flex items-baseline gap-2">
          <button type="button" onClick={() => onOpen(habit.id)} className="truncate text-left text-base font-semibold hover:underline">
            {habit.name}
          </button>
          <span className="flex items-center gap-0.5 text-[13px] font-semibold text-muted-foreground" aria-label={`Sequência de ${item.currentStreak} dias`}>
            <Flame className="size-3.5 text-orange-400" aria-hidden />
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
        <span key={amountLabel(item)} className="text-[13px] text-muted-foreground animate-in fade-in duration-300">{amountLabel(item)}</span>
      </div>
      <TapButton item={item} date={date} disabled={disabled} />
    </li>
  );
}
