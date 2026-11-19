# ADR 003: Login próprio com JWT em cookie HttpOnly

| | |
|---|---|
| **Status** | Aceita |
| **Data** | 2026-11-19 |

## Contexto
No começo o app tem um usuário só, mas deve aceitar outras contas depois. O front é um site estático no mesmo domínio da API. Um provedor de identidade completo, como o Keycloak, gastaria uns 400 MB de RAM no celular.

## Decisão
- `POST /api/auth/login` confere a senha (bcrypt) e grava um JWT RS256 em `streaks_token`, com `HttpOnly; Secure; SameSite=Lax; Max-Age=43200`.
- O SmallRye JWT lê o token do cookie (`mp.jwt.token.header=Cookie`).
- Todas as tabelas têm `user_id`, e um recurso de outro usuário responde 404.
- O primeiro usuário nasce de `STREAKS_ADMIN_EMAIL` / `STREAKS_ADMIN_PASSWORD` quando o banco está vazio.
- As chaves de dev e teste ficam em `backend/bootstrap/dev-keys/`, fora do classpath de produção. Em produção, as chaves vêm de um Secret.

## Alternativas consideradas
| Alternativa | Por que não |
|---|---|
| Keycloak / OIDC | RAM no celular; fica como exercício futuro de k8s. |
| Token em `localStorage` | Exposto a XSS; o cookie `HttpOnly` não é legível por JS. |
| Sessão no servidor | Exigiria estado compartilhado entre réplicas. |

## Consequências
- O backend é stateless: qualquer réplica valida o token.
- O `SameSite=Lax`, somado a exigir `application/json` nas escritas, barra formulários forjados.
- Trocar por OIDC depois mexe só no `adapter-web`.
