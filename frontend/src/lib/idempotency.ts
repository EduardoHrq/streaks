/** Uma chave nova por toque de "+". Só o "Tentar de novo" daquele toque reusa a mesma chave. */
export function newKey(): string {
  return crypto.randomUUID();
}
