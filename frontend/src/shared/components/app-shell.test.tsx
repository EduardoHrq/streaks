import { screen, within } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import { api } from "@/api/client";
import { server } from "@/test/server";
import { nav } from "@/test/navigation";
import { renderWithClient } from "@/test/render";
import { AppShell } from "@/shared/components/app-shell";

test("casca mostra barra inferior com 3 itens e marca a página atual", () => {
  nav.pathname = "/habitos";
  renderWithClient(<AppShell><p>conteúdo</p></AppShell>);
  const bottom = screen.getByRole("navigation", { name: "Navegação inferior" });
  const links = within(bottom).getAllByRole("link");
  expect(links.map((l) => l.textContent)).toEqual(["Hoje", "Hábitos", "Ajustes"]);
  expect(within(bottom).getByRole("link", { name: "Hábitos" })).toHaveAttribute("aria-current", "page");
  expect(screen.getByText("conteúdo")).toBeInTheDocument();
});

test("sessão expirada leva ao login", async () => {
  renderWithClient(<AppShell><p>x</p></AppShell>);
  server.use(http.get("/api/today", () => HttpResponse.json({ error: "unauthorized", code: "auth.invalidCredentials", message: "x" }, { status: 401 })));
  await api("/today").catch(() => {});
  expect(nav.replace).toHaveBeenCalledWith("/login");
});
