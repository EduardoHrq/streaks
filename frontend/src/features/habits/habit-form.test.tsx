import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { habit, yesNo } from "@/test/fixtures";
import { HabitForm } from "@/features/habits/habit-form";

test("trocar tipo mostra só os campos do tipo", async () => {
  renderWithClient(<HabitForm onDone={vi.fn()} />);
  expect(screen.getByLabelText("Meta por dia")).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: /Checklist/ }));
  expect(screen.queryByLabelText("Meta por dia")).not.toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Adicionar etapa" })).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: /Evitar/ }));
  expect(screen.getByText(/Cada dia sem recaída conta sozinho/)).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: /No máximo/ }));
  expect(screen.getByLabelText("Limite por dia")).toBeInTheDocument();
});

test("criar manda o pedido e devolve o hábito salvo", async () => {
  let body: unknown;
  server.use(http.post("/api/habits", async ({ request }) => { body = await request.json(); return HttpResponse.json(habit(), { status: 201 }); }));
  const onDone = vi.fn();
  renderWithClient(<HabitForm onDone={onDone} />);
  await userEvent.type(screen.getByLabelText("Nome"), "Água");
  await userEvent.type(screen.getByLabelText("Meta por dia"), "2000");
  await userEvent.type(screen.getByLabelText("Unidade"), "ml");
  await userEvent.clear(screen.getByLabelText("Cada toque soma"));
  await userEvent.type(screen.getByLabelText("Cada toque soma"), "250");
  await userEvent.click(screen.getByRole("button", { name: "Criar hábito" }));
  await vi.waitFor(() => expect(onDone).toHaveBeenCalledWith(habit()));
  expect(body).toMatchObject({ name: "Água", kind: "QUANTITATIVE", goal: { target: 2000, unit: "ml", increment: 250, mode: "REACH" } });
});

test("422 goal.target mostra a mensagem em pt-BR embaixo da meta", async () => {
  server.use(http.post("/api/habits", () => HttpResponse.json({ error: "invalid", code: "goal.target.positive", field: "goal.target", message: "x" }, { status: 422 })));
  renderWithClient(<HabitForm onDone={vi.fn()} />);
  await userEvent.type(screen.getByLabelText("Nome"), "Água");
  await userEvent.type(screen.getByLabelText("Meta por dia"), "0");
  await userEvent.click(screen.getByRole("button", { name: "Criar hábito" }));
  expect(await screen.findByText("A meta precisa ser maior que zero.")).toBeInTheDocument();
  expect(screen.getByLabelText("Meta por dia")).toHaveAccessibleDescription("A meta precisa ser maior que zero.");
});

test("409 mostra o aviso de conflito", async () => {
  server.use(http.patch("/api/habits/h-agua", () => HttpResponse.json({ error: "conflict", code: "habit.versionConflict", message: "x" }, { status: 409 })));
  renderWithClient(<HabitForm habit={habit()} onDone={vi.fn()} />);
  await userEvent.click(screen.getByRole("button", { name: "Salvar" }));
  expect(await screen.findByText("Este hábito mudou em outro aparelho. Recarregue para ver a versão atual.")).toBeInTheDocument();
});

test("excluir pede confirmação", async () => {
  let deleted = false;
  server.use(http.delete("/api/habits/h-agua", () => { deleted = true; return new HttpResponse(null, { status: 204 }); }));
  const onDeleted = vi.fn();
  renderWithClient(<HabitForm habit={habit()} onDone={vi.fn()} onDeleted={onDeleted} />);
  await userEvent.click(screen.getByRole("button", { name: "Excluir hábito" }));
  expect(await screen.findByText("Os registros dele também serão apagados.")).toBeInTheDocument();
  expect(deleted).toBe(false);
  await userEvent.click(screen.getByRole("button", { name: "Excluir" }));
  await vi.waitFor(() => expect(onDeleted).toHaveBeenCalled());
  expect(deleted).toBe(true);
});

test("checklist começa exigindo todas as etapas e acompanha as novas", async () => {
  renderWithClient(<HabitForm onDone={vi.fn()} />);
  await userEvent.click(screen.getByRole("button", { name: /Checklist/ }));
  await userEvent.click(screen.getByRole("button", { name: "Adicionar etapa" }));
  await userEvent.click(screen.getByRole("button", { name: "Adicionar etapa" }));
  expect(screen.getByText("3 de 3")).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Menos etapas exigidas" }));
  await userEvent.click(screen.getByRole("button", { name: "Adicionar etapa" }));
  expect(screen.getByText("2 de 4")).toBeInTheDocument();
});

test("amostras de cor têm alvo de toque de 44×44 px", () => {
  renderWithClient(<HabitForm onDone={vi.fn()} />);
  for (const name of ["azul", "vermelho"]) {
    expect(screen.getByRole("button", { name: `Cor ${name}` })).toHaveClass("size-11");
  }
});

test("horário num Sim/não vai no pedido", async () => {
  let body: unknown;
  server.use(http.post("/api/habits", async ({ request }) => { body = await request.json(); return HttpResponse.json(yesNo(), { status: 201 }); }));
  const onDone = vi.fn();
  renderWithClient(<HabitForm onDone={onDone} />);
  await userEvent.click(screen.getByRole("button", { name: /Sim\/não/ }));
  await userEvent.type(screen.getByLabelText("Nome"), "Ler");
  expect(screen.getByText("A qualquer momento")).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Adicionar horário" }));
  await userEvent.type(screen.getByLabelText("Horário 1"), "10:00");
  await userEvent.click(screen.getByRole("button", { name: "Criar hábito" }));
  await vi.waitFor(() => expect(onDone).toHaveBeenCalled());
  expect(body).toMatchObject({ kind: "POSITIVE", times: [{ start: "10:00", durationMinutes: null }] });
});

test("dois horários num Sim/não mostram a dica do checklist", async () => {
  renderWithClient(<HabitForm habit={yesNo({ times: [{ start: "10:00", durationMinutes: null }] })} onDone={vi.fn()} />);
  const hint = "Para marcar cada horário separado, use Checklist e dê um horário a cada etapa.";
  expect(screen.queryByText(hint)).not.toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Adicionar horário" }));
  expect(screen.getByText(hint)).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Remover horário 2" }));
  expect(screen.queryByText(hint)).not.toBeInTheDocument();
});

test("no checklist a seção Horários some e cada etapa ganha um horário", async () => {
  renderWithClient(<HabitForm onDone={vi.fn()} />);
  expect(screen.getByRole("group", { name: "Horários" })).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: /Checklist/ }));
  expect(screen.queryByRole("group", { name: "Horários" })).not.toBeInTheDocument();
  expect(screen.getByLabelText("Horário da etapa 1")).toBeInTheDocument();
  await userEvent.click(screen.getByRole("button", { name: "Adicionar etapa" }));
  expect(screen.getByLabelText("Horário da etapa 2")).toBeInTheDocument();
});

test("422 times[0].start mostra a mensagem sob o primeiro horário", async () => {
  server.use(http.patch("/api/habits/h-ler", () => HttpResponse.json({ error: "invalid", code: "request.timeFormat", field: "times[0].start", message: "x" }, { status: 422 })));
  renderWithClient(<HabitForm habit={yesNo({ times: [{ start: "10:00", durationMinutes: null }] })} onDone={vi.fn()} />);
  await userEvent.click(screen.getByRole("button", { name: "Salvar" }));
  expect(await screen.findByText("Horário inválido.")).toBeInTheDocument();
  expect(screen.getByLabelText("Horário 1")).toHaveAccessibleDescription("Horário inválido.");
});
