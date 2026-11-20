# Streaks

App de hábitos (web + PWA) com backend Kotlin/Quarkus em Clean Architecture, hospedado em Kubernetes num celular Android antigo.

- Design: [docs/superpowers/specs/2026-11-19-streaks-design.md](docs/superpowers/specs/2026-11-19-streaks-design.md)
- Plano do backend: [docs/superpowers/plans/2026-11-19-backend-v1.md](docs/superpowers/plans/2026-11-19-backend-v1.md)
- Design e plano do front: [docs/superpowers/specs/2026-11-20-frontend-v1-design.md](docs/superpowers/specs/2026-11-20-frontend-v1-design.md), [docs/superpowers/plans/2026-11-20-frontend-v1.md](docs/superpowers/plans/2026-11-20-frontend-v1.md)

## Backend

Requer Java 25+ e Docker (os testes sobem um Postgres automaticamente).

```bash
cd backend
./mvnw test
./mvnw install -DskipTests
STREAKS_ADMIN_EMAIL=dev@streaks.local STREAKS_ADMIN_PASSWORD=dev-password-123 ./mvnw -pl bootstrap quarkus:dev
```

Com o app rodando:

```bash
curl -i -c /tmp/c -H 'Content-Type: application/json' -d '{"email":"dev@streaks.local","password":"dev-password-123"}' localhost:8080/api/auth/login
curl -b /tmp/c localhost:8080/api/today
```

Imagem nativa (ARM64 no Mac M-series):

```bash
./mvnw -pl bootstrap -am package -DskipTests -Dquarkus.native.enabled=true -Dquarkus.package.jar.enabled=false -Dquarkus.native.native-image-xmx=3g
docker build -f bootstrap/src/main/docker/Dockerfile.native -t streaks-backend:dev bootstrap
```

## Frontend

Next.js estático (`output: 'export'`) com shadcn/ui, TanStack Query e PWA. Requer Node 24+ e o backend rodando em `:8080`.

```bash
cd frontend
npm install
npm run dev        # http://localhost:3000, com /api indo por proxy para o backend
npm test           # testes de componentes (Vitest + Testing Library + MSW)
npm run lint
npm run build      # gera out/, o site estático que o nginx serve
```

Depois de mudar um DTO no backend, gere os tipos de novo (o build do backend grava o contrato em `backend/bootstrap/target/openapi/`):

```bash
cd backend && ./mvnw install -DskipTests && cd ../frontend && npm run api:types
```

Ponta a ponta (com o backend em modo dev, como acima):

```bash
cd frontend
npx playwright install chromium
npm run e2e
```

Decisões: [docs/adr](docs/adr).
