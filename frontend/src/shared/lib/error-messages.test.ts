import { GENERIC_ERROR, messageFor } from "@/shared/lib/error-messages";

test("código conhecido vira texto em pt-BR", () => {
  expect(messageFor("goal.target.positive")).toBe("A meta precisa ser maior que zero.");
  expect(messageFor("entry.limitReached")).toBe("Você já chegou à meta ou ao limite deste dia.");
});

test.each([
  ["habit.times.count", "Use no máximo 6 horários."],
  ["habit.times.duplicate", "Há dois horários iguais."],
  ["habit.times.checklist", "No checklist, o horário fica em cada etapa."],
  ["time.duration.range", "A duração vai de 1 minuto a 24 horas."],
  ["request.timeFormat", "Horário inválido."],
  ["habit.color.format", "Escolha uma das cores da lista."],
  ["habit.icon.format", "Escolha um dos ícones da lista."],
  ["request.crossOrigin", "Pedido recusado por segurança. Recarregue a página e tente de novo."],
  ["auth.tooManyAttempts", "Muitas tentativas erradas. Espere 15 minutos e tente de novo."],
])("código novo %s tem texto próprio", (code, text) => {
  expect(messageFor(code)).toBe(text);
  expect(messageFor(code)).not.toBe(GENERIC_ERROR);
});

test("código desconhecido cai na mensagem genérica", () => {
  expect(messageFor("x.y")).toBe("Não foi possível salvar. Confira os campos.");
  expect(GENERIC_ERROR).toBe("Não foi possível salvar. Confira os campos.");
});
