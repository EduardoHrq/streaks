import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { DayChip } from "@/features/calendar/day-chip";
import { cell } from "@/test/fixtures";

test("rótulo acessível e clique", async () => {
  const onClick = vi.fn();
  render(<DayChip habitName="Água" color="#60a5fa" cell={cell({ date: "2026-11-19", state: "PARTIAL", fraction: 0.5 })} isToday={false} onClick={onClick} />);
  const chip = screen.getByRole("button", { name: "Água, quinta, 19: parcial" });
  expect(chip).toHaveTextContent("Q");
  await userEvent.click(chip);
  expect(onClick).toHaveBeenCalledOnce();
});

test("dia futuro não é clicável", () => {
  render(<DayChip habitName="Água" color="#60a5fa" cell={cell({ date: "2026-11-21", state: "FUTURE" })} isToday={false} onClick={() => {}} />);
  expect(screen.getByRole("button", { name: /futuro/ })).toBeDisabled();
});
