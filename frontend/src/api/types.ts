import type { components } from "@/api/schema";

type Schemas = components["schemas"];

export type TodayDto = Schemas["TodayDto"];
export type TodayItemDto = Schemas["TodayItemDto"];
export type TimeSlotDto = Schemas["TimeSlotDto"];
export type AgendaSectionDto = Schemas["AgendaSectionDto"];
export type AgendaRowDto = Schemas["AgendaRowDto"];
export type WeekSummaryDto = Schemas["WeekSummaryDto"];
export type DayProgressDto = Schemas["DayProgressDto"];
export type DayCellDto = Schemas["DayCellDto"];
export type DayViewDto = Schemas["DayViewDto"];
export type HabitDto = Schemas["HabitDto"];
export type HabitRequest = Schemas["HabitRequest"];
export type ScheduleDto = Schemas["ScheduleDto"];
export type GoalDto = Schemas["GoalDto"];
export type StatsDto = Schemas["StatsDto"];
export type MeDto = Schemas["MeDto"];
export type DayOfWeek = Schemas["DayOfWeek"];
export type DayState = DayCellDto["state"];
export type HabitKind = HabitDto["kind"];
export type GoalMode = GoalDto["mode"];
/** Os dias de início de semana que a API aceita. */
export type WeekStart = Extract<DayOfWeek, "MONDAY" | "SATURDAY" | "SUNDAY">;

/** Corpo de erro da API (`ErrorDto`). Não aparece no contrato OpenAPI, por isso fica escrito aqui. */
export interface ApiErrorBody {
  error: string;
  code: string;
  field?: string | null;
  message: string;
}
