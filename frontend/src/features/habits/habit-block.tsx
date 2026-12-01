import type { ComponentProps, CSSProperties, ReactNode } from "react";
import { HabitIcon } from "@/features/habits/habit-icon";
import { isBlockClick } from "@/shared/lib/block-click";
import { habitInk, habitWash } from "@/shared/lib/colors";
import { cn } from "@/shared/lib/utils";

type Props = {
  color: string;
  muted?: boolean;
  selected?: boolean;
  onOpen?: () => void;
  className?: string;
  style?: CSSProperties;
  children: ReactNode;
} & Omit<ComponentProps<"li">, "color">;

/** Fundo e borda tingidos pela cor do hábito: forte à esquerda (16% no escuro, 10% no claro) até a superfície a 70% da largura. */
export function habitTint(color: string): CSSProperties {
  return {
    background: `linear-gradient(100deg, ${habitWash(color, "block", "var(--card)")} 0%, var(--card) 70%)`,
    borderColor: `color-mix(in srgb, ${color} 22%, var(--border))`,
  };
}

/** A peça visual do hábito: fundo e borda tingidos pela cor, barra de 4 px à esquerda. */
export function HabitBlock({ color, muted = false, selected = false, onOpen, className, style, children, onClick, ...rest }: Props) {
  const tint: CSSProperties = muted ? {} : { ...habitTint(color), ...(selected && { borderColor: "var(--muted-foreground)" }) };
  return (
    <li
      {...rest}
      data-habit-color={color}
      data-selected={selected}
      data-tone={muted ? "muted" : "tinted"}
      onClick={(e) => {
        onClick?.(e);
        if (onOpen && isBlockClick(e)) onOpen();
      }}
      className={cn(
        "relative overflow-hidden rounded-xl border bg-card pl-4",
        onOpen && "cursor-pointer",
        muted && "border-dashed bg-transparent",
        selected && "border-muted-foreground",
        className,
      )}
      style={{ ...tint, ...style }}
    >
      <span aria-hidden data-slot="bar" className="absolute inset-y-0 left-0 w-1" style={{ background: color, opacity: muted ? 0.4 : 1 }} />
      {children}
    </li>
  );
}

/** Quadrado arredondado com o ícone do hábito na cor dele (escurecida no claro), sobre um fundo tingido. */
export function HabitIconTile({ icon, color, size = 36 }: { icon: string; color: string; size?: number }) {
  return (
    <span
      className={cn("flex shrink-0 items-center justify-center", size > 36 ? "rounded-xl" : "rounded-lg")}
      style={{ width: size, height: size, background: habitWash(color, "tile", "var(--card)") }}
    >
      <HabitIcon name={icon} className={size > 36 ? "size-6" : "size-5"} style={{ color: habitInk(color) }} aria-hidden />
    </span>
  );
}
