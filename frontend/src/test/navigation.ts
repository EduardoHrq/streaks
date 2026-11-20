import { vi } from "vitest";

/** Estado do roteador simulado; cada teste pode trocar `pathname` e `search` antes de renderizar. */
export const nav = {
  pathname: "/",
  search: new URLSearchParams(),
  push: vi.fn(),
  replace: vi.fn(),
  back: vi.fn(),
};

export function resetNav() {
  nav.pathname = "/";
  nav.search = new URLSearchParams();
  nav.push.mockReset();
  nav.replace.mockReset();
  nav.back.mockReset();
}

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: nav.push, replace: nav.replace, back: nav.back, prefetch: vi.fn(), refresh: vi.fn() }),
  usePathname: () => nav.pathname,
  useSearchParams: () => nav.search,
}));
