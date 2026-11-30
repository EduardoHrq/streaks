# Streaks no celular: design do deploy

| | |
|---|---|
| **Data** | 2026-11-30 |
| **Status** | Aprovado (2026-11-30) |
| **Depende de** | [Design do Streaks](2026-11-19-streaks-design.md), laboratório em `experiments/poco-docker/` |

## 1. Intenção

Colocar o Streaks (Postgres + backend Quarkus nativo + front estático) no k3s que já roda no
POCO M3 Pro, para **uso real no dia a dia**, inclusive fora de casa, e para **aprender Kubernetes
fazendo**: StatefulSet, Deployment com réplicas, Job, CronJob, Secret, ConfigMap, Ingress, probes.

O design original previa quatro etapas (Compose → k3d → CI/CD → celular). **O dono decidiu pular
as etapas 1 a 3 e ir direto ao celular**, que já está pronto antes do previsto. CI, registry e
Argo CD ficam para depois (não são parte deste design).

## 2. Metas, não-metas, anti-metas

**Metas**
- Abrir `https://streaks.<tailnet>.ts.net` no celular pessoal (Wi-Fi de casa ou dados móveis), logar,
  instalar como PWA e usar.
- Backend com **2 réplicas**, balanceamento visível em `/api/whoami`, rolling update sem erro.
- Tudo sobe sozinho depois de um reboot do celular, sem comando manual.
- Manifests separados por objeto, no mesmo molde do projeto derivativos (§5.1), comentados para estudo.
- Deixar o caminho aberto para **outros projetos** no mesmo celular depois (§5.7).

**Não-metas (agora)**
- CI/CD, registry, GitOps (Argo CD), imagens multi-arquitetura.
- HPA e `kubectl top`: o metrics-server não funciona neste kernel até a rodada de kernel (cpuset).
- NetworkPolicy: o kernel não tem `XT_MATCH_IPVS` (mesma rodada de kernel).
- Mac como segundo nó do cluster.
- Cópia do backup para fora do celular (vem logo depois; ver §5.6).

**Anti-metas** (seria um fracasso mesmo "funcionando")
- Segredo (senha do banco, chave JWT, senha do admin, auth key do Tailscale) no Git ou impresso em log.
- Porta aberta no roteador ou o app exposto à internet pública.
- Dados reais sem nenhum backup.
- Duas réplicas rodando migração ao mesmo tempo.

## 3. Restrições

Do celular (detalhes em `experiments/poco-docker/README.md`):
- **RAM**: 5,5 GB, ~3 GB livres com k3s, Docker e Android. Todo pod com `requests` e `limits`.
- **Runtime**: k3s com `--docker` (cri-dockerd). Imagens carregadas no Docker do celular ficam
  disponíveis para os pods sem registry (`imagePullPolicy: IfNotPresent`, tag explícita, nunca `latest`).
- **uid dos containers**: evitar 10000–19999 (faixa de apps do Android: o filtro eBPF nega rede a uid
  de app instalado sem a permissão INTERNET). 0, 70, 101, 1001, 65532 servem.
- **Rede**: as travas de rede do Android já estão resolvidas no módulo Magisk v3 e no
  `streaks-docker-start` (rotas da `cni0`, Doze desligado, `FORWARD`). Nada novo deve depender de
  `NodePort`/`hostNetwork`.
- **Armazenamento**: `local-path` (pasta no ext4 do `debian.img`, em `/var/lib/rancher/k3s/storage`).
- **Login exige HTTPS**: o cookie `streaks_token` é `Secure` (ADR 003). PWA também exige HTTPS.
- **Build**: no Mac M2 (arm64 nativo, 8 GB). O build nativo usa ~5 GB; não rodar com o k3d do
  derivativos ligado.

## 4. Abordagens consideradas

### 4.1 Ordem das etapas
| Opção | Decisão |
|---|---|
| Seguir o design original (Compose → k3d → CI → celular) | Não: o celular já está pronto e é o que o dono quer usar. |
| **Direto no celular**, CI depois | **Escolhida pelo dono.** |

### 4.2 HTTPS e acesso de fora de casa
O dono quer usar **também na rua** (dados móveis), então a receita de rede local (deSEC + Let's
Encrypt, do `app-na-rede-local.md` do derivativos) não basta. Tailscale, como no design original.

| Opção | Prós | Contras | Decisão |
|---|---|---|---|
| A. Tailscale Kubernetes Operator (Ingress `tailscale`) | declarativo, ensina operators/CRDs | +~150 MB; OAuth client e tags; proxy mexe em iptables/TUN num pod, terreno onde o Android já deu 4 travas | Não agora (experimento futuro) |
| **B. `tailscaled` no Debian (userspace networking) + `tailscale serve` → Traefik** | ~30 MB; não cria interface nem rotas (não briga com o Android); um único Ingress | fica fora do Kubernetes (script de boot) | **Escolhida pelo dono** |
| C. App oficial do Tailscale no Android | nada a instalar | não faz `serve` (sem certificado HTTPS) | Descartada |

## 5. O desenho

### 5.1 Estrutura (molde do derivativos)

Um arquivo por objeto, uma pasta por componente, cada pasta com `kustomization.yaml`, comentários
explicando cada campo. Aplicado com `kpoco apply -k deploy/k8s` (`kpoco` = `kubectl --kubeconfig
~/.kube/poco.yaml`; o dono não exporta `KUBECONFIG`).

```
deploy/k8s/
├── kustomization.yaml      namespace streaks + label app.kubernetes.io/part-of: streaks
├── namespace.yaml
├── ingress.yaml            host streaks.<tailnet>.ts.net: /api -> backend, / -> frontend
├── secret.example.yaml     só o formato, sem valores (ver §5.5)
├── postgres/               statefulset, service (headless), configmap
├── backend/                configmap, deployment, service, pdb, migrate-job
├── frontend/               configmap (nginx.conf), deployment, service
└── backup/                 cronjob, pvc
```

O caminho `deploy/k8s/` vem do design original (lá com overlays de Kustomize; aqui só há um
ambiente, então sem overlays).

### 5.2 Postgres
- **StatefulSet**, 1 réplica, `postgres:17-alpine` (a mesma versão do Dev Services), uid 70.
- Disco por `volumeClaimTemplates` no `local-path`, 2 Gi.
- Service **headless** `postgres` (DNS estável `postgres-0.postgres`), porta 5432, só interno.
- Senha do Secret (§5.5); usuário e banco `streaks` no ConfigMap.
- Probes com `pg_isready`. Limits enxutos (ordem de 256 Mi).

### 5.3 Backend
- **Deployment**, 2 réplicas, imagem nativa `streaks-backend:<git-sha>` (o `Dockerfile.native`
  existente, uid 1001).
- `RollingUpdate` com `maxUnavailable: 0`, `maxSurge: 1`, `preStop: sleep 5` (o padrão que deu zero
  erro no experimento com o whoami).
- Probes: `startupProbe` `/q/health/started`, `livenessProbe` `/q/health/live`, `readinessProbe`
  `/q/health/ready` (a readiness cai se o banco cair; SmallRye Health já está no projeto).
- ConfigMap: URL JDBC (`postgres:5432/streaks`), `FLYWAY_MIGRATE_AT_START=false`, caminhos das chaves JWT.
- Secret: usuário/senha do banco; chaves JWT montadas como **arquivo** (`JWT_PRIVATE_KEY_LOCATION`,
  `JWT_PUBLIC_KEY_LOCATION`).
- `HOSTNAME` já vira `streaks.pod-name`, então `/api/whoami` mostra a réplica.
- **PodDisruptionBudget** `minAvailable: 1` (com um nó só não protege de muito, mas é o objeto a aprender).
- Service ClusterIP `backend:8080`.

**Migração (Job `backend-migrate`)**: mesma imagem, `QUARKUS_INIT_AND_EXIT=true` e
`FLYWAY_MIGRATE_AT_START=true`: migra e sai. É também o único lugar com `STREAKS_ADMIN_EMAIL` /
`STREAKS_ADMIN_PASSWORD`, então o primeiro usuário nasce uma vez, sem disputa entre réplicas.
**A verificar primeiro (decisão do construtor, revisada pelo dono):** o primeiro usuário nasce num
observador de `StartupEvent` (`InitialUserStartup`). Se o `init-and-exit` encerrar o Quarkus antes
desse evento, o Job migra mas não cria o usuário. Nesse caso, a correção é uma mudança pequena no
backend para que a criação do usuário inicial também rode no modo init-and-exit, com teste (regra do
AGENTS.md). Não passar as variáveis de admin às réplicas: com o banco vazio, as duas tentariam
inserir ao mesmo tempo (o `UNIQUE` do e-mail barraria uma, que reiniciaria).

**Regra do projeto (decisão do dono): migrações compatíveis com a versão anterior.** Durante o
rolling update as réplicas antigas atendem sobre o banco já migrado, então cada migração só
acrescenta (coluna, tabela, índice). Mudança destrutiva (renomear, apagar, trocar tipo) é dividida
em duas versões: a primeira acrescenta e passa a usar o novo; a seguinte, com todas as réplicas
atualizadas, remove o velho. Um único caminho de deploy, sem parada. Esta regra entra no AGENTS.md.

O Job precisa terminar **antes** de as réplicas novas subirem. Um Job é imutável depois de criado:
a cada versão ele é recriado (nome com a versão, ou apagar e criar). Como orquestrar isso
(script, ordem de `apply`) fica com o construtor, desde que siga a regra "migra uma vez, antes".

### 5.4 Frontend
- Imagem `streaks-frontend:<git-sha>`: build do `out/` (Node) + **nginx sem root** (uid 101), num
  Dockerfile multi-stage em `frontend/`.
- `nginx.conf` num ConfigMap: servir `out/`, `try_files $uri $uri.html $uri/ =404` (export estático
  do Next gera `habitos.html` etc.), sem cache para `sw.js` e `index.html`, cache longo para
  `/_next/static/`.
- Deployment com 2 réplicas, RollingUpdate como o backend. Service `frontend:80`.

### 5.5 Segredos
- Um Secret `streaks-secrets` (ou um por consumidor; decisão do construtor) criado **à mão** com
  `kpoco create secret ... --from-file/--from-literal`, a partir de arquivos locais fora do Git.
- Chaves JWT de produção geradas com `openssl` no Mac, **diferentes** das de `dev-keys/`.
- No Git só `secret.example.yaml` e o passo a passo; nada de valores. (Sealed Secrets/SOPS ficam
  para a etapa de CI.)

### 5.6 Backup
- **CronJob** diário com `pg_dump` (imagem `postgres:17-alpine`) gravando num PVC `backups`, mantendo
  os últimos N arquivos.
- Copiar os dumps para fora do celular (Mac, nuvem) é o próximo passo depois deste design.

### 5.7 Entrada: Tailscale + Traefik, pensando em vários projetos
- `tailscaled` roda **dentro do Debian**, em `--tun=userspace-networking` (sem interface nem `ip rule`),
  estado em `/var/lib/tailscale`, iniciado pelo `streaks-docker-start` no boot. O login inicial
  (`tailscale up`) é feito pelo dono, uma vez.
- `tailscale serve --bg --https=443 http://127.0.0.1:80`: recebe HTTPS com certificado
  `*.ts.net` e repassa ao Traefik.
- **Roteamento por nome**: o Ingress do Streaks usa `host: streaks.<tailnet>.ts.net`, com o nome
  real da tailnet commitado no manifesto (decisão do dono: o nome não dá acesso a nada e já
  aparece nos registros públicos de certificados). Cada projeto
  futuro terá seu próprio nome (`derivativos.<tailnet>.ts.net`...) e seu próprio Ingress, todos
  atrás do mesmo Traefik. Sem regra "sem host" (ela capturaria `/` de todos os projetos).
- **Um nome por projeto** no Tailscale: o caminho mais simples é uma instância de `tailscaled` por
  projeto (cada uma com seu `--statedir`, `--socket` e `--hostname`; ~30 MB cada). As *Tailscale
  Services* (vários nomes num nó só) são a alternativa a avaliar quando o segundo projeto chegar.
- O painel do Tailscale precisa de MagicDNS e HTTPS habilitados (o dono faz).
- **Nome**: `ts.net` agora (decisão do dono). Domínio próprio (ex.: `*.seunome.dedyn.io` apontando
  para o IP `100.x` do POCO, certificado wildcard pedido pelo Traefik via DNS-01) fica para quando
  chegar o segundo projeto: aí basta um `tailscaled` para todos, e a troca mexe só na entrada
  (`host` do Ingress e certificado), não no app.

**A verificar na construção**: se o `tailscale serve` repassa o cabeçalho `Host` original ao Traefik.
Se não repassar, o roteamento por nome não funciona e a solução muda (ex.: Ingress sem host por
porta, ou um `serve` por projeto apontando para um entrypoint/porta próprio do Traefik).

### 5.8 Imagens e deploy
- Build no Mac (arm64). Backend: build nativo + `Dockerfile.native`. Frontend: Dockerfile novo.
- Envio: `docker save | ssh ... docker load` para o Docker do celular (via Termux + `su` + chroot).
- Tag = commit curto do Git; os manifests apontam para a tag.
- Um script (ou Makefile) no repositório pode empacotar build → envio → migração → apply. O formato
  fica com o construtor; os comandos no celular continuam sendo rodados pelo dono.

## 6. Pronto quando
1. `https://streaks.<tailnet>.ts.net` abre no celular pessoal pelos dados móveis, com cadeado válido;
   login funciona; o app instala como PWA.
2. `/api/whoami` alterna entre as 2 réplicas.
3. Um rolling update do backend com um loop de requisições não gera erro.
4. Reboot do celular: tudo volta sozinho (Postgres com os dados, backend, front, Tailscale).
5. O CronJob gerou pelo menos um dump restaurável (testado restaurando num banco descartável).
6. `git grep` não encontra nenhum segredo; `secret.example.yaml` documenta o formato.

## 7. Deixado para o construtor
- Nomes exatos de recursos, labels e valores de `requests`/`limits` (dentro do orçamento de RAM).
- Formato do script de build/envio/deploy.
- Um Secret ou vários.
- Retenção do backup (sugestão: 7 dias).
- Como recriar o Job de migração a cada versão.
