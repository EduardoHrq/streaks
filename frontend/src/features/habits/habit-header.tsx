import Link from "next/link";
import type { HabitDto } from "@/api/types";
import { Badge } from "@/shared/ui/badge";
import { Button } from "@/shared/ui/button";
import { habitBadge } from "@/shared/lib/colors";
import { frequencyLabel, habitType, timesLabel, typeLabel } from "@/features/habits/habit-labels";
import { HabitIconTile } from "@/features/habits/habit-block";

/** Ícone na cor do hábito, nome, etiquetas (tipo, frequência, horários, categoria) e descrição. */
export function HabitHeader({ habit }: { habit: HabitDto }) {
  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-start justify-between gap-3">
        <div className="flex items-center gap-3.5">
          <HabitIconTile icon={habit.icon} color={habit.color} size={48} />
          <div className="flex min-w-0 flex-col gap-1.5">
            <h2 className="text-2xl font-extrabold tracking-tight">{habit.name}</h2>
            <div className="flex flex-wrap gap-1.5">
              <Badge variant="outline" style={habitBadge(habit.color)}>
                {typeLabel(habitType(habit))}
              </Badge>
              <Badge variant="outline">{frequencyLabel(habit.schedule)}</Badge>
              {(habit.times ?? []).length > 0 && <Badge variant="outline">{timesLabel(habit.times ?? [])}</Badge>}
              {habit.category && <Badge variant="outline">{habit.category}</Badge>}
            </div>
          </div>
        </div>
        <Button variant="outline" asChild>
          <Link href={`/habito/editar?id=${habit.id}`}>Editar</Link>
        </Button>
      </div>
      {habit.description && <p className="text-[15px] leading-relaxed text-muted-foreground">{habit.description}</p>}
    </div>
  );
}
