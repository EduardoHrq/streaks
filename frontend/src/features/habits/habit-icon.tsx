import { createElement, type ComponentProps } from "react";
import type { LucideIcon } from "lucide-react";
import { habitIcon } from "@/features/habits/icons";

/** O ícone de um hábito pelo nome guardado nele. */
export function HabitIcon({ name, ...props }: { name: string } & ComponentProps<LucideIcon>) {
  return createElement(habitIcon(name), props);
}
