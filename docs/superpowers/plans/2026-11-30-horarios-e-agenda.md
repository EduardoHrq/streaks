# Horários e Hoje com agenda: plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Dar horários (início e duração opcional) aos hábitos e às etapas de checklist, e transformar a tela Hoje numa agenda de qualquer dia: faixa da semana com progresso, "A qualquer momento", um bloco por horário e "Fora do dia".

**Architecture:** O domínio ganha:
- o value object `TimeSlot`;
- `Habit.times` e `Substep.time`;
- `HabitHistory.isDueOn(day)`;
- a disposição da agenda (`agendaOf`);
- o progresso por dia e por semana (`weekProgress`).

O caso de uso `GetToday` passa a aceitar uma data e devolve seções e resumo da semana prontos. A API só acrescenta campos (`/today?date=`, `sections`, `weekSummary`, `times`, `time`). O front desenha a agenda a partir das seções, sem agrupar nem calcular.

**Tech Stack:** Kotlin + Quarkus (Maven multi-módulo), Postgres com JDBC e Flyway, Next.js 16 estático, TanStack Query, Vitest + MSW, Playwright.

**Spec:** `docs/superpowers/specs/2026-11-30-agenda-horarios-estilo-design.md`, seções 7 a 9. **Depende do plano** `2026-11-30-toque-e-estilo-cor-viva.md`: a agenda usa `HabitBlock`, `HabitIconTile` e o `TapButton` restilizado.

## Global Constraints

- `domain` e `application` sem Quarkus, Jakarta ou JDBC; toda regra de hábito no `domain`, com teste lá.
- "Hoje" sempre `User.today(clock)`; nunca `LocalDate.now()` no domínio.
- Toda consulta filtra por `user_id`; SQL só com `?`.
- Migração nova `V4__habit_times.sql`, que **só acrescenta**; nunca editar V1–V3.
- A API só acrescenta: sem `date`, o `/today` responde como antes, com campos novos a mais.
- **Horário não muda regra:** conclusão, sequência, estado, meta e força não leem `times` nem `Substep.time`.
- `TimeSlot`: início `HH:mm` (sem segundos), duração opcional em minutos de **1 a 1440**; o fim pode passar da meia-noite.
- `Habit.times`: de **0 a 6**, sem início repetido, guardado e devolvido em ordem de início; **proibido em checklist** (o horário mora nas etapas).
- Códigos novos, com texto em `frontend/src/shared/lib/error-messages.ts`:
  - `habit.times.count`;
  - `habit.times.duplicate`;
  - `habit.times.checklist`;
  - `time.duration.range`;
  - `request.timeFormat`.
- O front não agrupa, não ordena por horário e não calcula progresso; datas só com `src/shared/lib/dates.ts`; nada de atualização otimista.
- "Pronto quando": `./mvnw test` passa; `npm test && npm run lint && npm run build` passa.

## Review Focus

1. **O PWA offline guarda a agenda de outro dia como "último Hoje".** O `sw.js` cacheia todo `GET /api/today`, e depois disso um `?date=` passado sobrescreve o Hoje offline. Só a chamada sem `date` pode ir para o cache. Teste na Task 10.
2. **Etapa removida ou horário apagado depois de marcado:** `checkedSteps` com id que não existe mais não pode quebrar a agenda nem o `stepDone`. Teste na Task 5.
3. **Data muito antiga ou anterior à criação do hábito no `?date=`:** o hábito não aparece como devido antes de `startedAt`, e a resposta não fica lenta nem incompleta fora da janela de 400 dias. Teste na Task 4 (`isDueOn` antes do início) e na Task 7 (data fora da janela).
4. **Hábito editado num front antigo** (sem `times`): a edição apaga os horários. É aceito pelo spec, mas o `HabitRequest` sem o campo precisa continuar válido. Teste na Task 3.
5. **Toque duplo ou rápido em duas linhas de etapa do mesmo checklist:** cada `PUT` manda a lista `steps` inteira, e a segunda resposta não pode desfazer a primeira. A linha precisa partir do `checkedSteps` mais recente do cache e ficar travada enquanto envia. Teste na Task 13.

---

### Task 1: `TimeSlot`, `Habit.times` e `Substep.time` no domínio

**Files:**
- Create: `backend/domain/src/main/kotlin/app/streaks/domain/habit/TimeSlot.kt`
- Modify: `backend/domain/src/main/kotlin/app/streaks/domain/habit/Habit.kt`, `Checklist.kt`, `backend/domain/src/main/kotlin/app/streaks/domain/shared/ErrorCode.kt`
- Test: `backend/domain/src/test/kotlin/app/streaks/domain/habit/HabitTest.kt`, `Fixtures.kt` (parâmetro `times` no `habit(...)`)

**Interfaces:**
- Produces:
  - `data class TimeSlot(val start: LocalTime, val durationMinutes: Int? = null) { val end: LocalTime? }`. O `start` tem segundos e nanos zerados, e o `end` é `start.plusMinutes(durationMinutes)` (dá a volta na meia-noite).
  - `Habit.times: List<TimeSlot> = emptyList()`, também como parâmetro de `Habit.create`, que ordena por `start`.
  - `Substep.time: TimeSlot? = null`.
  - `ErrorCode.HABIT_TIMES_COUNT = "habit.times.count"`, `HABIT_TIMES_DUPLICATE = "habit.times.duplicate"`, `HABIT_TIMES_CHECKLIST = "habit.times.checklist"`, `TIME_DURATION_RANGE = "time.duration.range"`, `REQUEST_TIME_FORMAT = "request.timeFormat"`.
- Validação (campos exatos):
  - em `Habit.init`:
    - `times` com mais de 6 → `("times", HABIT_TIMES_COUNT)`;
    - início repetido → `("times", HABIT_TIMES_DUPLICATE)`;
    - `checklist != null && times.isNotEmpty()` → `("times", HABIT_TIMES_CHECKLIST)`;
    - duração fora de 1..1440 no índice `i` → `("times[i].durationMinutes", TIME_DURATION_RANGE)`;
  - em `Checklist.init`: duração inválida na etapa `i` → `("checklist.steps[i].time.durationMinutes", TIME_DURATION_RANGE)`.

- [ ] **Step 1: Escrever os testes que falham** (em `HabitTest`, com o helper `invalid`)
  - `` `horarios acima de 6 sao invalidos` ``: 7 horários → `("times","habit.times.count")`. Com 6, o hábito é válido.
  - `` `horario repetido e invalido` ``: `10:00` duas vezes → `habit.times.duplicate`.
  - `` `checklist nao aceita horarios no habito` ``.
  - `` `duracao fora de 1 a 1440 e invalida` ``: `0` e `1441` no índice 1 → campo `"times[1].durationMinutes"`. `1440` e `null` são válidos.
  - `` `horarios ficam em ordem de inicio` ``: criar com `[22:00, 10:00]` → `times.map{it.start}` igual a `[10:00, 22:00]`.
  - `` `fim passa da meia-noite` ``: `TimeSlot(23:30, 60).end` igual a `00:30`.
  - `` `etapa com duracao invalida aponta o indice` ``: etapa 2 → `"checklist.steps[2].time.durationMinutes"`.

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd backend && ./mvnw -pl domain test -Dtest=HabitTest`. Expected: FAIL (compilação).

- [ ] **Step 3: Implementar** o `TimeSlot`, os campos novos e as validações acima.

- [ ] **Step 4: Rodar e ver passar**

Run: `./mvnw -pl domain test`. Expected: PASS (os testes antigos continuam verdes).

- [ ] **Step 5: Commit**

```bash
git add backend/domain
git commit -m "feat(domain): horários em hábitos e em etapas de checklist"
```

### Task 2: Gravar e ler horários (migração V4)

**Files:**
- Create: `backend/adapter-persistence/src/main/resources/db/migration/V4__habit_times.sql`
- Modify: `backend/adapter-persistence/src/main/kotlin/app/streaks/adapter/persistence/habit/JdbcHabitRepository.kt`
- Test: `backend/bootstrap/src/test/kotlin/app/streaks/adapter/persistence/PersistenceTest.kt`

**Interfaces:**
- Consumes: `TimeSlot`, `Habit.times`, `Substep.time` (Task 1).

- [ ] **Step 1: Escrever o teste que falha**
  - `` `grava e le horarios do habito e das etapas` ``: inserir um hábito com `times = [10:00/null, 22:00/30]` e um checklist com etapas `10:00/15` e sem horário. `find` devolve os mesmos valores.
  - `update` trocando os horários por `[08:00]` → `find` devolve só `08:00`.
  - Um hábito de outro usuário com horários não vaza no `list` do primeiro.

- [ ] **Step 2: Rodar e ver falhar**

Run: `./mvnw -pl bootstrap test -Dtest=PersistenceTest` (com o Docker ligado). Expected: FAIL.

- [ ] **Step 3: Implementar**

- `V4__habit_times.sql`:

```sql
-- Horários de hábitos sem checklist e de cada etapa de checklist. Só acrescenta.
CREATE TABLE habit_times (
    habit_id         uuid NOT NULL REFERENCES habits (id) ON DELETE CASCADE,
    position         int  NOT NULL,
    start_time       time NOT NULL,
    duration_minutes int,
    PRIMARY KEY (habit_id, position)
);
ALTER TABLE habit_substeps ADD COLUMN start_time time;
ALTER TABLE habit_substeps ADD COLUMN duration_minutes int;
```

- `JdbcHabitRepository`:
  - `writeChildren` grava `habit_times` (e o update apaga antes, como já faz com `habit_substeps`) e as colunas novas da etapa;
  - `load` lê `habit_times` com `habit_id = ANY(?::uuid[]) ORDER BY position`, no mesmo molde das etapas.

- [ ] **Step 4: Rodar e ver passar**

Run: `./mvnw -pl bootstrap test -Dtest=PersistenceTest`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/adapter-persistence backend/bootstrap/src/test
git commit -m "feat(persistence): tabela habit_times e horário nas etapas (V4)"
```

### Task 3: Horários no caso de uso e na API de hábitos

**Files:**
- Modify:
  - `backend/application/src/main/kotlin/app/streaks/application/habit/HabitCommand.kt`;
  - os casos de uso que montam o `Habit` a partir do comando;
  - `backend/adapter-web/src/main/kotlin/app/streaks/adapter/web/habit/HabitDtos.kt`, `HabitMapping.kt`;
  - `backend/adapter-web/src/main/kotlin/app/streaks/adapter/web/common/Parsing.kt`.
- Test: `backend/application/src/test/kotlin/app/streaks/application/habit/HabitUseCasesTest.kt`, `backend/bootstrap/src/test/kotlin/app/streaks/adapter/web/HabitApiTest.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces:
  - `HabitCommand.times: List<TimeSlot> = emptyList()` e `StepInput.time: TimeSlot? = null`;
  - `TimeSlotDto(val start: String, val durationMinutes: Int? = null)`, com `start` em `"HH:mm"`;
  - `HabitDto.times: List<TimeSlotDto>` e `StepDto.time: TimeSlotDto?`;
  - `HabitRequest.times: List<TimeSlotDto> = emptyList()` e `StepRequest.time: TimeSlotDto? = null`;
  - `parseTime(field: String, raw: String): LocalTime`. Aceita exatamente `^\d{2}:\d{2}$` com hora válida; senão lança `DomainError.Invalid(field, REQUEST_TIME_FORMAT, …)`.
  - Os campos do erro de formato são `"times[i].start"` e `"checklist.steps[i].time.start"`.

- [ ] **Step 1: Escrever os testes que falham**
  - `HabitUseCasesTest`: `` `criar e editar preserva horarios e horario das etapas` ``. Editar uma etapa existente (com `id`) mudando só o horário mantém o mesmo `SubstepId`.
  - `HabitApiTest`:
    - `POST /api/habits` com `times:[{"start":"22:00"},{"start":"10:00","durationMinutes":60}]` → `201`, e o `GET` devolve `times` como `[{"start":"10:00","durationMinutes":null},{"start":"22:00",…}]` nessa ordem.
    - `"start":"9:00"` → `422` com `code` `request.timeFormat` e `field` `times[0].start`.
    - Checklist com `times` → `422` com `habit.times.checklist`.
    - `PATCH` sem o campo `times` (front antigo) → `200`, e os horários ficam vazios (Review Focus 4).

- [ ] **Step 2: Rodar e ver falhar**

Run: `./mvnw -pl application,bootstrap -am test -Dtest='HabitUseCasesTest,HabitApiTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: FAIL.

- [ ] **Step 3: Implementar** o mapeamento DTO ↔ comando ↔ domínio, com `parseTime` e a saída `start` formatada como `HH:mm`.

- [ ] **Step 4: Rodar e ver passar.** O mesmo comando, e depois `./mvnw test`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend
git commit -m "feat(api): horários no cadastro de hábitos e de etapas"
```

### Task 4: `isDueOn(day)`: devido em qualquer dia

**Files:**
- Modify: `backend/domain/src/main/kotlin/app/streaks/domain/history/HabitHistory.kt`
- Test: `backend/domain/src/test/kotlin/app/streaks/domain/history/DueOnTest.kt` (novo)

**Interfaces:**
- Produces: `HabitHistory.isDueOn(day: LocalDate): Boolean`. `isDueToday()` passa a ser `isDueOn(today)`.

Regra (spec 8.4), na ordem:
1. Dia neutro → `false`.
2. `day < startedAt` → `false`.
3. `NEGATIVE` → `true`.
4. Hábito por período → `doneInPeriodBefore(day) < times || (day <= today && há registro em day)`. O `doneInPeriodBefore` conta os dias feitos do período de `day` **antes de** `day`; como `doneDays` só vai até hoje, isso já é a projeção para o futuro.
5. Senão → `isScheduled(day)`. O `lastDoneBefore` usa só os dias feitos até hoje, o que já projeta o futuro.

- [ ] **Step 1: Escrever os testes que falham** (`TODAY = 2026-11-19`, quinta; semana começando na segunda)
  - `` `diario e devido no passado e no futuro` ``: 17 e 23 → `true`.
  - `` `dias da semana seguem o calendario` ``: `Weekdays(MON, WED)` → 18 `true`, 17 `false`, 23 `true`.
  - `` `semanal com cota cumprida antes do dia nao e devido` ``: `TimesPerWeek(2)` feito em 16 e 17 → 16 `true`, 17 `true` (há registro), 18 `false`, 19 `false`, 20 `false`, 23 `true`.
  - `` `semanal com cota aberta e devido ate o fim da semana` ``: `TimesPerWeek(2)` feito só em 16 → 18 `true`, 20 `true`.
  - `` `a cada 3 dias a partir da ultima vez projeta o proximo` ``: `EveryN(3, DAYS, fromLastDone = true)` feito em 16 → 18 `false`, 19 `true`. No futuro, o resultado bate com `schedule.isScheduledOn(day, lastDoneBefore)`.
  - `` `antes do inicio nunca e devido` ``: criado em 18 → 17 `false` (Review Focus 3).
  - `` `isDueOn de hoje e igual ao isDueToday antigo` ``: para cada frequência das fixtures, com e sem registro hoje.

- [ ] **Step 2: Rodar e ver falhar**

Run: `./mvnw -pl domain test -Dtest=DueOnTest`. Expected: FAIL.

- [ ] **Step 3: Implementar** `isDueOn` e `doneInPeriodBefore`.

- [ ] **Step 4: Rodar e ver passar.** Run: `./mvnw -pl domain test`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/domain
git commit -m "feat(domain): devido em qualquer dia, com projeção para o futuro"
```

### Task 5: Disposição da agenda

**Files:**
- Create: `backend/domain/src/main/kotlin/app/streaks/domain/history/Agenda.kt`
- Test: `backend/domain/src/test/kotlin/app/streaks/domain/history/AgendaTest.kt`

**Interfaces:**
- Consumes: `Habit.times`, `Substep.time` (Task 1).
- Produces:
  - `enum class AgendaSectionKind { ANYTIME, TIMED, OFF_DAY }`;
  - `data class AgendaInput(val habit: Habit, val due: Boolean, val checkedSteps: Set<SubstepId>)`;
  - `data class AgendaRow(val habitId: HabitId, val stepId: SubstepId?, val slot: TimeSlot?, val stepDone: Boolean?)`;
  - `data class AgendaSection(val kind: AgendaSectionKind, val start: LocalTime?, val rows: List<AgendaRow>)`;
  - `fun agendaOf(inputs: List<AgendaInput>): List<AgendaSection>`.
- Regras (spec 8.3):
  - Seções na ordem ANYTIME, TIMED por `start` crescente e OFF_DAY. Seção vazia não aparece.
  - Dentro de cada seção, as linhas ficam por `habit.sortOrder` e depois pela posição da etapa.
  - `stepDone` só existe em linha de etapa (`stepId in checkedSteps`).

- [ ] **Step 1: Escrever o teste que falha** `` `monta as secoes da agenda` ``

Entradas:
- A: Sim/não sem horário, `sortOrder 0`.
- B: quantidade com horários `15:00` e `10:00`, `sortOrder 1`.
- C: checklist com as etapas `s1` "Manhã" `10:00`, `s2` "Noite" `22:00` e `s3` "Extra" sem horário, `checkedSteps={s1}`, `sortOrder 2`.
- D: checklist sem horários, `sortOrder 3`.
- E: não devido, com horário `08:00`, `sortOrder 4`.

Esperado:

```
ANYTIME null: [A, C·s3 (stepDone=false), D (stepId=null)]
TIMED 10:00:  [B (slot 10:00), C·s1 (stepDone=true)]
TIMED 15:00:  [B (slot 15:00)]
TIMED 22:00:  [C·s2 (stepDone=false)]
OFF_DAY null: [E (slot=null)]
```

Mais dois testes:
- `` `sem nada devido so ha OFF_DAY` ``;
- `` `checkedSteps com id que nao existe e ignorado` `` (Review Focus 2).

- [ ] **Step 2: Rodar e ver falhar.** Run: `./mvnw -pl domain test -Dtest=AgendaTest`. Expected: FAIL.

- [ ] **Step 3: Implementar** `agendaOf`.

- [ ] **Step 4: Rodar e ver passar.** Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/domain
git commit -m "feat(domain): disposição da agenda por horário"
```

### Task 6: Progresso do dia e da semana

**Files:**
- Create: `backend/domain/src/main/kotlin/app/streaks/domain/history/WeekProgress.kt`
- Test: `backend/domain/src/test/kotlin/app/streaks/domain/history/WeekProgressTest.kt`

**Interfaces:**
- Consumes: `HabitHistory.isDueOn`, `HabitHistory.cell` (Task 4).
- Produces:
  - `fun HabitHistory.progressValueOn(day: LocalDate): Double?`, em que `null` = fora da conta;
  - `data class DayProgress(val date: LocalDate, val progress: Double?)`;
  - `data class WeekProgress(val days: List<DayProgress>, val progress: Double?)`;
  - `fun weekProgress(histories: List<HabitHistory>, weekDays: List<LocalDate>, today: LocalDate): WeekProgress`.
- `progressValueOn(day)`, na ordem (spec 8.2):
  1. `day > today` ou `!isDueOn(day)` → `null`.
  2. Estado `OFF`, `COVERED`, `BEFORE_START` ou `FUTURE` → `null`.
  3. Hábito por período → `1.0` se `DONE`, senão `null` (decisão do dono).
  4. Hoje, "Evitar" sem recaída → `1.0` (a célula já é `DONE`). Hoje, "No máximo" com registro e `isDoneEntry` → `1.0`; sem registro → `0.0`.
  5. `DONE` → `1.0`; `PARTIAL` → `fraction`; o resto → `0.0`.
- Dia = média dos valores não nulos, ou `null` se não houver nenhum. Semana = média de todos os valores não nulos dos dias `≤ today`, juntos (não a média das médias).

- [ ] **Step 1: Escrever os testes que falham** (semana de 16 a 22/11, `TODAY` 19)
  - `` `sim-nao diario soma por dia e na semana` ``: feito em 16 e 17, perdido em 18, pendente em 19 → dias `[1.0, 1.0, 0.0, 0.0, null, null, null]`, semana `0.5`.
  - `` `quantidade parcial vale a fracao` ``: meta 2.000, registro de 750 hoje → dia 19 = `0.375`.
  - `` `evitar limpo hoje vale 1 e recaida vale 0` ``: recaída em 17 → 17 `0.0`, 19 `1.0`.
  - `` `no maximo hoje dentro do limite vale 1 e sem registro vale 0` ``.
  - `` `semanal so conta onde foi feito` ``: `TimesPerWeek(3)` feito só em 16, junto com um diário pendente hoje → 16 = média de (diário, 1.0); 19 = só o diário (`0.0`); 17 e 18 sem o semanal.
  - `` `antes do inicio fica fora` ``: criado em 18 → 16 e 17 `null`.
  - `` `semana sem nada devido e nula` ``.

- [ ] **Step 2: Rodar e ver falhar.** Run: `./mvnw -pl domain test -Dtest=WeekProgressTest`. Expected: FAIL.

- [ ] **Step 3: Implementar.**

- [ ] **Step 4: Rodar e ver passar.** Run: `./mvnw -pl domain test`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/domain
git commit -m "feat(domain): progresso do dia e da semana"
```

### Task 7: `GetToday` para qualquer data

**Files:**
- Modify: `backend/application/src/main/kotlin/app/streaks/application/today/Queries.kt`, `TodayView.kt`
- Test: `backend/application/src/test/kotlin/app/streaks/application/today/QueryUseCasesTest.kt` (e o `UseCases` de teste, que ganha `today(user, date)`)

**Interfaces:**
- Consumes: Tasks 4–6.
- Produces:
  - `GetToday.invoke(user: User, date: LocalDate? = null): TodayView`;
  - `TodayView(date, items, sections: List<AgendaSection>, weekSummary: WeekProgress)`.
- Para `date` (padrão `user.today(clock)`):
  - `cell = h.cell(date)`;
  - `due = h.isDueOn(date)`;
  - `week = h.cells(date - 6, date)`;
  - `canIncrement = date <= today && habit.canIncrement(h.entryOn(date), date)`;
  - `currentStreak` continua o de hoje.
- `sections = agendaOf(...)`, com `checkedSteps` vindo da célula de `date`.
- `weekSummary = weekProgress(histories, 7 dias da semana que contém date a partir de user.weekStart, today)`.
- **Janela:**
  - carregar `from = min(date, today) - WINDOW_DAYS`;
  - usar o histórico completo quando a agenda olha mais longe, como já faz;
  - a semana pode ir até 6 dias depois de `date`.
- A ordem de `items` continua (`due` primeiro, depois `sortOrder`), agora com `due` relativo a `date`.

- [ ] **Step 1: Escrever os testes que falham** (relógio em 2026-11-19)
  - `` `today sem data continua igual` ``: o teste existente da semana passa sem mudanças.
  - `` `today de um dia passado usa a celula e a semana daquele dia` ``: `date=2026-11-17` → `cell.date` 17, `week` de 11 a 17 e `currentStreak` igual ao de hoje.
  - `` `today no futuro nao deixa somar` ``: quantidade em 21/11 → `canIncrement=false` e `cell.state=FUTURE`.
  - `` `today traz secoes e resumo da semana` ``: um hábito com horário `10:00` → `sections` com um TIMED `10:00`, e `weekSummary.days` de 16 a 22.
  - `` `data fora da janela de 400 dias` ``: `date = today - 500` com registro naquele dia → `cell.state=DONE` (Review Focus 3).

- [ ] **Step 2: Rodar e ver falhar.** Run: `./mvnw -pl application -am test -Dtest=QueryUseCasesTest -Dsurefire.failIfNoSpecifiedTests=false`. Expected: FAIL.

- [ ] **Step 3: Implementar.**

- [ ] **Step 4: Rodar e ver passar.** Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/application
git commit -m "feat(application): Hoje para qualquer data, com seções e semana"
```

### Task 8: `/api/today?date=` com seções e semana

**Files:**
- Modify: `backend/adapter-web/src/main/kotlin/app/streaks/adapter/web/today/TodayResource.kt`, `TodayDtos.kt`, `TodayMapping.kt`
- Test: `backend/bootstrap/src/test/kotlin/app/streaks/adapter/web/TodayApiTest.kt` (novo, no molde do `HabitApiTest`)

**Interfaces:**
- Consumes: `TodayView` (Task 7), `TimeSlotDto` (Task 3).
- Produces:
  - `@QueryParam("date") date: String?`, lido com `parseDate("date", it)` quando não for nulo;
  - `AgendaSectionDto(kind: String /* enum ANYTIME|TIMED|OFF_DAY */, start: String?, rows: List<AgendaRowDto>)`;
  - `AgendaRowDto(habitId: String, stepId: String?, start: String?, durationMinutes: Int?, end: String?, stepDone: Boolean?)`, com horas em `"HH:mm"`;
  - `DayProgressDto(date: LocalDate, progress: Double?)`;
  - `WeekSummaryDto(days: List<DayProgressDto>, progress: Double?)`;
  - `TodayDto(date, items, sections, weekSummary)`.
  - O `kind` ganha `@Schema(enumeration = …)`.

- [ ] **Step 1: Escrever os testes que falham**
  - Sem `date` → `200`, com `date` = hoje do usuário, `sections` e `weekSummary.days` com tamanho 7.
  - `?date=2026-11-17` → `date` igual, e `items[0].week` termina em 17.
  - `?date=17-11-2026` → `422` com `request.dateFormat` e `field` `date`.
  - Um checklist com etapa `10:00` marcada → a linha tem `stepId`, `start:"10:00"` e `stepDone:true`.

- [ ] **Step 2: Rodar e ver falhar.** Run: `./mvnw -pl bootstrap -am test -Dtest=TodayApiTest -Dsurefire.failIfNoSpecifiedTests=false`. Expected: FAIL.

- [ ] **Step 3: Implementar.**

- [ ] **Step 4: Rodar a suíte completa.** Run: `./mvnw test`. Expected: PASS. O contrato sai em `backend/bootstrap/target/openapi/openapi.json`.

- [ ] **Step 5: Commit**

```bash
git add backend
git commit -m "feat(api): /today aceita data e devolve seções e resumo da semana"
```

### Task 9: Tipos, mensagens de erro e cache do front

**Files:**
- Modify:
  - `frontend/src/api/schema.d.ts` (gerado), `frontend/src/api/types.ts`, `frontend/src/api/queries.ts`;
  - `frontend/src/shared/lib/error-messages.ts`, `frontend/src/shared/lib/dates.ts`;
  - `frontend/src/test/fixtures.ts`.
- Test: `frontend/src/api/queries.test.tsx`, `frontend/src/shared/lib/error-messages.test.ts`, `frontend/src/shared/lib/dates.test.ts`

**Interfaces:**
- Consumes: o contrato da Task 8.
- Produces:
  - Tipos `TimeSlotDto`, `AgendaSectionDto`, `AgendaRowDto`, `WeekSummaryDto` e `DayProgressDto` exportados de `types.ts`.
  - `keys.today(date?: string)`, que devolve `["today", date ?? "now"]`.
  - `useToday(date?: string)`, que chama `/today` ou `/today?date=…`.
  - `applyDayView` passa a atualizar **todas** as consultas `["today", …]` (`setQueriesData`), e as invalidações usam o prefixo `["today"]`.
  - `addDays(s: string, n: number): string` em `dates.ts`, sem `new Date("yyyy-mm-dd")`.
  - `formatTime(s: string): string` (devolve `"10:00"`) e `formatDuration(min: number): string` (`60 → "1h"`, `90 → "1h30"`, `45 → "45 min"`).
  - Textos:
    - `habit.times.count`: "Use no máximo 6 horários.";
    - `habit.times.duplicate`: "Há dois horários iguais.";
    - `habit.times.checklist`: "No checklist, o horário fica em cada etapa.";
    - `time.duration.range`: "A duração vai de 1 minuto a 24 horas.";
    - `request.timeFormat`: "Horário inválido.".
  - Fixtures: `today(...)` ganha `sections` (uma ANYTIME com cada item devido e uma OFF_DAY com os não devidos) e `weekSummary`.

- [ ] **Step 1: Gerar os tipos**

Run: `cd frontend && npm run api:types`. Expected: o `schema.d.ts` ganha os campos novos.

- [ ] **Step 2: Escrever os testes que falham**
  - `dates.test.ts`:
    - `addDays("2026-11-30", 1)` → `"2026-12-01"`;
    - `addDays("2026-03-01", -1)` → `"2026-02-28"`;
    - `formatDuration(90)` → `"1h30"`.
  - `error-messages.test.ts`: cada código novo tem texto próprio, diferente do `GENERIC_ERROR`.
  - `queries.test.tsx`: `` `applyDayView atualiza o Hoje de qualquer data em cache` `` (duas consultas, `now` e `2026-11-17`).

- [ ] **Step 3: Implementar.**

- [ ] **Step 4: Rodar.** Run: `npm test && npm run lint`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src
git commit -m "feat(front): tipos da agenda, cache do Hoje por data e textos dos novos erros"
```

### Task 10: Só o Hoje sem data vai para o cache offline

**Files:**
- Modify: `frontend/public/sw.js`
- Test: `frontend/e2e/today.spec.ts` (ou um teste unitário do roteador do SW, se existir um molde)

- [ ] **Step 1: Escrever o teste que falha**

Com o app carregado e online, abrir a agenda de um dia passado e depois ficar offline (`context.setOffline(true)`) e recarregar. O cabeçalho mostra a data de hoje, não a do dia passado.

- [ ] **Step 2: Rodar e ver falhar.** Run: `npm run e2e -- today.spec.ts`. Expected: FAIL.

- [ ] **Step 3: Implementar**

No `sw.js`, só aplicar o `networkFirst` com cache quando `url.pathname === "/api/today" && !url.searchParams.has("date")`. Com `date`, a chamada vai direto para a rede.

- [ ] **Step 4: Rodar e ver passar.** Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/public/sw.js frontend/e2e
git commit -m "fix(pwa): só o Hoje sem data fica no cache offline"
```

### Task 11: Horários no formulário, no detalhe e na aba Hábitos

**Files:**
- Modify: `frontend/src/features/habits/habit-form-model.ts`, `habit-form.tsx`, `habit-labels.ts`, `habit-header.tsx`, `habits-screen.tsx`
- Test: `frontend/src/features/habits/habit-form-model.test.ts`, `habit-form.test.tsx`, `habit-labels.test.ts`

**Interfaces:**
- Consumes: tipos da Task 9.
- Produces:
  - `FormState.times: TimeDraft[]` e `StepDraft.time?: TimeDraft`, com `TimeDraft = { start: string; durationMinutes: number | null }`;
  - `fromHabit` e `toRequest` levam e trazem os horários. Em checklist, `toRequest` manda `times: []`, e cada etapa leva o seu `time`;
  - `timesLabel(times: TimeSlotDto[]): string`, que junta com `" · "` (`"10:00 · 22:00"`) e devolve `""` quando vazio.

- [ ] **Step 1: Escrever os testes que falham**
  - `habit-form-model.test.ts`:
    - ida e volta `fromHabit → toRequest` preserva `times`, `durationMinutes` e o horário das etapas;
    - checklist manda `times: []`.
  - `habit-form.test.tsx`:
    - adicionar o horário "10:00" num Sim/não e salvar → o corpo do `POST` tem `times:[{start:"10:00",durationMinutes:null}]`;
    - com 2 horários num Sim/não aparece a dica "Para marcar cada horário separado, use Checklist e dê um horário a cada etapa.";
    - num checklist, a seção "Horários" some e cada etapa ganha um campo de horário;
    - um `422` com `field` `times[0].start` mostra "Horário inválido." sob o primeiro horário.
  - `habit-labels.test.ts`: `timesLabel([{start:"10:00"},{start:"22:00"}])` → `"10:00 · 22:00"`.

- [ ] **Step 2: Rodar e ver falhar.** Run: `npx vitest run src/features/habits`. Expected: FAIL.

- [ ] **Step 3: Implementar**

- Seção "Horários" depois da frequência: lista com adicionar e remover, cada horário com `input type="time"` e uma duração opcional (o componente fica a critério de quem implementa).
- Detalhe: `timesLabel` vira uma etiqueta a mais no cabeçalho, e o horário de cada etapa aparece ao lado do título.
- Aba Hábitos: `timesLabel` ao lado da frequência.

- [ ] **Step 4: Rodar.** Run: `npm test && npm run lint`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/features/habits
git commit -m "feat(front): horários no formulário, no detalhe e na lista de hábitos"
```

### Task 12: Cabeçalho da agenda, faixa da semana e navegação por data

**Files:**
- Create: `frontend/src/features/today/week-strip.tsx`, `frontend/src/features/today/agenda-header.tsx`
- Modify: `frontend/src/features/today/today-screen.tsx`, `frontend/src/app/(app)/page.tsx`
- Test: `frontend/src/features/today/week-strip.test.tsx`, `today-screen.test.tsx`

**Interfaces:**
- Consumes: `useToday(date)`, `addDays`, `WeekSummaryDto` (Task 9), `ProgressRing`.
- Produces:
  - `TodayScreen({ selectedId?, disabled?, date?: string, onDateChange?: (d: string) => void })`;
  - `WeekStrip({ summary: WeekSummaryDto; selected: string; today: string; onSelect: (d: string) => void })`;
  - `AgendaHeader({ date: string; weekProgress: number | null; onPrevWeek: () => void; onNextWeek: () => void })`.
  - O dia escolhido vive na URL como `?dia=yyyy-mm-dd` (sem `dia` = hoje), lido em `page.tsx` com `useSearchParams` e convivendo com `?habito=`.

- [ ] **Step 1: Escrever os testes que falham**
  - `week-strip.test.tsx`:
    - 7 botões com o rótulo "segunda, 16: 50%" (o `aria-label` usa a data por extenso e a porcentagem arredondada; "sem hábitos" quando é `null`);
    - o escolhido tem `aria-pressed="true"`;
    - clicar em outro chama `onSelect` com a data;
    - a barrinha usa `width: 50%`.
  - `today-screen.test.tsx`:
    - o anel do cabeçalho mostra "42%" com `weekSummary.progress = 0.42`;
    - clicar em "Próxima semana" chama `onDateChange(addDays(date, 7))`;
    - com `date` passado, o `GET` vai para `/api/today?date=2026-11-17`.

- [ ] **Step 2: Rodar e ver falhar.** Run: `npx vitest run src/features/today`. Expected: FAIL.

- [ ] **Step 3: Implementar**

- Cabeçalho: a data escolhida por extenso, as setas ‹ › ("Semana anterior" e "Próxima semana") e o anel `ProgressRing` com a porcentagem da semana. Sem progresso, o anel fica vazio e sem número.
- Faixa: os dias vêm de `weekSummary.days`, sem calcular datas. O escolhido fica com fundo claro e hoje com marca própria.
- `page.tsx` lê e grava `?dia=` com `router.replace`.

- [ ] **Step 4: Rodar.** Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src
git commit -m "feat(front): cabeçalho da agenda e faixa da semana com progresso"
```

### Task 13: Seções da agenda e linhas de etapa

**Files:**
- Create: `frontend/src/features/today/agenda-sections.tsx`, `frontend/src/features/entries/step-tap-button.tsx`
- Modify: `frontend/src/features/today/today-screen.tsx`, `today-row.tsx`, `frontend/src/features/entries/tap-button.tsx` (aceitar `date` diferente de hoje e `disabled` no futuro)
- Test: `frontend/src/features/today/today-screen.test.tsx`, `frontend/src/features/entries/step-tap-button.test.tsx`

**Interfaces:**
- Consumes: `sections` e `items` do `/today` (Task 9), `TodayRow` com `HabitBlock` (plano A), `useEntryActions(habitId, date)`.
- Produces:
  - `AgendaSections({ data: TodayDto; date: string; … })`. Desenha cada seção: "A qualquer momento", o título `HH:mm` de cada TIMED e "Fora do dia" recolhida num `<details>`.
  - `TodayRow` ganha `row?: AgendaRowDto`. Com `stepId`, o nome vira "Hábito · Etapa", o texto do dia mostra o andamento ("etapa 1 de 2") e o botão vira `StepTapButton`. Com `durationMinutes`, a linha mostra "até {end} · {formatDuration}".
  - `StepTapButton({ item: TodayItemDto; stepId: string; done: boolean; date: string; disabled?: boolean })`. O toque faz `set(0, steps)`, em que `steps` são os `cell.checkedSteps` **atuais do cache** mais ou menos o `stepId`.

- [ ] **Step 1: Escrever os testes que falham**
  - `today-screen.test.tsx`:
    - `` `seções na ordem que a API mandou` ``: os títulos `["A qualquer momento", "10:00", "22:00"]` e "Fora do dia" recolhida;
    - `` `hábito com dois horários aparece nas duas seções com o mesmo estado` ``;
    - `` `dia futuro desabilita os botões` ``.
  - `step-tap-button.test.tsx`:
    - marcar "Manhã" com `checkedSteps=[]` → `PUT` com `{ value: 0, steps: ["s1"] }`;
    - desmarcar com `["s1","s2"]` → `steps: ["s2"]`;
    - enquanto envia, um segundo toque é ignorado (Review Focus 5);
    - num dia passado, o `PUT` vai para `/entries/2026-11-17`.

- [ ] **Step 2: Rodar e ver falhar.** Run: `npx vitest run src/features/today src/features/entries`. Expected: FAIL.

- [ ] **Step 3: Implementar.** As linhas usam `HabitBlock` e `HabitIconTile` do plano A. O "Corrigir um dia" pelos quadradinhos continua funcionando.

- [ ] **Step 4: Rodar.** Run: `npm test && npm run lint && npm run build`. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/src
git commit -m "feat(front): Hoje vira agenda com seções por horário e linhas de etapa"
```

### Task 14: Ponta a ponta e verificação no navegador

**Files:**
- Modify: `frontend/e2e/today.spec.ts`

- [ ] **Step 1: Escrever o teste**

Fazer login e criar o checklist "Olhar e-mail" com as etapas "Manhã" `10:00` e "Noite" `22:00`. Na tela Hoje, a seção "10:00" tem "Olhar e-mail · Manhã". Tocar no ✓ dela; depois, a linha "Olhar e-mail · Noite" continua pendente e a barrinha de hoje na faixa sobe.

- [ ] **Step 2: Rodar.** Run: com o backend rodando (AGENTS.md), `npm run e2e`. Expected: PASS.

- [ ] **Step 3: Verificar no navegador**

Na configuração `frontend` do `.claude/launch.json`, tirar captura da agenda em 375×812 e 1280×800:
- hoje, um dia passado e um futuro;
- "Fora do dia" aberta;
- o último bloco acima da pílula de vidro.

- [ ] **Step 4: Suítes completas.** Run: `cd backend && ./mvnw test` e `cd frontend && npm test && npm run lint && npm run build`. Expected: tudo PASS.

- [ ] **Step 5: Commit**

```bash
git add frontend/e2e
git commit -m "test(e2e): checklist com horários marcado pela agenda"
```
