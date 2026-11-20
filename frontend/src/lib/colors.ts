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
