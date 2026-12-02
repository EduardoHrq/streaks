"use client";

import { keepPreviousData, useMutation, useQuery, useQueryClient, type QueryClient } from "@tanstack/react-query";
import { monthRange } from "@/shared/lib/dates";
import { api, ApiError } from "@/api/client";
import type { DayViewDto, HabitDto, HabitRequest, MeDto, StatsDto, TodayDto, WeekStart, DayCellDto } from "@/api/types";

const json = (body: unknown) => JSON.stringify(body);

/**
 * Caminho na API de um hábito. Cada pedaço é codificado: um `id` vindo da URL da página (`?id=../today`)
 * nunca vira outro caminho da API ao ser normalizado pelo navegador.
 */
const habitPath = (id: string, ...rest: string[]) => ["/habits", ...[id, ...rest].map(encodeURIComponent)].join("/");

export const keys = {
  today: (date?: string) => ["today", date ?? "now"] as const,
  habits: ["habits"] as const,
  habit: (id: string) => ["habit", id] as const,
  history: (id: string, ym?: string) => (ym ? (["history", id, ym] as const) : (["history", id] as const)),
  stats: (id: string) => ["stats", id] as const,
  me: ["me"] as const,
};

// ---------- leituras ----------

/** Prefixo de todas as consultas do Hoje, de qualquer data. */
const TODAY_PREFIX = ["today"] as const;

/**
 * Busca o Hoje e recusa uma resposta sem agenda ou sem semana (um backend antigo no meio do deploy,
 * ou o Hoje guardado sem rede antes dele): vira erro de carga, nunca uma tela quebrada.
 */
async function fetchToday(date?: string): Promise<TodayDto> {
  const data = await api<TodayDto>(date ? `/today?date=${encodeURIComponent(date)}` : "/today");
  if (!Array.isArray(data?.items) || !Array.isArray(data.sections) || !Array.isArray(data.weekSummary?.days)) {
    throw new ApiError(0, "today.shape", undefined, "unexpected /today shape");
  }
  return data;
}

/** O Hoje de um dia; trocando de dia, mostra o anterior (`isPlaceholderData`) até o novo chegar. */
export const useToday = (date?: string) =>
  useQuery({ queryKey: keys.today(date), queryFn: () => fetchToday(date), placeholderData: keepPreviousData });

/** A data de hoje segundo a API, se o /today sem data já está no cache; não busca nada. */
export const useTodayDate = () =>
  useQuery({ queryKey: keys.today(), queryFn: () => fetchToday(), enabled: false, select: (d) => d.date }).data;

/** As etapas marcadas de um hábito num dia, segundo o que o cache do Hoje tem agora (de qualquer consulta daquele dia). */
export function cachedCheckedSteps(client: QueryClient, habitId: string, date: string): string[] | undefined {
  for (const [, data] of client.getQueriesData<TodayDto>({ queryKey: TODAY_PREFIX })) {
    if (data?.date !== date) continue;
    const found = data.items.find((it) => it.habit.id === habitId);
    if (found) return found.cell.checkedSteps;
  }
  return undefined;
}

export const useHabits = () => useQuery({ queryKey: keys.habits, queryFn: () => api<HabitDto[]>("/habits") });

export const useHabit = (id: string | null) =>
  useQuery({ queryKey: keys.habit(id ?? ""), queryFn: () => api<HabitDto>(habitPath(id ?? "")), enabled: !!id });

/** As células de um mês ("2026-11"). */
export const useHistory = (id: string | null, ym: string) =>
  useQuery({
    queryKey: keys.history(id ?? "", ym),
    queryFn: () => {
      const { from, to } = monthRange(ym);
      return api<DayCellDto[]>(`${habitPath(id ?? "", "history")}?from=${from}&to=${to}`);
    },
    enabled: !!id,
  });

export const useStats = (id: string | null) =>
  useQuery({ queryKey: keys.stats(id ?? ""), queryFn: () => api<StatsDto>(habitPath(id ?? "", "stats")), enabled: !!id });

export const useMe = () => useQuery({ queryKey: keys.me, queryFn: () => api<MeDto>("/me") });

// ---------- cache ----------

/**
 * Põe no cache do Hoje o dia que a API devolveu (célula, sequência e se o "+" está liberado).
 * Não calcula nada: só troca valores pelos que vieram prontos.
 */
export function applyDayView(client: QueryClient, view: DayViewDto) {
  client.setQueriesData<TodayDto>({ queryKey: TODAY_PREFIX }, (data) => {
    if (!data) return data;
    return {
      ...data,
      items: data.items.map((it) => {
        if (it.habit.id !== view.habitId) return it;
        const isToday = view.cell.date === data.date;
        return {
          ...it,
          cell: isToday ? view.cell : it.cell,
          canIncrement: isToday ? view.canIncrement : it.canIncrement,
          currentStreak: view.currentStreak,
          week: it.week.map((c) => (c.date === view.cell.date ? view.cell : c)),
        };
      }),
    };
  });
}

function invalidateHabit(client: QueryClient, habitId: string) {
  return Promise.all([
    client.invalidateQueries({ queryKey: TODAY_PREFIX }),
    client.invalidateQueries({ queryKey: keys.habit(habitId) }),
    client.invalidateQueries({ queryKey: keys.history(habitId) }),
    client.invalidateQueries({ queryKey: keys.stats(habitId) }),
  ]);
}

// ---------- escritas de registro ----------

type EntryTarget = { habitId: string; date: string };

function useEntryMutation<V extends EntryTarget>(call: (vars: V) => Promise<DayViewDto>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: call,
    onSuccess: (view, vars) => {
      applyDayView(client, view);
      void invalidateHabit(client, vars.habitId);
    },
  });
}

export const useSetEntry = () =>
  useEntryMutation((v: EntryTarget & { value: number; steps: string[] }) =>
    api<DayViewDto>(habitPath(v.habitId, "entries", v.date), { method: "PUT", body: json({ value: v.value, steps: v.steps }) }),
  );

export const useIncrement = () =>
  useEntryMutation((v: EntryTarget & { key: string }) =>
    api<DayViewDto>(habitPath(v.habitId, "entries", v.date, "increment"), { method: "POST", idempotencyKey: v.key }),
  );

export const useDeleteEntry = () =>
  useEntryMutation((v: EntryTarget) => api<DayViewDto>(habitPath(v.habitId, "entries", v.date), { method: "DELETE" }));

// ---------- escritas de hábito e conta ----------

export function useSaveHabit() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (v: { id?: string; request: HabitRequest }) =>
      v.id
        ? api<HabitDto>(habitPath(v.id), { method: "PATCH", body: json(v.request) })
        : api<HabitDto>("/habits", { method: "POST", body: json(v.request) }),
    onSuccess: (habit) => {
      client.setQueryData(keys.habit(habit.id), habit);
      void client.invalidateQueries({ queryKey: keys.habits });
      void invalidateHabit(client, habit.id);
    },
  });
}

export function useDeleteHabit() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => api<void>(habitPath(id), { method: "DELETE" }),
    onSuccess: (_, id) => {
      client.removeQueries({ queryKey: keys.habit(id) });
      void client.invalidateQueries({ queryKey: keys.habits });
      void client.invalidateQueries({ queryKey: TODAY_PREFIX });
    },
  });
}

export function useReorder() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (ids: string[]) => api<void>("/habits/order", { method: "PUT", body: json({ ids }) }),
    onSettled: () => {
      void client.invalidateQueries({ queryKey: keys.habits });
      void client.invalidateQueries({ queryKey: TODAY_PREFIX });
    },
  });
}

export function useUpdateSettings() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (v: { timezone?: string; weekStart?: WeekStart }) => api<MeDto>("/me/settings", { method: "PATCH", body: json(v) }),
    onSuccess: (me) => {
      client.setQueryData(keys.me, me);
      void client.invalidateQueries({ queryKey: TODAY_PREFIX });
      void client.invalidateQueries({ queryKey: ["history"] });
    },
  });
}

export const useLogin = () =>
  useMutation({
    mutationFn: (v: { email: string; password: string }) => api<void>("/auth/login", { method: "POST", body: json(v) }),
  });

/** Apaga o que este aparelho guardou da conta: o cache das consultas e o Hoje guardado para uso sem rede. */
function forgetLocalData(client: QueryClient) {
  client.clear();
  // O último Hoje guardado para uso sem rede é dado pessoal: sai junto com a sessão
  // (o nome atual do public/sw.js e o antigo, caso o service worker ainda não tenha trocado).
  if (typeof caches !== "undefined") for (const name of ["streaks-today-v2", "streaks-today"]) void caches.delete(name);
}

/** Sai deste aparelho: a API encerra a sessão dele; os outros aparelhos continuam entrados. */
export function useLogout() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: () => api<void>("/auth/logout", { method: "POST" }),
    onSettled: () => forgetLocalData(client),
  });
}

/** Encerra todas as sessões da conta, inclusive esta. Só limpa e sai se a API confirmar. */
export function useLogoutEverywhere() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: () => api<void>("/me/sessions", { method: "DELETE" }),
    onSuccess: () => forgetLocalData(client),
  });
}
