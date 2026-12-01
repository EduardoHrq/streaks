/** Paleta do formulário: tons claros que funcionam sobre o fundo escuro. */
export const HABIT_COLORS = [
  { hex: "#60a5fa", name: "azul" },
  { hex: "#4ade80", name: "verde" },
  { hex: "#fb923c", name: "laranja" },
  { hex: "#fbbf24", name: "amarelo" },
  { hex: "#a78bfa", name: "roxo" },
  { hex: "#f472b6", name: "rosa" },
  { hex: "#22d3ee", name: "ciano" },
  { hex: "#f87171", name: "vermelho" },
] as const;

/** "#abc" ou "#aabbcc" com transparência em hex ("99", "4d"). Outra notação volta como veio. */
export function withAlpha(color: string, alpha: string): string {
  const short = /^#([0-9a-f])([0-9a-f])([0-9a-f])$/i.exec(color);
  if (short) return `#${short[1]}${short[1]}${short[2]}${short[2]}${short[3]}${short[3]}${alpha}`;
  return /^#[0-9a-f]{6}$/i.test(color) ? `${color}${alpha}` : color;
}

/**
 * Texto e ícone desenhados na cor do hábito. No escuro a cor sai pura (`--habit-ink: 100%`);
 * no claro ela é misturada ao texto do tema para passar de 4,5:1 sobre o fundo tingido.
 */
export function habitInk(color: string): string {
  return `color-mix(in srgb, ${color} var(--habit-ink), var(--foreground))`;
}

/** Peças tingidas pela cor do hábito; a força de cada uma vem do tema (`--tint-*` em globals.css). */
export type WashLevel = "block" | "tap" | "tile" | "badge";

/** A cor do hábito na força da peça, por cima de `base` (transparente por padrão). */
export function habitWash(color: string, level: WashLevel, base = "transparent"): string {
  return `color-mix(in srgb, ${color} var(--tint-${level}), ${base})`;
}

/** O selo do tipo do hábito: fundo tingido, borda translúcida e texto legível nos dois temas. */
export function habitBadge(color: string): { background: string; borderColor: string; color: string } {
  return { background: habitWash(color, "badge"), borderColor: withAlpha(color, "66"), color: habitInk(color) };
}
