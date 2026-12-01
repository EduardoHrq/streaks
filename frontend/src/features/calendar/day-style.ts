import type { DayCellDto, DayState } from "@/api/types";
import { withAlpha } from "@/shared/lib/colors";

export type DayStyle = { bg: string; border: string; fg: string; label: string };

const LABELS: Record<DayState, string> = {
  DONE: "feito",
  PARTIAL: "parcial",
  MISSED: "perdido",
  TODAY_PENDING: "pendente",
  OFF: "folga",
  COVERED: "coberto",
  RELAPSE: "recaída",
  BEFORE_START: "antes do início",
  FUTURE: "futuro",
};

/**
 * Como pintar um dia. A decisão é do estado que a API mandou; a fração só gradua o PARCIAL
 * (em DONE ela mede a volta seguinte, por isso não é lida).
 */
export function dayStyle(cell: DayCellDto, color: string, isToday: boolean): DayStyle {
  const label = LABELS[cell.state] ?? cell.state.toLowerCase();
  let style: Omit<DayStyle, "label">;
  switch (cell.state) {
    case "DONE":
      style = { bg: color, border: "none", fg: "var(--on-habit)" };
      break;
    case "PARTIAL":
      style = { bg: withAlpha(color, (cell.fraction ?? 0) >= 0.5 ? "99" : "4d"), border: "none", fg: "var(--foreground)" };
      break;
    case "MISSED":
      style = { bg: "transparent", border: "1.5px solid var(--day-outline)", fg: "var(--muted-foreground)" };
      break;
    case "RELAPSE":
      style = { bg: "var(--day-relapse-bg)", border: "1.5px solid var(--day-relapse-border)", fg: "var(--day-relapse-fg)" };
      break;
    case "TODAY_PENDING":
      style = { bg: "transparent", border: "1.5px solid var(--foreground)", fg: "var(--foreground)" };
      break;
    case "OFF":
    case "COVERED":
      style = { bg: "transparent", border: "1px dashed var(--day-outline)", fg: "var(--muted-foreground)" };
      break;
    default:
      style = { bg: "transparent", border: "1px solid var(--border)", fg: "var(--day-faint)" };
  }
  // Fora da cor do hábito, tudo vem do tema (globals.css), para valer no claro e no escuro.
  if (isToday && cell.state !== "TODAY_PENDING") style = { ...style, border: "2px solid var(--foreground)" };
  return { ...style, label };
}
