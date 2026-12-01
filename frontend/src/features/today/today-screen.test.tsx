import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { nav } from "@/test/navigation";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { cell, habit, item, today, TODAY, yesNo } from "@/test/fixtures";
import type { TodayDto } from "@/api/types";
import { TodayScreen } from "@/features/today/today-screen";

test("cabeçalho com a data da API e seção Fora de hoje", async () => {
  const later = item({ habit: habit({ id: "h-academia", name: "Academia", kind: "POSITIVE", goal: { target: 1, unit: "", increment: 1, mode: "REACH" }, schedule: { type: "TIMES_PER_WEEK", times: 3 } }), due: false });
  server.use(http.get("/api/today", () => HttpResponse.json(today([item(), item({ habit: yesNo() }), later]))));
  renderWithClient(<TodayScreen />);
  expect(await screen.findByText("Sexta, 20 de novembro")).toBeInTheDocument();
  const due = screen.getByRole("list", { name: "Hábitos de hoje" });
  expect(within(due).getAllByRole("listitem")).toHaveLength(2);
  const notDue = screen.getByRole("list", { name: "Fora de hoje" });
  expect(within(notDue).getByText("Academia")).toBeInTheDocument();
});

test("linha mostra o DayViewDto devolvido sem recalcular", async () => {
  let state: TodayDto = today([item({ currentStreak: 12, cell: cell({ state: "PARTIAL", value: 1750, fraction: 0.875 }) })]);
  server.use(
    http.get("/api/today", () => HttpResponse.json(state)),
    http.post(`/api/habits/h-agua/entries/${TODAY}/increment`, () => {
      const done = cell({ state: "DONE", value: 2000, laps: 1, fraction: 0 });
      state = today([item({ currentStreak: 13, cell: done, canIncrement: false })]);
      return HttpResponse.json({ habitId: "h-agua", cell: done, currentStreak: 13, canIncrement: false });
    }),
  );
  renderWithClient(<TodayScreen />);
  const row = await screen.findByRole("listitem");
  expect(within(row).getByLabelText("Sequência de 12 dias")).toBeInTheDocument();
  await userEvent.click(within(row).getByRole("button", { name: "Somar 250 ml em Água" }));
  expect(await within(row).findByLabelText("Sequência de 13 dias")).toBeInTheDocument();
  expect(within(row).getByText("2.000 / 2.000 ml")).toBeInTheDocument();
});

test("tocar no bloco abre o detalhe; o botão de toque não", async () => {
  let posted = false;
  server.use(
    http.get("/api/today", () => HttpResponse.json(today([item({ cell: cell({ state: "PARTIAL", value: 1750, fraction: 0.875 }) })]))),
    http.post(`/api/habits/h-agua/entries/${TODAY}/increment`, () => {
      posted = true;
      return HttpResponse.json({ habitId: "h-agua", cell: cell({ state: "DONE", value: 2000, laps: 1, fraction: 0 }), currentStreak: 13, canIncrement: false });
    }),
  );
  renderWithClient(<TodayScreen />);
  await userEvent.click(await screen.findByText("1.750 / 2.000 ml"));
  expect(nav.push).toHaveBeenCalledTimes(1);
  expect(nav.push.mock.calls[0][0]).toMatch(/^(\/habito\?id=|\/\?habito=)h-agua$/);
  nav.push.mockClear();
  await userEvent.click(screen.getByRole("button", { name: "Somar 250 ml em Água" }));
  await vi.waitFor(() => expect(posted).toBe(true));
  expect(nav.push).not.toHaveBeenCalled();
});

test("sem hábitos mostra o convite para criar", async () => {
  server.use(http.get("/api/today", () => HttpResponse.json(today([]))));
  renderWithClient(<TodayScreen />);
  expect(await screen.findByRole("link", { name: "Criar o primeiro hábito" })).toHaveAttribute("href", "/habito/novo");
});

test("tocar num dia passado da semana abre Corrigir um dia", async () => {
  server.use(http.get("/api/today", () => HttpResponse.json(today([item()]))));
  renderWithClient(<TodayScreen />);
  await userEvent.click(await screen.findByRole("button", { name: "Água, quinta, 19: feito" }));
  expect(await screen.findByRole("heading", { name: "Água · quinta, 19" })).toBeInTheDocument();
});
