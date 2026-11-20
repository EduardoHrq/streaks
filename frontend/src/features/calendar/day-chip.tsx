"use client";

import type { DayCellDto } from "@/api/types";
import { formatDayMonth, weekdayInitial } from "@/shared/lib/dates";
import { dayStyle } from "@/features/calendar/day-style";
import { cn } from "@/shared/lib/utils";

type Props = {
  cell: DayCellDto;
  color: string;
  habitName: string;
  isToday: boolean;
  onClick?: () => void;
  /** Texto dentro do quadrado; por padrão, a inicial do dia da semana. */
  text?: string;
  className?: string;
};

/** Um dia pintado pelo estado que a API mandou. Clicável quando o dia já aconteceu. */
export function DayChip({ cell, color, habitName, isToday, onClick, text, className }: Props) {
  const style = dayStyle(cell, color, isToday);
  const clickable = !!onClick && cell.state !== "FUTURE" && cell.state !== "BEFORE_START";
  return (
    <button
      type="button"
      onClick={clickable ? onClick : undefined}
      disabled={!clickable}
      aria-label={`${habitName}, ${formatDayMonth(cell.date)}: ${style.label}`}
      className={cn(
        "flex h-6 w-[26px] items-center justify-center rounded-md text-[10px] font-semibold box-border transition-[background-color,border-color,color,transform] duration-300 disabled:cursor-default",
        clickable && "cursor-pointer active:scale-90",
        className,
      )}
      style={{ background: style.bg, border: style.border, color: style.fg }}
    >
      {text ?? weekdayInitial(cell.date)}
    </button>
  );
}
