import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { WeekSummaryDto } from "@/api/types";
import { WeekStrip } from "@/features/today/week-strip";

const summary: WeekSummaryDto = {
  progress: 0.42,
  days: [
    { date: "2026-11-15", progress: 1 },
    { date: "2026-11-16", progress: 0.5 },
    { date: "2026-11-17", progress: 0.333 },
    { date: "2026-11-18", progress: null },
    { date: "2026-11-19", progress: 0 },
    { date: "2026-11-20", progress: 0.25 },
    { date: "2026-11-21", progress: null },
  ],
};

test("um botão por dia com a data por extenso e a porcentagem", () => {
  render(<WeekStrip summary={summary} selected="2026-11-20" today="2026-11-20" onSelect={() => {}} />);
  expect(screen.getAllByRole("button")).toHaveLength(7);
  expect(screen.getByRole("button", { name: "segunda, 16: 50%" })).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "terça, 17: 33%" })).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "quarta, 18: sem hábitos" })).toBeInTheDocument();
});

test("o escolhido fica pressionado e hoje ganha marca própria", () => {
  render(<WeekStrip summary={summary} selected="2026-11-17" today="2026-11-20" onSelect={() => {}} />);
  expect(screen.getByRole("button", { name: "terça, 17: 33%" })).toHaveAttribute("aria-pressed", "true");
  expect(screen.getByRole("button", { name: "segunda, 16: 50%" })).toHaveAttribute("aria-pressed", "false");
  expect(screen.getByRole("button", { name: "sexta, 20: 25%" })).toHaveAttribute("aria-current", "date");
  expect(screen.getByRole("button", { name: "terça, 17: 33%" })).not.toHaveAttribute("aria-current");
});

test("tocar em outro dia chama onSelect com a data", async () => {
  const onSelect = vi.fn();
  render(<WeekStrip summary={summary} selected="2026-11-20" today="2026-11-20" onSelect={onSelect} />);
  await userEvent.click(screen.getByRole("button", { name: "segunda, 16: 50%" }));
  expect(onSelect).toHaveBeenCalledWith("2026-11-16");
});

test("a barrinha mostra o progresso do dia", () => {
  render(<WeekStrip summary={summary} selected="2026-11-20" today="2026-11-20" onSelect={() => {}} />);
  const bar = screen.getByRole("button", { name: "segunda, 16: 50%" }).querySelector("[data-bar]");
  expect(bar).toHaveStyle({ width: "50%" });
  expect(screen.getByRole("button", { name: "quarta, 18: sem hábitos" }).querySelector("[data-bar]")).toBeNull();
});
