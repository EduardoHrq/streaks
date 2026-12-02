import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { server } from "@/test/server";
import { nav } from "@/test/navigation";
import { renderWithClient } from "@/test/render";
import { LoginScreen } from "./login-screen";

async function fill() {
  await userEvent.type(screen.getByLabelText("E-mail"), "dev@streaks.local");
  await userEvent.type(screen.getByLabelText("Senha"), "uma-senha-qualquer");
  await userEvent.click(screen.getByRole("button", { name: "Entrar" }));
}

test('login com 401 mostra "E-mail ou senha incorretos"', async () => {
  server.use(http.post("/api/auth/login", () => HttpResponse.json({ error: "unauthorized", code: "auth.invalidCredentials", message: "x" }, { status: 401 })));
  renderWithClient(<LoginScreen />);
  await fill();
  expect(await screen.findByRole("alert")).toHaveTextContent("E-mail ou senha incorretos");
  expect(nav.replace).not.toHaveBeenCalled();
});

test("login bloqueado (429) pede para esperar, sem dizer que a senha está errada", async () => {
  server.use(
    http.post("/api/auth/login", () =>
      HttpResponse.json({ error: "too_many_attempts", code: "auth.tooManyAttempts", message: "x" }, { status: 429, headers: { "Retry-After": "900" } }),
    ),
  );
  renderWithClient(<LoginScreen />);
  await fill();
  expect(await screen.findByRole("alert")).toHaveTextContent("Muitas tentativas erradas. Espere 15 minutos e tente de novo.");
  expect(nav.replace).not.toHaveBeenCalled();
});

test("login ok navega para Hoje", async () => {
  let body: unknown;
  server.use(
    http.post("/api/auth/login", async ({ request }) => {
      body = await request.json();
      return new HttpResponse(null, { status: 204 });
    }),
  );
  renderWithClient(<LoginScreen />);
  await fill();
  await vi.waitFor(() => expect(nav.replace).toHaveBeenCalledWith("/"));
  expect(body).toEqual({ email: "dev@streaks.local", password: "uma-senha-qualquer" });
});
