"use client";

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { ThemeProvider } from "next-themes";
import { useState, type ReactNode } from "react";
import { ServiceWorker } from "@/shared/components/service-worker";
import { Toaster } from "@/shared/ui/sonner";

/** Leituras tentam de novo; escritas nunca (o "Tentar de novo" do toque é quem repete, com a mesma chave). */
export function makeQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: { retry: 2, staleTime: 15_000, refetchOnWindowFocus: true },
      mutations: { retry: 0 },
    },
  });
}

export function Providers({ children }: { children: ReactNode }) {
  const [client] = useState(makeQueryClient);
  return (
    <QueryClientProvider client={client}>
      <ThemeProvider attribute="class" defaultTheme="dark" enableSystem disableTransitionOnChange>
        {children}
        <Toaster position="top-center" />
        <ServiceWorker />
      </ThemeProvider>
    </QueryClientProvider>
  );
}
