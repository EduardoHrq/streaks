import { Droplet, Target } from "lucide-react";
import { habitIcon } from "@/features/habits/icons";

test("ícone conhecido e desconhecido", () => {
  expect(habitIcon("droplet")).toBe(Droplet);
  expect(habitIcon("nao-existe")).toBe(Target);
});
