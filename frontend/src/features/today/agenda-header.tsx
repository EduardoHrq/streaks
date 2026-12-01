import { ChevronLeft, ChevronRight } from "lucide-react";
import { ProgressRing } from "@/shared/components/progress-ring";
import { Button } from "@/shared/ui/button";
import { formatLongDate } from "@/shared/lib/dates";

type Props = {
  /** A data por extenso ao lado das setas; `null` quando o título da tela já é a data. */
  date: string | null;
  weekProgress: number | null;
  onPrevWeek: () => void;
  onNextWeek: () => void;
};

/** A data escolhida por extenso (quando é hoje), as setas de semana e o anel com o progresso da semana. */
export function AgendaHeader({ date, weekProgress, onPrevWeek, onNextWeek }: Props) {
  return (
    <div className="flex items-center justify-between gap-3">
      <div className="flex min-w-0 items-center gap-1">
        <Button variant="ghost" size="icon" className="size-11 shrink-0 rounded-full" aria-label="Semana anterior" onClick={onPrevWeek}>
          <ChevronLeft />
        </Button>
        {date && <span className="truncate text-sm font-medium text-muted-foreground">{formatLongDate(date)}</span>}
        <Button variant="ghost" size="icon" className="size-11 shrink-0 rounded-full" aria-label="Próxima semana" onClick={onNextWeek}>
          <ChevronRight />
        </Button>
      </div>
      <ProgressRing fraction={weekProgress ?? 0} color="var(--foreground)" size={52} stroke={5}>
        {weekProgress !== null && (
          <span className="relative text-xs font-bold tabular-nums">
            <span className="sr-only">Progresso da semana: </span>
            <span>{Math.round(weekProgress * 100)}%</span>
          </span>
        )}
      </ProgressRing>
    </div>
  );
}
