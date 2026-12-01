import type { WeekStart } from "@/api/types";

// Datas da API são datas locais ("2026-11-20"). Toda conta aqui é feita em UTC sobre inteiros,
// nunca com new Date("2026-11-20") no fuso do aparelho, que no Brasil mostraria o dia anterior.

const WEEKDAYS = ["domingo", "segunda", "terça", "quarta", "quinta", "sexta", "sábado"];
const INITIALS = ["D", "S", "T", "Q", "Q", "S", "S"];
const MONTHS = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];
const WEEK_START_INDEX: Record<WeekStart, number> = { SUNDAY: 0, MONDAY: 1, SATURDAY: 6 };

const pad = (n: number) => String(n).padStart(2, "0");
const capitalize = (s: string) => s.charAt(0).toUpperCase() + s.slice(1);

export function parseLocalDate(s: string): { y: number; m: number; d: number } {
  const [y, m, d] = s.split("-").map(Number);
  return { y, m, d };
}

function weekdayIndex(s: string): number {
  const { y, m, d } = parseLocalDate(s);
  return new Date(Date.UTC(y, m - 1, d)).getUTCDay();
}

function daysInMonth(y: number, m: number): number {
  return new Date(Date.UTC(y, m, 0)).getUTCDate();
}

/** "Sexta, 20 de novembro" */
export function formatLongDate(s: string): string {
  const { m, d } = parseLocalDate(s);
  return `${capitalize(WEEKDAYS[weekdayIndex(s)])}, ${d} de ${MONTHS[m - 1]}`;
}

/** "quinta, 19" */
export function formatDayMonth(s: string): string {
  return `${WEEKDAYS[weekdayIndex(s)]}, ${parseLocalDate(s).d}`;
}

/** "3 de março de 2026" */
export function formatFullDate(s: string): string {
  const { y, m, d } = parseLocalDate(s);
  return `${d} de ${MONTHS[m - 1]} de ${y}`;
}

/** D S T Q Q S S */
export function weekdayInitial(s: string): string {
  return INITIALS[weekdayIndex(s)];
}

/** "2026-11-20" → "2026-11" */
export function monthOf(s: string): string {
  return s.slice(0, 7);
}

export function monthRange(ym: string): { from: string; to: string } {
  const [y, m] = ym.split("-").map(Number);
  return { from: `${ym}-01`, to: `${ym}-${pad(daysInMonth(y, m))}` };
}

/** Soma [n] dias (pode ser negativo) a uma data local, em UTC sobre inteiros. */
export function addDays(s: string, n: number): string {
  const { y, m, d } = parseLocalDate(s);
  const t = new Date(Date.UTC(y, m - 1, d + n));
  return `${t.getUTCFullYear()}-${pad(t.getUTCMonth() + 1)}-${pad(t.getUTCDate())}`;
}

/** "10:00:00" → "10:00" */
export function formatTime(s: string): string {
  return s.slice(0, 5);
}

/** 60 → "1h", 90 → "1h30", 45 → "45 min" */
export function formatDuration(min: number): string {
  if (min < 60) return `${min} min`;
  const h = Math.floor(min / 60);
  const r = min % 60;
  return r === 0 ? `${h}h` : `${h}h${pad(r)}`;
}

export function addMonths(ym: string, n: number): string {
  const [y, m] = ym.split("-").map(Number);
  const total = y * 12 + (m - 1) + n;
  return `${Math.floor(total / 12)}-${pad((total % 12) + 1)}`;
}

/** "Novembro de 2026" */
export function formatMonthYear(ym: string): string {
  const [y, m] = ym.split("-").map(Number);
  return `${capitalize(MONTHS[m - 1])} de ${y}`;
}

/** Os dias do mês numa grade semanal: `null` nas casas antes do dia 1, começando no [weekStart] do usuário. */
export function monthGrid(ym: string, weekStart: WeekStart): (string | null)[] {
  const [y, m] = ym.split("-").map(Number);
  const offset = (weekdayIndex(`${ym}-01`) - WEEK_START_INDEX[weekStart] + 7) % 7;
  const days = Array.from({ length: daysInMonth(y, m) }, (_, i) => `${ym}-${pad(i + 1)}`);
  return [...Array<null>(offset).fill(null), ...days];
}

/** As iniciais dos dias na ordem da grade, para o cabeçalho do calendário. */
export function weekdayHeader(weekStart: WeekStart): string[] {
  const start = WEEK_START_INDEX[weekStart];
  return Array.from({ length: 7 }, (_, i) => INITIALS[(start + i) % 7]);
}
