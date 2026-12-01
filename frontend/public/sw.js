// Service worker do Streaks (escrito à mão: o app é um export estático, sem servidor Node).
// - Casco do app (páginas e arquivos do build) fica guardado para abrir sem rede.
// - GET /api/today (sem `date`): rede primeiro; sem rede, devolve a última resposta guardada (só leitura).
// - Outras chamadas à API nunca são guardadas.
const SHELL_CACHE = "streaks-shell-v1";
const STATIC_CACHE = "streaks-static-v1";
// O nome muda quando o formato do /today muda: o activate apaga o Hoje guardado no formato antigo.
const TODAY_CACHE = "streaks-today-v2";
const KEEP = [SHELL_CACHE, STATIC_CACHE, TODAY_CACHE];
const SHELL = ["/", "/habito", "/habito/novo", "/habito/editar", "/habitos", "/ajustes", "/login", "/manifest.webmanifest", "/icons/icon-192.png"];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(SHELL_CACHE).then((cache) => Promise.allSettled(SHELL.map((url) => cache.add(new Request(url, { cache: "reload" }))))),
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((names) => Promise.all(names.filter((n) => !KEEP.includes(n)).map((n) => caches.delete(n))))
      .then(() => self.clients.claim()),
  );
});

async function networkFirst(request, cacheName, fallbackKey) {
  const cache = await caches.open(cacheName);
  try {
    const response = await fetch(request);
    if (response.ok) await cache.put(fallbackKey ?? request, response.clone());
    return response;
  } catch (error) {
    const cached = (await cache.match(fallbackKey ?? request, { ignoreSearch: true })) ?? (await caches.match("/"));
    if (cached) return cached;
    throw error;
  }
}

async function cacheFirst(request) {
  const cached = await caches.match(request);
  if (cached) return cached;
  const response = await fetch(request);
  if (response.ok) (await caches.open(STATIC_CACHE)).put(request, response.clone());
  return response;
}

self.addEventListener("fetch", (event) => {
  const { request } = event;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== self.location.origin) return;

  // Só o Hoje sem data é guardado; com `date` (outro dia) a chamada vai direto para a rede.
  if (url.pathname === "/api/today" && !url.searchParams.has("date")) {
    event.respondWith(networkFirst(request, TODAY_CACHE, "/api/today"));
    return;
  }
  if (url.pathname.startsWith("/api/")) return;
  if (request.mode === "navigate") {
    event.respondWith(networkFirst(request, SHELL_CACHE, url.pathname));
    return;
  }
  if (url.pathname.startsWith("/_next/static/") || url.pathname.startsWith("/icons/")) {
    event.respondWith(cacheFirst(request));
  }
});
