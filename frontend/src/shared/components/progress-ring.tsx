import type { ReactNode } from "react";

type Props = { fraction: number; color: string; size?: number; stroke?: number; children?: ReactNode };

/** Anel de progresso em SVG: o traço anda suave quando a fração muda (o conic-gradient não anima). */
export function ProgressRing({ fraction, color, size = 48, stroke = 5, children }: Props) {
  const radius = (size - stroke) / 2;
  const circumference = 2 * Math.PI * radius;
  const clamped = Math.min(Math.max(fraction, 0), 1);
  return (
    <span className="relative flex shrink-0 items-center justify-center" style={{ width: size, height: size }}>
      <svg className="absolute inset-0 -rotate-90" width={size} height={size} viewBox={`0 0 ${size} ${size}`} aria-hidden>
        <circle cx={size / 2} cy={size / 2} r={radius} fill="none" stroke="var(--secondary)" strokeWidth={stroke} />
        <circle
          cx={size / 2}
          cy={size / 2}
          r={radius}
          fill="none"
          stroke={color}
          strokeWidth={stroke}
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={circumference * (1 - clamped)}
          className="transition-[stroke-dashoffset] duration-500 ease-out"
          style={{ opacity: clamped === 0 ? 0 : 1 }}
        />
      </svg>
      {children}
    </span>
  );
}
