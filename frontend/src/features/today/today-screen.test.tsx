import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { nav } from "@/test/navigation";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { cell, habit, item, today, TODAY, yesNo } from "@/test/fixtures";
import type { TodayDto } from "@/api/types";
import { TodayScreen } from "@/features/today/today-screen";
import { addDays } from "@/shared/lib/dates";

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

const dated = (request: Request, progress: number | null): TodayDto => {
  const dto = today([item()], new URL(request.url).searchParams.get("date") ?? TODAY);
  return { ...dto, weekSummary: { progress, days: Array.from({ length: 7 }, (_, i) => ({ date: addDays("2026-11-15", i), progress: null })) } };
};

test("o anel do cabeçalho mostra a porcentagem da semana", async () => {
  server.use(http.get("/api/today", ({ request }) => HttpResponse.json(dated(request, 0.42))));
  renderWithClient(<TodayScreen />);
  expect(await screen.findByText("42%")).toBeInTheDocument();
  expect(screen.getAllByRole("button", { name: /^(domingo|segunda|terça|quarta|quinta|sexta|sábado), \d+: / })).toHaveLength(7);
});

test("sem progresso na semana o anel fica sem número", async () => {
  server.use(http.get("/api/today", ({ request }) => HttpResponse.json(dated(request, null))));
  renderWithClient(<TodayScreen />);
  await screen.findByText("Sexta, 20 de novembro");
  expect(screen.queryByText(/^\d+%$/)).toBeNull();
});

test("as setas pedem a semana seguinte e a anterior", async () => {
  server.use(http.get("/api/today", ({ request }) => HttpResponse.json(dated(request, 0.5))));
  const onDateChange = vi.fn();
  renderWithClient(<TodayScreen date="2026-11-17" onDateChange={onDateChange} />);
  await userEvent.click(await screen.findByRole("button", { name: "Próxima semana" }));
  expect(onDateChange).toHaveBeenLastCalledWith(addDays("2026-11-17", 7));
  await userEvent.click(screen.getByRole("button", { name: "Semana anterior" }));
  expect(onDateChange).toHaveBeenLastCalledWith(addDays("2026-11-17", -7));
});

test("com data escolhida, busca o Hoje daquele dia e marca hoje na faixa", async () => {
  const asked: (string | null)[] = [];
  server.use(
    http.get("/api/today", ({ request }) => {
      asked.push(new URL(request.url).searchParams.get("date"));
      return HttpResponse.json(dated(request, 0.5));
    }),
  );
  const onDateChange = vi.fn();
  renderWithClient(<TodayScreen date="2026-11-17" onDateChange={onDateChange} />);
  expect(await screen.findByText("Terça, 17 de novembro")).toBeInTheDocument();
  expect(asked).toContain("2026-11-17");
  expect(await screen.findByRole("button", { name: "sexta, 20: sem hábitos" })).toHaveAttribute("aria-current", "date");
  expect(screen.getByRole("button", { name: "terça, 17: sem hábitos" })).toHaveAttribute("aria-pressed", "true");
  await userEvent.click(screen.getByRole("button", { name: "segunda, 16: sem hábitos" }));
  expect(onDateChange).toHaveBeenLastCalledWith("2026-11-16");
  await userEvent.click(screen.getByRole("button", { name: "Ir para hoje" }));
  expect(onDateChange).toHaveBeenLastCalledWith(TODAY);
});

test("abrir um hábito em tela larga mantém o dia escolhido", async () => {
  server.use(http.get("/api/today", ({ request }) => HttpResponse.json(dated(request, null))));
  const original = window.matchMedia;
  window.matchMedia = ((q: string) => ({ ...original(q), matches: true })) as typeof window.matchMedia;
  try {
    renderWithClient(<TodayScreen date="2026-11-17" />);
    await userEvent.click(await screen.findByText("Água"));
    expect(nav.push).toHaveBeenCalledWith("/?dia=2026-11-17&habito=h-agua");
  } finally {
    window.matchMedia = original;
  }
});
