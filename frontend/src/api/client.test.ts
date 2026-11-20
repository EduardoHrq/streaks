import { http, HttpResponse } from "msw";
import { server } from "@/test/server";
import { api, ApiError, setUnauthorizedHandler } from "@/api/client";

test("422 vira ApiError com code e field", async () => {
  server.use(
    http.post("/api/habits", () =>
      HttpResponse.json(
        { error: "invalid", code: "goal.target.positive", field: "goal.target", message: "target must be > 0" },
        { status: 422 },
      ),
    ),
  );
  const error = await api("/habits", { method: "POST", body: "{}" }).catch((e) => e);
  expect(error).toBeInstanceOf(ApiError);
  expect(error).toMatchObject({ status: 422, code: "goal.target.positive", field: "goal.target" });
});

test("401 chama o handler de não autenticado", async () => {
  const onUnauthorized = vi.fn();
  setUnauthorizedHandler(onUnauthorized);
  server.use(http.get("/api/today", () => HttpResponse.json({ error: "unauthorized", code: "auth.invalidCredentials", message: "x" }, { status: 401 })));
  await expect(api("/today")).rejects.toBeInstanceOf(ApiError);
  expect(onUnauthorized).toHaveBeenCalledTimes(1);
});

test("401 no próprio login não chama o handler", async () => {
  const onUnauthorized = vi.fn();
  setUnauthorizedHandler(onUnauthorized);
  server.use(http.post("/api/auth/login", () => HttpResponse.json({ error: "unauthorized", code: "auth.invalidCredentials", message: "x" }, { status: 401 })));
  await expect(api("/auth/login", { method: "POST", body: "{}" })).rejects.toMatchObject({ code: "auth.invalidCredentials" });
  expect(onUnauthorized).not.toHaveBeenCalled();
});

test("increment manda Idempotency-Key e JSON", async () => {
  let key: string | null = null;
  server.use(
    http.post("/api/habits/h1/entries/2026-11-20/increment", ({ request }) => {
      key = request.headers.get("Idempotency-Key");
      return HttpResponse.json({ habitId: "h1" });
    }),
  );
  await api("/habits/h1/entries/2026-11-20/increment", { method: "POST", idempotencyKey: "k-1" });
  expect(key).toBe("k-1");
});

test("204 devolve undefined e falha de rede vira ApiError network", async () => {
  server.use(http.post("/api/auth/logout", () => new HttpResponse(null, { status: 204 })));
  await expect(api("/auth/logout", { method: "POST" })).resolves.toBeUndefined();
  server.use(http.get("/api/me", () => HttpResponse.error()));
  await expect(api("/me")).rejects.toMatchObject({ status: 0, code: "network" });
});
