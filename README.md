# Streaks

App de hábitos (web + PWA) com backend Kotlin/Quarkus em Clean Architecture, hospedado em Kubernetes num celular Android antigo.

- Design: [docs/superpowers/specs/2026-11-19-streaks-design.md](docs/superpowers/specs/2026-11-19-streaks-design.md)
- Plano do backend: [docs/superpowers/plans/2026-11-19-backend-v1.md](docs/superpowers/plans/2026-11-19-backend-v1.md)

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

Decisões: [docs/adr](docs/adr).
