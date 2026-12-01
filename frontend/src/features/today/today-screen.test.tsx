import { QueryClientProvider } from "@tanstack/react-query";
import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { delay, http, HttpResponse } from "msw";
import { nav } from "@/test/navigation";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { avoid, cell, checklistHabit, habit, item, today, TODAY, yesNo } from "@/test/fixtures";
import type { AgendaRowDto, TodayDto } from "@/api/types";
import { TodayScreen } from "@/features/today/today-screen";
import { addDays } from "@/shared/lib/dates";

const row = (habitId: string, over: Partial<AgendaRowDto> = {}): AgendaRowDto => ({
  habitId, stepId: null, start: null, durationMinutes: null, end: null, stepDone: null, ...over,
});
const academia = item({ habit: habit({ id: "h-academia", name: "Academia", kind: "POSITIVE", goal: { target: 1, unit: "", increment: 1, mode: "REACH" }, schedule: { type: "TIMES_PER_WEEK", times: 3 } }), due: false });
const ler = item({ habit: yesNo({ times: [{ start: "10:00", durationMinutes: 30 }, { start: "22:00", durationMinutes: null }] }) });
const email = item({
  habit: checklistHabit({
    id: "h-email",
    name: "Olhar e-mail",
    checklist: { steps: [{ id: "s1", title: "Manhã", time: { start: "10:00", durationMinutes: null } }, { id: "s2", title: "Noite", time: { start: "22:00", durationMinutes: null } }], required: null },
  }),
  cell: cell({ state: "PARTIAL", fraction: 0.5, checkedSteps: ["s1"] }),
});
const fumar = item({ habit: avoid() });

/** A agenda como a API manda: a ordem das seções e das linhas é dela. */
function agenda(date = TODAY, lerDone = false): TodayDto {
  const lerItem = lerDone ? { ...ler, cell: cell({ date, state: "DONE", value: 1, laps: 1 }) } : { ...ler, cell: { ...ler.cell, date } };
  return {
    ...today([item(), lerItem, email, fumar, academia], date),
    sections: [
      { kind: "ANYTIME", start: null, rows: [row("h-agua"), row("h-fumar")] },
      { kind: "TIMED", start: "10:00", rows: [row("h-ler", { start: "10:00", durationMinutes: 30, end: "10:30" }), row("h-email", { stepId: "s1", start: "10:00", stepDone: true })] },
      { kind: "TIMED", start: "22:00", rows: [row("h-ler", { start: "22:00" }), row("h-email", { stepId: "s2", start: "22:00", stepDone: false })] },
      { kind: "OFF_DAY", start: null, rows: [row("h-academia")] },
    ],
  };
}

test("seções na ordem que a API mandou", async () => {
  server.use(http.get("/api/today", () => HttpResponse.json(agenda())));
  renderWithClient(<TodayScreen />);
  expect(await screen.findByRole("heading", { level: 1, name: "Hoje" })).toBeInTheDocument();
  expect(screen.getAllByRole("heading", { level: 2 }).map((h) => h.textContent)).toEqual(["A qualquer momento", "10:00", "22:00"]);
  const off = screen.getByText("Fora do dia").closest("details");
  expect(off).not.toBeNull();
  expect(off).not.toHaveAttribute("open");
  expect(within(off as HTMLElement).getByText("Academia")).toBeInTheDocument();

  const morning = screen.getByRole("list", { name: "10:00" });
  expect(within(morning).getByText("até 10:30 · 30 min")).toBeInTheDocument();
  expect(within(morning).getByText("Olhar e-mail · Manhã")).toBeInTheDocument();
  expect(within(morning).getByText("1 de 2 etapas")).toBeInTheDocument();
  expect(within(morning).getByRole("button", { name: "Desmarcar Olhar e-mail · Manhã" })).toHaveAttribute("data-tone", "filled");
  const night = screen.getByRole("list", { name: "22:00" });
  expect(within(night).getByRole("button", { name: "Marcar Olhar e-mail · Noite como feito" })).toHaveAttribute("data-tone", "tinted");
  expect(within(night).queryByText(/^até /)).toBeNull();
});

test("hábito com dois horários aparece nas duas seções com o mesmo estado", async () => {
  let state = agenda();
  let body: unknown;
  server.use(
    http.get("/api/today", () => HttpResponse.json(state)),
    http.put(`/api/habits/h-ler/entries/${TODAY}`, async ({ request }) => {
      body = await request.json();
      state = agenda(TODAY, true);
      return HttpResponse.json({ habitId: "h-ler", cell: cell({ state: "DONE", value: 1, laps: 1 }), currentStreak: 13, canIncrement: false });
    }),
  );
  renderWithClient(<TodayScreen />);
  const morning = await screen.findByRole("list", { name: "10:00" });
  const night = screen.getByRole("list", { name: "22:00" });
  await userEvent.click(within(night).getByRole("button", { name: "Marcar Ler 20 minutos como feito" }));
  await vi.waitFor(() => expect(body).toEqual({ value: 1, steps: [] }));
  expect(await within(morning).findByRole("button", { name: "Desmarcar Ler 20 minutos" })).toBeInTheDocument();
  expect(within(night).getByRole("button", { name: "Desmarcar Ler 20 minutos" })).toBeInTheDocument();
});

test("toques rápidos em duas etapas do mesmo checklist não perdem o primeiro", async () => {
  const bodies: unknown[] = [];
  server.use(
    http.get("/api/today", () => HttpResponse.json(agenda())),
    http.put(`/api/habits/h-email/entries/${TODAY}`, async ({ request }) => {
      const body = (await request.json()) as { steps: string[] };
      bodies.push(body);
      await delay(80);
      return HttpResponse.json({ habitId: "h-email", cell: cell({ state: "PARTIAL", fraction: 0.5, checkedSteps: body.steps }), currentStreak: 12, canIncrement: false });
    }),
  );
  renderWithClient(<TodayScreen />);
  const morning = await screen.findByRole("list", { name: "10:00" });
  const night = screen.getByRole("list", { name: "22:00" });
  await userEvent.click(within(morning).getByRole("button", { name: "Desmarcar Olhar e-mail · Manhã" }));
  await userEvent.click(within(night).getByRole("button", { name: "Marcar Olhar e-mail · Noite como feito" }));
  await delay(200);
  expect(bodies[0]).toEqual({ value: 0, steps: [] });
  // O segundo toque, se passar, parte do que o primeiro deixou.
  for (const body of bodies.slice(1)) expect(body).toEqual({ value: 0, steps: ["s2"] });
  expect(bodies.length).toBeLessThanOrEqual(2);
});

test("a etapa mostra a resposta da API logo depois do PUT, antes de recarregar", async () => {
  let gets = 0;
  server.use(
    http.get("/api/today", async () => {
      if (gets++ > 0) await delay(3000);
      return HttpResponse.json(agenda());
    }),
    http.put(`/api/habits/h-email/entries/${TODAY}`, () =>
      HttpResponse.json({ habitId: "h-email", cell: cell({ state: "DONE", fraction: 1, checkedSteps: ["s1", "s2"] }), currentStreak: 12, canIncrement: false })),
  );
  renderWithClient(<TodayScreen />);
  const night = await screen.findByRole("list", { name: "22:00" });
  await userEvent.click(within(night).getByRole("button", { name: "Marcar Olhar e-mail · Noite como feito" }));
  expect(await within(night).findByRole("button", { name: "Desmarcar Olhar e-mail · Noite" })).toHaveAttribute("data-tone", "filled");
});

test("dia escolhido antes de saber qual é hoje: botões desabilitados", async () => {
  server.use(
    http.get("/api/today", async ({ request }) => {
      const date = new URL(request.url).searchParams.get("date");
      if (!date) await delay(3000);
      return HttpResponse.json(agenda(date ?? TODAY));
    }),
  );
  renderWithClient(<TodayScreen date={addDays(TODAY, 1)} />);
  expect(await screen.findByRole("button", { name: "Somar 250 ml em Água" })).toBeDisabled();
});

test("dia futuro desabilita os botões", async () => {
  const future = addDays(TODAY, 1);
  server.use(http.get("/api/today", ({ request }) => HttpResponse.json(agenda(new URL(request.url).searchParams.get("date") ?? TODAY))));
  renderWithClient(<TodayScreen date={future} />);
  expect(await screen.findByRole("heading", { level: 1, name: "Sábado, 21 de novembro" })).toBeInTheDocument();
  // Espera o "hoje" da API chegar (o botão Ir para hoje depende dele).
  await screen.findByRole("button", { name: "Ir para hoje" });
  for (const name of ["Somar 250 ml em Água", "Recaí", "Desmarcar Olhar e-mail · Manhã", "Marcar Olhar e-mail · Noite como feito", "Marcar Academia como feito"]) {
    for (const button of screen.getAllByRole("button", { name, hidden: true })) expect(button).toBeDisabled();
  }
  for (const button of screen.getAllByRole("button", { name: "Marcar Ler 20 minutos como feito" })) expect(button).toBeDisabled();
});

test("num dia passado, o botão age naquele dia", async () => {
  const past = "2026-11-17";
  let body: unknown;
  server.use(
    http.get("/api/today", ({ request }) => HttpResponse.json(agenda(new URL(request.url).searchParams.get("date") ?? TODAY))),
    http.put(`/api/habits/h-ler/entries/${past}`, async ({ request }) => {
      body = await request.json();
      return HttpResponse.json({ habitId: "h-ler", cell: cell({ date: past, state: "DONE", value: 1, laps: 1 }), currentStreak: 12, canIncrement: false });
    }),
  );
  renderWithClient(<TodayScreen date={past} />);
  const morning = await screen.findByRole("list", { name: "10:00" });
  await screen.findByRole("button", { name: "Ir para hoje" });
  await userEvent.click(within(morning).getByRole("button", { name: "Marcar Ler 20 minutos como feito" }));
  await vi.waitFor(() => expect(body).toEqual({ value: 1, steps: [] }));
});

test("trocando de dia, cabeçalho e faixa ficam e as linhas esperam", async () => {
  server.use(
    http.get("/api/today", async ({ request }) => {
      const date = new URL(request.url).searchParams.get("date");
      if (date === "2026-11-16") await delay(100);
      return HttpResponse.json(dated(request, 0.5));
    }),
  );
  const { client, rerender } = renderWithClient(<TodayScreen date="2026-11-17" />);
  expect(await screen.findByRole("heading", { level: 1, name: "Terça, 17 de novembro" })).toBeInTheDocument();
  rerender(
    <QueryClientProvider client={client}>
      <TodayScreen date="2026-11-16" />
    </QueryClientProvider>,
  );
  expect(screen.getByRole("heading", { level: 1, name: "Segunda, 16 de novembro" })).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Próxima semana" })).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "segunda, 16: sem hábitos" })).toHaveAttribute("aria-pressed", "true");
  const busy = screen.getByRole("region", { name: "Agenda do dia" });
  expect(busy).toHaveAttribute("aria-busy", "true");
  expect(within(busy).getByRole("button", { name: "Somar 250 ml em Água" })).toBeDisabled();
  await vi.waitFor(() => expect(screen.getByRole("region", { name: "Agenda do dia" })).toHaveAttribute("aria-busy", "false"));
  expect(screen.getByRole("button", { name: "Somar 250 ml em Água" })).toBeEnabled();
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
  expect(screen.getByRole("heading", { level: 1, name: "Hoje" })).toBeInTheDocument();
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
  expect(await screen.findByRole("heading", { level: 1, name: "Terça, 17 de novembro" })).toBeInTheDocument();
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

test("Hoje no formato antigo (sem seções nem semana) vira erro de carga, sem quebrar a tela", async () => {
  // Um backend antigo no meio do deploy, ou o Hoje guardado pelo service worker antes dele.
  server.use(http.get("/api/today", () => HttpResponse.json({ date: TODAY, items: [item()] })));
  renderWithClient(<TodayScreen />);
  expect(await screen.findByText("Não foi possível carregar o Hoje.")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Tentar de novo" })).toBeInTheDocument();
});

test("dia escolhido que não carrega mantém cabeçalho, faixa e Ir para hoje, com o erro embaixo", async () => {
  let fail = true;
  server.use(
    http.get("/api/today", ({ request }) => {
      if (new URL(request.url).searchParams.get("date") && fail) return HttpResponse.error();
      return HttpResponse.json(dated(request, 0.5));
    }),
  );
  const onDateChange = vi.fn();
  renderWithClient(<TodayScreen date="2026-11-17" onDateChange={onDateChange} />);
  expect(await screen.findByText("Não foi possível carregar o Hoje.")).toBeInTheDocument();
  expect(screen.getByRole("heading", { level: 1, name: "Terça, 17 de novembro" })).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Próxima semana" })).toBeInTheDocument();
  expect(await screen.findByRole("button", { name: "terça, 17: sem hábitos" })).toHaveAttribute("aria-pressed", "true");
  await userEvent.click(screen.getByRole("button", { name: "Ir para hoje" }));
  expect(onDateChange).toHaveBeenLastCalledWith(TODAY);

  fail = false;
  await userEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));
  expect(await screen.findByRole("button", { name: "Somar 250 ml em Água" })).toBeInTheDocument();
  expect(screen.queryByText("Não foi possível carregar o Hoje.")).toBeNull();
});

test("recaída num dia passado não diz que foi hoje", async () => {
  const past = "2026-11-17";
  server.use(
    http.get("/api/today", ({ request }) => {
      const date = new URL(request.url).searchParams.get("date") ?? TODAY;
      return HttpResponse.json(today([item({ habit: avoid(), currentStreak: 0, cell: cell({ date, state: "RELAPSE" }) })], date));
    }),
  );
  renderWithClient(<TodayScreen date={past} />);
  await screen.findByRole("button", { name: "Ir para hoje" });
  expect(await screen.findByText("Recaída registrada neste dia")).toBeInTheDocument();
  expect(screen.queryByText("Recaída registrada hoje")).toBeNull();
});
