import { dayStyle } from "@/features/calendar/day-style";
import { cell } from "@/test/fixtures";

const blue = "#60a5fa";

test("DONE escreve com a cor de texto sobre o hábito", () => {
  expect(dayStyle(cell({ state: "DONE" }), blue, false).fg).toBe("var(--on-habit)");
});

test("DONE é cor cheia mesmo com fraction da volta seguinte", () => {
  expect(dayStyle(cell({ state: "DONE", laps: 1, fraction: 0.25 }), blue, false).bg).toBe(blue);
});

test("PARTIAL usa a fração", () => {
  expect(dayStyle(cell({ state: "PARTIAL", fraction: 0.6 }), blue, false).bg).toBe("#60a5fa99");
  expect(dayStyle(cell({ state: "PARTIAL", fraction: 0.3 }), blue, false).bg).toBe("#60a5fa4d");
});

test("rótulos e contorno de hoje", () => {
  expect(dayStyle(cell({ state: "MISSED" }), blue, false).label).toBe("perdido");
  expect(dayStyle(cell({ state: "RELAPSE" }), blue, false).label).toBe("recaída");
  expect(dayStyle(cell({ state: "OFF" }), blue, false).label).toBe("folga");
  expect(dayStyle(cell({ state: "DONE" }), blue, true).border).toBe("2px solid #fafafa");
});

test("cor curta do hábito também funciona", () => {
  expect(dayStyle(cell({ state: "PARTIAL", fraction: 0.6 }), "#000", false).bg).toBe("#00000099");
});
