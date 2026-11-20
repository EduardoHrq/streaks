import { Ban, BookOpen, Coffee, Droplet, Dumbbell, Footprints, Leaf, Moon, Pencil, Target, type LucideIcon } from "lucide-react";

/** Os ícones que o formulário oferece, pelo nome guardado no hábito. */
export const HABIT_ICONS: { name: string; label: string; icon: LucideIcon }[] = [
  { name: "droplet", label: "gota", icon: Droplet },
  { name: "book-open", label: "livro", icon: BookOpen },
  { name: "footprints", label: "passos", icon: Footprints },
  { name: "dumbbell", label: "peso", icon: Dumbbell },
  { name: "coffee", label: "xícara", icon: Coffee },
  { name: "leaf", label: "folha", icon: Leaf },
  { name: "moon", label: "lua", icon: Moon },
  { name: "pencil", label: "lápis", icon: Pencil },
  { name: "ban", label: "proibido", icon: Ban },
  { name: "target", label: "alvo", icon: Target },
];

/** Ícone pelo nome; nome desconhecido (vindo de outra versão do app) cai no alvo. */
export function habitIcon(name: string): LucideIcon {
  return HABIT_ICONS.find((i) => i.name === name)?.icon ?? Target;
}
