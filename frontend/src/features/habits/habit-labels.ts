import type { DayOfWeek, HabitDto, ScheduleDto, TimeSlotDto, TodayItemDto } from "@/api/types";
import { formatTime } from "@/shared/lib/dates";

export type HabitType = "yesno" | "checklist" | "qty" | "atmost" | "any" | "avoid";

export function habitType(h: Pick<HabitDto, "kind" | "checklist" | "goal">): HabitType {
  if (h.kind === "NEGATIVE") return "avoid";
  if (h.kind === "POSITIVE") return h.checklist ? "checklist" : "yesno";
  if (h.goal.mode === "AT_MOST") return "atmost";
  if (h.goal.mode === "ANY_AMOUNT") return "any";
  return "qty";
}

const TYPE_LABELS: Record<HabitType, string> = {
  yesno: "Sim/não",
  checklist: "Checklist",
  qty: "Quantidade",
  atmost: "No máximo",
  any: "Qualquer quantidade",
  avoid: "Evitar",
};

export const typeLabel = (t: HabitType) => TYPE_LABELS[t];

export const isQuantity = (t: HabitType) => t === "qty" || t === "atmost" || t === "any";

const DAY_ORDER: DayOfWeek[] = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"];
const DAY_SHORT: Record<DayOfWeek, string> = {
  MONDAY: "seg", TUESDAY: "ter", WEDNESDAY: "qua", THURSDAY: "qui", FRIDAY: "sex", SATURDAY: "sáb", SUNDAY: "dom",
};

function joinPt(parts: string[]): string {
  return parts.length <= 1 ? (parts[0] ?? "") : `${parts.slice(0, -1).join(", ")} e ${parts[parts.length - 1]}`;
}

const capitalize = (s: string) => s.charAt(0).toUpperCase() + s.slice(1);
const times = (n: number, period: string) => `${n} ${n === 1 ? "vez" : "vezes"} por ${period}`;

export function frequencyLabel(s: ScheduleDto): string {
  switch (s.type) {
    case "DAILY":
      return "Todo dia";
    case "WEEKDAYS": {
      const days = DAY_ORDER.filter((d) => s.weekdays?.includes(d));
      return days.length === 7 ? "Todo dia" : capitalize(joinPt(days.map((d) => DAY_SHORT[d])));
    }
    case "TIMES_PER_WEEK":
      return times(s.times ?? 1, "semana");
    case "TIMES_PER_MONTH":
      return times(s.times ?? 1, "mês");
    case "EVERY_N": {
      const every = s.every ?? 1;
      if (every === 1) return s.unit === "WEEKS" ? "Toda semana" : s.unit === "MONTHS" ? "Todo mês" : "Todo dia";
      const unit = s.unit === "WEEKS" ? "semanas" : s.unit === "MONTHS" ? "meses" : "dias";
      return `A cada ${every} ${unit}`;
    }
  }
}

/** Os horários do hábito numa linha ("10:00 · 22:00"); vazio quando não tem horário. */
export function timesLabel(times: TimeSlotDto[]): string {
  return times.map((t) => formatTime(t.start)).join(" · ");
}

const NUMBER = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 3 });
export const formatAmount = (n: number) => NUMBER.format(n);

/**
 * A linha de texto de um hábito no Hoje. Só formata o que a API mandou.
 * [isToday]: se o dia da linha é hoje (segundo a API); fora de hoje o texto não diz "hoje".
 */
export function amountLabel(item: TodayItemDto, isToday = true): string {
  const { habit, cell } = item;
  const unit = habit.goal.unit ? ` ${habit.goal.unit}` : "";
  const value = formatAmount(cell.value ?? 0);
  switch (habitType(habit)) {
    case "qty":
      return `${value} / ${formatAmount(habit.goal.target)}${unit}`;
    case "atmost":
      return `${value} de no máximo ${formatAmount(habit.goal.target)}${unit}`;
    case "any":
      return `${value}${unit}`;
    case "checklist": {
      const total = habit.checklist?.steps.length ?? 0;
      const required = habit.checklist?.required;
      const base = `${cell.checkedSteps.length} de ${total} etapas`;
      return required && required < total ? `${base} · mínimo ${required}` : base;
    }
    case "avoid":
      if (cell.state === "RELAPSE") return isToday ? "Recaída registrada hoje" : "Recaída registrada neste dia";
      return `${item.currentStreak} ${item.currentStreak === 1 ? "dia" : "dias"} sem recaída`;
    case "yesno":
      return cell.state === "DONE" ? "Feito" : frequencyLabel(habit.schedule);
  }
}
