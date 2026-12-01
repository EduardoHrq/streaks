import type { HabitDto, HabitRequest, ScheduleDto, TimeSlotDto } from "@/api/types";
import { habitType, type HabitType } from "@/features/habits/habit-labels";

/** Um horário como o usuário preenche: início "HH:mm" (vazio enquanto não escolheu) e duração opcional em minutos. */
export type TimeDraft = { start: string; durationMinutes: number | null };

export type StepDraft = { id?: string; title: string; time?: TimeDraft };

/** O formulário de hábito como o usuário preenche (números como texto). Quem valida é a API. */
export type FormState = {
  type: HabitType;
  name: string;
  description: string;
  color: string;
  icon: string;
  category: string;
  target: string;
  unit: string;
  increment: string;
  allowExtra: boolean;
  steps: StepDraft[];
  required: number;
  schedule: ScheduleDto;
  times: TimeDraft[];
};

export function emptyForm(today?: string): FormState {
  return {
    type: "qty",
    name: "",
    description: "",
    color: "#60a5fa",
    icon: "droplet",
    category: "",
    target: "",
    unit: "",
    increment: "1",
    allowExtra: false,
    steps: [{ title: "" }],
    required: 1,
    schedule: { type: "DAILY", start: today },
    times: [],
  };
}

const toDraft = (t: TimeSlotDto): TimeDraft => ({ start: t.start, durationMinutes: t.durationMinutes ?? null });

export function fromHabit(h: HabitDto): FormState {
  const steps = h.checklist?.steps.map((s) => (s.time ? { id: s.id, title: s.title, time: toDraft(s.time) } : { id: s.id, title: s.title })) ?? [{ title: "" }];
  return {
    type: habitType(h),
    name: h.name,
    description: h.description,
    color: h.color,
    icon: h.icon,
    category: h.category,
    target: String(h.goal.target),
    unit: h.goal.unit ?? "",
    increment: String(h.goal.increment ?? 1),
    allowExtra: h.allowExtra,
    steps,
    required: h.checklist?.required ?? steps.length,
    schedule: h.schedule,
    times: (h.times ?? []).map(toDraft),
  };
}

/** Texto do campo para número; vazio vira 0 e a API responde com a mensagem certa. */
const toNumber = (s: string) => (s.trim() === "" ? 0 : Number(s.trim().replace(",", ".")));

/** Só os campos da frequência escolhida. */
function cleanSchedule(s: ScheduleDto): ScheduleDto {
  switch (s.type) {
    case "DAILY":
      return { type: "DAILY" };
    case "WEEKDAYS":
      return { type: "WEEKDAYS", weekdays: s.weekdays ?? [] };
    case "TIMES_PER_WEEK":
    case "TIMES_PER_MONTH":
      return { type: s.type, times: s.times ?? 1 };
    case "EVERY_N":
      return { type: "EVERY_N", every: s.every ?? 1, unit: s.unit ?? "DAYS", start: s.start, fromLastDone: s.fromLastDone ?? false };
  }
}

export function toRequest(f: FormState, version?: number): HabitRequest {
  const request: HabitRequest = {
    name: f.name.trim(),
    description: f.description.trim(),
    icon: f.icon,
    color: f.color,
    category: f.category.trim(),
    schedule: cleanSchedule(f.schedule),
    kind: "POSITIVE",
    goal: null,
    checklist: null,
    allowExtra: false,
    times: f.type === "checklist" ? [] : f.times.map((t) => ({ start: t.start, durationMinutes: t.durationMinutes })),
  };
  if (version !== undefined) request.version = version;

  switch (f.type) {
    case "yesno":
      break;
    case "checklist":
      request.checklist = {
        steps: f.steps.map((s) => ({
          ...(s.id ? { id: s.id } : {}),
          title: s.title.trim(),
          // O horário da etapa é opcional: sem início escolhido, a etapa vai sem horário.
          ...(s.time?.start ? { time: { start: s.time.start, durationMinutes: s.time.durationMinutes } } : {}),
        })),
        required: f.required,
      };
      break;
    case "qty":
    case "atmost":
      request.kind = "QUANTITATIVE";
      request.goal = { target: toNumber(f.target), unit: f.unit.trim(), increment: toNumber(f.increment), mode: f.type === "qty" ? "REACH" : "AT_MOST" };
      request.allowExtra = f.allowExtra;
      break;
    case "any":
      request.kind = "QUANTITATIVE";
      request.goal = { target: 0, unit: f.unit.trim(), increment: toNumber(f.increment), mode: "ANY_AMOUNT" };
      break;
    case "avoid":
      request.kind = "NEGATIVE";
      break;
  }
  return request;
}
