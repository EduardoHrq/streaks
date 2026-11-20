"use client";

import { useRef } from "react";
import { toast } from "sonner";
import { ApiError } from "@/api/client";
import { useDeleteEntry, useIncrement, useSetEntry } from "@/api/queries";
import { messageFor } from "@/shared/lib/error-messages";
import { newKey } from "@/shared/lib/idempotency";
import { useOnline } from "@/shared/lib/online";

/**
 * As ações de registro de um dia, com uma trava contra toque duplo e o tratamento de erro do toque:
 * falha de rede ou do servidor oferece "Tentar de novo" (repetindo a mesma chamada, com a mesma chave);
 * erro de regra mostra o texto em pt-BR (num aviso, ou onde [options.onRuleError] mandar).
 */
export function useEntryActions(habitId: string, date: string, options: { onRuleError?: (message: string) => void } = {}) {
  const setEntry = useSetEntry();
  const increment = useIncrement();
  const remove = useDeleteEntry();
  const lock = useRef(false);
  const online = useOnline();

  function run(call: () => Promise<unknown>): Promise<boolean> {
    if (lock.current) return Promise.resolve(false);
    lock.current = true;
    return call()
      .then(() => true)
      .catch((error) => {
        report(error, call);
        return false;
      })
      .finally(() => {
        lock.current = false;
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
    busy: setEntry.isPending || increment.isPending || remove.isPending,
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
