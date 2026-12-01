import { amountLabel, frequencyLabel, habitType, timesLabel, typeLabel } from "@/features/habits/habit-labels";
import { avoid, cell, checklistHabit, habit, item, yesNo } from "@/test/fixtures";

test("tipo do hábito nos 6 casos", () => {
  expect(habitType(yesNo())).toBe("yesno");
  expect(habitType(checklistHabit())).toBe("checklist");
  expect(habitType(habit())).toBe("qty");
  expect(habitType(habit({ goal: { target: 3, unit: "xícaras", increment: 1, mode: "AT_MOST" } }))).toBe("atmost");
  expect(habitType(habit({ goal: { target: 0, unit: "páginas", increment: 1, mode: "ANY_AMOUNT" } }))).toBe("any");
  expect(habitType(avoid())).toBe("avoid");
  expect(["yesno", "checklist", "qty", "atmost", "any", "avoid"].map((t) => typeLabel(t as never))).toEqual([
    "Sim/não", "Checklist", "Quantidade", "No máximo", "Qualquer quantidade", "Evitar",
  ]);
});

test("frequência em texto", () => {
  expect(frequencyLabel({ type: "DAILY" })).toBe("Todo dia");
  expect(frequencyLabel({ type: "WEEKDAYS", weekdays: ["FRIDAY", "MONDAY", "WEDNESDAY"] })).toBe("Seg, qua e sex");
  expect(frequencyLabel({ type: "TIMES_PER_WEEK", times: 3 })).toBe("3 vezes por semana");
  expect(frequencyLabel({ type: "TIMES_PER_WEEK", times: 1 })).toBe("1 vez por semana");
  expect(frequencyLabel({ type: "TIMES_PER_MONTH", times: 10 })).toBe("10 vezes por mês");
  expect(frequencyLabel({ type: "EVERY_N", every: 2, unit: "DAYS", start: "2026-01-01" })).toBe("A cada 2 dias");
  expect(frequencyLabel({ type: "EVERY_N", every: 3, unit: "WEEKS", start: "2026-01-01" })).toBe("A cada 3 semanas");
  expect(frequencyLabel({ type: "EVERY_N", every: 1, unit: "MONTHS", start: "2026-01-01" })).toBe("Todo mês");
});

test("texto de quantidade do dia", () => {
  expect(amountLabel(item({ cell: cell({ value: 1250 }) }))).toBe("1.250 / 2.000 ml");
  expect(amountLabel(item({ habit: habit({ goal: { target: 3, unit: "xícaras", increment: 1, mode: "AT_MOST" } }), cell: cell({ value: 2 }) }))).toBe(
    "2 de no máximo 3 xícaras",
  );
  expect(amountLabel(item({ habit: checklistHabit(), cell: cell({ checkedSteps: ["s1"] }) }))).toBe("1 de 3 etapas · mínimo 2");
  expect(amountLabel(item({ habit: avoid(), currentStreak: 41, cell: cell({ state: "DONE" }) }))).toBe("41 dias sem recaída");
  expect(amountLabel(item({ habit: avoid(), currentStreak: 0, cell: cell({ state: "RELAPSE" }) }))).toBe("Recaída registrada hoje");
  expect(amountLabel(item({ habit: avoid(), currentStreak: 0, cell: cell({ date: "2026-11-17", state: "RELAPSE" }) }), false)).toBe("Recaída registrada neste dia");
  expect(amountLabel(item({ habit: yesNo(), cell: cell({ state: "DONE" }) }))).toBe("Feito");
  expect(amountLabel(item({ habit: yesNo() }))).toBe("Todo dia");
});

test("horários em texto", () => {
  expect(timesLabel([{ start: "10:00" }, { start: "22:00" }])).toBe("10:00 · 22:00");
  expect(timesLabel([{ start: "07:30", durationMinutes: 45 }])).toBe("07:30");
  expect(timesLabel([])).toBe("");
});
