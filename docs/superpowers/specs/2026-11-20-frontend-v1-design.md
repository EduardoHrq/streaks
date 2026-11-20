# Streaks: design do frontend v1

| | |
|---|---|
| **Data** | 2026-11-20 |
| **Status** | Aprovado (2026-11-20) |
| **Spec pai** | [`2026-11-19-streaks-design.md`](2026-11-19-streaks-design.md), seções 6.3 e 6.4 |
| **Rascunhos visuais** | Canvas "Streaks Hoje" no Claude Design (privado do dono): artboards `Escuro`, `Desktop`, `Detalhe` e `Formulario`. Os números neles são ilustrativos. |

---

## 1. Intenção e porquê

O dono abre o app várias vezes por dia, no celular ou no computador, para **ver o que precisa fazer hoje e marcar com um toque**. O resto existe para apoiar isso: conferir como um hábito vai (sequência, mês), criar e ajustar hábitos e mudar poucas configurações.

O front é só visualização. Toda regra mora no backend (spec pai, seção 2). O valor do front está em deixar o registro diário rápido e a leitura do progresso agradável, no modo escuro e com a cara padrão do shadcn/ui.

## 2. Objetivos, não-objetivos e anti-objetivos

**Objetivos**
- Tela Hoje com os hábitos do dia, a semana de cada um e um toque para registrar, para todos os 6 tipos de hábito.
- Funcionar bem no celular (PWA instalado) e no desktop, com o mesmo código e layout responsivo.
- Modo escuro por padrão, com os componentes e o tema padrão do shadcn/ui.
- Detalhe do hábito com título, descrição, etiquetas, registro do dia, números e calendário do mês.
- Criar, editar e excluir hábitos numa tela única que se adapta ao tipo e à frequência.
- Corrigir dias passados pela semana (tela Hoje) e pelo calendário (detalhe).
- Sem rede: abrir o app e ler o último Hoje carregado, com as ações bloqueadas.

**Não-objetivos (v1)**
- Fila de ações offline (v2; o backend já tem idempotência para isso).
- Notificações e lembretes, criação de conta, arquivar hábito, notas do dia.
- Força, taxa de conclusão e gráficos além do calendário. A API já tem força e taxa, mas ficam de fora por escolha.
- Outros idiomas: a interface é só em pt-BR.

**Anti-objetivos (seria fracasso mesmo funcionando)**
- O front calcular estado do dia, sequência, meta cumprida ou se um hábito é devido.
- **Pintar o resultado de um toque antes da resposta da API** (atualização otimista do estado). O toque mostra "enviando" e depois exibe o que a API devolveu.
- Um visual próprio por cima do shadcn: o tema é o padrão dele, e cada hábito só acrescenta a própria cor.
- Copiar código, textos ou imagens do streak-main (GPLv3). Ele serviu só de inspiração para o detalhe do hábito.

## 3. Restrições

- **Site estático:** Next.js com `output: 'export'`, servido por nginx no mesmo domínio da API (spec pai 6.4). Não há servidor Node em produção.
- **Sem rotas dinâmicas por id:** os ids nascem depois do build. Páginas de um hábito usam parâmetro de busca (`/habito?id=…`).
- **Mesma origem:** o login é um cookie `HttpOnly` (`streaks_token`). Em desenvolvimento, front e API precisam parecer um só endereço, por proxy, para o cookie voltar. O backend em `%dev` já emite o cookie sem `Secure`.
- **Datas:** a API manda datas locais (`LocalDate`, `"2026-11-20"`). Elas nunca podem passar por `new Date("2026-11-20")`, que interpreta como UTC e, no Brasil, mostra o dia anterior. "Hoje" é o `date` que o `/today` devolve, nunca o relógio do aparelho.
- **Ferramentas:** Node 26 e npm estão instalados (não há pnpm). Usar as versões estáveis atuais de Next.js, React, Tailwind e shadcn/ui.

## 4. Abordagens consideradas

| Abordagem | Como é | Escolhida? |
|---|---|---|
| **A. Estático + TanStack Query + tipos gerados** | TanStack Query para cache, nova tentativa e estado "enviando". Tipos TypeScript gerados do contrato OpenAPI publicado pelo backend. PWA com Serwist. | **Sim.** O app vive na rede do celular, e cache e nova tentativa prontos valem mais que três dependências. Com os tipos gerados, uma mudança de DTO quebra o build do front, não o app no celular. |
| B. Estático + `fetch` próprio + tipos à mão | Hooks simples, tipos copiados dos DTOs, service worker escrito do zero | Não. Reescreveria cache e nova tentativa, e os tipos poderiam se afastar do backend sem aviso. |
| C. Next com servidor | Renderização no servidor ou o Next como intermediário da API | Descartada: o spec pai pede front estático e leve, sem processo Node no cluster. |

Na tela Hoje, três layouts foram desenhados: lista, cartões e lista com semana. O dono escolheu **lista com semana**.

## 5. Telas

Navegação: no desktop, barra no topo com "Hoje" e "Hábitos", e à direita "Novo hábito" e Configurações. No celular, uma barra inferior com **Hoje · Hábitos · Ajustes**, e o "+" de novo hábito no cabeçalho do Hoje. *(Decisão minha: os rascunhos do celular não mostram a barra inferior.)*

### 5.1 Login (`/login`)
- E-mail, senha e o botão "Entrar". Com 401, mostra "E-mail ou senha incorretos".
- Não há "criar conta": o primeiro usuário nasce da configuração do servidor.
- Qualquer 401 em outra tela leva para cá. Depois do login, volta para Hoje.

### 5.2 Hoje (`/`)
- **Cabeçalho:** a data de hoje por extenso ("Sexta, 20 de novembro"), tirada do `date` do `/today`.
- **Linha de cada hábito devido (`due=true`):**
  - nome e sequência atual, com ícone de chama;
  - a **semana**: 7 quadrados dos últimos 7 dias, de hoje-6 até hoje, com a inicial do dia da semana;
  - uma linha de texto (por exemplo "1.250 / 2.000 ml", "1 de 3 etapas", "41 dias sem fumar");
  - o botão de toque à direita.
- **Cor dos quadrados:** vem do `state` de cada célula.
  - `DONE`: cor do hábito.
  - `PARTIAL`: cor do hábito translúcida.
  - `MISSED`: só contorno.
  - `OFF`/`COVERED`: tracejado.
  - `RELAPSE`: vermelho.
  - `TODAY_PENDING`: contorno claro.
  - Hoje sempre ganha contorno destacado.
- **"Fora de hoje":** os hábitos com `due=false`, mais discretos e ainda marcáveis.
- **O toque por tipo:**

| Tipo (etiqueta) | `kind` / `mode` na API | Botão | Toque |
|---|---|---|---|
| Sim/não | `POSITIVE`, sem checklist | círculo com ✓ | não feito → `PUT …/entries/{hoje}` com `value: 1`; feito → `DELETE …/entries/{hoje}` |
| Checklist | `POSITIVE` com checklist | anel com "n/m" | abre painel com as etapas; cada marcação faz `PUT` com a lista `steps` completa |
| Quantidade | `QUANTITATIVE` / `REACH` | anel com "+incremento" | `POST …/increment` com `Idempotency-Key` nova (UUID) |
| No máximo | `QUANTITATIVE` / `AT_MOST` | anel com "+incremento" | igual à Quantidade |
| Qualquer quantidade | `QUANTITATIVE` / `ANY_AMOUNT` | anel com "+incremento" | igual à Quantidade |

- **Meta e limite ("permitir extras"):** em Quantidade e No máximo, o hábito tem a opção `allowExtra`, desligada por padrão (seção 8).
  - Desligada: a API não deixa passar da meta ou do limite.
  - Ligada: pode passar, e o dia continua cumprido.
  - O front não decide nada disso: cada item do `/today` e cada resposta de toque trazem `canIncrement`. Com `false`, o botão "+" fica desabilitado.
  - Se mesmo assim a API recusar (código `entry.limitReached`), aparece um aviso curto.
| Evitar | `NEGATIVE` | botão "Recaí" | confirmação ("A sequência de N dias volta a zero") → `PUT` com `value: 1`; depois disso o botão vira "Desfazer" → `DELETE` |

- **Resposta do toque:**
  - o `PUT` e o `POST` devolvem `DayViewDto`, com a célula (incluindo as etapas marcadas), a sequência atual e `canIncrement`, e a linha usa esses valores;
  - a semana daquela linha é atualizada recarregando o `/today`;
  - enquanto o pedido está no ar, o botão mostra "enviando" e não aceita outro toque igual.
- **Tocar num quadrado passado da semana** abre o painel "Corrigir um dia" (5.6).

### 5.3 Detalhe do hábito (`/habito?id=…`)
No celular é uma página. No desktop, abre no painel à direita da lista do Hoje e também pela aba Hábitos.
- **Cabeçalho:**
  - quadrado com o ícone, na cor do hábito, e o nome;
  - etiquetas logo abaixo: o **tipo** colorido, mais a **frequência** ("Todo dia", "Seg, qua e sex", "3 vezes por semana", "A cada 2 dias"…) e a **categoria**, se houver;
  - a descrição, se houver;
  - o botão "Editar".
- **Bloco "Hoje":** registra o dia sem voltar à lista.
  - Quantidade: valor e meta ("1.250 / 2.000 ml"), barra de progresso e os botões − e +incremento.
    - A barra fica cheia quando o estado é `DONE` e, nos outros casos, usa a `fraction`.
    - Não há "faltam X": seria o front calculando a meta.
    - O − faz `PUT` com o valor atual menos o incremento, e quem valida é a API.
    - O + segue o `canIncrement`.
  - Os outros tipos usam o mesmo botão da tela Hoje.
- **Três números com ícone:** sequência atual, maior sequência e dias feitos (`currentStreak`, `longestStreak` e `totalDoneDays` do `/stats`).
- **Calendário do mês:**
  - grade de quadrados com o número do dia, começando no `weekStart` do usuário;
  - a intensidade vem do **estado**:
    - `DONE`: cor cheia;
    - `PARTIAL`: cor média se a `fraction` for 0,5 ou mais, clara se for menos;
    - `MISSED`: vazio;
    - os outros estados seguem as regras da semana.
  - A `fraction` só é lida em `PARTIAL`, porque em `DONE` ela mede a volta seguinte;
  - dias futuros apagados e hoje com contorno;
  - setas para navegar entre meses, do mês atual até o mês do `startedAt` (seção 8). Cada mês é uma chamada ao `/history`, sempre abaixo do limite de 400 dias por chamada;
  - legenda "menos … mais";
  - rodapé com "Desde {startedAt}" (do `/stats`) e, em quantidade, "+X por toque".
- **Tocar num dia do calendário** abre "Corrigir um dia".

### 5.4 Criar e editar hábito (`/habito/novo`, `/habito/editar?id=…`)
Tela única, que se adapta. No desktop abre como `Dialog`; no celular, como página.
- **Tipo:** 6 cartões com nome e dica curta.
  - Sim/não: "Fiz ou não fiz".
  - Checklist: "Etapas do dia".
  - Quantidade: "Chegar a uma meta".
  - No máximo: "Não passar do limite".
  - Qualquer quantidade: "Todo registro conta".
  - Evitar: "O dia conta sozinho".
- **Nome e descrição:** a descrição é opcional, com até 500 caracteres.
- **Campos por tipo:**
  - Checklist: lista de etapas (adicionar, remover, renomear) e "o dia fecha com N de M".
    - Etapas existentes vão com o `id`, e renomear mantém o histórico.
    - Etapas novas vão sem `id`.
  - Quantidade e No máximo: meta ou limite, unidade, "cada toque soma" e a chave "Permitir passar da meta" ou "Permitir passar do limite" (`allowExtra`).
  - Qualquer quantidade: unidade e "cada toque soma".
  - Evitar: só um texto explicando.
- **Frequência:** pílulas Todo dia · Dias da semana · X por semana · X por mês · A cada N.
  - Dias da semana: 7 botões.
  - X por semana e X por mês: contador.
  - A cada N: intervalo, unidade (dias/semanas/meses), data de início e a chave "contar a partir da última vez" (`fromLastDone`).
  - A opção `monthWeekday` do `EVERY_N` em meses fica de fora da v1, com o padrão da API.
- **Cor e ícone:** paleta de 8 cores e um conjunto fixo de ícones do lucide (o padrão do shadcn). Um ícone desconhecido vindo da API cai no padrão `target`.
- **Categoria:** texto opcional.
- **Envio e erros:**
  - editar envia o hábito inteiro com `version`;
  - um 422 mostra, embaixo do campo indicado em `field`, o texto em pt-BR que o front tem para o `code` do erro (seção 7);
  - um 409 mostra "Este hábito mudou em outro aparelho. Recarregue para ver a versão atual.";
  - o front não repete as validações da API, só as obrigatórias de formulário (campo vazio).
- **Na edição, "Excluir hábito"** com confirmação (`AlertDialog`) → `DELETE /habits/{id}`.

### 5.5 Hábitos (`/habitos`)
- Lista de todos os hábitos, devidos hoje ou não, com nome, etiqueta de tipo e frequência.
- Reordenar arrastando → `PUT /habits/order`. A ordem vale para todas as listas.
- Tocar num hábito abre o detalhe.

### 5.6 Painel "Corrigir um dia"
`Sheet` de baixo no celular e `Dialog` no desktop. Mostra o hábito e a data por extenso.
- Sim/não: "Marcar como feito" ou "Limpar o dia".
- Quantidade, No máximo e Qualquer quantidade: campo numérico com o valor do dia → `PUT`. O valor 0 limpa o dia.
- Checklist: as etapas, já marcadas como estavam naquele dia (a célula traz `checkedSteps`).
- Evitar: "Registrar recaída" ou "Limpar o dia".
- Datas futuras não abrem o painel. Se mesmo assim a API recusar, aparece o texto do `code` dela.
- Depois de salvar, recarrega o `/today` e o mês aberto.

### 5.7 Configurações (`/ajustes`)
- **Fuso horário:** lista IANA de `Intl.supportedValuesOf('timeZone')` → `PATCH /me/settings`.
- **Início da semana:** segunda ou domingo → `PATCH /me/settings`.
- **Tema:** escuro (padrão), claro ou do sistema. É preferência do aparelho, guardada no navegador; não vai para a API.
- **"Sair"** → `POST /auth/logout` e volta ao login.

## 6. Visual

- **Tema:** shadcn/ui com cor base neutra e o tema escuro padrão. Fundo `#0a0a0a`, cartões `#171717`, bordas `#262626`, texto secundário `#a1a1a1`, cantos de 10 px e fonte Geist. O tema claro é o claro padrão do shadcn.
- **Cor do hábito:** vem do campo `color`. A paleta do formulário tem 8 tons claros, que funcionam sobre fundo escuro (azul `#60a5fa`, verde `#4ade80`, laranja `#fb923c`, amarelo `#fbbf24`, roxo `#a78bfa`, rosa `#f472b6`, ciano `#22d3ee`, vermelho `#f87171`). Sobre a cor cheia, o texto e os ícones são escuros.
- **Acessibilidade:**
  - alvos de toque de pelo menos 44 px;
  - botões de verdade com `aria-label` nos que só têm ícone;
  - os quadrados da semana e do calendário com rótulo ("Água, quinta 19: parcial");
  - contraste de 4,5:1 no texto.
- **Formatação** (permitida pelo spec pai): números em pt-BR ("1.250"), datas por extenso e montagem das grades. Nada além disso.

## 7. Arquitetura do front

- **Pasta:** `frontend/` na raiz do repositório (spec pai 6.1).
- **Next.js** com App Router e `output: 'export'`. Todas as páginas são client-side e buscam dados no navegador.
- **Dados:**
  - TanStack Query com uma chave por recurso: `today`, `habits`, `habit/{id}`, `history/{id}/{mês}`, `stats/{id}`, `me`;
  - depois de qualquer escrita, invalida `today` e os recursos daquele hábito;
  - nova tentativa automática só em leituras.
- **Cliente HTTP:**
  - todas as chamadas usam `/api/...` relativo, com `credentials: 'same-origin'` e `Content-Type: application/json`;
  - 401 leva ao login;
  - os erros da API (`ErrorDto`) chegam tipados às telas.
- **Erros em pt-BR:**
  - a API devolve um `code` estável por erro (por exemplo `habit.name.length`, `schedule.timesPerWeek.range`, `entry.futureDate`, `entry.limitReached`) e um `field` preciso (`goal.target`, `schedule.times`, `checklist.steps[1].title`…);
  - o front tem uma tabela `code` → texto em pt-BR;
  - um código desconhecido mostra "Não foi possível salvar. Confira os campos.";
  - o `message` da API, em inglês, serve só para log e nunca aparece na tela.
- **Escritas não têm nova tentativa automática.** Se um toque falhar, aparece "Não foi possível registrar" com o botão "Tentar de novo". No "+", esse botão reusa a mesma `Idempotency-Key`, então um registro que chegou ao servidor não conta duas vezes.
- **Tipos:** gerados do contrato OpenAPI do backend com `openapi-typescript`. O arquivo gerado fica versionado e é recriado por um script `npm run api:types`.
- **Idempotência:** cada toque de "+" gera uma `Idempotency-Key` nova (UUID). Só o "Tentar de novo" daquele toque reusa a chave.
- **PWA (Serwist):**
  - manifest com nome "Streaks", ícones e `theme_color` escuro;
  - o service worker guarda o casco do app e a última resposta de `GET /api/today` (rede primeiro, cache se falhar);
  - sem rede: faixa "Sem conexão: mostrando o último Hoje carregado", botões de ação desabilitados e as outras telas mostram aviso.
- **Desenvolvimento:** o comando de dev do front precisa servir `/api` pelo mesmo endereço, com proxy para o backend em `localhost:8080`. A forma (rewrites só em dev, ou um proxy à parte) fica com o construtor.
- **Testes:**
  - componentes renderizados a partir de DTOs de exemplo, verificando que cada `state` vira o visual certo e cada toque faz a chamada certa, com a API simulada;
  - um teste ponta a ponta do fluxo principal (login, marcar, somar, corrigir um dia) contra o backend rodando.

## 8. O que muda no backend (entra neste plano)

Cada regra nova tem teste no módulo onde mora (AGENTS.md). Uma só migração, `V3`, cobre as colunas novas.

1. **Descrição do hábito:**
   - coluna opcional;
   - o domínio valida até 500 caracteres;
   - `HabitRequest` e `HabitDto` ganham `description`.
2. **A semana no `/today`:**
   - cada `TodayItemDto` ganha `week: List<DayCellDto>` com 7 células, da mais antiga (hoje-6) até hoje;
   - as células são calculadas pelo `HabitHistory` do domínio, como no `/history`.
3. **Etapas em cada dia:** `DayCellDto` ganha `checkedSteps: List<String>` (ids; vazio fora de checklist). Isso vale para `/today`, `/history` e `DayViewDto`. O `checkedSteps` solto do `TodayItemDto` pode sair.
4. **Etapas com id na edição:**
   - `StepRequest` ganha `id` opcional. Com `id`, a etapa mantém a identidade mesmo renomeada; sem `id`, é etapa nova.
   - Um `id` que não pertence ao hábito é erro 422.
   - Títulos repetidos passam a ser aceitos.
   - Isso fecha a pendência "checklist com títulos repetidos não dá para editar".
5. **"Permitir extras" (`allowExtra`)** em Quantidade (`REACH`) e No máximo (`AT_MOST`), desligado por padrão:
   - **Desligado:** um registro que deixaria o valor do dia acima da meta ou do limite daquele dia é recusado com `entry.limitReached`. Isso vale para o `PUT` com valor acima e para o `+` quando o dia já está na meta ou no limite. Um `+` que passaria do alvo grava exatamente o alvo *(decisão minha)*.
   - **Ligado:**
     - em `REACH` pode passar da meta, e as voltas contam como hoje;
     - em `AT_MOST` pode passar do limite e **o dia continua cumprido**, ou seja, passa a ser cumprido com valor maior que zero;
     - o texto mostra "4 de no máximo 3".
   - **Mudar a opção depois não reescreve dias passados.** Registros já acima do alvo continuam como estão.
   - `HabitRequest` e `HabitDto` ganham `allowExtra`. `TodayItemDto` e `DayViewDto` ganham `canIncrement`, calculado no domínio.
6. **Data de início:** `StatsDto` ganha `startedAt` (já calculado no domínio), usado no "Desde" e no limite do calendário.
7. **Erros com código:**
   - `DomainError.Invalid` e os outros erros passam a carregar um `code` estável e um `field` preciso;
   - `ErrorDto` ganha `code`;
   - erros de JSON malformado também recebem código (`request.malformed`).
   - Os códigos ficam listados num só lugar do backend, para o front espelhar.
8. **Contrato OpenAPI:**
   - extensão `quarkus-smallrye-openapi`, que publica o contrato em `/q/openapi` para o front gerar os tipos;
   - os campos texto que são enumerações (`state`, `kind`, `mode`, `type` e `unit` da frequência) ganham a lista de valores no contrato;
   - assim, uma mudança de nome quebra o build do front.

## 9. Deixado para o construtor

- Biblioteca de arrastar para reordenar, de componentes de data e de tema (por exemplo `next-themes`).
- Forma do proxy de desenvolvimento.
- Biblioteca de simulação da API nos testes e o runner de ponta a ponta.
- Nomes internos de pastas, componentes e hooks.
- Os textos de apoio, como dicas e mensagens vazias, desde que curtos e em pt-BR.
