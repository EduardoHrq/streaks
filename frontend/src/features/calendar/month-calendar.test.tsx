import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { cell, habit } from "@/test/fixtures";
import { MonthCalendar } from "@/features/calendar/month-calendar";

const cells = [
  cell({ date: "2026-11-02", state: "DONE", laps: 1, fraction: 0.25, value: 2500 }),
  cell({ date: "2026-11-03", state: "PARTIAL", fraction: 0.6, value: 1200 }),
  cell({ date: "2026-11-04", state: "PARTIAL", fraction: 0.3, value: 600 }),
];

function setup(ym: string, onMonthChange = vi.fn(), onDayClick = vi.fn()) {
  render(
    <MonthCalendar habit={habit()} ym={ym} cells={cells} weekStart="MONDAY" startedAt="2026-10-15" today="2026-11-20" onMonthChange={onMonthChange} onDayClick={onDayClick} />,
  );
  return { onMonthChange, onDayClick };
}

test("calendário não volta antes do mês de início nem passa do mês atual", async () => {
  const { onMonthChange } = setup("2026-11");
  expect(screen.getByRole("heading", { name: "Novembro de 2026" })).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Próximo mês" })).toBeDisabled();
  await userEvent.click(screen.getByRole("button", { name: "Mês anterior" }));
  expect(onMonthChange).toHaveBeenCalledWith("2026-10");
});

test("no mês de início a seta de voltar fica desabilitada", () => {
  setup("2026-10");
  expect(screen.getByRole("button", { name: "Mês anterior" })).toBeDisabled();
  expect(screen.getByRole("button", { name: "Próximo mês" })).toBeEnabled();
});

test("calendário pinta DONE cheio e PARTIAL pela fração", () => {
  setup("2026-11");
  expect(screen.getByRole("button", { name: "Água, segunda, 2: feito" })).toHaveStyle({ background: "#60a5fa" });
  expect(screen.getByRole("button", { name: "Água, terça, 3: parcial" })).toHaveStyle({ background: "#60a5fa99" });
  expect(screen.getByRole("button", { name: "Água, quarta, 4: parcial" })).toHaveStyle({ background: "#60a5fa4d" });
  expect(screen.getByText(/Desde 15 de outubro de 2026/)).toBeInTheDocument();
});

test("tocar num dia passado chama onDayClick", async () => {
  const { onDayClick } = setup("2026-11");
  await userEvent.click(screen.getByRole("button", { name: "Água, terça, 3: parcial" }));
  expect(onDayClick).toHaveBeenCalledWith(cells[1]);
});
