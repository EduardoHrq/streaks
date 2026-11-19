# ADR 001: Clean Architecture em módulos Maven

| | |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-11-19 |

## Contexto
As regras de hábito (agenda, conclusão, sequências, força) são a parte mais valiosa e mais testada do sistema. Elas não podem depender de framework, banco ou HTTP, e o projeto também serve para praticar arquitetura limpa.

## Decisão
Cinco módulos Maven em `backend/`:
- `domain`: Kotlin puro, com as regras e os cálculos.
- `application`: casos de uso e portas (interfaces).
- `adapter-persistence`: Postgres via JDBC.
- `adapter-web`: REST e segurança.
- `bootstrap`: o app Quarkus que liga as portas aos adaptadores com produtores CDI.

A direção das dependências é garantida pelo próprio Maven: `domain` não declara nenhuma dependência e `application` só declara `domain`. Um import de Quarkus ou JDBC nessas camadas vira erro de compilação.

## Alternativas consideradas
| Alternativa | Por que não |
|---|---|
| Módulo único com pacotes | Nada impede um import errado; a fronteira vira convenção. |
| ArchUnit para checar pacotes | Redundante quando os módulos já impedem o import. |
| Gradle | Preferência do dono pelo Maven. |

## Consequências
- O domínio é testado sem subir Quarkus: os 50 testes rodam em menos de 1 segundo.
- Os casos de uso não carregam anotações, então o `bootstrap` precisa de um produtor por caso de uso.
- Os adaptadores precisam de `META-INF/beans.xml` para o Quarkus descobrir os beans deles.
