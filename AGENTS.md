# Streaks: instruções para agentes

## Estrutura
- `backend/`: Kotlin + Quarkus, Maven multi-módulo (`domain`, `application`, `adapter-persistence`, `adapter-web`, `bootstrap`). Os módulos são as camadas; dentro de cada um, pacotes por funcionalidade:
  - `domain`: `habit` (hábito, meta, agenda, conclusão), `entry` (registro, progresso), `history` (estado do dia, sequência, estatísticas), `user`, `shared` (ids, erros, `ErrorCode`).
  - `application`: `habit`, `entry`, `today`, `user`, cada um com seus casos de uso e suas portas; `shared` com os auxiliares.
  - `adapter-persistence`: `habit`, `entry`, `user`, `idempotency` e `jdbc` (helpers). `adapter-web`: `habit`, `entry`, `today`, `user`, `ops`, `error`, `common`, `security`, cada um com recursos, DTOs e mapeamento.
- `frontend/`: Next.js 16 estático + shadcn/ui + TanStack Query. Rotas finas em `src/app/`; telas e peças por funcionalidade em `src/features/{habits,entries,today,calendar,user}/`; o que é do app inteiro em `src/shared/{components,lib,ui}/`; cliente da API em `src/api/` (tipos gerados em `schema.d.ts`). Cada teste fica ao lado do arquivo que testa. Antes de mexer em APIs do Next, ler `frontend/AGENTS.md` e a doc em `frontend/node_modules/next/dist/docs/`.
- `docs/superpowers/specs/`: design aprovado (a autoridade).
- `docs/superpowers/plans/`: planos de implementação.
- `docs/adr/`: decisões de arquitetura.
- `deploy/`: manifests do k3s do celular, ver `deploy/README.md`.
- `experiments/`: laboratórios de estudo (ex.: `compact-headers/`), fora do build do app.

## Como rodar
Requer Java 25+, e o Docker rodando para os testes de banco (Quarkus Dev Services sobe um Postgres).

```bash
cd backend
./mvnw test                                   # todos os módulos
./mvnw -pl domain test                        # só o domínio (rápido, sem Docker)
./mvnw install -DskipTests && STREAKS_ADMIN_EMAIL=dev@streaks.local STREAKS_ADMIN_PASSWORD=dev-password-123 ./mvnw -pl bootstrap quarkus:dev
```

Front (com o backend acima rodando):

```bash
cd frontend
npm test && npm run lint && npm run build     # unitários, lint e site estático em out/
npm run api:types                             # depois de mudar DTO (lê backend/bootstrap/target/openapi/openapi.json)
npm run e2e                                   # ponta a ponta com Playwright
```

## Regras que não se negociam
- `domain` e `application` não dependem de Quarkus, Jakarta nem JDBC. Toda regra de hábito mora no `domain`.
- "Hoje" sempre no fuso do usuário (`User.today(clock)`), nunca `LocalDate.now()` no domínio.
- Valores de hábito são `BigDecimal`, comparados com `compareTo`.
- Toda consulta filtra por `user_id` (registros pelo dono do hábito, com `JOIN habits`); recurso de outro usuário responde 404. SQL só com parâmetros `?`, nunca com valor concatenado. Rota nova com `{id}` entra no `OwnershipApiTest` (ele falha se ficar de fora).
- Todo campo de texto que entra na API tem tamanho e formato validados no `domain`, mesmo que o front só ofereça opções (ex.: cor e ícone).
- No front, pedaço de caminho da API vindo de variável passa por `encodeURIComponent` (ver `habitPath` em `src/api/queries.ts`).
- Token só autentica com a sessão aberta (`ActiveSessionAugmentor`); sessão encerrada vira anônimo, nunca erro, para entrar e sair seguirem funcionando com o cookie velho. Login conta falhas por e-mail no banco (não na memória: há várias réplicas).
- CSRF: pedido que muda algo (POST, PUT, PATCH, DELETE) em `/api` só passa com `Origin` da lista `streaks.allowed-origins` (`CrossOriginFilter`). Endereço novo do app (outra porta no dev, outro domínio) entra nessa lista; em produção é `STREAKS_ALLOWED_ORIGINS` no ConfigMap `backend-config`, e sem ela o app não sobe. Nunca liberar CORS com cookie.
- Cabeçalho de segurança do site novo ou mudado vai em `security-headers.conf` (ConfigMap do frontend), e todo `location` com `add_header` inclui esse arquivo.
- `/q/openapi` e Swagger UI só no dev; o contrato sai do arquivo do build. A chave JWT de `dev-keys/` derruba o app em produção (`DevKeyGuard`).
- O front não calcula estado, sequência nem meta: a API devolve pronto. Nada de atualização otimista: o toque mostra "enviando" e depois o que a API respondeu.
- Datas da API são `LocalDate`: nunca `new Date("yyyy-mm-dd")` no front (use `src/shared/lib/dates.ts`); "hoje" é o `date` do `/today`.
- Texto de erro na tela vem do `code` da API (`src/shared/lib/error-messages.ts`), nunca do `message`. Código novo no backend (`ErrorCode`) ganha texto lá.
- Não copiar código do streak-main (GPLv3); reimplementar a partir do spec.
- Nunca imprimir nem commitar segredos. As chaves em `backend/bootstrap/dev-keys/` são só de desenvolvimento.
- Mudança de esquema = nova migração `V<n>__*.sql`; nunca editar uma migração aplicada.
- Migração compatível com a versão anterior: só acrescenta (coluna, tabela, índice). Renomear/apagar/trocar tipo vira duas versões: a primeira acrescenta e passa a usar o novo; a seguinte remove o velho.

## Pronto quando
`./mvnw test` passa, `npm test && npm run lint && npm run build` passa no `frontend/`, e a regra nova tem teste no módulo onde mora.
