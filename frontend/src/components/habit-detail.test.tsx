import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { cell, habit, item, stats, today, TODAY } from "@/test/fixtures";
import type { TodayItemDto } from "@/api/types";
import { HabitDetail } from "./habit-detail";

function api(todayItem: TodayItemDto) {
  server.use(
    http.get("/api/habits/h-agua", () => HttpResponse.json(todayItem.habit)),
    http.get("/api/today", () => HttpResponse.json(today([todayItem]))),
    http.get("/api/habits/h-agua/stats", () => HttpResponse.json(stats())),
    http.get("/api/me", () => HttpResponse.json({ id: "u", email: "dev@streaks.local", timezone: "America/Sao_Paulo", weekStart: "MONDAY" })),
    http.get("/api/habits/h-agua/history", ({ request }) => {
      const from = new URL(request.url).searchParams.get("from");
      return HttpResponse.json(from === "2026-11-01" ? todayItem.week : []);
    }),
  );
}

test("cabeçalho mostra o tipo, a frequência, a categoria e a descrição", async () => {
  api(item({ habit: habit({ description: "Uma garrafa de manhã" }) }));
  renderWithClient(<HabitDetail id="h-agua" />);
  expect(await screen.findByRole("heading", { name: "Água" })).toBeInTheDocument();
  expect(screen.getByText("Quantidade")).toBeInTheDocument();
  expect(screen.getByText("Todo dia")).toBeInTheDocument();
  expect(screen.getByText("Saúde")).toBeInTheDocument();
  expect(screen.getByText("Uma garrafa de manhã")).toBeInTheDocument();
  expect(screen.getByRole("link", { name: "Editar" })).toHaveAttribute("href", "/habito/editar?id=h-agua");
  expect(await screen.findByText("47")).toBeInTheDocument();
});

test("bloco hoje desabilita + quando canIncrement é false", async () => {
  api(item({ canIncrement: false, cell: cell({ state: "DONE", value: 2000, laps: 1 }) }));
  renderWithClient(<HabitDetail id="h-agua" />);
  expect(await screen.findByText("2.000")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Somar 250 ml" })).toBeDisabled();
  expect(screen.getByRole("button", { name: "Tirar 250 ml" })).toBeEnabled();
});

test("− faz PUT com o valor menos o incremento", async () => {
  const it = item({ cell: cell({ state: "PARTIAL", value: 1000, fraction: 0.5 }) });
  api(it);
  let body: unknown;
  server.use(http.put(`/api/habits/h-agua/entries/${TODAY}`, async ({ request }) => {
    body = await request.json();
    return HttpResponse.json({ habitId: "h-agua", cell: it.cell, currentStreak: 12, canIncrement: true });
  }));
  renderWithClient(<HabitDetail id="h-agua" />);
  await userEvent.click(await screen.findByRole("button", { name: "Tirar 250 ml" }));
  await vi.waitFor(() => expect(body).toEqual({ value: 750, steps: [] }));
});

test("tocar num dia passado do calendário abre DaySheet", async () => {
  api(item());
  renderWithClient(<HabitDetail id="h-agua" />);
  await userEvent.click(await screen.findByRole("button", { name: "Água, quinta, 19: feito" }));
  expect(await screen.findByRole("heading", { name: "Água · quinta, 19" })).toBeInTheDocument();
});
