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
import { habitBadge } from "@/shared/lib/colors";
import { frequencyLabel, habitType, timesLabel, typeLabel } from "@/features/habits/habit-labels";
import { HabitBlock, HabitIconTile } from "@/features/habits/habit-block";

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
    <HabitBlock
      ref={setNodeRef}
      color={habit.color}
      style={{ transform: CSS.Transform.toString(transform), transition }}
      onOpen={() => router.push(`/habito?id=${habit.id}`)}
      className={`flex items-center gap-3 py-3 pr-3 ${isDragging ? "opacity-70" : ""}`}
    >
      <button
        ref={setActivatorNodeRef}
        type="button"
        aria-label={`Arrastar ${habit.name}`}
        className="-mx-2 flex size-11 shrink-0 cursor-grab touch-none items-center justify-center rounded-md text-muted-foreground"
        {...attributes}
        {...listeners}
      >
        <GripVertical className="size-5" aria-hidden />
      </button>
      <HabitIconTile icon={habit.icon} color={habit.color} />
      <div className="flex min-w-0 flex-1 flex-col gap-1">
        <Link href={`/habito?id=${habit.id}`} className="truncate font-semibold hover:underline">
          {habit.name}
        </Link>
        <div className="flex flex-wrap gap-1.5">
          <Badge variant="outline" style={habitBadge(habit.color)}>
            {typeLabel(habitType(habit))}
          </Badge>
          <Badge variant="outline">{frequencyLabel(habit.schedule)}</Badge>
          {(habit.times ?? []).length > 0 && <Badge variant="outline">{timesLabel(habit.times ?? [])}</Badge>}
        </div>
      </div>
      {/* Dois alvos de 44 px empilhados: a coluna avança sobre o respiro do bloco (-my-3, -mr-2) para não esticar a linha. */}
      <div className="-my-3 -mr-2 flex flex-col">
        <Button variant="ghost" size="icon" className="size-11" aria-label={`Mover ${habit.name} para cima`} disabled={first} onClick={onUp}>
          <ChevronUp />
        </Button>
        <Button variant="ghost" size="icon" className="size-11" aria-label={`Mover ${habit.name} para baixo`} disabled={last} onClick={onDown}>
          <ChevronDown />
        </Button>
      </div>
    </HabitBlock>
  );
}
