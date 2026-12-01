import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { delay, http, HttpResponse } from "msw";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { QueryClient } from "@tanstack/react-query";
import { keys } from "@/api/queries";
import { cell, checklistHabit, item, TODAY, today } from "@/test/fixtures";
import type { DayViewDto, TodayItemDto } from "@/api/types";
import { StepTapButton } from "@/features/entries/step-tap-button";

const email = checklistHabit({
  id: "h-email",
  name: "Olhar e-mail",
  checklist: { steps: [{ id: "s1", title: "Manhã", time: { start: "10:00", durationMinutes: null } }, { id: "s2", title: "Noite", time: { start: "22:00", durationMinutes: null } }], required: null },
});
const view = (it: TodayItemDto): DayViewDto => ({ habitId: it.habit.id, cell: it.cell, currentStreak: it.currentStreak, canIncrement: it.canIncrement });

function putTo(date: string, bodies: unknown[], wait = 0) {
  server.use(
    http.put(`/api/habits/h-email/entries/${date}`, async ({ request }) => {
      bodies.push(await request.json());
      if (wait) await delay(wait);
      return HttpResponse.json(view(item({ habit: email })));
    }),
  );
}

test("marcar a etapa manda as etapas atuais mais ela", async () => {
  const bodies: unknown[] = [];
  putTo(TODAY, bodies);
  renderWithClient(<StepTapButton item={item({ habit: email, cell: cell({ checkedSteps: [] }) })} stepId="s1" done={false} date={TODAY} />);
  const button = screen.getByRole("button", { name: "Marcar Olhar e-mail · Manhã como feito" });
  expect(button).toHaveAttribute("data-tone", "tinted");
  await userEvent.click(button);
  await vi.waitFor(() => expect(bodies).toEqual([{ value: 0, steps: ["s1"] }]));
});

test("as etapas atuais vêm do cache do Hoje, não da linha desenhada", async () => {
  const bodies: unknown[] = [];
  putTo(TODAY, bodies);
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  // A outra linha já marcou a Noite: o cache tem s2, a linha ainda foi desenhada com [].
  client.setQueryData(keys.today(), today([item({ habit: email, cell: cell({ state: "PARTIAL", fraction: 0.5, checkedSteps: ["s2"] }) })]));
  renderWithClient(<StepTapButton item={item({ habit: email })} stepId="s1" done={false} date={TODAY} />, client);
  await userEvent.click(screen.getByRole("button", { name: "Marcar Olhar e-mail · Manhã como feito" }));
  await vi.waitFor(() => expect(bodies).toEqual([{ value: 0, steps: ["s2", "s1"] }]));
});

test("desmarcar a etapa manda as etapas atuais menos ela", async () => {
  const bodies: unknown[] = [];
  putTo(TODAY, bodies);
  renderWithClient(<StepTapButton item={item({ habit: email, cell: cell({ state: "DONE", checkedSteps: ["s1", "s2"] }) })} stepId="s1" done date={TODAY} />);
  const button = screen.getByRole("button", { name: "Desmarcar Olhar e-mail · Manhã" });
  expect(button).toHaveAttribute("data-tone", "filled");
  await userEvent.click(button);
  await vi.waitFor(() => expect(bodies).toEqual([{ value: 0, steps: ["s2"] }]));
});

test("etapas que saíram do checklist não vão no PUT", async () => {
  const bodies: unknown[] = [];
  putTo(TODAY, bodies);
  renderWithClient(<StepTapButton item={item({ habit: email, cell: cell({ state: "PARTIAL", checkedSteps: ["apagada", "s2"] }) })} stepId="s1" done={false} date={TODAY} />);
  await userEvent.click(screen.getByRole("button", { name: "Marcar Olhar e-mail · Manhã como feito" }));
  await vi.waitFor(() => expect(bodies).toEqual([{ value: 0, steps: ["s2", "s1"] }]));
});

test("enquanto envia, um segundo toque é ignorado", async () => {
  const bodies: unknown[] = [];
  putTo(TODAY, bodies, 80);
  renderWithClient(<StepTapButton item={item({ habit: email })} stepId="s1" done={false} date={TODAY} />);
  const button = screen.getByRole("button", { name: "Marcar Olhar e-mail · Manhã como feito" });
  await userEvent.click(button);
  await userEvent.click(button);
  expect(button).toHaveAttribute("aria-busy", "true");
  await vi.waitFor(() => expect(button).toHaveAttribute("aria-busy", "false"));
  expect(bodies).toHaveLength(1);
});

test("num dia passado, o PUT vai para aquele dia", async () => {
  const bodies: unknown[] = [];
  putTo("2026-11-17", bodies);
  renderWithClient(<StepTapButton item={item({ habit: email, cell: cell({ date: "2026-11-17" }) })} stepId="s2" done={false} date="2026-11-17" />);
  await userEvent.click(screen.getByRole("button", { name: "Marcar Olhar e-mail · Noite como feito" }));
  await vi.waitFor(() => expect(bodies).toEqual([{ value: 0, steps: ["s2"] }]));
});

test("desabilitado não envia", () => {
  renderWithClient(<StepTapButton item={item({ habit: email })} stepId="s1" done={false} date={TODAY} disabled />);
  expect(screen.getByRole("button", { name: "Marcar Olhar e-mail · Manhã como feito" })).toBeDisabled();
});
