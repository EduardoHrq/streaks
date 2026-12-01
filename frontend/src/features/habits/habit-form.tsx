"use client";

import { Minus, Plus, X } from "lucide-react";
import { useState, type CSSProperties, type FormEvent, type ReactNode } from "react";
import { ApiError } from "@/api/client";
import { useDeleteHabit, useSaveHabit } from "@/api/queries";
import type { DayOfWeek, HabitDto, ScheduleDto } from "@/api/types";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/shared/ui/alert-dialog";
import { Button } from "@/shared/ui/button";
import { Input } from "@/shared/ui/input";
import { Label } from "@/shared/ui/label";
import { Switch } from "@/shared/ui/switch";
import { Textarea } from "@/shared/ui/textarea";
import { HABIT_COLORS, habitWash } from "@/shared/lib/colors";
import { messageFor } from "@/shared/lib/error-messages";
import { emptyForm, fromHabit, toRequest, type FormState, type TimeDraft } from "@/features/habits/habit-form-model";
import { typeLabel, type HabitType } from "@/features/habits/habit-labels";
import { HABIT_ICONS } from "@/features/habits/icons";
import { cn } from "@/shared/lib/utils";

const TYPES: { type: HabitType; hint: string }[] = [
  { type: "yesno", hint: "Fiz ou não fiz" },
  { type: "checklist", hint: "Etapas do dia" },
  { type: "qty", hint: "Chegar a uma meta" },
  { type: "atmost", hint: "Não passar do limite" },
  { type: "any", hint: "Todo registro conta" },
  { type: "avoid", hint: "O dia conta sozinho" },
];

const SCHEDULES: { type: ScheduleDto["type"]; label: string }[] = [
  { type: "DAILY", label: "Todo dia" },
  { type: "WEEKDAYS", label: "Dias da semana" },
  { type: "TIMES_PER_WEEK", label: "X por semana" },
  { type: "TIMES_PER_MONTH", label: "X por mês" },
  { type: "EVERY_N", label: "A cada N" },
];

const WEEKDAYS: { day: DayOfWeek; short: string; name: string }[] = [
  { day: "MONDAY", short: "S", name: "segunda" },
  { day: "TUESDAY", short: "T", name: "terça" },
  { day: "WEDNESDAY", short: "Q", name: "quarta" },
  { day: "THURSDAY", short: "Q", name: "quinta" },
  { day: "FRIDAY", short: "S", name: "sexta" },
  { day: "SATURDAY", short: "S", name: "sábado" },
  { day: "SUNDAY", short: "D", name: "domingo" },
];

const UNITS: { unit: "DAYS" | "WEEKS" | "MONTHS"; label: string }[] = [
  { unit: "DAYS", label: "dias" },
  { unit: "WEEKS", label: "semanas" },
  { unit: "MONTHS", label: "meses" },
];

/** Item escolhido no formulário: fundo tingido pela cor do hábito e borda na cor dela. */
function chosen(color: string): CSSProperties {
  return { background: habitWash(color, "tap"), borderColor: color };
}

/** O campo da API (`field`) → o campo do formulário que mostra a mensagem. */
function slotOf(field: string | undefined): string {
  if (!field) return "top";
  if (field.startsWith("goal.target")) return "target";
  if (field.startsWith("goal.increment")) return "increment";
  if (field.startsWith("goal.unit")) return "unit";
  if (field.startsWith("schedule")) return "schedule";
  const time = /^times\[(\d+)]/.exec(field);
  if (time) return `time-${time[1]}`;
  if (field === "times") return "times";
  const stepTime = /^checklist\.steps\[(\d+)]\.time/.exec(field);
  if (stepTime) return `step-time-${stepTime[1]}`;
  if (field.startsWith("checklist")) return "steps";
  if (["name", "description", "category", "allowExtra"].includes(field)) return field;
  return "top";
}

type Props = {
  habit?: HabitDto;
  /** Data de hoje (do /today), usada como início padrão de "A cada N". */
  today?: string;
  onDone: (saved: HabitDto) => void;
  onDeleted?: () => void;
};

/** Criar ou editar um hábito numa tela única que mostra só os campos do tipo e da frequência escolhidos. */
export function HabitForm({ habit, today, onDone, onDeleted }: Props) {
  const [form, setForm] = useState<FormState>(() => (habit ? fromHabit(habit) : emptyForm(today)));
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [confirmDelete, setConfirmDelete] = useState(false);
  const save = useSaveHabit();
  const remove = useDeleteHabit();
  const set = (patch: Partial<FormState>) => setForm((f) => ({ ...f, ...patch }));
  const setSchedule = (patch: Partial<ScheduleDto>) => setForm((f) => ({ ...f, schedule: { ...f.schedule, ...patch } }));
  const quantity = form.type === "qty" || form.type === "atmost" || form.type === "any";

  function submit(e: FormEvent) {
    e.preventDefault();
    setErrors({});
    save.mutate(
      { id: habit?.id, request: toRequest(form, habit?.version) },
      {
        onSuccess: (saved) => onDone(saved),
        onError: (error) => {
          if (!(error instanceof ApiError)) return;
          setErrors({ [error.status === 409 ? "top" : slotOf(error.field)]: messageFor(error.code) });
        },
      },
    );
  }

  const err = (slot: string) =>
    errors[slot] ? (
      <p id={`err-${slot}`} role="alert" className="text-sm text-destructive">
        {errors[slot]}
      </p>
    ) : null;
  const describedBy = (slot: string) => (errors[slot] ? `err-${slot}` : undefined);

  return (
    <form onSubmit={submit} className="flex flex-col gap-6">
      {err("top")}

      <fieldset className="flex flex-col gap-2">
        <legend className="mb-2 text-sm font-semibold">Tipo</legend>
        <div className="grid grid-cols-2 gap-2">
          {TYPES.map((t) => (
            <button
              key={t.type}
              type="button"
              aria-pressed={form.type === t.type}
              onClick={() => set({ type: t.type })}
              className="flex min-h-16 flex-col items-start gap-0.5 rounded-xl border px-3 py-2.5 text-left transition-colors"
              style={form.type === t.type ? chosen(form.color) : undefined}
            >
              <span className="text-sm font-semibold">{typeLabel(t.type)}</span>
              <span className="text-xs text-muted-foreground">{t.hint}</span>
            </button>
          ))}
        </div>
      </fieldset>

      <Field id="name" label="Nome" error={err("name")}>
        <Input id="name" value={form.name} onChange={(e) => set({ name: e.target.value })} aria-describedby={describedBy("name")} className="h-11" />
      </Field>

      <Field id="description" label="Descrição" optional error={err("description")}>
        <Textarea
          id="description"
          rows={3}
          value={form.description}
          onChange={(e) => set({ description: e.target.value })}
          placeholder="Por que esse hábito, como fazer, um lembrete para você."
          aria-describedby={describedBy("description")}
        />
      </Field>

      {form.type === "checklist" && (
        <div className="flex flex-col gap-2">
          <span className="text-sm font-semibold">Etapas</span>
          {form.steps.map((s, i) => (
            <div key={s.id ?? `new-${i}`} className="flex flex-col gap-1.5">
            <div className="flex flex-wrap items-center gap-2">
              <Input
                aria-label={`Etapa ${i + 1}`}
                value={s.title}
                onChange={(e) => set({ steps: form.steps.map((x, j) => (j === i ? { ...x, title: e.target.value } : x)) })}
                className="h-11 min-w-40 flex-1"
              />
              <TimeFields
                value={s.time ?? { start: "", durationMinutes: null }}
                onChange={(time) => set({ steps: form.steps.map((x, j) => (j === i ? { ...x, time } : x)) })}
                startLabel={`Horário da etapa ${i + 1}`}
                durationLabel={`Duração da etapa ${i + 1}, em minutos`}
                describedBy={describedBy(`step-time-${i}`)}
              />
              <Button
                type="button"
                variant="outline"
                size="icon"
                className="size-11"
                aria-label={`Remover etapa ${i + 1}`}
                disabled={form.steps.length <= 1}
                onClick={() => {
                  const steps = form.steps.filter((_, j) => j !== i);
                  set({ steps, required: Math.min(form.required, steps.length) });
                }}
              >
                <X />
              </Button>
            </div>
            {err(`step-time-${i}`)}
            </div>
          ))}
          <Button type="button" variant="outline" className="h-10 border-dashed" onClick={() => set({ steps: [...form.steps, { title: "" }], required: form.required === form.steps.length ? form.steps.length + 1 : form.required })}>
            Adicionar etapa
          </Button>
          <Counter
            label="O dia fecha com"
            value={form.required}
            text={`${form.required} de ${form.steps.length}`}
            min={1}
            max={form.steps.length}
            onChange={(required) => set({ required })}
            decreaseLabel="Menos etapas exigidas"
            increaseLabel="Mais etapas exigidas"
          />
          {err("steps")}
        </div>
      )}

      {quantity && (
        <div className="flex flex-col gap-3">
          <div className="grid grid-cols-2 gap-2">
            {form.type !== "any" && (
              <Field id="target" label={form.type === "atmost" ? "Limite por dia" : "Meta por dia"} error={err("target")}>
                <Input id="target" inputMode="decimal" value={form.target} onChange={(e) => set({ target: e.target.value })} aria-describedby={describedBy("target")} className="h-11" />
              </Field>
            )}
            <Field id="unit" label="Unidade" error={err("unit")}>
              <Input id="unit" value={form.unit} onChange={(e) => set({ unit: e.target.value })} placeholder="ml, páginas…" aria-describedby={describedBy("unit")} className="h-11" />
            </Field>
            <Field id="increment" label="Cada toque soma" error={err("increment")}>
              <Input id="increment" inputMode="decimal" value={form.increment} onChange={(e) => set({ increment: e.target.value })} aria-describedby={describedBy("increment")} className="h-11" />
            </Field>
          </div>
          {form.type !== "any" && (
            <div className="flex items-center justify-between gap-3">
              <Label htmlFor="allowExtra" className="flex flex-col items-start gap-0.5">
                <span>{form.type === "atmost" ? "Permitir passar do limite" : "Permitir passar da meta"}</span>
                <span className="text-xs font-normal text-muted-foreground">Desligado, o + para no alvo.</span>
              </Label>
              <Switch id="allowExtra" checked={form.allowExtra} onCheckedChange={(allowExtra) => set({ allowExtra })} />
            </div>
          )}
          {err("allowExtra")}
        </div>
      )}

      {form.type === "avoid" && (
        <p className="rounded-xl border bg-card px-3.5 py-3 text-sm leading-relaxed text-muted-foreground">
          Cada dia sem recaída conta sozinho. Na tela Hoje, o botão &quot;Recaí&quot; registra quando escapar.
        </p>
      )}

      <fieldset className="flex flex-col gap-3">
        <legend className="mb-2 text-sm font-semibold">Frequência</legend>
        <div className="flex flex-wrap gap-1.5">
          {SCHEDULES.map((s) => (
            <button
              key={s.type}
              type="button"
              aria-pressed={form.schedule.type === s.type}
              onClick={() => setSchedule({ type: s.type })}
              className={cn(
                "h-11 rounded-xl border px-3.5 text-[13px] font-semibold text-muted-foreground transition-colors",
                form.schedule.type === s.type && "text-foreground",
              )}
              style={form.schedule.type === s.type ? chosen(form.color) : undefined}
            >
              {s.label}
            </button>
          ))}
        </div>
        {form.schedule.type === "WEEKDAYS" && (
          <div className="grid grid-cols-7 gap-1.5">
            {WEEKDAYS.map((w) => {
              const on = form.schedule.weekdays?.includes(w.day) ?? false;
              return (
                <button
                  key={w.day}
                  type="button"
                  aria-label={w.name}
                  aria-pressed={on}
                  onClick={() =>
                    setSchedule({ weekdays: on ? (form.schedule.weekdays ?? []).filter((d) => d !== w.day) : [...(form.schedule.weekdays ?? []), w.day] })
                  }
                  className="h-11 rounded-xl border text-[13px] font-semibold"
                  style={on ? { background: form.color, color: "var(--on-habit)", borderColor: form.color } : undefined}
                >
                  {w.short}
                </button>
              );
            })}
          </div>
        )}
        {(form.schedule.type === "TIMES_PER_WEEK" || form.schedule.type === "TIMES_PER_MONTH") && (
          <Counter
            label={form.schedule.type === "TIMES_PER_WEEK" ? "Vezes por semana" : "Vezes por mês"}
            value={form.schedule.times ?? 1}
            text={`${form.schedule.times ?? 1} ${(form.schedule.times ?? 1) === 1 ? "vez" : "vezes"}`}
            min={1}
            max={form.schedule.type === "TIMES_PER_WEEK" ? 7 : 31}
            onChange={(times) => setSchedule({ times })}
            decreaseLabel="Menos vezes"
            increaseLabel="Mais vezes"
          />
        )}
        {form.schedule.type === "EVERY_N" && (
          <div className="flex flex-col gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <Label htmlFor="every">A cada</Label>
              <Input
                id="every"
                inputMode="numeric"
                className="h-11 w-16 text-center"
                value={String(form.schedule.every ?? 1)}
                onChange={(e) => setSchedule({ every: Number(e.target.value) || 0 })}
              />
              <div className="flex gap-0.5 rounded-xl border bg-card p-0.5">
                {UNITS.map((u) => (
                  <button
                    key={u.unit}
                    type="button"
                    aria-pressed={(form.schedule.unit ?? "DAYS") === u.unit}
                    onClick={() => setSchedule({ unit: u.unit })}
                    className={cn("h-11 rounded-lg px-3 text-[13px] font-semibold text-muted-foreground", (form.schedule.unit ?? "DAYS") === u.unit && "text-foreground")}
                    style={(form.schedule.unit ?? "DAYS") === u.unit ? { background: chosen(form.color).background } : undefined}
                  >
                    {u.label}
                  </button>
                ))}
              </div>
            </div>
            <div className="flex items-center justify-between gap-3">
              <Label htmlFor="start">Começando em</Label>
              <Input id="start" type="date" className="h-10 w-auto" value={form.schedule.start ?? ""} onChange={(e) => setSchedule({ start: e.target.value })} />
            </div>
            <div className="flex items-center justify-between gap-3">
              <Label htmlFor="fromLastDone" className="flex flex-col items-start gap-0.5">
                <span>Contar a partir da última vez</span>
                <span className="text-xs font-normal text-muted-foreground">Se fizer antes, o próximo prazo anda junto.</span>
              </Label>
              <Switch id="fromLastDone" checked={form.schedule.fromLastDone ?? false} onCheckedChange={(fromLastDone) => setSchedule({ fromLastDone })} />
            </div>
          </div>
        )}
        {err("schedule")}
      </fieldset>

      {form.type !== "checklist" && (
        <fieldset className="flex flex-col gap-2">
          <legend className="mb-2 text-sm font-semibold">Horários</legend>
          {form.times.length === 0 && <p className="text-sm text-muted-foreground">A qualquer momento</p>}
          {form.times.map((t, i) => (
            <div key={i} className="flex flex-col gap-1.5">
              <div className="flex items-center gap-2">
                <TimeFields
                  value={t}
                  onChange={(time) => set({ times: form.times.map((x, j) => (j === i ? time : x)) })}
                  startLabel={`Horário ${i + 1}`}
                  durationLabel={`Duração do horário ${i + 1}, em minutos`}
                  describedBy={describedBy(`time-${i}`)}
                />
                <Button
                  type="button"
                  variant="outline"
                  size="icon"
                  className="ml-auto size-11"
                  aria-label={`Remover horário ${i + 1}`}
                  onClick={() => set({ times: form.times.filter((_, j) => j !== i) })}
                >
                  <X />
                </Button>
              </div>
              {err(`time-${i}`)}
            </div>
          ))}
          <Button type="button" variant="outline" className="h-11 border-dashed" onClick={() => set({ times: [...form.times, { start: "", durationMinutes: null }] })}>
            Adicionar horário
          </Button>
          {form.type === "yesno" && form.times.length >= 2 && (
            <p className="text-xs text-muted-foreground">Para marcar cada horário separado, use Checklist e dê um horário a cada etapa.</p>
          )}
          {err("times")}
        </fieldset>
      )}

      <fieldset className="flex flex-col gap-2.5">
        <legend className="mb-2 text-sm font-semibold">Cor e ícone</legend>
        {/* Área de toque de 44×44 px (a amostra visível tem 36 px): 4 por linha no celular, 8 a partir do sm. */}
        <div data-slot="swatches" className="grid w-fit grid-cols-[repeat(4,2.75rem)] gap-2 sm:grid-cols-[repeat(8,2.75rem)]">
          {HABIT_COLORS.map((c) => (
            <button
              key={c.hex}
              type="button"
              aria-label={`Cor ${c.name}`}
              aria-pressed={form.color === c.hex}
              onClick={() => set({ color: c.hex })}
              className="flex size-11 items-center justify-center rounded-xl"
            >
              <span
                aria-hidden
                className="size-9 rounded-xl border-[3px]"
                style={{ background: c.hex, borderColor: form.color === c.hex ? "var(--foreground)" : "var(--background)" }}
              />
            </button>
          ))}
        </div>
        <div className="flex flex-wrap gap-2">
          {HABIT_ICONS.map((i) => {
            const on = form.icon === i.name;
            return (
              <button
                key={i.name}
                type="button"
                aria-label={`Ícone ${i.label}`}
                aria-pressed={on}
                onClick={() => set({ icon: i.name })}
                className="flex size-11 items-center justify-center rounded-xl border"
                style={on ? { background: form.color, borderColor: form.color } : undefined}
              >
                <i.icon className={cn("size-5", on && "text-[color:var(--on-habit)]")} aria-hidden />
              </button>
            );
          })}
        </div>
      </fieldset>

      <Field id="category" label="Categoria" optional error={err("category")}>
        <Input id="category" value={form.category} onChange={(e) => set({ category: e.target.value })} aria-describedby={describedBy("category")} className="h-11" />
      </Field>

      <Button type="submit" className="h-11" disabled={save.isPending}>
        {habit ? "Salvar" : "Criar hábito"}
      </Button>

      {habit && (
        <>
          <Button type="button" variant="ghost" className="h-11 text-destructive" onClick={() => setConfirmDelete(true)}>
            Excluir hábito
          </Button>
          <AlertDialog open={confirmDelete} onOpenChange={setConfirmDelete}>
            <AlertDialogContent>
              <AlertDialogHeader>
                <AlertDialogTitle>Excluir hábito?</AlertDialogTitle>
                <AlertDialogDescription>Os registros dele também serão apagados.</AlertDialogDescription>
              </AlertDialogHeader>
              <AlertDialogFooter>
                <AlertDialogCancel>Cancelar</AlertDialogCancel>
                <AlertDialogAction variant="destructive" onClick={() => remove.mutate(habit.id, { onSuccess: () => onDeleted?.() })}>
                  Excluir
                </AlertDialogAction>
              </AlertDialogFooter>
            </AlertDialogContent>
          </AlertDialog>
        </>
      )}
    </form>
  );
}

function Field({ id, label, optional, error, children }: { id: string; label: string; optional?: boolean; error: ReactNode; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-2">
      <Label htmlFor={id}>
        {label}
        {optional && <span className="font-normal text-muted-foreground"> (opcional)</span>}
      </Label>
      {children}
      {error}
    </div>
  );
}

type TimeFieldsProps = {
  value: TimeDraft;
  onChange: (t: TimeDraft) => void;
  startLabel: string;
  durationLabel: string;
  describedBy?: string;
};

/** Início ("HH:mm") e duração opcional em minutos. Quem valida os valores é a API. */
function TimeFields({ value, onChange, startLabel, durationLabel, describedBy }: TimeFieldsProps) {
  return (
    <div className="flex items-center gap-2">
      <Input
        type="time"
        aria-label={startLabel}
        aria-describedby={describedBy}
        value={value.start}
        onChange={(e) => onChange({ ...value, start: e.target.value })}
        className="h-11 w-28"
      />
      <div className="relative">
        <Input
          inputMode="numeric"
          aria-label={durationLabel}
          placeholder="duração"
          value={value.durationMinutes === null ? "" : String(value.durationMinutes)}
          onChange={(e) => {
            const digits = e.target.value.replace(/\D/g, "");
            onChange({ ...value, durationMinutes: digits === "" ? null : Number(digits) });
          }}
          className="h-11 w-24 pr-9"
        />
        <span aria-hidden className="pointer-events-none absolute top-1/2 right-3 -translate-y-1/2 text-xs text-muted-foreground">
          min
        </span>
      </div>
    </div>
  );
}

type CounterProps = {
  label: string;
  value: number;
  text: string;
  min: number;
  max: number;
  onChange: (n: number) => void;
  decreaseLabel: string;
  increaseLabel: string;
};

function Counter({ label, value, text, min, max, onChange, decreaseLabel, increaseLabel }: CounterProps) {
  return (
    <div className="flex items-center justify-between gap-3">
      <span className="text-sm text-muted-foreground">{label}</span>
      <div className="flex items-center gap-2">
        <Button type="button" variant="outline" size="icon" aria-label={decreaseLabel} disabled={value <= min} onClick={() => onChange(value - 1)}>
          <Minus />
        </Button>
        <span className="min-w-16 text-center text-[15px] font-semibold">{text}</span>
        <Button type="button" variant="outline" size="icon" aria-label={increaseLabel} disabled={value >= max} onClick={() => onChange(value + 1)}>
          <Plus />
        </Button>
      </div>
    </div>
  );
}
