"use client";

import { ChevronLeft } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useToday } from "@/api/queries";
import { HabitForm } from "@/features/habits/habit-form";
import { Button } from "@/shared/ui/button";

export default function NewHabitPage() {
  const router = useRouter();
  const today = useToday().data?.date;
  return (
    <main className="mx-auto flex w-full max-w-xl flex-col gap-4 p-4">
      <div className="flex items-center gap-3">
        <Button variant="outline" size="icon" className="size-11" asChild>
          <Link href="/" aria-label="Fechar">
            <ChevronLeft />
          </Link>
        </Button>
        <h1 className="text-2xl font-extrabold tracking-tight">Novo hábito</h1>
      </div>
      <HabitForm today={today} onDone={(saved) => router.replace(`/habito?id=${saved.id}`)} />
    </main>
  );
}
