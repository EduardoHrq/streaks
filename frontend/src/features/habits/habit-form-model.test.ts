import { emptyForm, fromHabit, toRequest, type FormState } from "@/features/habits/habit-form-model";
import { avoid, checklistHabit, habit, yesNo } from "@/test/fixtures";

const base: FormState = { ...emptyForm("2026-11-20"), name: " Água ", description: " Uma garrafa ", category: " Saúde ", color: "#60a5fa", icon: "droplet" };
const common = { name: "Água", description: "Uma garrafa", category: "Saúde", color: "#60a5fa", icon: "droplet", schedule: { type: "DAILY" }, times: [] };

test("sim/não", () => {
  expect(toRequest({ ...base, type: "yesno" })).toEqual({ ...common, kind: "POSITIVE", goal: null, checklist: null, allowExtra: false });
});

test("checklist com etapas novas e existentes", () => {
  const f: FormState = { ...base, type: "checklist", steps: [{ id: "s1", title: "Alongar" }, { title: " Correr " }], required: 1 };
  expect(toRequest(f)).toEqual({
    ...common, kind: "POSITIVE", goal: null, allowExtra: false,
    checklist: { steps: [{ id: "s1", title: "Alongar" }, { title: "Correr" }], required: 1 },
  });
});

test("quantidade, no máximo e qualquer quantidade", () => {
  const q = { ...base, target: "2000", unit: "ml", increment: "250", allowExtra: true };
  expect(toRequest({ ...q, type: "qty" })).toEqual({ ...common, kind: "QUANTITATIVE", checklist: null, allowExtra: true, goal: { target: 2000, unit: "ml", increment: 250, mode: "REACH" } });
  expect(toRequest({ ...q, type: "atmost", target: "3", unit: "xícaras", increment: "1" })).toEqual({
    ...common, kind: "QUANTITATIVE", checklist: null, allowExtra: true, goal: { target: 3, unit: "xícaras", increment: 1, mode: "AT_MOST" },
  });
  expect(toRequest({ ...q, type: "any", unit: "páginas", increment: "1,5" })).toEqual({
    ...common, kind: "QUANTITATIVE", checklist: null, allowExtra: false, goal: { target: 0, unit: "páginas", increment: 1.5, mode: "ANY_AMOUNT" },
  });
});

test("evitar", () => {
  expect(toRequest({ ...base, type: "avoid" })).toEqual({ ...common, kind: "NEGATIVE", goal: null, checklist: null, allowExtra: false });
});

test("frequência manda só os campos do tipo e a versão vai na edição", () => {
  const f: FormState = { ...base, type: "yesno", schedule: { type: "TIMES_PER_WEEK", times: 3, weekdays: ["MONDAY"], every: 2 } };
  expect(toRequest(f, 4)).toMatchObject({ schedule: { type: "TIMES_PER_WEEK", times: 3 }, version: 4 });
  expect(toRequest(f, 4).schedule).toEqual({ type: "TIMES_PER_WEEK", times: 3 });
  const n: FormState = { ...base, type: "yesno", schedule: { type: "EVERY_N", every: 2, unit: "DAYS", start: "2026-11-20", fromLastDone: true, times: 9 } };
  expect(toRequest(n).schedule).toEqual({ type: "EVERY_N", every: 2, unit: "DAYS", start: "2026-11-20", fromLastDone: true });
});

test("fromHabit → toRequest preserva o hábito e os ids das etapas", () => {
  const h = checklistHabit({ version: 3 });
  expect(toRequest(fromHabit(h), h.version).checklist).toEqual({
    steps: [{ id: "s1", title: "Alongar" }, { id: "s2", title: "Correr" }, { id: "s3", title: "Força" }], required: 2,
  });
  expect(fromHabit(habit()).target).toBe("2000");
  expect(fromHabit(yesNo()).type).toBe("yesno");
  expect(fromHabit(avoid()).type).toBe("avoid");
});

test("fromHabit → toRequest preserva os horários e a duração", () => {
  const h = yesNo({ times: [{ start: "10:00", durationMinutes: 30 }, { start: "22:00", durationMinutes: null }] });
  expect(toRequest(fromHabit(h)).times).toEqual([{ start: "10:00", durationMinutes: 30 }, { start: "22:00", durationMinutes: null }]);
  expect(fromHabit(habit()).times).toEqual([]);
});

test("checklist manda times vazio e cada etapa leva o seu horário", () => {
  const h = checklistHabit({
    checklist: {
      steps: [{ id: "s1", title: "Alongar", time: { start: "07:00", durationMinutes: 15 } }, { id: "s2", title: "Correr", time: null }],
      required: 2,
    },
  });
  const f = fromHabit(h);
  expect(f.steps[0].time).toEqual({ start: "07:00", durationMinutes: 15 });
  const r = toRequest({ ...f, times: [{ start: "10:00", durationMinutes: null }] });
  expect(r.times).toEqual([]);
  expect(r.checklist?.steps).toEqual([{ id: "s1", title: "Alongar", time: { start: "07:00", durationMinutes: 15 } }, { id: "s2", title: "Correr" }]);
});
