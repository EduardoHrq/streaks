import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { delay, http, HttpResponse } from "msw";
import { Toaster } from "@/shared/ui/sonner";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { QueryClient } from "@tanstack/react-query";
import { keys } from "@/api/queries";
import { avoid, cell, checklistHabit, item, TODAY, today, yesNo } from "@/test/fixtures";
import type { DayViewDto, TodayItemDto } from "@/api/types";
import { TapButton } from "@/features/entries/tap-button";

const entryUrl = (id: string) => `/api/habits/${id}/entries/${TODAY}`;
const view = (it: TodayItemDto, over: Partial<DayViewDto> = {}): DayViewDto => ({
  habitId: it.habit.id, cell: it.cell, currentStreak: it.currentStreak, canIncrement: it.canIncrement, ...over,
});

function setup(it: TodayItemDto) {
  return renderWithClient(
    <>
      <TapButton item={it} date={TODAY} />
      <Toaster />
    </>,
  );
}

test("sim-não pendente: toque faz PUT value 1", async () => {
  const it = item({ habit: yesNo() });
  let body: unknown;
  server.use(http.put(entryUrl(it.habit.id), async ({ request }) => { body = await request.json(); return HttpResponse.json(view(it)); }));
  setup(it);
  await userEvent.click(screen.getByRole("button", { name: "Marcar Ler 20 minutos como feito" }));
  await vi.waitFor(() => expect(body).toEqual({ value: 1, steps: [] }));
});

test("sim-não feito: toque faz DELETE", async () => {
  const it = item({ habit: yesNo(), cell: cell({ state: "DONE", value: 1, laps: 1 }) });
  let deleted = false;
  server.use(http.delete(entryUrl(it.habit.id), () => { deleted = true; return HttpResponse.json(view(it)); }));
  setup(it);
  await userEvent.click(screen.getByRole("button", { name: "Desmarcar Ler 20 minutos" }));
  await vi.waitFor(() => expect(deleted).toBe(true));
});

test("quantidade: toque faz POST increment com Idempotency-Key", async () => {
  const it = item();
  const keys: (string | null)[] = [];
  server.use(http.post(`${entryUrl(it.habit.id)}/increment`, ({ request }) => { keys.push(request.headers.get("Idempotency-Key")); return HttpResponse.json(view(it)); }));
  setup(it);
  await userEvent.click(screen.getByRole("button", { name: "Somar 250 ml em Água" }));
  await vi.waitFor(() => expect(keys).toHaveLength(1));
  expect(keys[0]).toMatch(/^[0-9a-f-]{36}$/);
});

test("quantidade com canIncrement false: botão desabilitado", () => {
  setup(item({ canIncrement: false, cell: cell({ state: "DONE", value: 2000, laps: 1 }) }));
  expect(screen.getByRole("button", { name: "Somar 250 ml em Água" })).toBeDisabled();
});

test("dois toques rápidos geram um pedido só", async () => {
  const it = item();
  let calls = 0;
  server.use(http.post(`${entryUrl(it.habit.id)}/increment`, async () => { calls++; await delay(80); return HttpResponse.json(view(it)); }));
  setup(it);
  const button = screen.getByRole("button", { name: "Somar 250 ml em Água" });
  await userEvent.click(button);
  await userEvent.click(button);
  expect(button).toHaveAttribute("aria-busy", "true");
  await vi.waitFor(() => expect(button).toHaveAttribute("aria-busy", "false"));
  expect(calls).toBe(1);
});

test("falha + Tentar de novo reusa a mesma chave", async () => {
  const it = item();
  const keys: (string | null)[] = [];
  server.use(
    http.post(`${entryUrl(it.habit.id)}/increment`, ({ request }) => {
      keys.push(request.headers.get("Idempotency-Key"));
      return keys.length === 1 ? HttpResponse.error() : HttpResponse.json(view(it));
    }),
  );
  setup(it);
  await userEvent.click(screen.getByRole("button", { name: "Somar 250 ml em Água" }));
  await userEvent.click(await screen.findByRole("button", { name: "Tentar de novo" }));
  await vi.waitFor(() => expect(keys).toHaveLength(2));
  expect(keys[1]).toBe(keys[0]);
});

test("erro de regra mostra o texto em pt-BR, sem Tentar de novo", async () => {
  const it = item();
  server.use(http.post(`${entryUrl(it.habit.id)}/increment`, () =>
    HttpResponse.json({ error: "invalid", code: "entry.limitReached", field: "value", message: "x" }, { status: 422 })));
  setup(it);
  await userEvent.click(screen.getByRole("button", { name: "Somar 250 ml em Água" }));
  const message = await screen.findByText("Você já chegou à meta ou ao limite deste dia.");
  const toastEl = message.closest("[data-sonner-toast]") as HTMLElement;
  expect(within(toastEl).queryByRole("button", { name: "Tentar de novo" })).not.toBeInTheDocument();
});

test("evitar: Recaí pede confirmação antes do PUT", async () => {
  const it = item({ habit: avoid(), currentStreak: 41, cell: cell({ state: "DONE" }) });
  let body: unknown;
  server.use(http.put(entryUrl(it.habit.id), async ({ request }) => { body = await request.json(); return HttpResponse.json(view(it)); }));
  setup(it);
  await userEvent.click(screen.getByRole("button", { name: "Recaí" }));
  expect(await screen.findByText("A sequência de 41 dias volta a zero.")).toBeInTheDocument();
  expect(body).toBeUndefined();
  await userEvent.click(screen.getByRole("button", { name: "Registrar" }));
  await vi.waitFor(() => expect(body).toEqual({ value: 1, steps: [] }));
});

test("evitar com recaída hoje: Desfazer faz DELETE", async () => {
  const it = item({ habit: avoid(), currentStreak: 0, cell: cell({ state: "RELAPSE", value: 1 }) });
  let deleted = false;
  server.use(http.delete(entryUrl(it.habit.id), () => { deleted = true; return HttpResponse.json(view(it)); }));
  setup(it);
  await userEvent.click(screen.getByRole("button", { name: "Desfazer" }));
  await vi.waitFor(() => expect(deleted).toBe(true));
});

test("checklist: marcar etapa manda a lista completa", async () => {
  const it = item({ habit: checklistHabit(), cell: cell({ state: "PARTIAL", fraction: 0.5, checkedSteps: ["s1"] }) });
  let body: unknown;
  server.use(http.put(entryUrl(it.habit.id), async ({ request }) => { body = await request.json(); return HttpResponse.json(view(it)); }));
  setup(it);
  await userEvent.click(screen.getByRole("button", { name: "Abrir etapas de Treino" }));
  const correr = await screen.findByRole("checkbox", { name: "Correr" });
  expect(screen.getByRole("checkbox", { name: "Alongar" })).toHaveAttribute("aria-checked", "true");
  await userEvent.click(correr);
  await vi.waitFor(() => expect(body).toEqual({ value: 0, steps: ["s1", "s2"] }));
});

test("checklist: o horário da etapa aparece ao lado do título", async () => {
  const habit = checklistHabit({
    checklist: { steps: [{ id: "s1", title: "Alongar", time: { start: "07:00", durationMinutes: 15 } }, { id: "s2", title: "Correr" }], required: 2 },
  });
  setup(item({ habit }));
  await userEvent.click(screen.getByRole("button", { name: "Abrir etapas de Treino" }));
  expect(await screen.findByRole("checkbox", { name: "Alongar 07:00" })).toBeInTheDocument();
  expect(screen.getByRole("checkbox", { name: "Correr" })).toBeInTheDocument();
});

test("sim-não pendente fica tingido, feito fica cheio", () => {
  const { unmount } = setup(item({ habit: yesNo() }));
  const tinted = screen.getByRole("button", { name: "Marcar Ler 20 minutos como feito" });
  expect(tinted).toHaveAttribute("data-tone", "tinted");
  unmount();

  const habit = yesNo();
  setup(item({ habit, cell: cell({ state: "DONE", value: 1, laps: 1 }) }));
  const filled = screen.getByRole("button", { name: "Desmarcar Ler 20 minutos" });
  expect(filled).toHaveAttribute("data-tone", "filled");
  // A cor do hábito pura (o jsdom normaliza o hex para rgb).
  const probe = document.createElement("span");
  probe.style.background = habit.color;
  expect(filled.style.background).toBe(probe.style.background);
  expect(filled.style.background).not.toContain("color-mix");
});

test("evitar num dia passado: a confirmação fala do dia, não de hoje", async () => {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  client.setQueryData(keys.today(), today([], TODAY));
  const it = item({ habit: avoid(), currentStreak: 41, cell: cell({ date: "2026-11-17", state: "DONE" }) });
  renderWithClient(<TapButton item={it} date="2026-11-17" />, client);
  await userEvent.click(screen.getByRole("button", { name: "Recaí" }));
  expect(await screen.findByText("Registrar uma recaída neste dia?")).toBeInTheDocument();
});

test("evitar hoje: a confirmação fala de hoje", async () => {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  client.setQueryData(keys.today(), today([], TODAY));
  renderWithClient(<TapButton item={item({ habit: avoid(), cell: cell({ state: "DONE" }) })} date={TODAY} />, client);
  await userEvent.click(screen.getByRole("button", { name: "Recaí" }));
  expect(await screen.findByText("Registrar uma recaída hoje?")).toBeInTheDocument();
});
