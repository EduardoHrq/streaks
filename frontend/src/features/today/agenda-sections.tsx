"use client";

import { ChevronRight } from "lucide-react";
import type { AgendaRowDto, AgendaSectionDto, DayCellDto, TodayDto, TodayItemDto } from "@/api/types";
import { TodayRow } from "@/features/today/today-row";

type Props = {
  data: TodayDto;
  /** O dia em que os botões agem. */
  date: string;
  onOpen: (habitId: string) => void;
  onDayClick?: (item: TodayItemDto, cell: DayCellDto) => void;
  selectedId?: string | null;
  disabled?: boolean;
};

const heading = "px-1 text-xs font-semibold tracking-wide text-muted-foreground uppercase";

/** O título de cada seção: "A qualquer momento", o horário ou "Fora do dia". */
function title(section: AgendaSectionDto): string {
  if (section.kind === "ANYTIME") return "A qualquer momento";
  if (section.kind === "OFF_DAY") return "Fora do dia";
  return section.start ?? "";
}

/** As seções da agenda na ordem em que a API mandou; cada linha aponta para o item do hábito. */
export function AgendaSections({ data, date, onOpen, onDayClick, selectedId = null, disabled = false }: Props) {
  const items = new Map(data.items.map((it) => [it.habit.id, it]));

  const list = (section: AgendaSectionDto) => (
    <ul aria-label={title(section)} className="flex flex-col gap-2">
      {section.rows.map((row: AgendaRowDto, index) => {
        const item = items.get(row.habitId);
        if (!item) return null;
        return (
          <TodayRow
            key={`${row.habitId}:${row.stepId ?? ""}`}
            index={index}
            item={item}
            row={row}
            date={date}
            onOpen={onOpen}
            onDayClick={onDayClick}
            selected={row.habitId === selectedId}
            disabled={disabled}
          />
        );
      })}
    </ul>
  );

  return (
    <>
      {data.sections
        .filter((section) => section.rows.length > 0)
        .map((section, i) =>
          section.kind === "OFF_DAY" ? (
            <details key={`off-${i}`} className="group mt-4 flex flex-col gap-2">
              <summary className={`${heading} flex min-h-11 cursor-pointer list-none items-center gap-1 [&::-webkit-details-marker]:hidden`}>
                <ChevronRight className="size-4 transition-transform group-open:rotate-90" aria-hidden />
                <span>Fora do dia</span>
              </summary>
              {list(section)}
            </details>
          ) : (
            <section key={`${section.kind}-${section.start ?? i}`} className="flex flex-col gap-2 [&:not(:first-child)]:mt-4">
              <h2 className={section.kind === "TIMED" ? `${heading} tabular-nums` : heading}>{title(section)}</h2>
              {list(section)}
            </section>
          ),
        )}
    </>
  );
}
