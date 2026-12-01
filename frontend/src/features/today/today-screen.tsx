"use client";

import { Plus } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import type { DayCellDto, TodayItemDto } from "@/api/types";
import { useToday } from "@/api/queries";
import { Button } from "@/shared/ui/button";
import { Skeleton } from "@/shared/ui/skeleton";
import { formatLongDate } from "@/shared/lib/dates";
import { WIDE } from "@/shared/lib/use-media";
import { DaySheet } from "@/features/entries/day-sheet";
import { TodayRow } from "@/features/today/today-row";

type Props = {
  selectedId?: string | null;
  disabled?: boolean;
};

/** A tela Hoje: o que é devido hoje, depois o que está fora de hoje. */
export function TodayScreen({ selectedId = null, disabled = false }: Props) {
  const router = useRouter();
  const { data, isPending, isError, refetch } = useToday();
  const [fixing, setFixing] = useState<{ item: TodayItemDto; cell: DayCellDto } | null>(null);

  const open = (id: string) => {
    const wide = window.matchMedia(WIDE).matches;
    router.push(wide ? `/?habito=${id}` : `/habito?id=${id}`);
  };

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

  const due = data.items.filter((i) => i.due);
  const later = data.items.filter((i) => !i.due);
  const row = (it: TodayItemDto, index: number) => (
    <TodayRow key={it.habit.id} index={index} item={it} date={data.date} onOpen={open} onDayClick={(item, cell) => setFixing({ item, cell })} selected={it.habit.id === selectedId} disabled={disabled} />
  );

  return (
    <section className="flex flex-col gap-2 px-4 pt-6 md:px-0">
      <div className="flex items-end justify-between gap-3 px-1 pb-2">
        <div className="flex flex-col gap-0.5">
          <span className="text-sm text-muted-foreground">{formatLongDate(data.date)}</span>
          <h1 className="text-3xl font-extrabold tracking-tight">Hoje</h1>
        </div>
        <Button variant="outline" size="icon" className="size-11 rounded-full md:hidden" asChild>
          <Link href="/habito/novo" aria-label="Novo hábito">
            <Plus />
          </Link>
        </Button>
      </div>

      {data.items.length === 0 ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-dashed p-6">
          <p className="text-muted-foreground">Nenhum hábito ainda.</p>
          <Button asChild>
            <Link href="/habito/novo">Criar o primeiro hábito</Link>
          </Button>
        </div>
      ) : (
        <>
          <ul aria-label="Hábitos de hoje" className="flex flex-col gap-2">
            {due.map(row)}
          </ul>
          {later.length > 0 && (
            <>
              <h2 className="mt-4 px-1 text-xs font-semibold tracking-wide text-muted-foreground uppercase">Fora de hoje</h2>
              <ul aria-label="Fora de hoje" className="flex flex-col gap-2">
                {later.map(row)}
              </ul>
            </>
          )}
        </>
      )}
      {fixing && (
        <DaySheet habit={fixing.item.habit} cell={fixing.cell} open disabled={disabled} onOpenChange={(o) => !o && setFixing(null)} />
      )}
    </section>
  );
}
