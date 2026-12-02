export const GENERIC_ERROR = "Não foi possível salvar. Confira os campos.";

/** Texto em pt-BR para cada `code` de erro da API (ver backend `ErrorCode`). */
const MESSAGES: Record<string, string> = {
  "habit.name.length": "O nome precisa ter de 1 a 80 caracteres.",
  "habit.category.length": "A categoria pode ter no máximo 40 caracteres.",
  "habit.description.length": "A descrição pode ter no máximo 500 caracteres.",
  "auth.tooManyAttempts": "Muitas tentativas erradas. Espere 15 minutos e tente de novo.",
  "habit.color.format": "Escolha uma das cores da lista.",
  "habit.icon.format": "Escolha um dos ícones da lista.",
  "habit.checklist.kind": "Checklist só existe em hábitos do tipo Sim/não.",
  "habit.negative.goal": "Hábitos de evitar não têm meta.",
  "habit.allowExtra.mode": "Permitir extras só vale para Quantidade e No máximo.",
  "habit.versionConflict": "Este hábito mudou em outro aparelho. Recarregue para ver a versão atual.",
  "habit.times.count": "Use no máximo 6 horários.",
  "habit.times.duplicate": "Há dois horários iguais.",
  "habit.times.checklist": "No checklist, o horário fica em cada etapa.",
  "time.duration.range": "A duração vai de 1 minuto a 24 horas.",
  "request.timeFormat": "Horário inválido.",
  "request.crossOrigin": "Pedido recusado por segurança. Recarregue a página e tente de novo.",
  "goal.target.positive": "A meta precisa ser maior que zero.",
  "goal.target.negative": "A meta não pode ser negativa.",
  "goal.increment.positive": "Cada toque precisa somar mais que zero.",
  "goal.unit.length": "A unidade pode ter no máximo 20 caracteres.",
  "amount.format": "Use até 3 casas decimais e um valor menor que um bilhão.",
  "checklist.step.title": "Cada etapa precisa de um nome de 1 a 80 caracteres.",
  "checklist.steps.count": "O checklist precisa ter de 1 a 20 etapas.",
  "checklist.steps.duplicateId": "Há etapas repetidas no checklist.",
  "checklist.steps.unknownId": "Uma etapa não existe mais. Recarregue o hábito.",
  "checklist.required.range": "O mínimo de etapas precisa estar entre 1 e o total.",
  "schedule.timesPerWeek.range": "Escolha de 1 a 7 vezes por semana.",
  "schedule.timesPerMonth.range": "Escolha de 1 a 31 vezes por mês.",
  "schedule.weekdays.empty": "Escolha pelo menos um dia da semana.",
  "schedule.every.min": "O intervalo precisa ser de pelo menos 1.",
  "schedule.monthWeekday.unit": "Essa opção só vale para intervalos em meses.",
  "entry.value.invalid": "Valor inválido: use um número positivo com até 3 casas decimais.",
  "entry.steps.unknown": "Uma etapa não existe mais. Recarregue o hábito.",
  "entry.idempotencyKey.length": "Não foi possível registrar. Tente de novo.",
  "entry.futureDate": "Não dá para registrar um dia que ainda não chegou.",
  "entry.limitReached": "Você já chegou à meta ou ao limite deste dia.",
  "history.range": "Intervalo de datas inválido.",
  "settings.timezone.unknown": "Fuso horário desconhecido.",
  "settings.weekStart.invalid": "A semana pode começar na segunda, no sábado ou no domingo.",
  "user.password.length": "A senha é curta demais.",
  "request.required": "Preencha este campo.",
  "request.unknownValue": "Valor não reconhecido.",
  "request.dateFormat": "Data inválida.",
  "request.malformed": GENERIC_ERROR,
  notFound: "Não encontrado. Ele pode ter sido excluído.",
  "auth.invalidCredentials": "E-mail ou senha incorretos.",
  network: "Sem conexão com o servidor.",
};

export const LOAD_ERROR = "Não foi possível carregar. Verifique a conexão e tente de novo.";

/** Mensagem para uma leitura que falhou: só 404 vira "não encontrado"; o resto é conexão ou servidor. */
export function loadErrorMessage(error: unknown): string {
  const status = (error as { status?: number } | null)?.status;
  return status === 404 ? MESSAGES.notFound : LOAD_ERROR;
}

export function messageFor(code: string): string {
  return MESSAGES[code] ?? GENERIC_ERROR;
}
