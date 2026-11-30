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

Em breve: virá em uma tarefa posterior.
