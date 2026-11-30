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

## 2. Publicar

```bash
deploy/deploy.sh
```

O script, em ordem:

1. Para se a árvore do Git tiver mudanças (exceto a troca de `newTag` de um deploy anterior): a tag da imagem é o hash curto do commit.
2. Confere se os três Secrets existem.
3. Compila o backend nativo e constrói as imagens `streaks-backend:<tag>` e `streaks-frontend:<tag>` (`linux/arm64`).
4. Envia as imagens para o Docker do celular (`docker save | ssh ... docker load`).
5. Troca `newTag` nos dois `kustomization.yaml`.
6. Aplica `deploy/k8s/prereqs` (Postgres e ConfigMap do backend, necessários já no primeiro deploy) e espera o Postgres ficar pronto; depois roda a migração (Job `backend-migrate`) e espera terminar; se falhar, mostra os logs e para.
7. Aplica `deploy/k8s` e espera o rollout de `backend` e `frontend`.
8. Lembra de commitar a mudança de `newTag`.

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
kpoco -n streaks logs -f pod/restore-check      # a contagem de users deve ser >= 1
kpoco -n streaks get pod restore-check          # Completed = ok, Error = restauração falhou
kpoco -n streaks delete pod restore-check
```

### Copiar um dump para o Mac

O PVC é ReadWriteOnce, mas só há um nó, então um pod auxiliar pode montá-lo:

```bash
kpoco -n streaks run backup-copy --image=postgres:17-alpine --restart=Never \
  --overrides='{"spec":{"containers":[{"name":"backup-copy","image":"postgres:17-alpine","command":["sleep","600"],"volumeMounts":[{"name":"b","mountPath":"/backups"}]}],"volumes":[{"name":"b","persistentVolumeClaim":{"claimName":"backups"}}]}}'
kpoco -n streaks wait --for=condition=Ready pod/backup-copy --timeout=60s
kpoco -n streaks exec backup-copy -- ls -l /backups
kpoco cp streaks/backup-copy:/backups/streaks-AAAA-MM-DD.dump ./streaks-AAAA-MM-DD.dump
kpoco -n streaks delete pod backup-copy
```

### Restaurar no banco real (destrutivo)

Operação deliberada: `--clean` apaga os objetos atuais antes de recriá-los, e tudo o que foi
gravado depois do dump é perdido. Antes, faça um backup manual novo e copie-o para o Mac.
Pare o backend para ninguém gravar durante a restauração:

```bash
kpoco -n streaks scale deployment/backend --replicas=0
kpoco -n streaks exec -i postgres-0 -- sh -c \
  'pg_restore -U "$POSTGRES_USER" -d streaks --clean --if-exists --no-owner --single-transaction' < streaks-AAAA-MM-DD.dump
kpoco -n streaks scale deployment/backend --replicas=2
```

O `pg_restore` roda dentro do `postgres-0`, que já tem `POSTGRES_PASSWORD` no ambiente; a
conexão local pelo socket não pede senha. `--single-transaction` faz tudo ou nada: se algo
falhar, o banco continua exatamente como estava e basta tentar de novo (com outro dump, se
for o caso). O backend volta com 2 réplicas porque é o que o `deployment.yaml` declara (o
próximo `apply -k` faria o mesmo).
