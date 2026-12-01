import type { WeekSummaryDto } from "@/api/types";
import { cn } from "@/shared/lib/utils";
import { formatDayMonth, parseLocalDate, weekdayInitial } from "@/shared/lib/dates";

type Props = { summary: WeekSummaryDto; selected: string; today: string; onSelect: (d: string) => void };

const percent = (p: number) => `${Math.round(p * 100)}%`;

/** Os 7 dias da semana que a API devolveu, cada um com a barrinha do progresso do dia. */
export function WeekStrip({ summary, selected, today, onSelect }: Props) {
  return (
    <div role="group" aria-label="Dias da semana" className="grid grid-cols-7 gap-1">
      {summary.days.map(({ date, progress }) => {
        const isSelected = date === selected;
        const isToday = date === today;
        return (
          <button
            key={date}
            type="button"
            aria-label={`${formatDayMonth(date)}: ${progress === null ? "sem hábitos" : percent(progress)}`}
            aria-pressed={isSelected}
            aria-current={isToday ? "date" : undefined}
            onClick={() => onSelect(date)}
            className={cn(
              "flex min-h-16 flex-col items-center justify-center gap-1 rounded-xl px-1 py-2 transition-colors focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none",
              isSelected ? "bg-card text-foreground shadow-sm ring-1 ring-border dark:bg-foreground dark:text-background dark:ring-0" : "text-muted-foreground hover:bg-card/60",
            )}
          >
            <span className="text-[11px] font-semibold uppercase">{weekdayInitial(date)}</span>
            <span className={cn("text-base leading-none font-bold tabular-nums", isToday && !isSelected && "text-foreground")}>{parseLocalDate(date).d}</span>
            <span aria-hidden className="relative h-1 w-6 overflow-hidden rounded-full bg-current/15">
              {progress !== null && <span data-bar className="absolute inset-y-0 left-0 rounded-full bg-current" style={{ width: percent(progress) }} />}
            </span>
            <span aria-hidden className={cn("size-1 rounded-full", isToday && !isSelected ? "bg-foreground" : "bg-transparent")} />
          </button>
        );
      })}
    </div>
  );
}
