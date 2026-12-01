"use client";

import { DndContext, KeyboardSensor, PointerSensor, TouchSensor, closestCenter, useSensor, useSensors, type DragEndEvent } from "@dnd-kit/core";
import { SortableContext, arrayMove, sortableKeyboardCoordinates, useSortable, verticalListSortingStrategy } from "@dnd-kit/sortable";
import { CSS } from "@dnd-kit/utilities";
import { ChevronDown, ChevronUp, GripVertical } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import type { HabitDto } from "@/api/types";
import { useHabits, useReorder } from "@/api/queries";
import { Badge } from "@/shared/ui/badge";
import { Button } from "@/shared/ui/button";
import { Skeleton } from "@/shared/ui/skeleton";
import { isBlockClick } from "@/shared/lib/block-click";
import { withAlpha } from "@/shared/lib/colors";
import { frequencyLabel, habitType, typeLabel } from "@/features/habits/habit-labels";
import { HabitIcon } from "@/features/habits/habit-icon";

/** Todos os hábitos, na ordem que vale para as listas. Reordena arrastando ou pelos botões de mover. */
export function HabitsScreen() {
  const habits = useHabits();
  const reorder = useReorder();
  const [order, setOrder] = useState<string[] | null>(null);
  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 6 } }),
    useSensor(TouchSensor, { activationConstraint: { delay: 150, tolerance: 6 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  );

  if (habits.isPending) return <Skeleton className="m-4 h-64 rounded-xl" />;
  if (habits.isError) return <p className="p-6 text-muted-foreground">Não foi possível carregar os hábitos.</p>;

  const byId = new Map(habits.data.map((h) => [h.id, h]));
  const ids = (order ?? habits.data.map((h) => h.id)).filter((id) => byId.has(id));

  const commit = (next: string[]) => {
    setOrder(next);
    reorder.mutate(next);
  };
  const move = (from: number, to: number) => commit(arrayMove(ids, from, to));
  const onDragEnd = ({ active, over }: DragEndEvent) => {
    if (!over || active.id === over.id) return;
    move(ids.indexOf(String(active.id)), ids.indexOf(String(over.id)));
  };

  return (
    <main className="mx-auto flex w-full max-w-xl flex-col gap-3 p-4 md:pt-8">
      <h1 className="text-2xl font-extrabold tracking-tight">Hábitos</h1>
      {ids.length === 0 ? (
        <p className="text-muted-foreground">Nenhum hábito ainda.</p>
      ) : (
        <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={onDragEnd}>
          <SortableContext items={ids} strategy={verticalListSortingStrategy}>
            <ul className="flex flex-col gap-2">
              {ids.map((id, i) => (
                <HabitRow key={id} habit={byId.get(id)!} first={i === 0} last={i === ids.length - 1} onUp={() => move(i, i - 1)} onDown={() => move(i, i + 1)} />
              ))}
            </ul>
          </SortableContext>
        </DndContext>
      )}
    </main>
  );
}

type RowProps = { habit: HabitDto; first: boolean; last: boolean; onUp: () => void; onDown: () => void };

function HabitRow({ habit, first, last, onUp, onDown }: RowProps) {
  const router = useRouter();
  const { attributes, listeners, setNodeRef, setActivatorNodeRef, transform, transition, isDragging } = useSortable({ id: habit.id });
  return (
    <li
      ref={setNodeRef}
      style={{ transform: CSS.Transform.toString(transform), transition }}
      onClick={(e) => isBlockClick(e) && router.push(`/habito?id=${habit.id}`)}
      className={`flex cursor-pointer items-center gap-3 rounded-xl border bg-card p-3 ${isDragging ? "opacity-70" : ""}`}
    >
      <button
        ref={setActivatorNodeRef}
        type="button"
        aria-label={`Arrastar ${habit.name}`}
        className="flex size-11 shrink-0 cursor-grab touch-none items-center justify-center rounded-md text-muted-foreground"
        {...attributes}
        {...listeners}
      >
        <GripVertical className="size-5" aria-hidden />
      </button>
      <span className="flex size-9 shrink-0 items-center justify-center rounded-lg" style={{ background: habit.color }}>
        <HabitIcon name={habit.icon} className="size-5 text-[color:var(--on-habit)]" aria-hidden />
      </span>
      <div className="flex min-w-0 flex-1 flex-col gap-1">
        <Link href={`/habito?id=${habit.id}`} className="truncate font-semibold hover:underline">
          {habit.name}
        </Link>
        <div className="flex flex-wrap gap-1.5">
          <Badge variant="outline" style={{ background: withAlpha(habit.color, "26"), borderColor: withAlpha(habit.color, "66"), color: habit.color }}>
            {typeLabel(habitType(habit))}
          </Badge>
          <Badge variant="outline">{frequencyLabel(habit.schedule)}</Badge>
        </div>
      </div>
      <div className="flex flex-col">
        <Button variant="ghost" size="icon" className="size-8" aria-label={`Mover ${habit.name} para cima`} disabled={first} onClick={onUp}>
          <ChevronUp />
        </Button>
        <Button variant="ghost" size="icon" className="size-8" aria-label={`Mover ${habit.name} para baixo`} disabled={last} onClick={onDown}>
          <ChevronDown />
        </Button>
      </div>
    </li>
  );
}
