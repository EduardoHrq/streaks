import { habitBadge, habitInk, habitWash, withAlpha } from "@/shared/lib/colors";

test("texto na cor do hábito segue a mistura do tema", () => {
  expect(habitInk("#fbbf24")).toBe("color-mix(in srgb, #fbbf24 var(--habit-ink), var(--foreground))");
});

test("tingido usa a força do tema para cada peça", () => {
  expect(habitWash("#fbbf24", "block", "var(--card)")).toBe("color-mix(in srgb, #fbbf24 var(--tint-block), var(--card))");
  expect(habitWash("#fbbf24", "tap")).toBe("color-mix(in srgb, #fbbf24 var(--tint-tap), transparent)");
});

test("selo do tipo: fundo tingido, borda translúcida e texto legível", () => {
  expect(habitBadge("#fbbf24")).toEqual({
    background: "color-mix(in srgb, #fbbf24 var(--tint-badge), transparent)",
    borderColor: "#fbbf2466",
    color: "color-mix(in srgb, #fbbf24 var(--habit-ink), var(--foreground))",
  });
});

test("withAlpha aceita cor curta e devolve outra notação como veio", () => {
  expect(withAlpha("#000", "99")).toBe("#00000099");
  expect(withAlpha("red", "99")).toBe("red");
});
