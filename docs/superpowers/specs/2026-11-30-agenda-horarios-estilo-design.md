# Streaks: horários, Hoje com agenda e estilo "Cor viva"

| | |
|---|---|
| **Data** | 2026-11-30 |
| **Status** | Rascunho para aprovação |
| **Specs pai** | [`2026-11-19-streaks-design.md`](2026-11-19-streaks-design.md) (domínio e API), [`2026-11-20-frontend-v1-design.md`](2026-11-20-frontend-v1-design.md) (telas e visual) |
| **Rascunhos visuais** | Mockups da conversa de brainstorming em `.superpowers/brainstorm/` (local, fora do Git): `hoje-agenda-layout.html` (estrutura B), `estilo-b-v2.html` (direção escolhida) e `nav-vidro.html` (navegação). Os números neles são ilustrativos. |

---

## 1. Intenção e porquê

O dono quer organizar o dia pelos hábitos: saber **o que fazer e quando**. Hoje o app só diz o que é devido no dia, sem ordem no tempo. Exemplo que motivou o pedido: "olhar o e-mail" às 10:00 e de novo às 22:00, como **um único hábito** em que cada horário é marcado separado. Ele é feito como um **checklist com duas etapas com horário** ("Manhã · 10:00" e "Noite · 22:00"): só no checklist o horário se liga a algo marcável. Nos outros tipos, o horário só posiciona o hábito na agenda.

Junto disso, o visual padrão do shadcn ficou genérico para um app usado várias vezes por dia. O dono quer uma cara própria, partindo da cor de cada hábito, e uma navegação no celular no estilo de vidro que a Apple adotou.

São quatro entregas:
1. **Toque no bloco:** abrir o detalhe tocando em qualquer parte da linha, não só no título.
2. **Estilo "Cor viva"** no app inteiro, com a **navegação flutuante de vidro** no celular.
3. **Horários** nos hábitos e nas etapas de checklist.
4. **A tela Hoje vira agenda:** faixa de dias no topo, "A qualquer momento" e depois um bloco por horário.

## 2. Objetivos, não-objetivos e anti-objetivos

**Objetivos**
- Um hábito pode ter horários (início e duração opcional). Num checklist, o horário mora em cada etapa, e a linha daquele horário marca só aquela etapa.
- A tela Hoje mostra qualquer dia da semana, agrupado por horário, com o progresso de cada dia e da semana.
- Um visual próprio e coerente em todas as telas, construído sobre o shadcn.
- Navegação de vidro só com ícones no celular, com opção de mostrar os nomes.

**Não-objetivos (agora)**
- Lembretes e notificações nos horários (continuam na v2 do spec pai).
- Horário diferente por dia da semana.
- Visão de calendário em grade de horas, com blocos proporcionais à duração.
- Arrastar hábitos entre horários na agenda.
- Vidro com refração (filtro SVG de distorção).

**Anti-objetivos (seria fracasso mesmo funcionando)**
- **O horário mudar a regra do dia.** Conclusão, sequência, meta, estado e força continuam exatamente como hoje. Horário só organiza; a única ligação é etapa ↔ linha da agenda.
- O front agrupar, ordenar por horário, decidir onde uma etapa aparece ou calcular progresso. Isso vem pronto da API.
- Vidro espalhado pelo app. Ele mora só na navegação inferior do celular.
- Quebrar o app instalado no celular durante o deploy: a API só acrescenta campos.

## 3. Restrições

- As do spec pai e do front v1 continuam: front estático, datas `LocalDate` sem `new Date("yyyy-mm-dd")`, "hoje" no fuso do usuário, nada de atualização otimista, texto de erro pelo `code`.
- **Migração só acrescenta** (AGENTS.md): uma `V4` com tabela e colunas novas.
- **A API só acrescenta:** o PWA em cache pode chamar a API nova com o front antigo durante o rollout. Os campos atuais do `/today` continuam com o mesmo significado quando `date` não é enviado.
- **Celular antigo** (Poco M3 Pro): efeitos visuais leves. Desfoque com `backdrop-filter` numa só superfície, sem filtros SVG.
- O tema claro existe e continua (escolha em Ajustes). O escuro é o padrão e recebe a maior parte do cuidado.

## 4. Abordagens consideradas

**Ordem de entrega**

| Abordagem | Como é | Escolhida? |
|---|---|---|
| A. Funcionalidade primeiro | toque → horários → agenda → estilo | Não. A tela Hoje nova nasceria no visual antigo e seria repintada no fim: duas vezes o mesmo trabalho. |
| **B. Estilo primeiro** | toque → estilo + navegação → horários → agenda | **Sim.** As peças do estilo novo (bloco tingido, barra de cor, botão preenchido) são feitas uma vez, e a agenda já nasce com elas. |

**Como a API entrega a agenda**

| Abordagem | Como é | Escolhida? |
|---|---|---|
| **Seções prontas** | `/today` ganha `sections` (agrupadas e ordenadas) e `weekSummary` | **Sim.** Segue "a API devolve pronto"; a regra de onde cada etapa aparece fica no domínio, com teste. |
| Só os horários | `/today` manda os horários e o front agrupa | Não. O front passaria a decidir a disposição das etapas. |

**Estrutura da tela** (mockups): A coluna de horário à esquerda, **B horário como título de seção** (escolhida), C linha do tempo vertical.
**Direção visual:** A Grafite (shadcn refinado), **B Cor viva** (escolhida), C Chama (cor própria âmbar). Da C veio a barra de cor de ponta a ponta.

## 5. Entrega 1: toque no bloco

- Em toda linha de hábito (tela Hoje e aba Hábitos), tocar em qualquer parte do bloco abre o detalhe, no celular e no desktop.
- O botão de toque e os quadradinhos da semana continuam com a ação própria e não abrem o detalhe.
- Acessibilidade: o nome do hábito continua sendo o controle que abre o detalhe para teclado e leitor de tela. O bloco inteiro só amplia a área de toque. Não pode haver botão dentro de botão.

## 6. Entrega 2: estilo "Cor viva"

Revoga, no front v1, o anti-objetivo "um visual próprio por cima do shadcn" e a seção 6 ("Visual"). A nova direção vale para **todas as telas**: Hoje, detalhe, formulário, Hábitos, Ajustes e login.

**Base (tema escuro, valores do mockup)**
- Fonte **Figtree** (no lugar da Geist), pesos 400–800. Títulos de tela em 800 com espaçamento levemente negativo.
- Fundo `#0d0d10`, superfície `#17171c`, borda `#24242a`, texto `#f5f5f7`, texto secundário `#9b9ba6`.
- Cantos maiores e com hierarquia: blocos ~18 px, chips de dia ~14 px, botões redondos.
- Implementado como variáveis do tema shadcn em `globals.css` e classes nos componentes. Os componentes do shadcn continuam.
- Tema claro: a mesma direção em versão clara. Os tons exatos ficam com o construtor, com contraste de 4,5:1.

**Bloco de hábito (a peça principal)**
- Fundo levemente tingido pela cor do hábito, do lado esquerdo (~16%) até a superfície neutra (~70% da largura). A borda também é levemente tingida.
- **Barra de cor de 4 px de ponta a ponta**, colada na borda esquerda e cortada pelo canto arredondado do bloco.
- Ícone num quadrado arredondado com a cor do hábito a ~26%.
- Botão de toque: tingido (~22%) quando pendente e **preenchido na cor do hábito** quando feito, com texto e ícone escuros.
- Sequência com a chama na cor do hábito.
- Quadradinhos da semana redondos. Os estados continuam com o significado do front v1 (feito = cor cheia, parcial = translúcido, perdido = contorno, folga/coberto = tracejado, recaída = vermelho, hoje = contorno claro).

**Navegação**
- **Celular:** a barra inferior presa à borda sai. Entra uma **pílula flutuante de vidro**, centralizada e acima da borda inferior (respeitando a área segura), com o conteúdo rolando por baixo.
  - Vidro: fundo translúcido claro, `backdrop-filter: blur(~14px) saturate(~180%)`, borda clara fina, brilho interno no topo e sombra.
  - Com `prefers-reduced-transparency`, a pílula fica sólida.
  - **Só ícones** por padrão, com o ativo dentro de uma pílula mais clara. Cada item tem `aria-label` e `aria-current`.
  - Em Ajustes, a chave **"Mostrar nomes na navegação"** põe o nome embaixo de cada ícone. É preferência do aparelho, guardada no navegador como o tema, e não vai para a API.
  - O conteúdo de cada tela ganha espaço no fim para não ficar escondido sob a pílula.
- **Desktop:** a barra do topo continua, restilizada na direção Cor viva, **sem vidro**.

**Skills de design na implementação:** `shadcn` para componentes e tema; `impeccable` para revisar o resultado contra este documento; `ui-ux-pro-max` para conferir acessibilidade e contraste.

## 7. Entrega 3: horários

### 7.1 Domínio
- Novo value object **`TimeSlot`**: `start: LocalTime` (hora e minuto, sem segundos) e `duration: Duration?` (em minutos, de 1 a 1.440). O fim é `start + duration` e pode passar da meia-noite (mostrado como está, por exemplo "23:30 até 00:30").
- **`Habit.times: List<TimeSlot>`**: vale para hábitos **sem checklist**.
  - De 0 a 6 horários *(decisão minha)*; sem dois com o mesmo início.
  - Lista vazia significa "a qualquer momento".
  - É guardada e devolvida ordenada por início.
- **`Substep.time: TimeSlot?`**: horário opcional de cada etapa de checklist. Etapas podem repetir horário.
- **Checklist não tem `times` próprios.** Um hábito com checklist e `times` não vazio é inválido. O horário mora nas etapas.
- Nenhuma regra de conclusão, sequência, estado ou força lê horário (anti-objetivo).
- Novos `ErrorCode`, cada um com texto em `error-messages.ts`:
  - `habit.times.count` (mais de 6);
  - `habit.times.duplicate` (início repetido);
  - `habit.times.checklist` (checklist com `times`);
  - `time.duration.range` (duração fora de 1..1440);
  - `request.timeFormat` (hora mal formatada).

### 7.2 Dados (migração `V4`, só acrescenta)
- Tabela `habit_times(habit_id uuid → habits ON DELETE CASCADE, position int, start_time time, duration_minutes int null, PRIMARY KEY (habit_id, position))`.
- `habit_substeps` ganha `start_time time null` e `duration_minutes int null`.
- As consultas seguem filtrando por `user_id`, pelo dono do hábito.

### 7.3 API
- `TimeSlotDto(start: "HH:mm", durationMinutes: Int?)`.
- `HabitDto.times: List<TimeSlotDto>` e `StepDto.time: TimeSlotDto?`.
- `HabitRequest.times` (padrão vazio) e `StepRequest.time` (padrão nulo). Como os dois têm padrão, um front antigo que não manda os campos continua funcionando. **Atenção:** salvar um hábito por um front antigo apaga os horários dele, porque a edição manda o hábito inteiro. É aceitável: o rollout troca o front junto.

### 7.4 Formulário e detalhe
- **Formulário**, seção "Horários", depois da frequência:
  - Sem checklist: lista de horários (adicionar, remover), cada um com início e duração opcional. Vazia = "A qualquer momento". Vale para todos os tipos, "Evitar" incluído.
  - Em Sim/não com 2 ou mais horários, uma dica curta: "Para marcar cada horário separado, use Checklist e dê um horário a cada etapa." *(decisão minha: em Sim/não, o primeiro toque fecha o dia e todas as linhas ficam feitas.)*
  - Checklist: a seção some, e cada etapa ganha um campo de horário opcional (início e duração) ao lado do título.
- **Detalhe:** os horários entram nas etiquetas do cabeçalho ("10:00 · 22:00"). Nas etapas, o horário aparece ao lado do título.
- **Aba Hábitos:** os horários aparecem na linha de cada hábito, ao lado da frequência.

## 8. Entrega 4: a tela Hoje vira agenda

### 8.1 Tela (estrutura B)
- **Cabeçalho:** a data do dia escolhido por extenso, as setas ‹ › para semana anterior e seguinte, e à direita o **anel com a porcentagem da semana** ("42%").
- **Faixa de 7 dias** da semana que contém o dia escolhido, começando no `weekStart` do usuário.
  - Cada dia mostra dia da semana, número e uma **barrinha com o progresso do dia**.
  - O dia escolhido é destacado (fundo claro).
  - Tocar num dia troca o dia mostrado.
  - Hoje tem marca própria quando não é o escolhido.
- **Corpo**, de cima para baixo:
  1. **"A qualquer momento"**: as linhas sem horário.
  2. **Um título por horário** ("10:00"), em ordem, com as linhas que começam nele. A duração aparece na linha ("até 19:30 · 1h30").
  3. **"Fora do dia"**: os hábitos não devidos no dia, numa seção recolhida (abre ao tocar), mais discretos e ainda marcáveis.
- **Cada linha** é o bloco da seção 6: ícone, nome, sequência, os 7 quadradinhos, o texto do dia e o botão.
  - Hábito com vários horários aparece uma vez em cada horário, sempre com o mesmo estado e o mesmo toque. Em quantidade, cada toque soma.
  - **Etapa de checklist** aparece como "Nome do hábito · Título da etapa", com um ✓ simples que marca ou desmarca **só aquela etapa** (`PUT` com a lista `steps` completa, como o painel de checklist já faz). O texto do dia mostra o andamento do checklist ("etapa 1 de 2").
  - Checklist **sem nenhuma etapa com horário** aparece como hoje: uma linha, com o anel "n/m" que abre o painel.
  - Checklist **com pelo menos uma etapa com horário**: cada etapa vira uma linha própria, e as sem horário vão para "A qualquer momento".
- **Dia escolhido no passado:** o botão age naquele dia, e os quadradinhos mostram os 7 dias que terminam nele. É o mesmo efeito do "Corrigir um dia", mas direto.
- **Dia escolhido no futuro:** a tela mostra o que vai estar devido, com os botões desabilitados.
- **Desktop:** lista à esquerda e detalhe no painel à direita, como hoje. O bloco de registro do detalhe **continua agindo sobre hoje**, com o título "Hoje" visível, qualquer que seja o dia escolhido na agenda *(decisão minha: só a agenda segue a data; para outro dia no detalhe, o calendário e o "Corrigir um dia" continuam valendo)*.
- Depois de qualquer toque, recarrega o `/today` do dia escolhido.

### 8.2 Progresso (domínio)
- **Valor de um hábito num dia**, para hábitos devidos naquele dia:
  - `DONE` = 1;
  - `PARTIAL` = `fraction` (água 750/2.000 → 0,375; checklist 1/2 → 0,5);
  - `MISSED`, `TODAY_PENDING` e `RELAPSE` = 0.
  - **Exceção do dia em andamento** *(decisão minha)*: hoje, "Evitar" sem recaída e "No máximo" dentro do limite valem 1, porque estão cumpridos até agora. Sem isso, a barra de hoje ficaria presa mesmo com tudo em dia.
  - `OFF`, `COVERED`, `BEFORE_START` e `FUTURE` ficam fora da conta.
  - **Hábitos por período** ("X vezes por semana" e "X vezes por mês") **só entram nos dias em que ficaram `DONE`**, valendo 1. Nos outros dias, mesmo devidos, ficam fora da conta (decisão do dono). Um semanal cumprido no fim da semana não derruba o anel. O custo aceito: um semanal esquecido também não derruba.
- **Progresso do dia** = soma dos valores ÷ número de hábitos devidos no dia. Sem hábito devido, é nulo (barrinha vazia).
- **Progresso da semana** = a mesma conta juntando todos os hábito-dia da semana **até hoje** (dias futuros fora). Nulo se não houver nenhum.
- Os dois são `Double` de 0 a 1. O front só formata em porcentagem e desenha a barra e o anel.

### 8.3 Disposição (domínio)
Uma função do domínio monta as seções a partir dos hábitos e do dia:
- Hábito sem checklist e sem horários → "A qualquer momento".
- Hábito sem checklist com horários → uma linha em cada horário.
- Checklist sem etapa com horário → uma linha em "A qualquer momento".
- Checklist com etapa com horário → uma linha por etapa: as com horário no seu horário, as sem horário em "A qualquer momento".
- Não devido no dia → "Fora do dia", uma linha por hábito, sem horário.
- **Ordem:** seções por horário de início. Dentro de cada seção, pela `sortOrder` do hábito, depois pela posição da etapa.

### 8.4 API (`GET /api/today`)
- Novo parâmetro opcional **`date`** (`yyyy-mm-dd`). Sem ele, vale "hoje" no fuso do usuário, e a resposta continua como é hoje para o front antigo.
- **"Devido" num dia que não é hoje** *(decisão minha; generaliza o `isDueToday` para um `isDueOn(day)` no domínio)*:
  - **Dia passado `D`:** a mesma regra do `isDueToday`, avaliada como se fosse `D`, olhando só os registros até `D`. Exemplo: um "3 vezes por semana" estava devido em `D` se a cota do período ainda não estava cumprida pelos registros anteriores a `D` (ou se há registro em `D`).
  - **Dia futuro `D`:** projeção com os registros até hoje, supondo que nada mais será feito. Um semanal com a cota já cumprida fica fora; um "a cada N a partir da última vez" fica devido a partir de último feito + N; as frequências fixas seguem o calendário delas.
  - Esse "devido" decide `items[].due`, quem vai para "Fora do dia" e o denominador do progresso (8.2).
- Para a data escolhida:
  - `items[].cell`, `due` e `week` (os 7 dias que terminam nela) passam a ser relativos a ela;
  - `canIncrement` é `false` em datas futuras;
  - `currentStreak` continua sendo a sequência **de hoje** *(decisão minha: o número da chama não muda ao navegar)*.
- **Campos novos** (só acréscimo):
  - `sections: List<AgendaSectionDto>`:
    - `AgendaSectionDto(kind: ANYTIME | TIMED | OFF_DAY, start: "HH:mm"?, rows: List<AgendaRowDto>)`;
    - `AgendaRowDto(habitId, stepId?, start?, durationMinutes?, end?, stepDone?)`. A linha aponta para o item do hábito em `items`, e `stepDone` vem pronto quando é etapa.
  - `weekSummary: WeekSummaryDto(days: List<DayProgressDto(date, progress: Double?)>, progress: Double?)`. Contém os 7 dias da semana do usuário que contém `date`.
- Datas muito distantes: sem limite novo. O caso de uso já recorre ao histórico completo quando precisa.

## 9. Testes

Cada regra nova tem teste no módulo onde mora (AGENTS.md):
- **domain:** validações de `TimeSlot` e de `times` (contagem, duplicado, checklist); disposição (cada linha da 8.3); progresso (cada linha da 8.2, incluindo a exceção do dia em andamento, os hábitos por período e as semanas com dias futuros); `isDueOn` em dia passado, hoje e futuro para cada frequência (o de hoje igual ao `isDueToday` atual); prova de que horário não altera estado nem sequência.
- **adapter-persistence:** gravar e ler horários e horário de etapa; filtro por `user_id`.
- **adapter-web:** `/today?date=` passado, futuro e sem data; contrato OpenAPI com os campos novos.
- **front:**
  - bloco inteiro abre o detalhe, mas o botão e os quadradinhos não;
  - navegação com e sem nomes;
  - agenda desenhando as seções vindas da API;
  - linha de etapa enviando a lista `steps` certa;
  - botões desabilitados no futuro;
  - formulário com horários e etapas com horário.
- **e2e:** criar um checklist com duas etapas com horário, marcar uma pela agenda e ver a outra pendente.

## 10. Deixado para o construtor

- Tons exatos do tema claro, dentro da direção e do contraste.
- Componente de escolha de hora e de duração (nativo `type="time"` ou outro).
- Como o bloco inteiro vira área de toque sem aninhar botões.
- Nomes internos de classes, funções e componentes; formato do `end` quando passa da meia-noite (desde que seja "HH:mm").
- Ícones da navegação (lucide), desde que sejam os mesmos três destinos de hoje.
- Animações, desde que respeitem `prefers-reduced-motion` e não pintem resultado antes da API.
