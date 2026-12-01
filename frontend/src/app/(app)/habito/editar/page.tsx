"use client";

import { ChevronLeft } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense } from "react";
import { useHabit } from "@/api/queries";
import { HabitForm } from "@/features/habits/habit-form";
import { Button } from "@/shared/ui/button";
import { Skeleton } from "@/shared/ui/skeleton";
import { loadErrorMessage } from "@/shared/lib/error-messages";

function EditHabit() {
  const router = useRouter();
  const id = useSearchParams().get("id");
  const habit = useHabit(id);
  return (
    <main className="mx-auto flex w-full max-w-xl flex-col gap-4 p-4">
      <div className="flex items-center gap-3">
        <Button variant="outline" size="icon" className="size-11" asChild>
          <Link href={id ? `/habito?id=${id}` : "/"} aria-label="Voltar">
            <ChevronLeft />
          </Link>
        </Button>
        <h1 className="text-2xl font-extrabold tracking-tight">Editar hábito</h1>
      </div>
      {habit.isError && <p className="text-muted-foreground">{loadErrorMessage(habit.error)}</p>}
      {!habit.data && !habit.isError && <Skeleton className="h-96 rounded-xl" />}
      {habit.data && (
        <HabitForm
          key={habit.data.version}
          habit={habit.data}
          onDone={(saved) => router.replace(`/habito?id=${saved.id}`)}
          onDeleted={() => router.replace("/")}
        />
      )}
    </main>
  );
}

export default function Page() {
  return (
    <Suspense>
      <EditHabit />
    </Suspense>
  );
}
