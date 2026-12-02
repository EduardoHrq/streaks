# Deploy do Streaks no celular

Runbook do dono. Tudo roda no Mac, a partir da raiz do repositório.

## Alias `kpoco`

O `kubectl` padrão do Mac aponta para outro cluster. Para falar com o celular, use sempre o kubeconfig dele. Nos comandos abaixo, `kpoco` é este alias:

```bash
alias kpoco='kubectl --kubeconfig ~/.kube/poco.yaml'
```

(Os scripts definem o equivalente internamente; o alias é só para uso interativo.)

## Pré-requisitos

- k3s funcionando no celular e acessível (`kpoco get nodes` mostra o nó `Ready`).
- Tailscale serve configurado no celular, expondo o cluster na tailnet.
- `~/.kube/poco.yaml` com o kubeconfig do celular.
- Docker rodando no Mac (Apple Silicon: as imagens saem `linux/arm64` direto).
- SSH para o celular (`u0_a274@192.168.3.111`, porta `8022`, Termux) funcionando sem pedir senha.
- Feche outros containers pesados no Mac (por exemplo o k3d de outros projetos): o build nativo do backend usa até 3 GB de heap só no `native-image`.
- `shellcheck` é opcional, só para editar o script.

## 1. Criar os segredos (uma vez)

```bash
deploy/secrets/create-secrets.sh
```

Cria `streaks-db`, `streaks-jwt` e `streaks-admin` no namespace `streaks`, a partir de arquivos em `~/.streaks-secrets/` (fora do repositório). É idempotente: pode rodar de novo.

- **Senha do admin: no mínimo 12 caracteres** (o mesmo `MIN_PASSWORD` do backend). O script pede duas vezes e recusa senha curta ou e-mail sem `@`; se um `admin-email`/`admin-password` já salvo for inválido, ele para e diz qual arquivo apagar.
- **`streaks-admin` só semeia um banco VAZIO**: o Job de migração cria esse usuário apenas se ainda não houver nenhum. Mudar o e-mail ou a senha depois não altera usuário nenhum.
- **Nunca regere o `db-password`** depois do primeiro deploy: o Postgres guarda a senha do `initdb` no volume, e com um Secret novo o backend deixa de autenticar. Não apague `~/.streaks-secrets/db-password`.

## 2. Publicar

```bash
deploy/deploy.sh
```

O script, em ordem:

1. Para se a árvore do Git tiver mudanças (exceto a troca de `newTag` de um deploy anterior): a tag da imagem é o hash curto do commit.
2. Confere, antes do build demorado, se o cluster responde (senão: "cluster inacessível", veja Tailscale/Wi-Fi e `~/.kube/poco.yaml`), se os três Secrets existem e se o SSH do celular entra sem senha.
3. Compila o backend nativo e constrói as imagens `streaks-backend:<tag>` e `streaks-frontend:<tag>` (`linux/arm64`). Se a imagem da tag já existe no Docker do Mac (deploy repetido do mesmo commit), reaproveita e pula o build.
4. Envia as imagens para o Docker do celular (`docker save | ssh ... docker load`), sempre.
5. Troca `newTag` nos dois `kustomization.yaml`.
6. Aplica `deploy/k8s/prereqs` (Postgres e ConfigMap do backend, necessários já no primeiro deploy) e espera o Postgres ficar pronto; depois roda a migração (Job `backend-migrate`) e acompanha o Job por até 300 s: `Complete` segue; `Failed` mostra os logs e para na hora; se o prazo estourar, mostra também os pods e o `describe` (um pod `Pending` não tem logs).
7. Aplica `deploy/k8s` e espera o rollout de `backend` e `frontend`.
8. Lembra de commitar a mudança de `newTag`.

Se algo falhar entre o passo 5 e o fim da migração (inclusive Ctrl-C), o script devolve os dois `kustomization.yaml` à tag que tinham antes. Eles nunca ficam apontando para uma tag cuja migração não rodou; não aplique `deploy/k8s` à mão com uma tag que não passou pela migração.

Depois de um deploy bem-sucedido, commite a nova tag:

```bash
git add deploy/k8s/kustomization.yaml deploy/k8s/migrate/kustomization.yaml
git commit -m "chore(deploy): deploy <tag>"
```

Conferindo:

```bash
kpoco -n streaks get pods
```

Devem aparecer `postgres-0`, os `backend-*` e os `frontend-*` em `1/1 Running`. O app fica em `https://streaks.<tailnet>`.

O backend só aceita pedidos que mudam algo vindos do endereço do app, `STREAKS_ALLOWED_ORIGINS` em `deploy/k8s/backend-config/configmap.yaml` (hoje `https://streaks.taila5e12c.ts.net`). Se o nome da tailnet ou o domínio mudar, troque ali também; senão todo login e toda gravação respondem 403 com "Pedido recusado por segurança".

Na primeira publicação com sessões (migração `V5`), cada aparelho precisa entrar de novo uma vez: os tokens antigos não têm sessão e passam a dar 401. Um rollback para a versão anterior continua funcionando (ela ignora as tabelas novas).

## Rollback

Volta o backend para a revisão anterior:

```bash
kpoco -n streaks rollout undo deploy/backend
```

Para o frontend: `kpoco -n streaks rollout undo deploy/frontend`. Um rollback não desfaz migrações do banco; migrações são sempre novas versões (`V<n>__*.sql`), então só publique o que for compatível com a versão anterior do backend.

## Logs

```bash
kpoco -n streaks logs deploy/backend
kpoco -n streaks logs deploy/frontend
kpoco -n streaks logs job/backend-migrate
kpoco -n streaks logs -f statefulset/postgres
```

Acompanhar ao vivo: acrescente `-f`.

## Backup e restauração

O CronJob `postgres-backup` roda todo dia às 03:30 (America/Sao_Paulo) e grava
`/backups/streaks-AAAA-MM-DD.dump` (formato custom do `pg_dump`) no PVC `backups`. Dumps com
mais de 7 dias são apagados. Atenção: o PVC fica no mesmo disco do celular, então isto cobre
erro lógico, não perda do aparelho; copie dumps para o Mac de vez em quando.

### Backup manual

```bash
kpoco -n streaks create job backup-manual --from=cronjob/postgres-backup
kpoco -n streaks wait --for=condition=complete job/backup-manual --timeout=120s
kpoco -n streaks logs job/backup-manual
kpoco -n streaks delete job backup-manual
```

### Testar a restauração

Prova que o dump mais recente restaura, num banco descartável (`restore_check`); o banco real
não é tocado. O Pod apaga o banco de teste ao terminar, mesmo se a restauração falhar.

```bash
kpoco apply -f deploy/k8s/backup/restore-check.yaml
kpoco -n streaks logs -f pod/restore-check      # mostra "users: N"; N precisa ser >= 1
kpoco -n streaks get pod restore-check          # Completed = ok; Error = sem dump, restauração falhou ou 0 users
kpoco -n streaks delete pod restore-check
```

### Copiar um dump para o Mac

`kubectl exec` e `kubectl cp` não funcionam neste cluster (veja "Problemas conhecidos"), então
a cópia é feita pelo lado do celular, por SSH. O PVC `local-path` é só uma pasta no Debian do
celular; primeiro descubra qual (o k3s grava em `/var/lib/rancher/k3s/storage/...` dentro do
chroot, que no Android fica em `/data/linux/root`):

```bash
PV="$(kpoco -n streaks get pvc backups -o jsonpath='{.spec.volumeName}')"
DIR="$(kpoco get pv "$PV" -o jsonpath='{.spec.hostPath.path}{.spec.local.path}')"
echo "$DIR"     # se sair vazio: kpoco get pv "$PV" -o yaml | grep path
```

(O `local-path` do k3s cria PVs `hostPath`; o `{.spec.local.path}` cobre a variante `local`.)

Listar e copiar (o `su --mount-master` enxerga a montagem do Debian):

```bash
ssh -p 8022 u0_a274@192.168.3.111 "su --mount-master -c 'ls -l /data/linux/root$DIR'"
ssh -p 8022 u0_a274@192.168.3.111 "su --mount-master -c 'cat /data/linux/root$DIR/streaks-AAAA-MM-DD.dump'" > streaks-AAAA-MM-DD.dump
```

### Levar um dump do Mac para o PVC

Para restaurar um dump que só existe no Mac (por exemplo depois de perder o celular e recriar o
cluster), coloque-o de volta na pasta do PVC `backups` (o `DIR` vem do bloco acima):

```bash
ssh -p 8022 u0_a274@192.168.3.111 \
  "su --mount-master -c 'cat > /data/linux/root$DIR/streaks-AAAA-MM-DD.dump && chmod 644 /data/linux/root$DIR/streaks-AAAA-MM-DD.dump'" \
  < streaks-AAAA-MM-DD.dump
```

O arquivo copiado ganha data de modificação nova: vira o "mais recente" para o `restore-check`
e só some pela retenção daqui a 7 dias.

### Restaurar no banco real (destrutivo)

Operação deliberada: `--clean` apaga os objetos atuais antes de recriá-los, e tudo o que foi
gravado depois do dump é perdido. Antes, faça um backup manual novo e copie-o para o Mac.

A restauração roda num Pod próprio, `deploy/k8s/backup/restore.yaml` (fora de qualquer
`kustomization.yaml`), que monta o PVC `backups` e fala com o Postgres pela rede. O dump é
escolhido trocando `AAAA-MM-DD` pela data na hora de aplicar:

```bash
# 1. Para o backend, para ninguém gravar durante a restauração.
kpoco -n streaks scale deployment/backend --replicas=0
kpoco -n streaks wait --for=delete pod -l app.kubernetes.io/name=backend --timeout=120s   # "no matching resources" = já saíram

# 2. Restaura (troque a data pela do dump escolhido).
sed 's/AAAA-MM-DD/2026-11-30/' deploy/k8s/backup/restore.yaml | kpoco apply -f -
kpoco -n streaks logs -f pod/restore        # se o container ainda estiver subindo, repita
kpoco -n streaks get pod restore            # Completed = restaurado; Error = nada mudou
kpoco -n streaks delete pod restore

# 3. Religa o backend.
kpoco -n streaks scale deployment/backend --replicas=2
kpoco -n streaks rollout status deploy/backend --timeout=300s
```

`--single-transaction` faz tudo ou nada: se algo falhar (inclusive dump inexistente, que o Pod
recusa antes de começar, listando os dumps disponíveis), o banco continua exatamente como
estava e basta tentar de novo. O backend volta com 2 réplicas porque é o que o
`deployment.yaml` declara.

**Atenção:** durante a restauração não rode `deploy/deploy.sh` nem `kpoco apply -k deploy/k8s`:
os dois devolvem o backend para 2 réplicas, que voltariam a gravar no meio do `pg_restore`.

## Problemas conhecidos

- **`kubectl exec`, probes `exec` e `kubectl cp` não funcionam.** O Docker do celular roda o
  `runc` com `DOCKER_RAMDISK=true` (chroot em vez de `pivot_root`), e o processo do `exec` cai
  fora da raiz do container (`kpoco -n streaks exec postgres-0 -- cat /etc/os-release` responde
  "No such file"). Em vez disso: probes `tcpSocket`/`httpGet`; `kpoco logs` para ver o que
  acontece; um Job ou Pod próprio para rodar algo no cluster (como `restore-check.yaml` e
  `restore.yaml`); cópia de arquivos pelo lado do celular, por SSH (acima). Detalhes em
  `experiments/poco-docker/README.md`.
- **StatefulSet preso na versão antiga.** Se o `postgres-0` nunca ficou Ready, o StatefulSet não
  o troca pelo template novo, e o rollout espera para sempre. Apague o pod; ele volta com o
  template atual e os dados continuam no PVC:

  ```bash
  kpoco -n streaks delete pod postgres-0
  ```

- **Migração falhou.** O `deploy.sh` mostra os logs do Job e devolve os `kustomization.yaml` à
  tag anterior; o backend em produção continua na versão antiga. Corrija, faça commit e publique
  de novo. No primeiro deploy (banco vazio), admin com senha curta (menos de 12 caracteres) faz
  o Job falhar: apague `~/.streaks-secrets/admin-password` e rode
  `deploy/secrets/create-secrets.sh` de novo.
