import type { NextConfig } from "next";

const isProd = process.env.NODE_ENV === "production";

/**
 * Produção: site estático em `out/`, servido por nginx no mesmo endereço da API.
 * Desenvolvimento: sem export, e `/api` vai por proxy para o backend em :8080, para o cookie de login valer
 * (rewrites não funcionam com `output: 'export'`, por isso cada modo tem só o que precisa).
 */
const nextConfig: NextConfig = {
  ...(isProd
    ? { output: "export", images: { unoptimized: true } }
    : {
        async rewrites() {
          return [{ source: "/api/:path*", destination: "http://localhost:8080/api/:path*" }];
        },
      }),
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
