"use client";

import { useIsMutating } from "@tanstack/react-query";
import { toast } from "sonner";
import { ApiError } from "@/api/client";
import { useDeleteEntry, useIncrement, useSetEntry } from "@/api/queries";
import { messageFor } from "@/shared/lib/error-messages";
import { newKey } from "@/shared/lib/idempotency";
import { useOnline } from "@/shared/lib/online";

/** Os registros em andamento, por `habitId:date`, de todas as linhas da tela. */
const locks = new Set<string>();

function sameTarget(vars: unknown, habitId: string, date: string): boolean {
  const v = vars as { habitId?: string; date?: string } | undefined;
  return v?.habitId === habitId && v?.date === date;
}

/**
 * As ações de registro de um dia, com uma trava contra toque duplo e o tratamento de erro do toque:
 * falha de rede ou do servidor oferece "Tentar de novo" (repetindo a mesma chamada, com a mesma chave);
 * erro de regra mostra o texto em pt-BR (num aviso, ou onde [options.onRuleError] mandar).
 * A trava e o "enviando" valem por hábito e dia, para todas as linhas dele (as etapas de um checklist e os
 * vários horários): um toque só parte quando o anterior respondeu, com o cache já atualizado.
 */
export function useEntryActions(habitId: string, date: string, options: { onRuleError?: (message: string) => void } = {}) {
  const setEntry = useSetEntry();
  const increment = useIncrement();
  const remove = useDeleteEntry();
  const online = useOnline();
  const lockKey = `${habitId}:${date}`;
  const pending = useIsMutating({ predicate: (m) => sameTarget(m.state.variables, habitId, date) });

  function run(call: () => Promise<unknown>): Promise<boolean> {
    if (locks.has(lockKey)) return Promise.resolve(false);
    locks.add(lockKey);
    return call()
      .then(() => true)
      .catch((error) => {
        report(error, call);
        return false;
      })
      .finally(() => {
        locks.delete(lockKey);
      });
  }

  function report(error: unknown, again: () => Promise<unknown>) {
    if (!(error instanceof ApiError) || error.status === 401) return;
    if (error.status === 0 || error.status >= 500) {
      toast.error("Não foi possível registrar", { action: { label: "Tentar de novo", onClick: () => void run(again) } });
    } else if (options.onRuleError) {
      options.onRuleError(messageFor(error.code));
    } else {
      toast.error(messageFor(error.code));
    }
  }

  return {
    busy: pending > 0 || setEntry.isPending || increment.isPending || remove.isPending,
    /** Sem rede: os botões de registro ficam desabilitados. */
    offline: !online,
    set: (value: number, steps: string[] = []) => run(() => setEntry.mutateAsync({ habitId, date, value, steps })),
    increment: () => {
      const key = newKey();
      return run(() => increment.mutateAsync({ habitId, date, key }));
    },
    clear: () => run(() => remove.mutateAsync({ habitId, date })),
  };
}
