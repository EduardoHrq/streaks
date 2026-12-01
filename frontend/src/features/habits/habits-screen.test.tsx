import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { nav } from "@/test/navigation";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { avoid, habit, yesNo } from "@/test/fixtures";
import { HabitsScreen } from "@/features/habits/habits-screen";

const list = [habit({ sortOrder: 0 }), yesNo({ sortOrder: 1, schedule: { type: "WEEKDAYS", weekdays: ["MONDAY", "FRIDAY"] } }), avoid({ sortOrder: 2 })];

test("lista todos os hábitos com tipo e frequência", async () => {
  server.use(http.get("/api/habits", () => HttpResponse.json(list)));
  renderWithClient(<HabitsScreen />);
  const rows = await screen.findAllByRole("listitem");
  expect(rows).toHaveLength(3);
  expect(within(rows[1]).getByText("Sim/não")).toBeInTheDocument();
  expect(within(rows[1]).getByText("Seg e sex")).toBeInTheDocument();
  expect(within(rows[0]).getByRole("link", { name: "Água" })).toHaveAttribute("href", "/habito?id=h-agua");
});

test("os horários aparecem ao lado da frequência", async () => {
  server.use(http.get("/api/habits", () => HttpResponse.json([yesNo({ times: [{ start: "07:00", durationMinutes: null }, { start: "21:30", durationMinutes: null }] })])));
  renderWithClient(<HabitsScreen />);
  const [row] = await screen.findAllByRole("listitem");
  expect(within(row).getByText("07:00 · 21:30")).toBeInTheDocument();
});

test("hábito sem o campo times (backend antigo) aparece sem quebrar", async () => {
  const old: Partial<ReturnType<typeof yesNo>> = yesNo();
  delete old.times;
  server.use(http.get("/api/habits", () => HttpResponse.json([old])));
  renderWithClient(<HabitsScreen />);
  const [row] = await screen.findAllByRole("listitem");
  expect(within(row).getByText("Sim/não")).toBeInTheDocument();
});

test("reordenar manda PUT order com a nova ordem", async () => {
  let body: unknown;
  server.use(
    http.get("/api/habits", () => HttpResponse.json(list)),
    http.put("/api/habits/order", async ({ request }) => { body = await request.json(); return new HttpResponse(null, { status: 204 }); }),
  );
  renderWithClient(<HabitsScreen />);
  await userEvent.click(await screen.findByRole("button", { name: "Mover Não fumar para cima" }));
  await vi.waitFor(() => expect(body).toEqual({ ids: ["h-agua", "h-fumar", "h-ler"] }));
  expect(screen.getAllByRole("listitem").map((r) => within(r).getByRole("link").textContent)).toEqual(["Água", "Não fumar", "Ler 20 minutos"]);
  expect(screen.getByRole("button", { name: "Mover Água para cima" })).toBeDisabled();
});

test("tocar no bloco abre o detalhe; mover não", async () => {
  server.use(http.get("/api/habits", () => HttpResponse.json(list)));
  renderWithClient(<HabitsScreen />);
  const rows = await screen.findAllByRole("listitem");
  await userEvent.click(within(rows[1]).getByText("Seg e sex"));
  expect(nav.push).toHaveBeenCalledWith(`/habito?id=${list[1].id}`);
  nav.push.mockClear();
  await userEvent.click(within(rows[0]).getByRole("button", { name: "Mover Água para baixo" }));
  expect(nav.push).not.toHaveBeenCalled();
});

test("botões de mover têm alvo de toque de 44 px", async () => {
  server.use(http.get("/api/habits", () => HttpResponse.json(list)));
  renderWithClient(<HabitsScreen />);
  expect(await screen.findByRole("button", { name: "Mover Água para baixo" })).toHaveClass("size-11");
  expect(screen.getByRole("button", { name: "Mover Água para cima" })).toHaveClass("size-11");
});
