import type { MouseEvent } from "react";

const INTERACTIVE = 'button, a, input, select, textarea, label, [role="button"], [role="dialog"]';

/** Verdadeiro quando o clique caiu no corpo do bloco, e não num controle dentro dele nem num portal. */
export function isBlockClick(e: MouseEvent<HTMLElement>): boolean {
  const target = e.target;
  if (!(target instanceof Element) || !e.currentTarget.contains(target)) return false;
  const control = target.closest(INTERACTIVE);
  return control === null || !e.currentTarget.contains(control) || control === e.currentTarget;
}
