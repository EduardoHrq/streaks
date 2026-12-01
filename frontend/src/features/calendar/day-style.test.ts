import { dayStyle } from "@/features/calendar/day-style";
import type { DayState } from "@/api/types";
import { cell } from "@/test/fixtures";

const blue = "#60a5fa";

test("DONE escreve com a cor de texto sobre o hábito", () => {
  expect(dayStyle(cell({ state: "DONE" }), blue, false).fg).toBe("var(--on-habit)");
});

test("DONE é cor cheia mesmo com fraction da volta seguinte", () => {
  expect(dayStyle(cell({ state: "DONE", laps: 1, fraction: 0.25 }), blue, false).bg).toBe(blue);
});

test("PARTIAL usa a fração e escreve na cor do texto do tema", () => {
  expect(dayStyle(cell({ state: "PARTIAL", fraction: 0.6 }), blue, false).bg).toBe("#60a5fa99");
  expect(dayStyle(cell({ state: "PARTIAL", fraction: 0.3 }), blue, false).bg).toBe("#60a5fa4d");
  expect(dayStyle(cell({ state: "PARTIAL", fraction: 0.3 }), blue, false).fg).toBe("var(--foreground)");
});

test("rótulos e contorno de hoje", () => {
  expect(dayStyle(cell({ state: "MISSED" }), blue, false).label).toBe("perdido");
  expect(dayStyle(cell({ state: "RELAPSE" }), blue, false).label).toBe("recaída");
  expect(dayStyle(cell({ state: "OFF" }), blue, false).label).toBe("folga");
  expect(dayStyle(cell({ state: "DONE" }), blue, true).border).toBe("2px solid var(--foreground)");
});

test("hoje pendente é contorno na cor do texto do tema", () => {
  expect(dayStyle(cell({ state: "TODAY_PENDING" }), blue, true)).toMatchObject({
    bg: "transparent",
    border: "1.5px solid var(--foreground)",
    fg: "var(--foreground)",
  });
});

test("perdido é contorno, folga e coberto são tracejados, recaída é vermelha", () => {
  expect(dayStyle(cell({ state: "MISSED" }), blue, false)).toMatchObject({ border: "1.5px solid var(--day-outline)", fg: "var(--muted-foreground)" });
  expect(dayStyle(cell({ state: "OFF" }), blue, false).border).toBe("1px dashed var(--day-outline)");
  expect(dayStyle(cell({ state: "COVERED" }), blue, false).border).toBe("1px dashed var(--day-outline)");
  expect(dayStyle(cell({ state: "RELAPSE" }), blue, false)).toMatchObject({
    bg: "var(--day-relapse-bg)",
    border: "1.5px solid var(--day-relapse-border)",
    fg: "var(--day-relapse-fg)",
  });
});

test("nenhum estado fora da cor do hábito usa cor fixa: tudo vem do tema", () => {
  const states: DayState[] = ["PARTIAL", "MISSED", "TODAY_PENDING", "OFF", "COVERED", "RELAPSE", "BEFORE_START", "FUTURE"];
  for (const state of states) {
    for (const isToday of [false, true]) {
      const s = dayStyle(cell({ state, fraction: 0.3 }), blue, isToday);
      expect(`${s.border} ${s.fg}`).not.toMatch(/#[0-9a-f]{3,8}\b/i);
    }
  }
});

test("cor curta do hábito também funciona", () => {
  expect(dayStyle(cell({ state: "PARTIAL", fraction: 0.6 }), "#000", false).bg).toBe("#00000099");
});
