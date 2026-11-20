import type { ApiErrorBody } from "@/api/types";

/** Erro de uma chamada à API. `status` 0 com `code` "network" é falha de rede. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    readonly field?: string,
    message?: string,
  ) {
    super(message ?? code);
    this.name = "ApiError";
  }
}

let onUnauthorized: () => void = () => {};

/** Quem trata a sessão expirada (a casca do app manda para o login). */
export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler;
}

export type ApiInit = RequestInit & { idempotencyKey?: string };

/** Chama `/api{path}` no mesmo endereço do app, com o cookie de login, e devolve o JSON da resposta. */
export async function api<T>(path: string, init: ApiInit = {}): Promise<T> {
  const { idempotencyKey, headers, ...rest } = init;
  const h = new Headers(headers);
  h.set("Accept", "application/json");
  if (rest.body !== undefined && !h.has("Content-Type")) h.set("Content-Type", "application/json");
  if (idempotencyKey) h.set("Idempotency-Key", idempotencyKey);

  let res: Response;
  try {
    res = await fetch(`${window.location.origin}/api${path}`, { ...rest, headers: h, credentials: "same-origin" });
  } catch {
    throw new ApiError(0, "network", undefined, "network error");
  }

  if (res.status === 401 && path !== "/auth/login") onUnauthorized();
  if (!res.ok) {
    const body = (await res.json().catch(() => null)) as ApiErrorBody | null;
    throw new ApiError(res.status, body?.code ?? "unknown", body?.field ?? undefined, body?.message ?? res.statusText);
  }
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}
