import { defineConfig } from "vitest/config";

// Fuso fixo: no Brasil, ler "2026-11-20" como UTC mostra o dia 19; os testes de data precisam desse fuso para pegar o erro.
process.env.TZ = "America/Sao_Paulo";
import react from "@vitejs/plugin-react";
import tsconfigPaths from "vite-tsconfig-paths";

export default defineConfig({
  plugins: [tsconfigPaths(), react()],
  test: {
    environment: "jsdom",
    environmentOptions: { jsdom: { url: "http://localhost:3000/" } },
    setupFiles: ["./src/test/setup.ts"],
    globals: true,
    css: false,
    include: ["src/**/*.test.{ts,tsx}"],
  },
});
