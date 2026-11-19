# Streaks: documento de design

| | |
|---|---|
| **Data** | 2026-11-19 |
| **Status** | Rascunho para aprovação |
| **Referência de comportamento** | `streaks-other-dev/streak-main` (Flutter, GPLv3) |

---

## 1. Intenção e porquê

Um app de hábitos web (instalável como PWA) com a parte de hábitos tão completa quanto a do streak-main, hospedado em infraestrutura própria: primeiro no Mac, depois num celular Android antigo (Poco M3 Pro) rodando Kubernetes.

O objetivo principal é **aprender infraestrutura pela primeira vez**: containers, Kubernetes, control plane e workers, Services, balanceamento, ingress, deploy contínuo. Kotlin, Quarkus, Clean Architecture e projetos multi-módulo o dono já domina; ali o objetivo é fazer bem feito, não aprender. O app também vai ser usado de verdade no dia a dia.

## 2. Objetivos, não-objetivos e anti-objetivos

**Objetivos**
- Hábitos completos: três tipos, vários tipos de valor, várias frequências, checklist, sequências e estatísticas, com o mesmo comportamento do streak-main.
- Toda regra de negócio no backend; o front só mostra e envia ações.
- Rodar em Kubernetes com mais de uma réplica do backend, balanceamento visível e deploy automatizado.
- Começar com um usuário, sem fechar a porta para várias contas.

**Não-objetivos (agora)**
- To-dos, foco/pomodoro, ilha, widgets, temas múltiplos e as demais partes do streak-main que não são hábitos.
- Uso offline completo (ver 6.4).
- App nativo.

**Anti-objetivos (seria fracasso mesmo funcionando)**
- Lógica de hábito duplicada ou decidida no front.
- Domínio dependendo de Quarkus, Hibernate ou qualquer infra.
- Infra que só funciona "na minha máquina": tudo deve subir a partir do repositório.
- Copiar código do streak-main. Ele é GPLv3; reimplementamos o comportamento a partir da leitura, sem copiar código.

## 3. Restrições

- **Hardware final:** Poco M3 Pro 5G (camellia), MediaTek Dimensity 700, ARM64, 6 GB de RAM, kernel 4.14. Tudo precisa ter imagem `linux/arm64` e caber com folga em memória.
- **Celular:** o caminho (VM no Termux, root + chroot ou postmarketOS) ainda está sendo investigado em outra sessão. Este design não depende dessa escolha até a etapa 4 da infra.
- **Mac de desenvolvimento:** Apple M2 (ARM64 nativo, então imagens `arm64` saem sem emulação), **8 GB de RAM**. Build nativo do GraalVM consome 4–6 GB; o cluster k3d da etapa 2 precisa de limites de memória enxutos e o build nativo não deve rodar com o cluster cheio.
- **Custo:** zero. Serviços gratuitos (GitHub com repositório **público**, GHCR, Tailscale). Sem domínio próprio.
- **Uso real só no celular (etapa 4).** As etapas 1–3 usam dados de teste (seed); não há migração de dados entre etapas.
- **Banco:** Postgres.

## 4. Abordagens consideradas

| Abordagem | Como é | Escolhida? |
|---|---|---|
| **A. Progressiva** | Docker Compose no Mac → k3d multi-nó no Mac → CI com imagens ARM64 e Argo CD → k3s no celular com o Mac como segundo nó | **Sim.** Cada etapa ensina uma camada, e quando algo quebra fica claro em qual camada o problema está. |
| B. Kubernetes desde o dia 1 | Desenvolver direto no k3d com Tilt/Skaffold | Não. Feedback mais lento, e os erros de infra se misturam com os do app logo no começo. |
| Cloudflare Workers (guia original) | Worker + D1 | Descartada: Workers não roda JVM, e Containers exige plano pago. |
| Docker Swarm / Nomad | Orquestradores mais simples | Descartadas: o objetivo é aprender Kubernetes. |

Outras decisões tomadas na conversa:
- **SQLite → Postgres.** O SQLite tem um único escritor e não convive bem com várias réplicas gravando.
- **Front estático.** Next.js com `output: 'export'`, servido por nginx: leve, fácil de cachear para o PWA e sem lógica no servidor.
- **Acesso por Tailscale, não Cloudflare Tunnel.** O Tunnel só tem endereço fixo com domínio próprio na Cloudflare (pago); o "quick tunnel" gratuito muda de URL a cada reinício, o que quebra PWA e cookies. O Tailscale cria uma rede privada grátis entre os aparelhos do dono e dá HTTPS com endereço fixo `*.ts.net`. Para abrir a outras pessoas no futuro: convidá-las para a rede, usar o Tailscale Funnel (público, grátis) ou comprar um domínio.
- **Repositório público** no GitHub: runners ARM64 gratuitos (`ubuntu-24.04-arm`) para o build nativo, e o Argo CD lê o repo sem credencial. Reforça a regra de não copiar código GPLv3.
- **Login próprio.** O Quarkus emite um JWT num cookie `HttpOnly`. Todas as tabelas têm `user_id` desde o início. Keycloak fica como exercício futuro, porque gasta ~400 MB de RAM.

## 5. O domínio de hábitos

Comportamento derivado do streak-main (`lib/features/habits/data/habit.dart`). **As regras escritas aqui vencem** quando divergem dele; ele só decide o que este documento não cobre (decisão minha). Divergências conhecidas e intencionais:
- Todo cálculo (conclusão, força, taxa) usa a meta vigente em cada dia, para qualquer tipo com meta, e o histórico de metas não é apagado ao mudar o tipo.
- Em "no máximo", um dia acima do limite vale 0 na força, coerente com não contar como feito.

### 5.1 Tipos de hábito
| Tipo | Feito no dia quando… | Sem registro no dia significa… |
|---|---|---|
| **Fazer** (`POSITIVE`) | atinge a meta do dia (padrão: 1 marcação) | não feito |
| **Evitar** (`NEGATIVE`) | não há registro (registro = recaída) | dia limpo (feito) |
| **Quantidade** (`QUANTITATIVE`) | a soma do dia atinge a meta | não feito |

### 5.2 Como um dia se completa
- **Meta numérica** (`dailyTarget`, decimal, com `unit`, por exemplo "copos" ou "páginas").
  - `anyAmount`: qualquer valor > 0 completa.
  - `atMost`: completa se 0 < valor ≤ meta (limite, por exemplo "no máximo 2 cafés").
  - `increment`: passo do botão "+" (por exemplo 250 ml).
- **Checklist** (`substeps`): completa quando todas as etapas são marcadas, ou quando `stepsNeeded` delas são (`anySteps`).
- **Histórico de metas:** mudar a meta não reescreve o passado. Cada dia é avaliado pela meta vigente naquela data.
- **Progresso** devolvido para quantidade: `laps` (quantas vezes a meta foi batida) e `fraction` (parte da volta atual).

### 5.3 Frequências (`Schedule`)
| Frequência | Regra |
|---|---|
| Diária | todo dia conta |
| X vezes por semana | o período (semana) fica feito quando há ≥ X dias feitos; os outros dias da semana ficam "cobertos" |
| X vezes por mês | igual, com o mês como período |
| Dias da semana escolhidos | só os dias marcados contam; os outros ficam fora |
| A cada N dias / semanas / meses | conta a partir de `scheduleStart`; mensal no mesmo dia do mês (ou no mesmo "n-ésimo dia da semana") |
| A cada N, a partir da última vez | o próximo dia devido é N após o último dia feito |

Início da semana configurável por usuário (segunda, sábado ou domingo).

### 5.4 Estados de um dia (o que o front recebe para pintar)
`DONE`, `PARTIAL` (com fração), `MISSED`, `TODAY_PENDING`, `OFF` (fora da agenda), `COVERED` (período já cumprido ou feito adiantado), `RELAPSE` (evitar), `BEFORE_START`, `FUTURE`.

### 5.5 Sequências e números
- **Sequência atual e recorde**, por frequência: diária e dias escolhidos contam dias; semanal e mensal contam períodos seguidos cumpridos; "evitar" conta dias limpos.
- Hoje ainda pendente não quebra a sequência.
- **Força** (0–100): média ponderada dos últimos 90 dias devidos, com meia-vida de 12 dias.
- **Totais:** dias feitos, soma das quantidades, taxa de conclusão no intervalo.
- `startedAt` = o mais antigo entre a data de criação e o primeiro registro.

### 5.6 Fuso horário
"Hoje" é calculado no fuso do usuário (configuração dele, por exemplo `America/Sao_Paulo`), nunca no fuso do servidor. Registros são guardados por **data local** (`LocalDate`), não por instante.

### 5.7 Versões
- **v1 (núcleo):** 5.1 a 5.6; criar, editar e excluir hábitos; preencher dias passados; tela "Hoje", calendário/grade por hábito e estatísticas básicas; ordenar; categorias simples.
- **v2:** férias e dias de descanso, segundas chances, notas do dia, lembretes (Web Push), arquivar, custo e dinheiro economizado em "evitar", meta total, importação/exportação.

O modelo da v1 não deve impedir a v2: por exemplo, o cálculo de dia "neutro" deve ser um ponto de extensão, mesmo que na v1 nunca seja verdadeiro.

## 6. Arquitetura do app

### 6.1 Repositório
```
streaks/
├── backend/            # Maven, multi-módulo
├── frontend/           # Next.js + shadcn/ui
├── deploy/
│   ├── compose/        # etapa 1
│   ├── k8s/            # manifests (base + overlays por ambiente, Kustomize)
│   └── argocd/         # etapa 3
├── docs/               # PRD, ADRs, arquitetura, este design
└── .github/workflows/
```

### 6.2 Backend (Kotlin + Quarkus, Clean Architecture)
| Módulo | Conteúdo | Pode depender de |
|---|---|---|
| `domain` | Entidades, value objects, regras (5.x), cálculo de estados, sequências e força. Kotlin puro, sem anotações de framework. | nada (só stdlib) |
| `application` | Casos de uso (`CreateHabit`, `LogEntry`, `GetToday`, `GetHabitHistory`, …), portas (`HabitRepository`, `EntryRepository`, `Clock`, `PasswordHasher`, `TokenIssuer`) | `domain` |
| `adapter-persistence` | Postgres (Hibernate ORM/Panache ou jOOQ, à escolha do construtor), migrações Flyway | `application` |
| `adapter-web` | REST (Quarkus REST + Jackson), DTOs, mapeamento de erros, segurança | `application` |
| `bootstrap` | App Quarkus: liga portas a adaptadores (produtores CDI), configuração, health, métricas | todos |

Regras: o grafo de dependências é garantido pelos próprios módulos Maven (`domain` e `application` não declaram Quarkus nem JDBC). O `domain` tem testes unitários extensos com relógio fixo, cobrindo cada linha das tabelas 5.1–5.5.

Compilação: imagem **nativa** (GraalVM/Mandrel) para `linux/arm64`, alvo < 100 MB de RAM por réplica. A JVM fica para desenvolvimento.

### 6.3 API (REST/JSON, prefixo `/api`)
- `POST /auth/login`, `POST /auth/logout`, `GET /me`, `PATCH /me/settings` (fuso, início da semana)
- `GET/POST /habits`, `GET/PATCH/DELETE /habits/{id}`, `PUT /habits/order`
- `GET /today?date=` → hábitos devidos e o estado de cada um, prontos para mostrar
- `PUT /habits/{id}/entries/{date}`: define valor e etapas do dia (idempotente)
- `POST /habits/{id}/entries/{date}/increment`: soma `increment`; exige header `Idempotency-Key`
- `DELETE /habits/{id}/entries/{date}`
- `GET /habits/{id}/history?from=&to=` → células com estado (5.4) e progresso
- `GET /habits/{id}/stats`

O front nunca calcula estado, sequência ou meta: só exibe os campos recebidos. Formatar números e datas e montar a grade visual são permitidos.

### 6.4 Front (Next.js + shadcn/ui, PWA)
- Exportação estática, servida por nginx no mesmo domínio da API (ingress roteia `/api` → backend e `/` → front); sem CORS.
- PWA: manifest, ícones, service worker que cacheia o "casco" do app (HTML/JS/CSS) e a última resposta de `/today` para leitura.
- **Offline (decisão minha):** na v1, sem rede o app mostra os dados cacheados em modo leitura e bloqueia ações. Uma fila de ações reenviadas com `Idempotency-Key` fica para a v2. A idempotência já existe no back para isso.
- Telas v1: Login, Hoje, Detalhe do hábito (grade, calendário, números), Criar/editar hábito, Configurações.

### 6.5 Dados (Postgres)
- `users(id, email, password_hash, timezone, week_start, created_at)`
- `habits(id, user_id, name, icon, color, category, kind, sort_order, schedule_type, schedule_params jsonb, daily_target, unit, increment, any_amount, at_most, any_steps, steps_needed, schedule_start, created_at, archived_at, version)`
- `habit_substeps(id, habit_id, title, position)`
- `habit_goal_history(habit_id, valid_from, daily_target)`
- `entries(habit_id, day date, value numeric, steps text[], logged_at, PRIMARY KEY(habit_id, day))`
- `idempotency_keys(user_id, key, response, created_at)`, com expiração

`version` dá trava otimista para edições concorrentes (dois aparelhos, duas réplicas). Toda consulta filtra por `user_id`.

## 7. Infraestrutura (Abordagem A)

| Etapa | O que sobe | O que se aprende |
|---|---|---|
| **1. Compose (Mac)** | `postgres`, `backend`, `frontend`, um proxy reverso (Traefik ou nginx) na frente | imagem multi-stage, rede, volume, variáveis e segredos, healthcheck |
| **2. k3d (Mac)** | Cluster de 3 nós (1 server + 2 agents). Postgres em StatefulSet com PVC; backend em Deployment com **2+ réplicas**; front em Deployment; Services; Ingress (Traefik do k3s); ConfigMap/Secret; probes; HPA; PodDisruptionBudget; Flyway rodando como Job antes do rollout | control plane × workers, scheduling, Service e balanceamento, rolling update, autoescala |
| **3. CI/CD** | GitHub Actions: testes, build nativo e imagens multi-arquitetura (`amd64`+`arm64`) no GHCR. Depois, Argo CD no cluster sincronizando `deploy/k8s` | GitOps, registry, versionamento de imagem |
| **4. Celular** | k3s no Poco (server), Mac como agent quando ligado, os dois nós conversando pela rede Tailscale; Tailscale Kubernetes Operator (ou `tailscale serve`) expondo o ingress em HTTPS `https://streaks.<tailnet>.ts.net`; backup do Postgres por CronJob (`pg_dump`) | cluster real em ARM, rede entre nós, exposição segura sem abrir portas, operação |

Testar o PWA no celular antes da etapa 4 (opcional): `tailscale serve` no Mac expõe o ambiente local em HTTPS. No próprio Mac, `localhost` já conta como contexto seguro.

Cada etapa termina com um roteiro escrito (`docs/infra/NN-*.md`) explicando o que foi feito e por quê. O dono quer acompanhar cada passo.

Endpoint de diagnóstico: `GET /api/whoami` retorna o nome do pod que respondeu, para **ver** o balanceamento entre réplicas.

## 8. Resiliência e padrões

**Padrões de código**
- Ports & Adapters; casos de uso com uma responsabilidade cada (SOLID).
- **Strategy** para frequência (`Schedule` selado com uma implementação por tipo) e para regra de conclusão (`CompletionRule`: meta, qualquer valor, no máximo, checklist).
- **Value Objects:** `HabitId`, `Quantity`, `DailyTarget`, `Unit`, `UserTimeZone`.
- `Clock` como porta, para testes determinísticos.
- Erros de domínio como tipos (`sealed`), mapeados para HTTP no adaptador web.

**Resiliência**
- Liveness e readiness (SmallRye Health); readiness falha se o banco cair, e o Service para de mandar tráfego.
- Desligamento gracioso (`quarkus.shutdown.timeout`) somado ao `preStop` do pod: rolling update sem erro.
- Timeout e retry com backoff em operações de banco (SmallRye Fault Tolerance) e pool de conexões com limite por réplica.
- Idempotência nos registros; trava otimista nas edições.
- Migrações uma vez só (Job), nunca disputadas entre réplicas.
- Limites de CPU e memória em todos os pods (essencial no celular).
- Métricas Prometheus (Micrometer) e logs em JSON; Prometheus e Grafana são opcionais por causa da RAM no celular.
- Backup diário do Postgres; teste de restauração documentado.

## 9. Segurança
- Senha com Argon2/bcrypt; JWT curto em cookie `HttpOnly; Secure; SameSite=Lax`.
- Escrita só com `Content-Type: application/json` (barra formulário forjado).
- Segredos em Secret do k8s, nunca no Git. Sealed Secrets ou SOPS na etapa 3.
- Rate limit no login (middleware do Traefik).
- Tailscale: nenhuma porta aberta no roteador; só aparelhos da rede do dono alcançam o app. O login do app continua existindo (defesa em profundidade e preparo para várias contas).

## 10. Deixado para o construtor
- ORM: já decidido no plano do backend, JDBC direto e sem ORM (ADR 002).
- Biblioteca de PWA no Next (ou service worker manual).
- Biblioteca de gráficos do front (sobre shadcn).
- Formato exato dos DTOs, desde que o front receba estados prontos.
- Nomes de pacotes, estrutura interna de cada módulo.
