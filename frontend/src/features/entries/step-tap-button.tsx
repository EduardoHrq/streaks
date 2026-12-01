"use client";

import { useQueryClient } from "@tanstack/react-query";
import { Check, Loader2 } from "lucide-react";
import type { TodayItemDto } from "@/api/types";
import { cachedCheckedSteps } from "@/api/queries";
import { useEntryActions } from "@/features/entries/use-entry-actions";
import { habitInk, habitWash } from "@/shared/lib/colors";

type Props = { item: TodayItemDto; stepId: string; done: boolean; date: string; disabled?: boolean };

/**
 * O ✓ de uma etapa do checklist na agenda: marca ou desmarca só ela.
 * Manda a lista completa (`PUT` com `steps`), partindo das etapas que o cache tem agora,
 * para não desfazer o que a linha da outra etapa acabou de marcar.
 */
export function StepTapButton({ item, stepId, done, date, disabled: disabledProp = false }: Props) {
  const { habit } = item;
  const client = useQueryClient();
  const actions = useEntryActions(habit.id, date);
  const busy = actions.busy;
  const disabled = disabledProp || actions.offline;
  const title = habit.checklist?.steps.find((s) => s.id === stepId)?.title ?? "";
  const name = `${habit.name} · ${title}`;

  const toggle = () => {
    const current = cachedCheckedSteps(client, habit.id, date) ?? item.cell.checkedSteps;
    // Uma etapa apagada do checklist não volta no PUT: a API recusaria a lista inteira.
    const known = new Set(habit.checklist?.steps.map((s) => s.id) ?? []);
    const others = current.filter((s) => s !== stepId && known.has(s));
    void actions.set(0, done ? others : [...others, stepId]);
  };

  return (
    <button
      type="button"
      aria-label={done ? `Desmarcar ${name}` : `Marcar ${name} como feito`}
      aria-busy={busy}
      disabled={disabled || busy}
      onClick={toggle}
      data-tone={done ? "filled" : "tinted"}
      className="flex size-12 shrink-0 items-center justify-center rounded-full transition-[background-color,transform] duration-300 active:scale-90 disabled:opacity-60"
      style={{ background: done ? habit.color : habitWash(habit.color, "tap") }}
    >
      {busy ? (
        <Loader2 className="size-5 animate-spin" aria-hidden />
      ) : (
        <Check key={String(done)} className="size-5 animate-in zoom-in-50 duration-300" strokeWidth={2.5} style={{ color: done ? "var(--on-habit)" : habitInk(habit.color) }} aria-hidden />
      )}
    </button>
  );
}
