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
      style = { bg: withAlpha(color, (cell.fraction ?? 0) >= 0.5 ? "99" : "4d"), border: "none", fg: "#fafafa" };
      break;
    case "MISSED":
      style = { bg: "transparent", border: "1.5px solid #737373", fg: "#a1a1a1" };
      break;
    case "RELAPSE":
      style = { bg: "#7f1d1d", border: "1.5px solid #f87171", fg: "#fecaca" };
      break;
    case "TODAY_PENDING":
      style = { bg: "transparent", border: "1.5px solid #fafafa", fg: "#fafafa" };
      break;
    case "OFF":
    case "COVERED":
      style = { bg: "transparent", border: "1px dashed #525252", fg: "#a1a1a1" };
      break;
    default:
      style = { bg: "transparent", border: "1px solid #262626", fg: "#525252" };
  }
  if (isToday && cell.state !== "TODAY_PENDING") style = { ...style, border: "2px solid #fafafa" };
  return { ...style, label };
}
