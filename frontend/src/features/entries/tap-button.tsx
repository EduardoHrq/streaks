"use client";

import { Check, Loader2 } from "lucide-react";
import { useState } from "react";
import type { DayCellDto, TodayItemDto } from "@/api/types";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/shared/ui/alert-dialog";
import { Button } from "@/shared/ui/button";
import { formatAmount, habitType } from "@/features/habits/habit-labels";
import { ChecklistSheet } from "@/features/entries/checklist-sheet";
import { ProgressRing } from "@/shared/components/progress-ring";
import { useEntryActions } from "@/features/entries/use-entry-actions";
import { useTodayDate } from "@/api/queries";
import { habitInk, habitWash } from "@/shared/lib/colors";

type Props = { item: TodayItemDto; date: string; disabled?: boolean };

/** Quanto do anel pintar: cheio no DONE, a fração no PARCIAL, vazio no resto. Só desenho. */
function ringFraction(cell: DayCellDto): number {
  if (cell.state === "DONE") return 1;
  if (cell.state === "PARTIAL") return cell.fraction ?? 0;
  return 0;
}

/** O fundo tingido do estado pendente: a cor do hábito a 22% (16% no claro). */
const tint = (color: string) => habitWash(color, "tap");

/** O botão de um toque de cada hábito, que escolhe a ação pelo tipo. */
export function TapButton({ item, date, disabled: disabledProp = false }: Props) {
  const { habit, cell } = item;
  const type = habitType(habit);
  const actions = useEntryActions(habit.id, date);
  const todayDate = useTodayDate();
  const disabled = disabledProp || actions.offline;
  const [stepsOpen, setStepsOpen] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const busy = actions.busy;
  const spinner = <Loader2 className="size-5 animate-spin" aria-hidden />;

  if (type === "avoid") {
    const relapsed = cell.state === "RELAPSE";
    return (
      <>
        <Button
          variant="secondary"
          className="h-11 shrink-0 rounded-2xl px-4 transition-transform active:scale-95"
          aria-busy={busy}
          disabled={disabled || busy}
          onClick={() => (relapsed ? void actions.clear() : setConfirmOpen(true))}
        >
          {busy ? spinner : relapsed ? "Desfazer" : "Recaí"}
        </Button>
        <AlertDialog open={confirmOpen} onOpenChange={setConfirmOpen}>
          <AlertDialogContent>
            <AlertDialogHeader>
              <AlertDialogTitle>{todayDate && date !== todayDate ? "Registrar uma recaída neste dia?" : "Registrar uma recaída hoje?"}</AlertDialogTitle>
              <AlertDialogDescription>{`A sequência de ${item.currentStreak} dias volta a zero.`}</AlertDialogDescription>
            </AlertDialogHeader>
            <AlertDialogFooter>
              <AlertDialogCancel>Cancelar</AlertDialogCancel>
              <AlertDialogAction onClick={() => void actions.set(1)}>Registrar</AlertDialogAction>
            </AlertDialogFooter>
          </AlertDialogContent>
        </AlertDialog>
      </>
    );
  }

  if (type === "yesno") {
    const done = cell.state === "DONE";
    return (
      <button
        type="button"
        aria-label={done ? `Desmarcar ${habit.name}` : `Marcar ${habit.name} como feito`}
        aria-busy={busy}
        disabled={disabled || busy}
        onClick={() => void (done ? actions.clear() : actions.set(1))}
        data-tone={done ? "filled" : "tinted"}
        className="flex size-12 shrink-0 items-center justify-center rounded-full transition-[background-color,transform] duration-300 active:scale-90 disabled:opacity-60"
        style={{ background: done ? habit.color : tint(habit.color) }}
      >
        {busy ? spinner : <Check key={String(done)} className="size-5 animate-in zoom-in-50 duration-300" strokeWidth={2.5} style={{ color: done ? "var(--on-habit)" : habitInk(habit.color) }} aria-hidden />}
      </button>
    );
  }

  const fraction = ringFraction(cell);
  const done = cell.state === "DONE";
  const checklist = type === "checklist";
  const unit = habit.goal.unit ? ` ${habit.goal.unit}` : "";
  const label = checklist ? `Abrir etapas de ${habit.name}` : `Somar ${formatAmount(habit.goal.increment ?? 1)}${unit} em ${habit.name}`;
  const text = checklist
    ? `${cell.checkedSteps.length}/${habit.checklist?.steps.length ?? 0}`
    : done && !item.canIncrement
      ? null
      : `+${formatAmount(habit.goal.increment ?? 1)}`;

  return (
    <>
      <button
        type="button"
        aria-label={label}
        aria-busy={busy}
        disabled={disabled || busy || (!checklist && !item.canIncrement)}
        onClick={() => (checklist ? setStepsOpen(true) : void actions.increment())}
        className="shrink-0 rounded-full transition-[transform,opacity] duration-150 active:scale-90 disabled:cursor-not-allowed disabled:opacity-50"
      >
        <ProgressRing fraction={fraction} color={habit.color}>
          <span
            className="flex size-[38px] items-center justify-center rounded-full text-xs font-bold transition-colors duration-300"
            style={{ background: done ? habit.color : tint(habit.color), color: done ? "var(--on-habit)" : undefined }}
          >
            {busy ? spinner : text ?? <Check className="size-4 animate-in zoom-in-50 duration-300" strokeWidth={3} aria-hidden />}
          </span>
        </ProgressRing>
      </button>
      {checklist && (
        <ChecklistSheet item={item} open={stepsOpen} onOpenChange={setStepsOpen} busy={busy || disabled} onSave={(steps) => void actions.set(0, steps)} />
      )}
    </>
  );
}
