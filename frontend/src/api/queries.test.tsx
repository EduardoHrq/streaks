import { QueryClient } from "@tanstack/react-query";
import { applyDayView, keys } from "@/api/queries";
import { cell, item, today, TODAY } from "@/test/fixtures";

test("aplica o DayViewDto devolvido ao Hoje sem recalcular", () => {
  const client = new QueryClient();
  const before = item({ cell: cell({ state: "PARTIAL", value: 1000, fraction: 0.5 }), currentStreak: 12, canIncrement: true });
  client.setQueryData(["today"], today([before]));

  const returned = cell({ state: "DONE", value: 2000, laps: 1, fraction: 0 });
  applyDayView(client, { habitId: before.habit.id, cell: returned, currentStreak: 13, canIncrement: false });

  const after = client.getQueryData<ReturnType<typeof today>>(["today"])!.items[0];
  expect(after.cell).toEqual(returned);
  expect(after.currentStreak).toBe(13);
  expect(after.canIncrement).toBe(false);
  expect(after.week[6]).toEqual(returned);
  expect(after.week[6].date).toBe(TODAY);
});

test("dia passado só troca a célula da semana", () => {
  const client = new QueryClient();
  const before = item();
  client.setQueryData(["today"], today([before]));
  const yesterday = cell({ date: "2026-11-19", state: "MISSED" });
  applyDayView(client, { habitId: before.habit.id, cell: yesterday, currentStreak: 0, canIncrement: true });
  const after = client.getQueryData<ReturnType<typeof today>>(["today"])!.items[0];
  expect(after.cell).toEqual(before.cell);
  expect(after.week[5]).toEqual(yesterday);
  expect(after.currentStreak).toBe(0);
});

test("applyDayView atualiza o Hoje de qualquer data em cache", () => {
  const client = new QueryClient();
  const other = "2026-11-17";
  client.setQueryData(["today", "now"], today([item()]));
  client.setQueryData(["today", other], today([item({ cell: cell({ date: other }) })], other));

  const habitId = item().habit.id;
  applyDayView(client, { habitId, cell: cell({ date: other, state: "DONE", laps: 1 }), currentStreak: 5, canIncrement: false });

  const now = client.getQueryData<ReturnType<typeof today>>(["today", "now"])!.items[0];
  const past = client.getQueryData<ReturnType<typeof today>>(["today", other])!.items[0];
  expect(now.currentStreak).toBe(5);
  expect(now.cell.state).toBe("TODAY_PENDING");
  expect(past.cell.state).toBe("DONE");
  expect(past.canIncrement).toBe(false);
});

test("keys.today devolve a chave por data", () => {
  expect(keys.today()).toEqual(["today", "now"]);
  expect(keys.today("2026-11-17")).toEqual(["today", "2026-11-17"]);
});
