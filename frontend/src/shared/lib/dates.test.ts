import { addDays, addMonths, formatDuration, formatTime, formatDayMonth, formatFullDate, formatLongDate, formatMonthYear, monthGrid, monthOf, monthRange, weekdayInitial } from "@/shared/lib/dates";

test("data local não volta um dia", () => {
  expect(formatLongDate("2026-11-20")).toBe("Sexta, 20 de novembro");
  expect(formatLongDate("2026-03-01")).toBe("Domingo, 1 de março");
});

test("dia e mês curtos e data completa", () => {
  expect(formatDayMonth("2026-11-19")).toBe("quinta, 19");
  expect(formatFullDate("2026-03-03")).toBe("3 de março de 2026");
});

test("inicial do dia da semana", () => {
  expect(["2026-11-15", "2026-11-16", "2026-11-17", "2026-11-18", "2026-11-19", "2026-11-20", "2026-11-21"].map(weekdayInitial)).toEqual([
    "D", "S", "T", "Q", "Q", "S", "S",
  ]);
});

test("grade de novembro/2026 começando na segunda", () => {
  const g = monthGrid("2026-11", "MONDAY");
  expect(g.slice(0, 6)).toEqual([null, null, null, null, null, null]);
  expect(g[6]).toBe("2026-11-01");
  expect(g.filter(Boolean)).toHaveLength(30);
  expect(monthGrid("2026-11", "SUNDAY")[0]).toBe("2026-11-01");
  expect(monthGrid("2026-11", "SATURDAY").slice(0, 2)).toEqual([null, "2026-11-01"]);
});

test("meses", () => {
  expect(monthRange("2026-02")).toEqual({ from: "2026-02-01", to: "2026-02-28" });
  expect(monthRange("2028-02")).toEqual({ from: "2028-02-01", to: "2028-02-29" });
  expect(addMonths("2026-01", -1)).toBe("2025-12");
  expect(addMonths("2026-11", 2)).toBe("2027-01");
  expect(monthOf("2026-11-20")).toBe("2026-11");
  expect(formatMonthYear("2026-11")).toBe("Novembro de 2026");
});

test("addDays cruza mês, ano e fevereiro sem usar o fuso", () => {
  expect(addDays("2026-11-30", 1)).toBe("2026-12-01");
  expect(addDays("2026-03-01", -1)).toBe("2026-02-28");
  expect(addDays("2026-12-31", 1)).toBe("2027-01-01");
});

test("formatTime e formatDuration", () => {
  expect(formatTime("10:00:00")).toBe("10:00");
  expect(formatTime("10:00")).toBe("10:00");
  expect(formatDuration(60)).toBe("1h");
  expect(formatDuration(90)).toBe("1h30");
  expect(formatDuration(45)).toBe("45 min");
  expect(formatDuration(1440)).toBe("24h");
});

test("os testes rodam no fuso de São Paulo, onde o erro de UTC apareceria", () => {
  expect(new Date(2026, 10, 20).getTimezoneOffset()).toBe(180);
});
