"use client";

import { Plus } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import type { DayCellDto, TodayItemDto } from "@/api/types";
import { useToday } from "@/api/queries";
import { Button } from "@/shared/ui/button";
import { Skeleton } from "@/shared/ui/skeleton";
import { addDays, formatLongDate } from "@/shared/lib/dates";
import { WIDE } from "@/shared/lib/use-media";
import { DaySheet } from "@/features/entries/day-sheet";
import { AgendaHeader } from "@/features/today/agenda-header";
import { AgendaSections } from "@/features/today/agenda-sections";
import { WeekStrip } from "@/features/today/week-strip";

type Props = {
  selectedId?: string | null;
  disabled?: boolean;
  /** O dia mostrado (`yyyy-mm-dd`); sem ele, hoje. */
  date?: string;
  onDateChange?: (d: string) => void;
};

/** A tela Hoje de qualquer dia: cabeçalho com a semana, a faixa dos 7 dias e a agenda do dia escolhido. */
export function TodayScreen({ selectedId = null, disabled = false, date, onDateChange }: Props) {
  const router = useRouter();
  const { data, isPending, isError, isPlaceholderData, refetch } = useToday(date);
  // "Hoje" vem da API (o /today sem data), nunca do relógio do aparelho. Sem `date`, é a mesma consulta.
  const todayDate = useToday().data?.date;
  const [fixing, setFixing] = useState<{ item: TodayItemDto; cell: DayCellDto } | null>(null);

  const open = (id: string) => {
    const wide = window.matchMedia(WIDE).matches;
    const query = new URLSearchParams(date ? { dia: date, habito: id } : { habito: id });
    router.push(wide ? `/?${query}` : `/habito?id=${id}`);
  };
  const go = (d: string) => onDateChange?.(d);

  if (isPending) {
    return (
      <div className="flex flex-col gap-2 p-4" aria-busy="true">
        {[0, 1, 2].map((i) => (
          <Skeleton key={i} className="h-24 rounded-xl" />
        ))}
      </div>
    );
  }
  if (isError) {
    return (
      <div className="flex flex-col items-start gap-3 p-6">
        <p className="text-muted-foreground">Não foi possível carregar o Hoje.</p>
        <Button variant="outline" onClick={() => void refetch()}>
          Tentar de novo
        </Button>
      </div>
    );
  }

  // Enquanto o dia escolhido carrega, o anterior continua na tela (cabeçalho e faixa já no dia novo), com as linhas esperando.
  const loading = isPlaceholderData;
  const shown = loading ? (date ?? todayDate ?? data.date) : data.date;
  const isToday = shown === (todayDate ?? (date ? undefined : data.date));
  // Dia futuro: a agenda mostra o que vai estar devido, sem deixar marcar. Só compara datas `yyyy-mm-dd`.
  // Com um dia escolhido e "hoje" ainda desconhecido, espera saber antes de deixar marcar.
  const future = todayDate ? shown > todayDate : date !== undefined;

  return (
    <section className="flex flex-col gap-2 px-4 pt-6 md:px-0">
      <div className="flex items-center justify-between gap-3 px-1">
        <h1 className="text-3xl font-extrabold tracking-tight">{isToday ? "Hoje" : formatLongDate(shown)}</h1>
        <div className="flex items-center gap-2">
          {todayDate && shown !== todayDate && (
            <Button variant="outline" className="h-11 rounded-full" onClick={() => go(todayDate)}>
              Ir para hoje
            </Button>
          )}
          <Button variant="outline" size="icon" className="size-11 rounded-full md:hidden" asChild>
            <Link href="/habito/novo" aria-label="Novo hábito">
              <Plus />
            </Link>
          </Button>
        </div>
      </div>
      <AgendaHeader date={isToday ? shown : null} weekProgress={data.weekSummary.progress} onPrevWeek={() => go(addDays(shown, -7))} onNextWeek={() => go(addDays(shown, 7))} />
      <div className="pb-2">
        <WeekStrip summary={data.weekSummary} selected={shown} today={todayDate ?? ""} onSelect={go} />
      </div>

      {data.items.length === 0 ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-dashed p-6">
          <p className="text-muted-foreground">Nenhum hábito ainda.</p>
          <Button asChild>
            <Link href="/habito/novo">Criar o primeiro hábito</Link>
          </Button>
        </div>
      ) : (
        <div role="region" aria-label="Agenda do dia" aria-busy={loading} className="flex flex-col gap-2">
          <AgendaSections
            data={data}
            date={data.date}
            onOpen={open}
            onDayClick={(item, cell) => setFixing({ item, cell })}
            selectedId={selectedId}
            disabled={disabled || loading || future}
          />
        </div>
      )}
      {fixing && (
        <DaySheet habit={fixing.item.habit} cell={fixing.cell} open disabled={disabled} onOpenChange={(o) => !o && setFixing(null)} />
      )}
    </section>
  );
}
