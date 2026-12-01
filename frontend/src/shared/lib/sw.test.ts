import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it, vi } from "vitest";

// O SW só registra em produção, então o e2e (npm run dev) não o exercita: testamos o roteador com `self` falso.
type FetchHandler = (event: { request: unknown; respondWith: (p: Promise<Response>) => void }) => void;

const source = readFileSync(resolve(__dirname, "../../../public/sw.js"), "utf8");
const origin = "http://localhost:3000";

function load() {
  let onFetch: FetchHandler | undefined;
  const put = vi.fn();
  const cache = { put, match: vi.fn().mockResolvedValue(undefined), add: vi.fn() };
  const caches = { open: vi.fn().mockResolvedValue(cache), match: vi.fn().mockResolvedValue(undefined), keys: vi.fn(), delete: vi.fn() };
  const fetchMock = vi.fn().mockImplementation(async () => new Response("{}", { status: 200 }));
  const self = {
    location: { origin },
    addEventListener: (type: string, handler: FetchHandler) => {
      if (type === "fetch") onFetch = handler;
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
  return { request };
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
