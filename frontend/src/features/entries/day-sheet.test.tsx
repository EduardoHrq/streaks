import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { cell, checklistHabit, habit, yesNo } from "@/test/fixtures";
import type { DayCellDto, HabitDto } from "@/api/types";
import { DaySheet } from "@/features/entries/day-sheet";

const YESTERDAY = "2026-11-19";
const url = (h: HabitDto) => `/api/habits/${h.id}/entries/${YESTERDAY}`;
const ok = (h: HabitDto, c: DayCellDto) => HttpResponse.json({ habitId: h.id, cell: c, currentStreak: 3, canIncrement: true });

function open(h: HabitDto, c: DayCellDto, onOpenChange = vi.fn()) {
  renderWithClient(<DaySheet habit={h} cell={c} open onOpenChange={onOpenChange} />);
  return onOpenChange;
}

test("título com o dia por extenso", () => {
  open(yesNo(), cell({ date: YESTERDAY, state: "MISSED" }));
  expect(screen.getByRole("heading", { name: "Ler 20 minutos · quinta, 19" })).toBeInTheDocument();
});

test("checklist abre com as etapas do dia marcadas e salva a lista", async () => {
  const h = checklistHabit();
  const c = cell({ date: YESTERDAY, state: "PARTIAL", fraction: 0.5, checkedSteps: ["s2"] });
  let body: unknown;
  server.use(http.put(url(h), async ({ request }) => { body = await request.json(); return ok(h, c); }));
  const onOpenChange = open(h, c);
  expect(screen.getByRole("checkbox", { name: "Correr" })).toHaveAttribute("aria-checked", "true");
  expect(screen.getByRole("checkbox", { name: "Alongar" })).toHaveAttribute("aria-checked", "false");
  await userEvent.click(screen.getByRole("checkbox", { name: "Alongar" }));
  await userEvent.click(screen.getByRole("button", { name: "Salvar" }));
  await vi.waitFor(() => expect(body).toEqual({ value: 0, steps: ["s1", "s2"] }));
  await vi.waitFor(() => expect(onOpenChange).toHaveBeenCalledWith(false));
});

test("quantidade salva o valor digitado", async () => {
  const h = habit();
  const c = cell({ date: YESTERDAY, state: "PARTIAL", value: 1000, fraction: 0.5 });
  let body: unknown;
  server.use(http.put(url(h), async ({ request }) => { body = await request.json(); return ok(h, c); }));
  open(h, c);
  const input = screen.getByLabelText("Valor do dia (ml)");
  expect(input).toHaveValue(1000);
  await userEvent.clear(input);
  await userEvent.type(input, "1500");
  await userEvent.click(screen.getByRole("button", { name: "Salvar" }));
  await vi.waitFor(() => expect(body).toEqual({ value: 1500, steps: [] }));
});

test("sim-não: limpar o dia faz DELETE", async () => {
  const h = yesNo();
  let deleted = false;
  server.use(http.delete(url(h), () => { deleted = true; return ok(h, cell({ date: YESTERDAY, state: "MISSED" })); }));
  open(h, cell({ date: YESTERDAY, state: "DONE", value: 1 }));
  await userEvent.click(screen.getByRole("button", { name: "Limpar o dia" }));
  await vi.waitFor(() => expect(deleted).toBe(true));
});

test("erro entry.limitReached aparece em pt-BR no painel", async () => {
  const h = habit();
  server.use(http.put(url(h), () => HttpResponse.json({ error: "invalid", code: "entry.limitReached", field: "value", message: "x" }, { status: 422 })));
  open(h, cell({ date: YESTERDAY, state: "PARTIAL", value: 1000, fraction: 0.5 }));
  const input = screen.getByLabelText("Valor do dia (ml)");
  await userEvent.clear(input);
  await userEvent.type(input, "5000");
  await userEvent.click(screen.getByRole("button", { name: "Salvar" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("Você já chegou à meta ou ao limite deste dia.");
});

test("dia futuro não abre", () => {
  open(yesNo(), cell({ date: "2026-11-21", state: "FUTURE" }));
  expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
});
