# Streaks: instruções para agentes

## Estrutura
- `backend/`: Kotlin + Quarkus, Maven multi-módulo (`domain`, `application`, `adapter-persistence`, `adapter-web`, `bootstrap`).
- `docs/superpowers/specs/`: design aprovado (a autoridade).
- `docs/superpowers/plans/`: planos de implementação.
- `docs/adr/`: decisões de arquitetura.
- `experiments/`: laboratórios de estudo (ex.: `compact-headers/`), fora do build do app.

## Como rodar
Requer Java 25+, e o Docker rodando para os testes de banco (Quarkus Dev Services sobe um Postgres).

```bash
cd backend
./mvnw test                                   # todos os módulos
./mvnw -pl domain test                        # só o domínio (rápido, sem Docker)
./mvnw install -DskipTests && STREAKS_ADMIN_EMAIL=dev@streaks.local STREAKS_ADMIN_PASSWORD=dev-password-123 ./mvnw -pl bootstrap quarkus:dev
```

## Regras que não se negociam
- `domain` e `application` não dependem de Quarkus, Jakarta nem JDBC. Toda regra de hábito mora no `domain`.
- "Hoje" sempre no fuso do usuário (`User.today(clock)`), nunca `LocalDate.now()` no domínio.
- Valores de hábito são `BigDecimal`, comparados com `compareTo`.
- Toda consulta filtra por `user_id`; recurso de outro usuário responde 404.
- O front não calcula estado, sequência nem meta: a API devolve pronto.
- Não copiar código do streak-main (GPLv3); reimplementar a partir do spec.
- Nunca imprimir nem commitar segredos. As chaves em `backend/bootstrap/dev-keys/` são só de desenvolvimento.
- Mudança de esquema = nova migração `V<n>__*.sql`; nunca editar uma migração aplicada.

## Pronto quando
`./mvnw test` passa, e a regra nova tem teste no módulo onde mora.
