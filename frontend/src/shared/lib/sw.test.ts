import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it, vi } from "vitest";

// O SW só registra em produção, então o e2e (npm run dev) não o exercita: testamos o roteador com `self` falso.
type FetchHandler = (event: { request: unknown; respondWith: (p: Promise<Response>) => void }) => void;
type ActivateHandler = (event: { waitUntil: (p: Promise<unknown>) => void }) => void;

const source = readFileSync(resolve(__dirname, "../../../public/sw.js"), "utf8");
const origin = "http://localhost:3000";

function load() {
  let onFetch: FetchHandler | undefined;
  let onActivate: ActivateHandler | undefined;
  const put = vi.fn();
  const cache = { put, match: vi.fn().mockResolvedValue(undefined), add: vi.fn() };
  const caches = { open: vi.fn().mockResolvedValue(cache), match: vi.fn().mockResolvedValue(undefined), keys: vi.fn(), delete: vi.fn() };
  const fetchMock = vi.fn().mockImplementation(async () => new Response("{}", { status: 200 }));
  const self = {
    location: { origin },
    addEventListener: (type: string, handler: FetchHandler & ActivateHandler) => {
      if (type === "fetch") onFetch = handler;
      if (type === "activate") onActivate = handler;
    },
    skipWaiting: vi.fn(),
    clients: { claim: vi.fn() },
  };
  new Function("self", "caches", "fetch", source)(self, caches, fetchMock);
  async function request(path: string) {
    const respondWith = vi.fn();
    onFetch!({ request: { method: "GET", url: origin + path, mode: "cors" }, respondWith });
    if (respondWith.mock.calls[0]) await respondWith.mock.calls[0][0];
    return { handled: respondWith.mock.calls.length > 0, put };
  }
  /** Roda o `activate` com estes caches existentes; devolve os nomes apagados. */
  async function activate(existing: string[]) {
    caches.keys.mockResolvedValue(existing);
    let done: Promise<unknown> = Promise.resolve();
    onActivate!({ waitUntil: (p) => (done = p) });
    await done;
    return caches.delete.mock.calls.map(([name]) => name as string);
  }
  return { request, activate, caches };
}

describe("service worker: cache do Hoje", () => {
  it("GET /api/today (sem data) passa pelo cache rede-primeiro", async () => {
    const { handled, put } = await load().request("/api/today");
    expect(handled).toBe(true);
    expect(put).toHaveBeenCalledTimes(1);
  });

  it("GET /api/today?date=... não é guardado nem tratado pelo cache", async () => {
    const { handled, put } = await load().request("/api/today?date=2026-11-17");
    expect(handled).toBe(false);
    expect(put).not.toHaveBeenCalled();
  });
});

describe("service worker: troca de versão", () => {
  it("o Hoje guardado no formato antigo (streaks-today) é apagado ao ativar", async () => {
    const sw = load();
    const deleted = await sw.activate(["streaks-today", "streaks-shell-v1", "streaks-static-v1"]);
    expect(deleted).toEqual(["streaks-today"]);
  });

  it("o Hoje novo vai para um cache que o activate mantém", async () => {
    const sw = load();
    await sw.request("/api/today");
    const name = sw.caches.open.mock.calls[0][0] as string;
    expect(name).not.toBe("streaks-today");
    expect(await sw.activate([name])).toEqual([]);
  });
});
