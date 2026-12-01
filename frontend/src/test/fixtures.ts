import type { AgendaRowDto, AgendaSectionDto, WeekSummaryDto, DayCellDto, HabitDto, StatsDto, TodayDto, TodayItemDto } from "@/api/types";

export const TODAY = "2026-11-20";

export function habit(overrides: Partial<HabitDto> = {}): HabitDto {
  return {
    id: "h-agua",
    name: "Água",
    icon: "droplet",
    color: "#60a5fa",
    category: "Saúde",
    kind: "QUANTITATIVE",
    schedule: { type: "DAILY" },
    goal: { target: 2000, unit: "ml", increment: 250, mode: "REACH" },
    checklist: null,
    sortOrder: 0,
    version: 0,
    archived: false,
    description: "",
    allowExtra: false,
    times: [],
    ...overrides,
  };
}

export function cell(overrides: Partial<DayCellDto> = {}): DayCellDto {
  return { date: TODAY, state: "TODAY_PENDING", laps: 0, fraction: 0, value: null, checkedSteps: [], ...overrides };
}

/** Os 7 dias até [today], todos com [state], com o último sendo [last]. */
export function week(last: DayCellDto, state: DayCellDto["state"] = "DONE"): DayCellDto[] {
  const [y, m, d] = last.date.split("-").map(Number);
  return Array.from({ length: 6 }, (_, i) => {
    const day = new Date(Date.UTC(y, m - 1, d - (6 - i))).toISOString().slice(0, 10);
    return cell({ date: day, state, laps: state === "DONE" ? 1 : 0, fraction: 0, value: state === "DONE" ? 1 : null });
  }).concat([last]);
}

export function item(overrides: Partial<TodayItemDto> = {}): TodayItemDto {
  const c = overrides.cell ?? cell();
  return { habit: habit(), cell: c, due: true, currentStreak: 12, week: week(c), canIncrement: true, ...overrides };
}

export function today(items: TodayItemDto[], date = TODAY): TodayDto {
  const row = (it: TodayItemDto): AgendaRowDto => ({ habitId: it.habit.id, stepId: null, start: null, durationMinutes: null, end: null, stepDone: null });
  const sections: AgendaSectionDto[] = [
    { kind: "ANYTIME", start: null, rows: items.filter((it) => it.due).map(row) },
    { kind: "OFF_DAY", start: null, rows: items.filter((it) => !it.due).map(row) },
  ];
  const weekSummary: WeekSummaryDto = { days: [], progress: null };
  return { date, items, sections, weekSummary };
}

export function stats(overrides: Partial<StatsDto> = {}): StatsDto {
  return {
    currentStreak: 12,
    longestStreak: 47,
    strength: 80,
    totalDoneDays: 231,
    totalAmount: 0,
    last30: { doneDays: 25, dueDays: 30, amount: 0, rate: 0.83 },
    startedAt: "2026-03-03",
    ...overrides,
  };
}

export const yesNo = (overrides: Partial<HabitDto> = {}) =>
  habit({ id: "h-ler", name: "Ler 20 minutos", icon: "book-open", color: "#4ade80", kind: "POSITIVE", goal: { target: 1, unit: "", increment: 1, mode: "REACH" }, ...overrides });

export const checklistHabit = (overrides: Partial<HabitDto> = {}) =>
  habit({
    id: "h-treino",
    name: "Treino",
    icon: "dumbbell",
    color: "#fb923c",
    kind: "POSITIVE",
    goal: { target: 1, unit: "", increment: 1, mode: "REACH" },
    checklist: { steps: [{ id: "s1", title: "Alongar" }, { id: "s2", title: "Correr" }, { id: "s3", title: "Força" }], required: 2 },
    ...overrides,
  });

export const avoid = (overrides: Partial<HabitDto> = {}) =>
  habit({ id: "h-fumar", name: "Não fumar", icon: "ban", color: "#a78bfa", kind: "NEGATIVE", goal: { target: 1, unit: "", increment: 1, mode: "REACH" }, ...overrides });
