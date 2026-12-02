import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "@/test/server";
import { nav } from "@/test/navigation";
import { renderWithClient } from "@/test/render";
import { SettingsScreen } from "@/features/user/settings-screen";

afterEach(() => localStorage.removeItem("streaks.navLabels"));

const me = { id: "u", email: "dev@streaks.local", timezone: "America/Sao_Paulo", weekStart: "MONDAY" };

test("ajustes envia timezone e início da semana", async () => {
  const bodies: unknown[] = [];
  server.use(
    http.get("/api/me", () => HttpResponse.json(me)),
    http.patch("/api/me/settings", async ({ request }) => { const b = await request.json(); bodies.push(b); return HttpResponse.json({ ...me, ...(b as object) }); }),
  );
  renderWithClient(<SettingsScreen />);
  const tz = await screen.findByLabelText("Fuso horário");
  expect(tz).toHaveValue("America/Sao_Paulo");
  await userEvent.selectOptions(tz, "America/Manaus");
  await vi.waitFor(() => expect(bodies).toContainEqual({ timezone: "America/Manaus" }));
  await userEvent.click(screen.getByRole("button", { name: "Domingo" }));
  await vi.waitFor(() => expect(bodies).toContainEqual({ weekStart: "SUNDAY" }));
});

test("sair chama logout e vai para o login", async () => {
  let loggedOut = false;
  server.use(
    http.get("/api/me", () => HttpResponse.json(me)),
    http.post("/api/auth/logout", () => { loggedOut = true; return new HttpResponse(null, { status: 204 }); }),
  );
  renderWithClient(<SettingsScreen />);
  await userEvent.click(await screen.findByRole("button", { name: "Sair" }));
  await vi.waitFor(() => expect(nav.replace).toHaveBeenCalledWith("/login"));
  expect(loggedOut).toBe(true);
});

test("sair de todos os aparelhos encerra as sessões, limpa os dados e vai para o login", async () => {
  let ended = false;
  server.use(
    // Depois de encerradas as sessões, a API não reconhece mais o cookie.
    http.get("/api/me", () => (ended ? HttpResponse.json({ error: "unauthorized", code: "auth.invalidCredentials", message: "x" }, { status: 401 }) : HttpResponse.json(me))),
    http.delete("/api/me/sessions", () => { ended = true; return new HttpResponse(null, { status: 204 }); }),
  );
  const { client } = renderWithClient(<SettingsScreen />);
  await userEvent.click(await screen.findByRole("button", { name: "Sair de todos os aparelhos" }));
  await vi.waitFor(() => expect(nav.replace).toHaveBeenCalledWith("/login"));
  expect(ended).toBe(true);
  expect(client.getQueryData(["me"])).toBeUndefined();
});

test("chave Mostrar nomes na navegação grava a preferência", async () => {
  localStorage.removeItem("streaks.navLabels");
  server.use(http.get("/api/me", () => HttpResponse.json(me)));
  renderWithClient(<SettingsScreen />);
  await userEvent.click(await screen.findByRole("switch", { name: "Mostrar nomes na navegação" }));
  expect(localStorage.getItem("streaks.navLabels")).toBe("1");
});
