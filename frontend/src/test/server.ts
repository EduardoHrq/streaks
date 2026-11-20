import { setupServer } from "msw/node";

/** API simulada dos testes. Cada teste registra o que precisa com `server.use(...)`. */
export const server = setupServer();
