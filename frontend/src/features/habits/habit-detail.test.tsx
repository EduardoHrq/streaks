import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { cell, habit, item, stats, today, TODAY } from "@/test/fixtures";
import type { TodayItemDto } from "@/api/types";
import { HabitDetail } from "@/features/habits/habit-detail";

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

test("cabeçalho mostra os horários numa etiqueta", async () => {
  api(item({ habit: habit({ times: [{ start: "10:00", durationMinutes: null }, { start: "22:00", durationMinutes: 30 }] }) }));
  renderWithClient(<HabitDetail id="h-agua" />);
  expect(await screen.findByText("10:00 · 22:00")).toBeInTheDocument();
});

test("hábito sem o campo times (backend antigo) abre sem quebrar", async () => {
  const old: Partial<ReturnType<typeof habit>> = habit();
  delete old.times;
  api(item({ habit: old as ReturnType<typeof habit> }));
  renderWithClient(<HabitDetail id="h-agua" />);
  expect(await screen.findByRole("heading", { name: "Água" })).toBeInTheDocument();
  expect(screen.getByText("Todo dia")).toBeInTheDocument();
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

test("− com incremento decimal manda número limpo e não passa de zero", async () => {
  const h = habit({ goal: { target: 5, unit: "km", increment: 0.1, mode: "REACH" } });
  const it = item({ habit: h, cell: cell({ state: "PARTIAL", value: 0.3, fraction: 0.06 }) });
  api(it);
  const bodies: unknown[] = [];
  server.use(http.put(`/api/habits/h-agua/entries/${TODAY}`, async ({ request }) => {
    bodies.push(await request.json());
    return HttpResponse.json({ habitId: "h-agua", cell: it.cell, currentStreak: 12, canIncrement: true });
  }));
  renderWithClient(<HabitDetail id="h-agua" />);
  await userEvent.click(await screen.findByRole("button", { name: "Tirar 0,1 km" }));
  await vi.waitFor(() => expect(bodies).toEqual([{ value: 0.2, steps: [] }]));
});

test("− com valor menor que o incremento manda zero", async () => {
  const h = habit({ goal: { target: 5, unit: "km", increment: 1, mode: "REACH" } });
  const it = item({ habit: h, cell: cell({ state: "PARTIAL", value: 0.5, fraction: 0.1 }) });
  api(it);
  let body: unknown;
  server.use(http.put(`/api/habits/h-agua/entries/${TODAY}`, async ({ request }) => {
    body = await request.json();
    return HttpResponse.json({ habitId: "h-agua", cell: it.cell, currentStreak: 12, canIncrement: true });
  }));
  renderWithClient(<HabitDetail id="h-agua" />);
  await userEvent.click(await screen.findByRole("button", { name: "Tirar 1 km" }));
  await vi.waitFor(() => expect(body).toEqual({ value: 0, steps: [] }));
});

test("falha de rede no detalhe não diz que o hábito foi excluído", async () => {
  api(item());
  server.use(http.get("/api/habits/h-agua", () => HttpResponse.error()));
  renderWithClient(<HabitDetail id="h-agua" />);
  expect(await screen.findByText("Não foi possível carregar. Verifique a conexão e tente de novo.")).toBeInTheDocument();
  expect(screen.queryByText(/excluído/)).not.toBeInTheDocument();
});

test("404 no detalhe diz que não encontrou", async () => {
  api(item());
  server.use(http.get("/api/habits/h-agua", () => HttpResponse.json({ error: "not_found", code: "notFound", message: "x" }, { status: 404 })));
  renderWithClient(<HabitDetail id="h-agua" />);
  expect(await screen.findByText("Não encontrado. Ele pode ter sido excluído.")).toBeInTheDocument();
});

test("nome com HTML aparece como texto, sem virar elemento", async () => {
  const name = '<img src=x onerror="window.__xss=1">';
  api(item({ habit: habit({ name, description: "<script>window.__xss=1</script>" }) }));
  const { container } = renderWithClient(<HabitDetail id="h-agua" />);
  expect(await screen.findByRole("heading", { name })).toBeInTheDocument();
  expect(container.querySelector("img, script")).toBeNull();
  expect((window as { __xss?: number }).__xss).toBeUndefined();
});

test("id vindo da URL não escapa do caminho do hábito (../ chega como um id só)", async () => {
  const asked: string[] = [];
  server.use(
    http.get("/api/habits/:id", ({ params }) => {
      asked.push(String(params.id));
      return HttpResponse.json({ error: "not_found", code: "notFound", field: null, message: "habit not found" }, { status: 404 });
    }),
    http.get("/api/today", () => HttpResponse.json(today([item()]))),
    http.get("/api/me", () => HttpResponse.json({ id: "u", email: "dev@streaks.local", timezone: "America/Sao_Paulo", weekStart: "MONDAY" })),
  );
  renderWithClient(<HabitDetail id="../today" />);
  await vi.waitFor(() => expect(asked).toContain("../today"));
});
