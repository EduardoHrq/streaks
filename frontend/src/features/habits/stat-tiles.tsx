import { Check, Flame, Trophy } from "lucide-react";
import type { StatsDto } from "@/api/types";
import { habitTint } from "@/features/habits/habit-block";

/** Sequência atual, maior sequência e dias feitos, como a API calculou, no tingido da cor do hábito. */
export function StatTiles({ stats, color }: { stats: StatsDto; color: string }) {
  const tiles = [
    { icon: Flame, color: "text-orange-400", value: stats.currentStreak, label: "Sequência atual" },
    { icon: Trophy, color: "text-amber-400", value: stats.longestStreak, label: "Maior sequência" },
    { icon: Check, color: "text-green-400", value: stats.totalDoneDays, label: "Dias feitos" },
  ];
  return (
    <div className="grid grid-cols-3 gap-2">
      {tiles.map((t) => (
        <div key={t.label} className="flex flex-col gap-2 rounded-xl border bg-card p-3" style={habitTint(color)}>
          <t.icon className={`size-[18px] ${t.color}`} aria-hidden />
          <span className="flex items-baseline gap-1">
            <span key={t.value} className="text-2xl font-bold animate-in fade-in zoom-in-90 duration-300">{t.value}</span>
            <span className="text-[13px] text-muted-foreground">{t.value === 1 ? "dia" : "dias"}</span>
          </span>
          <span className="text-xs text-muted-foreground">{t.label}</span>
        </div>
      ))}
    </div>
  );
}
