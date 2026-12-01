# Streaks no celular: plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** O Streaks rodando no k3s do POCO, acessível por `https://streaks.<tailnet>.ts.net` de qualquer lugar, sobrevivendo a reboots, com backup diário.

**Architecture:** Manifests em `deploy/k8s/`, um arquivo por objeto, no molde do projeto derivativos (Kustomize). Imagens arm64 geradas no Mac e carregadas no Docker do celular (sem registry). Entrada: `tailscaled` (userspace) no Debian, com `tailscale serve` repassando HTTPS ao Traefik, que roteia pelo nome.

**Tech Stack:** k3s v1.37 (runtime Docker), Kustomize (embutido no kubectl), Postgres 17, Quarkus 3.40 nativo, Next.js estático + nginx sem root, Tailscale.

**Spec:** `docs/superpowers/specs/2026-11-30-streaks-no-celular-design.md` (contexto do celular: `experiments/poco-docker/README.md`). Ler os dois antes da tarefa 1.

**Branch:** `feat/deploy-celular`, criada a partir de `experiments/poco-kernel` (a tarefa 3 altera `experiments/poco-docker/debian/streaks-docker-start`).

## Quem faz o quê

- **Arquivos do repositório:** o agente escreve e commita.
- **Comandos no celular** (Termux, `su`, Debian) **e** `kpoco ...`: o **dono** roda. O agente escreve os comandos no passo e espera o resultado. Nunca executar nada no celular nem no cluster pelo agente.
- `kpoco` = `kubectl --kubeconfig ~/.kube/poco.yaml`. Nunca `kubectl` sem isso: o contexto padrão do Mac é outro cluster (k3d do derivativos).
- Celular: SSH `ssh -p 8022 u0_a274@192.168.3.111`; Debian em `/data/linux/root`, entrada pelo alias `debian` do Termux.

## Global Constraints

- Nenhum segredo no Git nem em log: senha do banco, chaves JWT de produção, senha do admin, auth key do Tailscale. Arquivos de segredo ficam em `~/.streaks-secrets/` no Mac (fora do repo).
- Todo pod com `resources.requests` e `resources.limits.memory`.
- uid de container fora de 10000–19999. Postgres 70, backend 1001, nginx 101.
- Imagens `streaks-backend:<tag>` e `streaks-frontend:<tag>`, tag = `git rev-parse --short HEAD` do build, `imagePullPolicy: IfNotPresent`, nunca `latest`.
- Namespace `streaks`; label comum `app.kubernetes.io/part-of: streaks`; cada componente com `app.kubernetes.io/name: <componente>`.
- Migrações compatíveis com a versão anterior (regra do projeto, vai para o AGENTS.md na tarefa 1).
- Manifests comentados em pt-BR, explicando cada campo novo, como no derivativos.
- `kpoco apply -k deploy/k8s` nunca aplica o Job de migração (ele fica em `deploy/k8s/migrate/`, fora da raiz).

## Review Focus

1. **Reboot com dados:** depois de reiniciar o celular, os hábitos continuam lá (PVC do Postgres no `local-path`). → tarefa 10, passo de reboot.
2. **Backend subindo antes do banco** (reboot, Postgres ainda iniciando): o pod não pode entrar em CrashLoop permanente; a `startupProbe` dá folga e o pod fica pronto sozinho. → tarefa 6, `startupProbe` com `failureThreshold: 60`; verificado na tarefa 10.
3. **Recarregar numa rota interna** (`/habitos`, `/ajustes`, link aberto pelo PWA): responde a página, não 404. → tarefa 7, verificação `curl /habitos`.
4. **Service worker preso na versão velha** depois de um deploy: `sw.js` e `*.html` sem cache. → tarefa 7, verificação de cabeçalhos.
5. **Deploy sem os Secrets criados:** o script para com uma mensagem clara em vez de deixar pods em erro. → tarefa 8, checagem no início do `deploy.sh`.

---

### Task 1: Backend com modo `init` (migra, cria o primeiro usuário e sai)

O `QUARKUS_INIT_AND_EXIT` sai antes do `StartupEvent` (`InitializationTaskRecorder` lança `PreventFurtherStepsException`), então o `InitialUserStartup` não rodaria no Job. Em vez dele: um `@QuarkusMain` que, com o argumento `init`, deixa a inicialização completa rodar (Flyway + `StartupEvent`) e retorna 0 sem esperar.

**Files:**
- Create: `backend/bootstrap/src/main/kotlin/app/streaks/bootstrap/StreaksMain.kt`
- Create: `backend/bootstrap/src/test/kotlin/app/streaks/bootstrap/InitModeTest.kt`
- Modify: `AGENTS.md` (regra de migrações; seção "Deploy no celular" apontando para `deploy/README.md`, criado na tarefa 8)

**Interfaces:**
- Produces: a imagem do backend aceita o argumento `init`: `./application -Dquarkus.http.host=0.0.0.0 init` migra (se `FLYWAY_MIGRATE_AT_START=true`), cria o admin (se `STREAKS_ADMIN_*` definidos e banco vazio) e sai com código 0. Sem argumento, comportamento atual.

- [ ] **Step 1: Teste que falha**

`InitModeTest` com `@QuarkusMainTest`; `@Launch("init")` verifica `result.exitCode() == 0`. Um segundo teste lança `init` com `STREAKS_ADMIN_EMAIL=init@streaks.local` / `STREAKS_ADMIN_PASSWORD=init-password-123` (via `@TestProfile` com `getConfigOverrides` para `streaks.admin.email`/`password`) e verifica o código 0 e que a saída contém o log de criação do usuário inicial (o que `EnsureInitialUser` loga hoje; se não loga nada, adicionar um `Log.info` em `InitialUserStartup` e afirmar sobre ele).

- [ ] **Step 2: Rodar e ver falhar**

Run: `cd backend && ./mvnw -pl bootstrap test -Dtest=InitModeTest`
Expected: FAIL (sem `@QuarkusMain`, o app não termina com `init` e o teste estoura o tempo ou o código não bate).

- [ ] **Step 3: `class StreaksMain : QuarkusApplication` em `StreaksMain.kt`**

`@QuarkusMain`; `run(vararg args: String): Int` devolve 0 imediatamente se `args.firstOrNull() == "init"`, senão `Quarkus.waitForExit()` e 0.

- [ ] **Step 4: Rodar os testes do módulo**

Run: `cd backend && ./mvnw -pl bootstrap test`
Expected: PASS (todos, inclusive os de API, que continuam no modo normal).

- [ ] **Step 5: AGENTS.md**

Em "Regras que não se negociam", acrescentar: "Migração compatível com a versão anterior: só acrescenta (coluna, tabela, índice). Renomear/apagar/trocar tipo vira duas versões: a primeira acrescenta e passa a usar o novo; a seguinte remove o velho." Em "Estrutura", acrescentar `deploy/` (manifests do k3s do celular, ver `deploy/README.md`).

- [ ] **Step 6: Commit**

```bash
git add backend/bootstrap/src/main/kotlin/app/streaks/bootstrap/StreaksMain.kt backend/bootstrap/src/test/kotlin/app/streaks/bootstrap/InitModeTest.kt AGENTS.md
git commit -m "feat(bootstrap): init mode that migrates, seeds the first user and exits"
```

---

### Task 2: Imagem do frontend (Next estático + nginx sem root)

**Files:**
- Create: `frontend/Dockerfile`
- Create: `frontend/.dockerignore`

**Interfaces:**
- Produces: imagem `streaks-frontend:<tag>` (linux/arm64) servindo `out/` em `/usr/share/nginx/html`, porta **8080**, uid 101. A configuração do nginx vem de fora (ConfigMap da tarefa 7, montado em `/etc/nginx/conf.d/default.conf`); a imagem usa o padrão dela até lá.

- [ ] **Step 1: Dockerfile multi-stage**

Estágio `build`: `node:24-alpine`, `npm ci`, `npm run build` (gera `out/`). Estágio final: `nginxinc/nginx-unprivileged:1.29-alpine` (versão exata; se essa tag não existir, a `1.x-alpine` estável mais recente), `COPY --from=build /app/out /usr/share/nginx/html`. `.dockerignore`: `node_modules`, `.next`, `out`, `e2e`, `test-results`, `playwright-report`.

- [ ] **Step 2: Build e teste local**

Run: `cd frontend && docker build -t streaks-frontend:test . && docker run -d --rm --name sf -p 8081:8080 streaks-frontend:test && sleep 1 && curl -s -o /dev/null -w "%{http_code}\n" localhost:8081/ && docker exec sf id -u; docker stop sf`
Expected: `200` e `101`.

- [ ] **Step 3: Commit**

```bash
git add frontend/Dockerfile frontend/.dockerignore
git commit -m "build(frontend): static site image on unprivileged nginx"
```

---

### Task 3: Entrada pelo Tailscale (testada com o whoami)

**Files:**
- Modify: `experiments/poco-docker/debian/streaks-docker-start` (sobe o `tailscaled` antes do k3s)
- Modify: `experiments/poco-docker/README.md` (seção Tailscale + trava encontrada, se houver)

**Interfaces:**
- Produces: o nome real da tailnet (`<tailnet>`, ex. `tail1234.ts.net`), usado pelo Ingress da tarefa 7; `https://streaks.<tailnet>` entregando ao Traefik com o cabeçalho `Host` original.

- [ ] **Step 1: Script de boot**

No `streaks-docker-start`, antes do bloco do k3s: se `/usr/sbin/tailscaled` existir, `mkdir -p /run/tailscale /var/lib/tailscale` e `setsid tailscaled --tun=userspace-networking --statedir=/var/lib/tailscale --socket=/run/tailscale/tailscaled.sock > /var/log/tailscaled.log 2>&1 < /dev/null &`. Comentário explicando o userspace (sem interface nem `ip rule`, não briga com o Android).

- [ ] **Step 2: Dono instala e loga (celular)**

Dentro do Debian: instalar pelo repositório oficial (`curl -fsSL https://pkgs.tailscale.com/stable/debian/trixie.noarmor.gpg -o /usr/share/keyrings/tailscale-archive-keyring.gpg`, `curl -fsSL https://pkgs.tailscale.com/stable/debian/trixie.tailscale-keyring.list -o /etc/apt/sources.list.d/tailscale.list`, `apt update && apt install -y tailscale`), copiar o `streaks-docker-start` novo (como no README), iniciar o `tailscaled` com a mesma linha do script e rodar `tailscale up --hostname=streaks`. O dono abre o link de login no navegador. No painel do Tailscale: MagicDNS e HTTPS habilitados. Mac e celular pessoal também na tailnet (app do Tailscale).
Expected: `tailscale status` lista `streaks`; `tailscale status --json | grep MagicDNSSuffix` mostra o nome da tailnet.

- [ ] **Step 3: Alvo do serve**

Dono, no Debian: `curl -s -o /dev/null -w "%{http_code}\n" http://127.0.0.1/whoami`.
Expected: `200` → alvo `http://127.0.0.1:80`. Se não for 200, usar `http://192.168.3.111:80` e anotar no README do experimento (o DNAT do ServiceLB pode não valer para loopback).

- [ ] **Step 4: Serve e prova do `Host`**

Dono: `tailscale serve --bg <alvo do passo 3>`. No Mac: `curl -s https://streaks.<tailnet>/whoami | grep -E "^(Host|Hostname):"`.
Expected: `Host: streaks.<tailnet>` e um `Hostname: whoami-...` (o Traefik recebeu o nome original). Se o `Host` vier como `127.0.0.1`, parar e voltar ao spec §5.7 ("a verificar na construção") antes de seguir.

- [ ] **Step 5: Reboot**

Dono reinicia o celular; sem tocar em nada, o curl do passo 4 volta a responder (o `serve` fica gravado no estado do `tailscaled`).

- [ ] **Step 6: Commit**

```bash
git add experiments/poco-docker/debian/streaks-docker-start experiments/poco-docker/README.md
git commit -m "feat(experiments): tailscaled in userspace mode at boot, serve in front of Traefik"
```

---

### Task 4: Segredos

**Files:**
- Create: `deploy/secrets/create-secrets.sh`
- Create: `deploy/k8s/secret.example.yaml` (não listado em nenhum `kustomization.yaml`)
- Modify: `.gitignore` (`.streaks-secrets/`, `*.pem` fora de `backend/bootstrap/dev-keys/`)

**Interfaces:**
- Produces (no namespace `streaks`):
  - Secret `streaks-db`: chaves `username` (= `streaks`), `password`.
  - Secret `streaks-jwt`: arquivos `privateKey.pem` (PKCS#8, RSA 2048), `publicKey.pem`.
  - Secret `streaks-admin`: chaves `email`, `password`.

- [ ] **Step 1: `create-secrets.sh`**

Bash, `set -euo pipefail`. Lê de `~/.streaks-secrets/`: gera `db-password` (`openssl rand -base64 24`) e as chaves JWT (`openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out privateKey.pem`; `openssl pkey -in privateKey.pem -pubout -out publicKey.pem`) **só se ainda não existirem**; pede e-mail e senha do admin com `read` (senha com `-s`) se `admin-email`/`admin-password` não existirem; `chmod 600` em tudo. Cria o namespace se faltar (`kpoco create namespace streaks --dry-run=client -o yaml | kpoco apply -f -`) e os três Secrets com `kpoco create secret generic ... --dry-run=client -o yaml | kpoco apply -f -` (idempotente). Nunca imprime valores. Usa `kubectl --kubeconfig ~/.kube/poco.yaml` (alias não existe em script).

- [ ] **Step 2: `secret.example.yaml`**

Os três Secrets com `stringData` de exemplo (`<senha>`, `<pem>`), comentário dizendo para usar o script e nunca commitar valores.

- [ ] **Step 3: Verificação local do script (sem cluster)**

Run: `bash -n deploy/secrets/create-secrets.sh && shellcheck deploy/secrets/create-secrets.sh` (instalar com `brew install shellcheck` se faltar)
Expected: sem erros.

- [ ] **Step 4: Dono roda**

Dono: `deploy/secrets/create-secrets.sh` e depois `kpoco -n streaks get secrets`.
Expected: `streaks-db`, `streaks-jwt`, `streaks-admin`.

- [ ] **Step 5: Commit**

```bash
git add deploy/secrets/create-secrets.sh deploy/k8s/secret.example.yaml .gitignore
git commit -m "feat(deploy): production secrets created from local files, never committed"
```

---

### Task 5: Postgres

**Files:**
- Create: `deploy/k8s/kustomization.yaml` (raiz: `namespace: streaks`, label comum com `includeSelectors: false`, `resources: [namespace.yaml, postgres/]`; as tarefas 6, 7 e 9 acrescentam as outras pastas)
- Create: `deploy/k8s/namespace.yaml`
- Create: `deploy/k8s/postgres/{kustomization,configmap,statefulset,service}.yaml`

**Interfaces:**
- Consumes: Secret `streaks-db` (tarefa 4).
- Produces: Service headless `postgres` porta 5432 (`postgres:5432` no namespace); banco `streaks`.

- [ ] **Step 1: Manifests**

- ConfigMap `postgres-config`: `POSTGRES_DB=streaks`, `PGDATA=/var/lib/postgresql/data/pgdata`.
- StatefulSet `postgres`: 1 réplica, `serviceName: postgres`, `postgres:17-alpine`; `POSTGRES_USER`/`POSTGRES_PASSWORD` do `streaks-db`; `securityContext` `runAsUser: 70`, `fsGroup: 70`; `volumeClaimTemplates` `data` 2Gi `local-path` em `/var/lib/postgresql/data`; readiness e liveness `exec: pg_isready -U streaks -d streaks`; requests `50m`/`128Mi`, limit memória `256Mi`.
- Service `postgres`: `clusterIP: None`, porta `5432` nomeada `postgres`.

- [ ] **Step 2: Render local**

Run: `kubectl kustomize deploy/k8s > /dev/null && echo ok` (não fala com cluster)
Expected: `ok`.

- [ ] **Step 3: Dono aplica**

Dono: `kpoco apply -k deploy/k8s && kpoco -n streaks rollout status statefulset/postgres --timeout=180s && kpoco -n streaks exec postgres-0 -- psql -U streaks -d streaks -c "select version();"`.
Expected: `PostgreSQL 17...`.

- [ ] **Step 4: Commit**

```bash
git add deploy/k8s/kustomization.yaml deploy/k8s/namespace.yaml deploy/k8s/postgres
git commit -m "feat(deploy): Postgres StatefulSet on local-path"
```

---

### Task 6: Backend e Job de migração

**Files:**
- Create: `deploy/k8s/backend/{kustomization,configmap,deployment,service,pdb}.yaml`
- Create: `deploy/k8s/migrate/{kustomization,job}.yaml`
- Modify: `deploy/k8s/kustomization.yaml` (`resources` + `backend/`; bloco `images` com `streaks-backend` e `streaks-frontend`, `newTag: CHANGE_ME` até o primeiro deploy)

**Interfaces:**
- Consumes: Secrets `streaks-db`, `streaks-jwt`, `streaks-admin`; Service `postgres`; imagem com o modo `init` (tarefa 1).
- Produces: Service `backend` porta 8080 nomeada `http`; Job `backend-migrate` em `deploy/k8s/migrate/` (kustomization própria: `namespace: streaks`, mesmo bloco `images` só com `streaks-backend`).

- [ ] **Step 1: Manifests**

- ConfigMap `backend-config`: `QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://postgres:5432/streaks`, `FLYWAY_MIGRATE_AT_START=false`, `JWT_PRIVATE_KEY_LOCATION=/keys/privateKey.pem`, `JWT_PUBLIC_KEY_LOCATION=/keys/publicKey.pem`.
- Deployment `backend`: 2 réplicas; RollingUpdate `maxSurge: 1`, `maxUnavailable: 0`; imagem `streaks-backend` (tag pelo `images` da Kustomize); `envFrom` o ConfigMap; `QUARKUS_DATASOURCE_USERNAME`/`PASSWORD` do `streaks-db`; volume `streaks-jwt` montado em `/keys` (read-only); `preStop: sleep: seconds: 5`; probes: startup `/q/health/started` (`periodSeconds: 2`, `failureThreshold: 60`), liveness `/q/health/live`, readiness `/q/health/ready`; `runAsNonRoot`, `allowPrivilegeEscalation: false`, `capabilities: drop [ALL]`; requests `50m`/`64Mi`, limit memória `192Mi`.
- Service `backend`: ClusterIP, porta `8080` nomeada `http`.
- PDB `backend`: `minAvailable: 1`.
- Job `backend-migrate`: mesma imagem, `args: ["init"]`, `FLYWAY_MIGRATE_AT_START=true` por cima do ConfigMap, `STREAKS_ADMIN_EMAIL`/`PASSWORD` do `streaks-admin`, mesmos Secrets e `/keys`, `backoffLimit: 2`, `ttlSecondsAfterFinished: 86400`, `restartPolicy: Never`, mesmos limits.

- [ ] **Step 2: Render local**

Run: `kubectl kustomize deploy/k8s > /dev/null && kubectl kustomize deploy/k8s/migrate > /dev/null && echo ok`
Expected: `ok`.

- [ ] **Step 3: Commit** (o primeiro deploy de verdade acontece na tarefa 8)

```bash
git add deploy/k8s/backend deploy/k8s/migrate deploy/k8s/kustomization.yaml
git commit -m "feat(deploy): backend Deployment, PDB and one-shot migration Job"
```

---

### Task 7: Frontend e Ingress

**Files:**
- Create: `deploy/k8s/frontend/{kustomization,configmap,deployment,service}.yaml`
- Create: `deploy/k8s/ingress.yaml`
- Modify: `deploy/k8s/kustomization.yaml` (`resources` + `frontend/`, `ingress.yaml`)

**Interfaces:**
- Consumes: imagem da tarefa 2; `<tailnet>` da tarefa 3; Service `backend`.
- Produces: Service `frontend` porta 80 nomeada `http` → 8080; Ingress `streaks` com `host: streaks.<tailnet>`.

- [ ] **Step 1: Manifests**

- ConfigMap `frontend-nginx` com `default.conf`: `listen 8080`; `root /usr/share/nginx/html`; `location /` com `try_files $uri $uri.html $uri/ =404`; `location = /sw.js` e `~ \.html$` com `Cache-Control: no-cache`; `location /_next/static/` com `Cache-Control: public, max-age=31536000, immutable`; `error_page 404 /404.html`.
- Deployment `frontend`: 2 réplicas, mesmo RollingUpdate e `preStop` do backend; ConfigMap montado em `/etc/nginx/conf.d/default.conf` (`subPath`); readiness/liveness `GET /` porta `http` (8080); `runAsUser: 101`; requests `10m`/`16Mi`, limit `64Mi`.
- Service `frontend`: porta `80` nomeada `http`, `targetPort: http`.
- Ingress `streaks`: `ingressClassName: traefik`, `host: streaks.<tailnet>` (valor real), `/api` Prefix → `backend:http`, `/` Prefix → `frontend:http`. Sem regra sem host (comentário explicando: ela capturaria `/` de outros projetos).

- [ ] **Step 2: Render local**

Run: `kubectl kustomize deploy/k8s | grep -c "kind: Ingress"`
Expected: `1`.

- [ ] **Step 3: Commit** (verificação no cluster na tarefa 8)

```bash
git add deploy/k8s/frontend deploy/k8s/ingress.yaml deploy/k8s/kustomization.yaml
git commit -m "feat(deploy): frontend on nginx and Ingress by tailnet name"
```

---

### Task 8: Script de deploy e primeiro deploy

**Files:**
- Create: `deploy/deploy.sh`
- Create: `deploy/README.md` (passo a passo: pré-requisitos, segredos, deploy, rollback com `kpoco -n streaks rollout undo deploy/backend`, logs, como restaurar backup)

**Interfaces:**
- Consumes: tudo acima.
- Produces: `deploy/deploy.sh` que o dono roda no Mac a partir da raiz do repo.

- [ ] **Step 1: `deploy.sh`**

Bash, `set -euo pipefail`, `K="kubectl --kubeconfig $HOME/.kube/poco.yaml"`. Em ordem:
1. Para se a árvore do Git tiver mudanças fora de `deploy/k8s/**/kustomization.yaml` (a tag tem de corresponder a um commit). `TAG=$(git rev-parse --short HEAD)`.
2. Para com mensagem clara se faltar algum dos Secrets `streaks-db`, `streaks-jwt`, `streaks-admin` (aponta para `deploy/secrets/create-secrets.sh`).
3. Build: backend nativo (comando do README, com `-Dquarkus.native.native-image-xmx=3g`) e `docker build` das duas imagens com `--platform linux/arm64` e tag `$TAG`.
4. Envio: para cada imagem, `docker save <img> | ssh -p 8022 u0_a274@192.168.3.111 "su --mount-master -c 'chroot /data/linux/root /usr/bin/env -i PATH=/usr/sbin:/usr/bin:/sbin:/bin docker load'"` (host e usuário em variáveis no topo do script).
5. Atualiza `newTag` para `$TAG` em `deploy/k8s/kustomization.yaml` e `deploy/k8s/migrate/kustomization.yaml` (`sed -i ''`).
6. Migração: `$K -n streaks delete job backend-migrate --ignore-not-found`, `$K apply -k deploy/k8s/migrate`, `$K -n streaks wait --for=condition=complete job/backend-migrate --timeout=300s`; em falha, mostra `$K -n streaks logs job/backend-migrate` e para.
7. `$K apply -k deploy/k8s`, `rollout status` de `deploy/backend` e `deploy/frontend`.
8. Lembra o dono de commitar a mudança de `newTag`.

- [ ] **Step 2: Verificação local**

Run: `bash -n deploy/deploy.sh && shellcheck deploy/deploy.sh`
Expected: sem erros.

- [ ] **Step 3: Commit do script**

```bash
git add deploy/deploy.sh deploy/README.md
git commit -m "feat(deploy): build, ship to the phone, migrate once, roll out"
```

- [ ] **Step 4: Dono faz o primeiro deploy**

Dono: fechar o k3d do derivativos (RAM do build nativo), `deploy/deploy.sh`.
Expected: Job `Complete`; `kpoco -n streaks get pods` com `postgres-0`, 2 `backend-*` e 2 `frontend-*` `1/1 Running`.

- [ ] **Step 5: Verificações**

No Mac (na tailnet). `/api/whoami` exige login (`@Authenticated`), então primeiro o login:
- Login com o admin pelo `curl` do README do projeto, com o host novo, guardando o cookie em `/tmp/sc` (`-c /tmp/sc`) → 200; `curl -b /tmp/sc https://streaks.<tailnet>/api/today` → 200.
- `for i in 1 2 3 4 5 6; do curl -s -b /tmp/sc https://streaks.<tailnet>/api/whoami; echo; done` → alterna entre os dois pods do backend.
- `curl -s -o /dev/null -w "%{http_code}\n" https://streaks.<tailnet>/habitos` → `200` (Review Focus 3).
- `curl -sI https://streaks.<tailnet>/sw.js | grep -i cache-control` → `no-cache` (Review Focus 4).

- [ ] **Step 6: Commit da tag**

```bash
git add deploy/k8s/kustomization.yaml deploy/k8s/migrate/kustomization.yaml
git commit -m "chore(deploy): first deploy to the phone"
```

---

### Task 9: Backup diário

**Files:**
- Create: `deploy/k8s/backup/{kustomization,pvc,cronjob}.yaml`
- Create: `deploy/k8s/backup/restore-check.yaml` (Pod manual, fora do `kustomization.yaml`)
- Modify: `deploy/k8s/kustomization.yaml` (`resources` + `backup/`)
- Modify: `deploy/README.md` (backup e restauração)

**Interfaces:**
- Consumes: Service `postgres`, Secret `streaks-db`.
- Produces: PVC `backups` (1Gi, `local-path`); dumps `/backups/streaks-YYYY-MM-DD.dump` (formato custom), 7 dias.

- [ ] **Step 1: Manifests**

- CronJob `postgres-backup`: `schedule: "30 3 * * *"`, `timeZone: America/Sao_Paulo`, `concurrencyPolicy: Forbid`, `postgres:17-alpine`, `runAsUser: 70`, `PGPASSWORD`/`PGUSER` do `streaks-db`, comando `pg_dump -h postgres -d streaks -Fc -f /backups/streaks-$(date +%F).dump && find /backups -name '*.dump' -mtime +7 -delete`, PVC `backups` em `/backups`, requests `10m`/`32Mi`, limit `128Mi`.
- `restore-check.yaml`: Pod `restore-check` (mesma imagem, mesmo PVC e Secret) que cria o banco `restore_check`, restaura o dump mais recente, imprime `select count(*) from users;`, apaga o banco e termina.

- [ ] **Step 2: Render local**

Run: `kubectl kustomize deploy/k8s | grep -c "kind: CronJob"`
Expected: `1`.

- [ ] **Step 3: Dono testa**

Dono: `kpoco apply -k deploy/k8s`, `kpoco -n streaks create job backup-manual --from=cronjob/postgres-backup`, `kpoco -n streaks wait --for=condition=complete job/backup-manual --timeout=120s`, `kpoco apply -f deploy/k8s/backup/restore-check.yaml`, `kpoco -n streaks logs -f pod/restore-check`, `kpoco -n streaks delete pod restore-check`.
Expected: a contagem de `users` é ≥ 1.

- [ ] **Step 4: Commit**

```bash
git add deploy/k8s/backup deploy/k8s/kustomization.yaml deploy/README.md
git commit -m "feat(deploy): daily pg_dump CronJob with 7-day retention and a restore check"
```

---

### Task 10: Aceite

**Files:**
- Modify: `README.md` (seção "No celular" apontando para `deploy/README.md`)
- Modify: `docs/superpowers/specs/2026-11-30-streaks-no-celular-design.md` (status "Implementado" e o que mudou na construção)

- [ ] **Step 1: Celular pessoal, dados móveis (Wi-Fi desligado)**

Dono abre `https://streaks.<tailnet>`, cadeado válido, faz login, cria um hábito, instala como PWA, reabre pelo ícone. (Spec §6.1)

- [ ] **Step 2: Rolling update sem erro**

Dono: num terminal, com o cookie da tarefa 8, `while true; do curl -s -b /tmp/sc -o /dev/null -w "%{http_code} " -m 2 https://streaks.<tailnet>/api/whoami; sleep 0.3; done`; no outro, um commit qualquer no backend e `deploy/deploy.sh`.
Expected: só `200` durante o rollout.

- [ ] **Step 3: Reboot**

Dono reinicia o celular, não toca em nada, espera ~5 min.
Expected: o hábito criado no passo 1 continua lá (Review Focus 1); backends `1/1` sem CrashLoop (Review Focus 2).

- [ ] **Step 4: Nenhum segredo no Git**

Run: `git grep -nE "BEGIN (RSA )?PRIVATE KEY" -- ':!backend/bootstrap/dev-keys' ; git grep -n "tskey-" -- ':!docs/superpowers'`
Expected: nenhuma linha.

- [ ] **Step 5: Commit**

```bash
git add README.md docs/superpowers/specs/2026-11-30-streaks-no-celular-design.md
git commit -m "docs: Streaks running on the phone"
```
