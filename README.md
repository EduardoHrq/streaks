# Streaks

**Um app de hábitos que roda em Kubernetes dentro de um celular Android antigo.**

Backend em Kotlin + Quarkus (imagem nativa), front em Next.js, Postgres, e um cluster k3s num POCO M3 Pro de 6 GB de RAM com kernel recompilado para aceitar containers. O app está em uso real, acessível de qualquer lugar por HTTPS.

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Quarkus](https://img.shields.io/badge/Quarkus_native-4695EB?logo=quarkus&logoColor=white)
![Java 25](https://img.shields.io/badge/Java-25-E76F00?logo=openjdk&logoColor=white)
![Next.js](https://img.shields.io/badge/Next.js_16-000000?logo=nextdotjs&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL_17-4169E1?logo=postgresql&logoColor=white)
![Kubernetes](https://img.shields.io/badge/k3s-FFC61C?logo=k3s&logoColor=black)
![Android](https://img.shields.io/badge/Android_(root)-3DDC84?logo=android&logoColor=white)
![Tailscale](https://img.shields.io/badge/Tailscale-242424?logo=tailscale&logoColor=white)

<p align="center">
  <img src="docs/images/hoje.png" width="250" alt="Tela Hoje: hábitos do dia com progresso, sequência e a semana">
  &nbsp;
  <img src="docs/images/detalhe.png" width="250" alt="Detalhe de um hábito: sequência atual, recorde, dias feitos e calendário do mês">
  &nbsp;
  <img src="docs/images/habitos.png" width="250" alt="Lista de hábitos com tipo, frequência e horário">
</p>

---

## Por que este projeto existe

| | |
|---|---|
| 🎯 **Motivação** | Aprender infraestrutura de verdade: containers, Kubernetes, Ingress, réplicas, Jobs e backups. Kotlin, Quarkus e arquitetura limpa eu já conhecia; ali o objetivo era fazer bem feito. |
| 💸 **Restrição** | Custo zero. Sem nuvem paga e sem domínio próprio. O "servidor" é um celular parado na gaveta. |
| 📱 **Uso real** | Não é demo: o app guarda meus hábitos do dia a dia, então precisa sobreviver a reboot, ter backup e não perder dados em deploy. |
| 🧠 **Produto** | Um app de hábitos completo: sim/não, quantidade, checklist, "evitar", várias frequências, sequências e estatísticas. |

**Objetivos**
- Toda regra de hábito no backend. O front só mostra o que a API devolve e envia ações.
- Backend com 2 réplicas atrás de um Ingress, rolling update sem erro e migrações em Job separado.
- Tudo sobe sozinho depois de um reboot do celular.
- Infra reproduzível a partir do repositório, documentada para estudo.

**O que eu não queria** (seria fracasso mesmo funcionando)
- Lógica de hábito duplicada no front.
- Domínio dependendo de framework ou banco.
- Segredo no Git, porta aberta no roteador ou o app exposto à internet pública.

---

## Arquitetura

### Como um pedido chega ao celular

```mermaid
flowchart LR
    U["📱 Celular / 💻 Mac<br/>(PWA instalado)"] -- "HTTPS<br/>streaks.&lt;tailnet&gt;.ts.net" --> TS

    subgraph POCO["POCO M3 Pro (Android + Debian em chroot)"]
        TS["Tailscale serve<br/>(TLS)"] --> TR["Traefik<br/>Ingress"]
        subgraph K3S["k3s · namespace streaks"]
            TR -- "/" --> FE["frontend ×2<br/>nginx + site estático"]
            TR -- "/api" --> BE["backend ×2<br/>Quarkus nativo"]
            BE --> PG[("Postgres 17<br/>StatefulSet")]
            MIG["Job<br/>migrações Flyway"] -.-> PG
            BKP["CronJob 03:30<br/>pg_dump, 7 dias"] -.-> PG
        end
    end
```

- **Sem porta aberta no roteador.** O acesso é pela rede privada do Tailscale, que também dá o HTTPS com endereço fixo.
- **Migração antes do rollout.** As réplicas sobem com Flyway desligado; um Job roda as migrações e o deploy só continua se ele terminar.
- **Memória contada.** Cada réplica do backend pede 64 MiB e tem limite de 192 MiB. A imagem nativa sobe em cerca de 0,5 s e usa uns 50 MiB.

### Backend: arquitetura limpa garantida pelo Maven

```mermaid
flowchart BT
    D["<b>domain</b><br/>regras de hábito, sequência, força<br/><i>Kotlin puro, sem dependências</i>"]
    A["<b>application</b><br/>casos de uso + portas"]
    P["<b>adapter-persistence</b><br/>Postgres via JDBC, Flyway"]
    W["<b>adapter-web</b><br/>REST, JWT, segurança"]
    B["<b>bootstrap</b><br/>app Quarkus que liga tudo"]
    A --> D
    P --> A
    W --> A
    B --> P
    B --> W
```

Cada camada é um módulo Maven. `domain` não declara nenhuma dependência e `application` só declara `domain`, então importar Quarkus ou JDBC no domínio **não compila**. A fronteira não depende de disciplina nem de revisão.

### Deploy

```mermaid
flowchart LR
    G["git commit"] --> S["deploy.sh"]
    S --> N["build nativo<br/>linux/arm64 no Mac M2"]
    N --> L["docker save | ssh<br/>docker load no celular"]
    L --> M["Job de migração"]
    M -- "ok" --> R["rollout<br/>backend + frontend"]
    M -- "falhou" --> V["volta a tag anterior<br/>e mostra os logs"]
```

A tag da imagem é o hash do commit. O script se recusa a rodar com a árvore suja e devolve os manifests à tag anterior se algo falhar antes da migração terminar.

---

## Problemas difíceis e como resolvi

Os melhores aprendizados vieram do celular. O registro completo, com sintoma, causa e ajuste, está em [`experiments/`](experiments).

| Problema | Causa | Solução |
|---|---|---|
| O Docker não roda no celular | O kernel de fábrica (Linux 4.14) não tem IPC namespace, cgroup de devices/pids e matches de iptables que containers exigem | Compilei o kernel open source da Xiaomi com essas opções, com patches para o build e para manter a compatibilidade com os módulos de fábrica → [`experiments/poco-kernel`](experiments/poco-kernel) |
| `runc: pivot_root: invalid argument` | A montagem acima do Debian é o `/data` do Android, que é *shared* | `DOCKER_RAMDISK=true` (runc usa chroot). Efeito colateral: `kubectl exec` não funciona, então as probes são `tcpSocket`/`httpGet` e as tarefas rodam como Jobs |
| Container sem rede, mesmo com a rota certa | O Android roteia só por `ip rule`, sem tabela `main`; a rota da `docker0` nunca é consultada | Duas regras de roteamento, no mesmo padrão que o Android usa no hotspot |
| CoreDNS e Traefik reiniciando sem parar | O filtro eBPF do modo Doze trata uid ≥ 10000 como app e corta a rede, até o `localhost`, de pods que rodam como 65532 | Desligar o Doze no boot e nunca usar uid de app (10000–19999) em pods |
| Pod não fala com pod | O `tetherctrl_FORWARD` do Android termina em `DROP`, e o flannel acrescenta as regras dele depois | Regras `ACCEPT` para a rede dos pods no topo da `FORWARD`, no script de boot |
| HTTPS grátis com endereço fixo | O Cloudflare Tunnel grátis muda de URL a cada reinício, o que quebra PWA e cookies | Tailscale: rede privada entre meus aparelhos, com certificado `*.ts.net` fixo |
| Build nativo num Mac de 8 GB | O `native-image` usa de 4 a 6 GB | Build fora do cluster, com limite de heap e sem outros containers pesados |
| Dois toques no "+" ao mesmo tempo, em réplicas diferentes | Ler, somar e gravar perde incremento | `INSERT … ON CONFLICT DO UPDATE SET value = value + ?`, atômico no banco, e cabeçalho `Idempotency-Key` para reenvio |
| "Hoje" errado perto da meia-noite | O servidor está em outro fuso | O domínio calcula "hoje" no fuso do usuário; registros são guardados por data local |

---

## O domínio

Hábitos têm mais regra do que parece. Tudo isso mora no módulo `domain`, com relógio fixo nos testes:

- **Tipos:** sim/não, quantidade com meta (ex.: 2.000 ml, +250 por toque), "no máximo" (limite), checklist com etapas, e "evitar", em que registrar é recair.
- **Frequências:** todo dia, X vezes por semana ou por mês, dias da semana escolhidos, a cada N dias/semanas/meses.
- **Estado de cada dia:** feito, parcial, perdido, pendente, fora da agenda, coberto (a semana já foi cumprida), recaída.
- **Números:** sequência atual e recorde (em dias ou em períodos, conforme a frequência), dias feitos, taxa de conclusão.
- **Histórico de metas:** mudar a meta não reescreve o passado; cada dia é julgado pela meta que valia naquele dia.

O front não calcula nada disso, e não faz atualização otimista: o toque mostra "enviando" e depois o que a API respondeu.

---

## Segurança

Fiz uma revisão de segurança deliberada e corrigi o que encontrei, sempre com teste de regressão:

- **Acesso a dados de outro usuário (IDOR):** toda consulta filtra por dono, e recurso alheio responde 404. Um teste lê o contrato OpenAPI e **falha se uma rota nova com `{id}` não estiver coberta**.
- **Login:** JWT RS256 em cookie `HttpOnly; Secure; SameSite=Lax`, sessão por aparelho (sair encerra só aquele; há "sair de todos"), limite de 5 tentativas por 15 minutos contado no banco (há várias réplicas) e mesmo tempo de resposta para e-mail inexistente.
- **CSRF:** pedido que muda algo só passa com `Origin` do próprio app. `SameSite` sozinho não basta: outra porta ou outro serviço da mesma rede conta como o mesmo site.
- **Entrada:** SQL só com parâmetros, tamanho e formato de todo texto validados no domínio, inclusive campos que o front só oferece como opção.
- **Cabeçalhos:** CSP, `nosniff`, `no-store` e `frame-ancestors 'none'` na API e no site.
- **Chaves:** a chave JWT de desenvolvimento está no repositório de propósito, e o app **se recusa a subir em produção** se a encontrar (compara a impressão digital).

---

## Qualidade

| | |
|---|---|
| **Backend** | 242 testes: 101 do domínio (puros, rápidos), 54 dos casos de uso e 87 de API contra um Postgres real (Quarkus Dev Services) |
| **Frontend** | 171 testes de componente (Vitest + Testing Library + MSW) e ponta a ponta com Playwright |
| **Contrato** | Os tipos TypeScript do front são gerados do OpenAPI que o backend grava no build |
| **Processo** | TDD, design escrito antes do código ([specs](docs/superpowers/specs)), decisões registradas em [ADRs](docs/adr) |

Algumas decisões que valem a leitura:
- [ADR 001](docs/adr/001-clean-architecture-multimodulo.md): por que módulos Maven em vez de pacotes + ArchUnit.
- [ADR 002](docs/adr/002-postgres-jdbc-sem-orm.md): JDBC direto, sem ORM, para caber na memória do celular.
- [ADR 003](docs/adr/003-jwt-em-cookie.md): JWT em cookie `HttpOnly`, e não em `localStorage`.
- [ADR 004](docs/adr/004-java-25.md): bytecode Java 25.

---

## Stack

| Camada | Tecnologia |
|---|---|
| Backend | Kotlin, Quarkus 3 (REST, SmallRye JWT, Flyway), JDBC sem ORM, imagem nativa com Mandrel |
| Banco | PostgreSQL 17 |
| Frontend | Next.js 16 exportado como site estático, React, TanStack Query, shadcn/ui, Tailwind, PWA |
| Infra | k3s, Traefik, Kustomize, nginx, Tailscale, Docker num Debian em chroot no Android com Magisk |
| Testes | JUnit, REST Assured, Testcontainers, Vitest, Testing Library, MSW, Playwright |

---

## Rodando localmente

Requer Java 25+, Node 24+ e Docker (os testes e o modo dev sobem um Postgres sozinhos).

```bash
cd backend
./mvnw install -DskipTests
STREAKS_ADMIN_EMAIL=dev@streaks.local STREAKS_ADMIN_PASSWORD=dev-password-123 ./mvnw -pl bootstrap quarkus:dev
```

Em outro terminal:

```bash
cd frontend
npm install
npm run dev
```

Abra http://localhost:3000 e entre com `dev@streaks.local` / `dev-password-123`.

<details>
<summary>Testes, tipos da API e imagem nativa</summary>

```bash
cd backend && ./mvnw test                     # todos os módulos
cd backend && ./mvnw -pl domain test          # só o domínio, rápido e sem Docker
cd frontend && npm test && npm run lint && npm run build
cd frontend && npm run api:types              # depois de mudar um DTO no backend
cd frontend && npx playwright install chromium && npm run e2e
```

Imagem nativa ARM64 (Mac com Apple Silicon):

```bash
cd backend
./mvnw -pl bootstrap -am package -DskipTests -Dquarkus.native.enabled=true -Dquarkus.package.jar.enabled=false -Dquarkus.native.native-image-xmx=3g
docker build -f bootstrap/src/main/docker/Dockerfile.native -t streaks-backend:dev bootstrap
```

O deploy no celular está em [`deploy/README.md`](deploy/README.md).
</details>

---

## Estrutura

```
backend/        Kotlin + Quarkus, um módulo Maven por camada
frontend/       Next.js estático; telas por funcionalidade em src/features/
deploy/         manifests do k3s (Kustomize), deploy.sh, backup e restauração
experiments/    laboratórios: kernel do celular, Docker no Android, object headers do JDK 25
docs/           specs de design, planos de implementação e ADRs
```

---

## Próximos passos

- CI com runners ARM64 do GitHub e GitOps com Argo CD.
- Nova rodada de kernel (cpuset e IPVS) para ter `metrics-server`, HPA e NetworkPolicy.
- Lembretes por Web Push, férias e dias de descanso, notas do dia.
- Cópia automática do backup para fora do celular.

---

## Licença

[MIT](LICENSE), com duas exceções: os patches e configs em `experiments/poco-kernel` derivam do kernel Linux e seguem a GPL-2.0, e o Maven Wrapper (`backend/mvnw`, `backend/mvnw.cmd`) segue a Apache-2.0.

O comportamento dos hábitos foi inspirado num app open source sob GPLv3; o Streaks foi escrito do zero a partir de uma especificação própria, sem copiar código.
