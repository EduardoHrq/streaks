import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import type { TodayDto } from "@/api/types";
import { nav } from "@/test/navigation";
import { server } from "@/test/server";
import { renderWithClient } from "@/test/render";
import { item, today, TODAY } from "@/test/fixtures";
import { addDays } from "@/shared/lib/dates";
import TodayPage from "@/app/(app)/page";

const asked: (string | null)[] = [];

beforeEach(() => {
  asked.length = 0;
  server.use(
    http.get("/api/today", ({ request }) => {
      const date = new URL(request.url).searchParams.get("date");
      asked.push(date);
      const dto: TodayDto = today([item()], date ?? TODAY);
      return HttpResponse.json({ ...dto, weekSummary: { progress: null, days: Array.from({ length: 7 }, (_, i) => ({ date: addDays("2026-11-15", i), progress: null })) } });
    }),
  );
});

test("lê o dia de ?dia= e troca a data mantendo ?habito=", async () => {
  nav.search = new URLSearchParams({ habito: "h-agua", dia: "2026-11-17" });
  renderWithClient(<TodayPage />);
  expect(await screen.findByText("Terça, 17 de novembro")).toBeInTheDocument();
  expect(asked).toContain("2026-11-17");
  await userEvent.click(screen.getByRole("button", { name: "segunda, 16: sem hábitos" }));
  expect(nav.replace).toHaveBeenLastCalledWith("/?habito=h-agua&dia=2026-11-16", { scroll: false });
});

test("escolher hoje tira o ?dia= da URL", async () => {
  nav.search = new URLSearchParams({ dia: "2026-11-17" });
  renderWithClient(<TodayPage />);
  await userEvent.click(await screen.findByRole("button", { name: "sexta, 20: sem hábitos" }));
  expect(nav.replace).toHaveBeenLastCalledWith("/", { scroll: false });
});

test("?dia= inválido é ignorado e mostra hoje", async () => {
  nav.search = new URLSearchParams({ dia: "2026-11-17&x=1" });
  renderWithClient(<TodayPage />);
  expect(await screen.findByText("Sexta, 20 de novembro")).toBeInTheDocument();
  expect(asked.every((d) => d === null)).toBe(true);
});
