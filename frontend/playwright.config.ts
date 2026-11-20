import { defineConfig, devices } from "@playwright/test";

/**
 * Ponta a ponta contra o backend real em modo dev (rodando antes, em :8080) e o front em `npm run dev`.
 * Ver README: suba o backend com STREAKS_ADMIN_EMAIL/STREAKS_ADMIN_PASSWORD e rode `npm run e2e`.
 */
export default defineConfig({
  testDir: "./e2e",
  timeout: 60_000,
  fullyParallel: false,
  workers: 1,
  reporter: "list",
  use: { baseURL: "http://localhost:3000", trace: "retain-on-failure", locale: "pt-BR", timezoneId: "America/Sao_Paulo" },
  projects: [{ name: "desktop", use: { ...devices["Desktop Chrome"] } }],
  webServer: { command: "npm run dev", url: "http://localhost:3000/login", reuseExistingServer: true, timeout: 120_000 },
});
