import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { HabitBlock, habitTint } from "./habit-block";

describe("habitTint", () => {
  it("tinge o fundo da cor até a superfície e a borda levemente", () => {
    const tint = habitTint("#a78bfa");
    expect(tint.background).toBe("linear-gradient(100deg, color-mix(in srgb, #a78bfa var(--tint-block), var(--card)) 0%, var(--card) 70%)");
    expect(tint.borderColor).toBe("color-mix(in srgb, #a78bfa 22%, var(--border))");
  });
});

describe("HabitBlock", () => {
  it("desenha a barra na cor do hábito", () => {
    render(<HabitBlock color="#a78bfa">x</HabitBlock>);
    const bar = screen.getByRole("listitem").querySelector("[data-slot=bar]") as HTMLElement;
    expect(bar.style.background).toBe("rgb(167, 139, 250)");
  });

  it("muted não tinge", () => {
    const { rerender } = render(<HabitBlock color="#a78bfa">x</HabitBlock>);
    const li = screen.getByRole("listitem");
    expect(li.dataset.tone).toBe("tinted");
    expect(li.dataset.habitColor).toBe("#a78bfa");
    rerender(
      <HabitBlock color="#a78bfa" muted>
        x
      </HabitBlock>,
    );
    expect(li.dataset.tone).toBe("muted");
    expect(li.style.background).not.toContain("color-mix");
  });

  it("selected troca a borda tingida pela borda de seleção", () => {
    render(
      <HabitBlock color="#a78bfa" selected>
        x
      </HabitBlock>,
    );
    const li = screen.getByRole("listitem");
    expect(li.dataset.selected).toBe("true");
    expect(li.style.borderColor).toBe("var(--muted-foreground)");
  });

  it("clique no fundo chama onOpen; clique em botão filho não", () => {
    const onOpen = vi.fn();
    render(
      <HabitBlock color="#a78bfa" onOpen={onOpen}>
        <span>texto</span>
        <button type="button">ok</button>
      </HabitBlock>,
    );
    fireEvent.click(screen.getByRole("button"));
    expect(onOpen).not.toHaveBeenCalled();
    fireEvent.click(screen.getByText("texto"));
    expect(onOpen).toHaveBeenCalledTimes(1);
  });
});
