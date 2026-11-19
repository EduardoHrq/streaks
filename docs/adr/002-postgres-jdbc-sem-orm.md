# ADR 002: Postgres com JDBC direto, sem ORM

| | |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-11-19 |

## Contexto
O backend vai rodar com várias réplicas num celular com 6 GB de RAM, como imagem nativa. O modelo tem poucas tabelas e consultas simples, e o domínio já é separado das linhas do banco.

## Decisão
- Postgres, com migrações Flyway em `adapter-persistence/src/main/resources/db/migration`.
- SQL explícito sobre o `DataSource` do Agroal, com transações `@Transactional` (Narayana).
- A agenda fica em `schedule_params jsonb`; os registros ficam em `entries(habit_id, day)`.
- O "+" usa `INSERT … ON CONFLICT DO UPDATE SET value = value + ?`, que é atômico mesmo com réplicas concorrentes.
- As edições usam trava otimista pela coluna `version`.

## Alternativas consideradas
| Alternativa | Por que não |
|---|---|
| Hibernate ORM / Panache | Mais memória e mais tempo de build nativo; exigiria entidades espelhando o domínio. |
| jOOQ | Geração de código adiciona um passo de build para poucas consultas. |
| SQLite | Um único escritor; não convive com várias réplicas. |
| NoSQL | Os dados de hábito cabem bem em tabelas. |

## Consequências
- Cada consulta é visível e revisável no código.
- O mapeamento linha → domínio é manual, e os testes de ida e volta em `PersistenceTest` são a rede de proteção.
- `numeric(12,3)` é normalizado na leitura (`8.000` vira `8`).
