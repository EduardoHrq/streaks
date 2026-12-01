import { expect, test, type Page } from "@playwright/test";

const EMAIL = process.env.E2E_EMAIL ?? "dev@streaks.local";
const PASSWORD = process.env.E2E_PASSWORD ?? "dev-password-123";

async function login(page: Page) {
  await page.goto("/login");
  await page.getByLabel("E-mail").fill(EMAIL);
  await page.getByLabel("Senha").fill(PASSWORD);
  await page.getByRole("button", { name: "Entrar" }).click();
  await expect(page.getByRole("heading", { name: "Hoje" })).toBeVisible();
}

async function createHabit(page: Page, fill: () => Promise<void>) {
  await page.getByRole("banner").getByRole("button", { name: "Novo hábito" }).click();
  const dialog = page.getByRole("dialog");
  await fill();
  await dialog.getByRole("button", { name: "Criar hábito" }).click();
  await expect(dialog).toBeHidden();
}

test("quantidade: somar duas vezes e corrigir ontem", async ({ page }) => {
  const name = `Água ${Date.now()}`;
  await login(page);
  await createHabit(page, async () => {
    const dialog = page.getByRole("dialog");
    await dialog.getByLabel("Nome").fill(name);
    await dialog.getByLabel("Meta por dia").fill("2000");
    await dialog.getByLabel("Unidade").fill("ml");
    await dialog.getByLabel("Cada toque soma").fill("250");
  });

  const row = page.getByRole("list", { name: "A qualquer momento" }).getByRole("listitem").filter({ hasText: name });
  const plus = row.getByRole("button", { name: `Somar 250 ml em ${name}` });
  await plus.click();
  await expect(row.getByText("250 / 2.000 ml")).toBeVisible();
  await plus.click();
  await expect(row.getByText("500 / 2.000 ml")).toBeVisible();

  // Ontem só é corrigível depois do início do hábito: um registro de ontem pela API antecipa o início.
  const { date } = await (await page.request.get("/api/today")).json();
  const [y, m, d] = date.split("-").map(Number);
  const yesterday = new Date(Date.UTC(y, m - 1, d - 1)).toISOString().slice(0, 10);
  const habits = await (await page.request.get("/api/habits")).json();
  const id = habits.find((h: { name: string }) => h.name === name).id;
  expect((await page.request.put(`/api/habits/${id}/entries/${yesterday}`, { data: { value: 1000, steps: [] } })).ok()).toBe(true);
  await page.reload();

  await row.locator('button[aria-label$=": parcial"]:not([disabled])').click();
  const panel = page.getByRole("dialog");
  await panel.getByLabel("Valor do dia (ml)").fill("2000");
  await panel.getByRole("button", { name: "Salvar" }).click();
  await expect(panel).toBeHidden();
  await expect(row.locator('button[aria-label$=": feito"]:not([disabled])')).toBeVisible();
  await expect(row.getByText("500 / 2.000 ml")).toBeVisible();
});

test("sim/não: marcar e desmarcar", async ({ page }) => {
  const name = `Ler ${Date.now()}`;
  await login(page);
  await createHabit(page, async () => {
    const dialog = page.getByRole("dialog");
    await dialog.getByRole("button", { name: /Sim\/não/ }).click();
    await dialog.getByLabel("Nome").fill(name);
  });
  const row = page.getByRole("list", { name: "A qualquer momento" }).getByRole("listitem").filter({ hasText: name });
  await row.getByRole("button", { name: `Marcar ${name} como feito` }).click();
  await expect(row.getByText("Feito")).toBeVisible();
  await row.getByRole("button", { name: `Desmarcar ${name}` }).click();
  await expect(row.getByRole("button", { name: `Marcar ${name} como feito` })).toBeVisible();
});

test("checklist com horários: marcar uma etapa na agenda mantém a outra pendente e sobe a barra de hoje", async ({ page }) => {
  const name = `Olhar e-mail ${Date.now()}`;
  await login(page);
  await createHabit(page, async () => {
    const dialog = page.getByRole("dialog");
    await dialog.getByRole("button", { name: /Checklist/ }).click();
    await dialog.getByLabel("Nome").fill(name);
    while ((await dialog.getByLabel(/^Etapa \d+$/).count()) < 2) await dialog.getByRole("button", { name: "Adicionar etapa" }).click();
    await dialog.getByLabel("Etapa 1", { exact: true }).fill("Manhã");
    await dialog.getByLabel("Horário da etapa 1").fill("10:00");
    await dialog.getByLabel("Etapa 2", { exact: true }).fill("Noite");
    await dialog.getByLabel("Horário da etapa 2").fill("22:00");
  });

  const todayDay = page.getByRole("group", { name: "Dias da semana" }).locator('[aria-current="date"]');
  const percentOf = async () => Number(/(\d+)%/.exec((await todayDay.getAttribute("aria-label")) ?? "")?.[1] ?? NaN);

  await expect(page.getByRole("heading", { name: "10:00" })).toBeVisible();
  const morning = `${name} · Manhã`;
  const night = `${name} · Noite`;
  const section = page.locator("section").filter({ has: page.getByRole("heading", { name: "10:00" }) });
  await expect(section.getByText(morning)).toBeVisible();
  const before = await percentOf();

  await page.getByRole("button", { name: `Marcar ${morning} como feito` }).click();
  await expect(page.getByRole("button", { name: `Desmarcar ${morning}` })).toBeVisible();
  await expect(page.getByRole("button", { name: `Marcar ${night} como feito` })).toBeVisible();
  await expect.poll(percentOf).toBeGreaterThan(before);
});
