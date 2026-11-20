"use client";

import { useRouter } from "next/navigation";
import { useToday } from "@/api/queries";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/shared/ui/dialog";
import { WIDE } from "@/shared/lib/use-media";
import { HabitForm } from "@/features/habits/habit-form";

/** "Novo hábito" no desktop: o formulário numa janela por cima da tela atual. */
export function NewHabitDialog({ onClose }: { onClose: () => void }) {
  const router = useRouter();
  const today = useToday().data?.date;
  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>Novo hábito</DialogTitle>
          <DialogDescription>Escolha o tipo; o resto do formulário se ajusta a ele.</DialogDescription>
        </DialogHeader>
        <HabitForm
          today={today}
          onDone={(saved) => {
            onClose();
            router.push(window.matchMedia(WIDE).matches ? `/?habito=${saved.id}` : `/habito?id=${saved.id}`);
          }}
        />
      </DialogContent>
    </Dialog>
  );
}
