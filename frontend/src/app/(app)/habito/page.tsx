"use client";

import { ChevronLeft } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense } from "react";
import { HabitDetail } from "@/components/habit-detail";
import { Button } from "@/components/ui/button";

function HabitPage() {
  const id = useSearchParams().get("id");
  return (
    <main className="mx-auto flex w-full max-w-xl flex-col gap-3 p-4">
      <Button variant="outline" size="icon" className="size-11" asChild>
        <Link href="/" aria-label="Voltar para Hoje">
          <ChevronLeft />
        </Link>
      </Button>
      {id ? <HabitDetail id={id} /> : <p className="text-muted-foreground">Hábito não informado.</p>}
    </main>
  );
}

export default function Page() {
  return (
    <Suspense>
      <HabitPage />
    </Suspense>
  );
}
