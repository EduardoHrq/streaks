"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { Suspense } from "react";
import { useToday } from "@/api/queries";
import { HabitDetail } from "@/features/habits/habit-detail";
import { TodayScreen } from "@/features/today/today-screen";
import { useMediaQuery, WIDE } from "@/shared/lib/use-media";

const LOCAL_DATE = /^\d{4}-\d{2}-\d{2}$/;

/** Agenda do dia (?dia=, sem ele é hoje); em tela larga, o hábito escolhido (?habito=) abre ao lado. */
function TodayWithDetail() {
  const router = useRouter();
  const params = useSearchParams();
  const selected = params.get("habito");
  const dia = params.get("dia");
  const date = dia && LOCAL_DATE.test(dia) ? dia : undefined;
  const todayDate = useToday().data?.date;
  const wide = useMediaQuery(WIDE);
  const showDetail = wide && !!selected;

  // Troca só o `dia`, mantendo o `habito`; voltar para hoje tira o `dia` da URL.
  const changeDate = (d: string) => {
    const next = new URLSearchParams(params.toString());
    if (d === todayDate) next.delete("dia");
    else next.set("dia", d);
    const query = next.toString();
    router.replace(query ? `/?${query}` : "/", { scroll: false });
  };

  return (
    <main className="mx-auto flex w-full max-w-6xl flex-wrap items-start gap-6 md:px-6 md:py-2">
      <div className="w-full max-w-xl flex-[1_1_380px] md:mx-auto lg:mx-0 lg:max-w-[520px]">
        <TodayScreen selectedId={showDetail ? selected : null} date={date} onDateChange={changeDate} />
      </div>
      {showDetail && (
        <aside className="min-w-0 flex-[999_1_480px] rounded-xl border bg-background p-5 lg:mt-6">
          <HabitDetail key={selected} id={selected} />
        </aside>
      )}
    </main>
  );
}

export default function TodayPage() {
  return (
    <Suspense>
      <TodayWithDetail />
    </Suspense>
  );
}
