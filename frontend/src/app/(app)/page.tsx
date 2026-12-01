"use client";

import { useSearchParams } from "next/navigation";
import { Suspense } from "react";
import { HabitDetail } from "@/features/habits/habit-detail";
import { TodayScreen } from "@/features/today/today-screen";
import { useMediaQuery, WIDE } from "@/shared/lib/use-media";

/** Hoje; em tela larga, o hábito escolhido (?habito=) abre ao lado. */
function TodayWithDetail() {
  const selected = useSearchParams().get("habito");
  const wide = useMediaQuery(WIDE);
  const showDetail = wide && !!selected;
  return (
    <main className="mx-auto flex w-full max-w-6xl flex-wrap items-start gap-6 md:px-6 md:py-2">
      <div className="w-full max-w-xl flex-[1_1_380px] md:mx-auto lg:mx-0 lg:max-w-[520px]">
        <TodayScreen selectedId={showDetail ? selected : null} />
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
