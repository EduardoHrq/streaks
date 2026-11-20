import { GENERIC_ERROR, messageFor } from "@/shared/lib/error-messages";

test("código conhecido vira texto em pt-BR", () => {
  expect(messageFor("goal.target.positive")).toBe("A meta precisa ser maior que zero.");
  expect(messageFor("entry.limitReached")).toBe("Você já chegou à meta ou ao limite deste dia.");
});

test("código desconhecido cai na mensagem genérica", () => {
  expect(messageFor("x.y")).toBe("Não foi possível salvar. Confira os campos.");
  expect(GENERIC_ERROR).toBe("Não foi possível salvar. Confira os campos.");
});
