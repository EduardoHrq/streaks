#!/usr/bin/env bash
# Deploy do Streaks no celular: build das imagens (arm64) no Mac, envio por SSH,
# migração única e rollout. Rode a partir da raiz do repositório:
#
#   deploy/deploy.sh
#
# Pré-requisitos e passo a passo: deploy/README.md.
# Roda no /bin/bash 3.2 do macOS: nada de `wait -n`, arrays associativos ou ${var,,}.
set -euo pipefail

# --- Configuração (celular e cluster) ---
PHONE_HOST="${PHONE_HOST:-192.168.3.111}"
PHONE_PORT="${PHONE_PORT:-8022}"
PHONE_USER="${PHONE_USER:-u0_a274}"
KUBECONFIG_FILE="${KUBECONFIG_FILE:-$HOME/.kube/poco.yaml}"
NAMESPACE="streaks"

# Comando que carrega a imagem no Docker do chroot Debian do celular (root via Magisk).
REMOTE_DOCKER_LOAD="su --mount-master -c 'chroot /data/linux/root /usr/bin/env -i PATH=/usr/sbin:/usr/bin:/sbin:/bin docker load'"

kpoco() { kubectl --kubeconfig "$KUBECONFIG_FILE" "$@"; }

imagem_local_existe() { docker image inspect "$1" >/dev/null 2>&1; }

# Espera um Job terminar lendo as condições dele (o `kubectl wait --for=condition=complete`
# esperava o prazo inteiro mesmo com o Job já em Failed).
# $1 = nome do Job, $2 = prazo em segundos, $3 = intervalo entre leituras.
# Retorno: 0 = Complete, 1 = Failed, 2 = estourou o prazo.
esperar_job() {
  local job="$1" prazo="$2" intervalo="$3" inicio condicoes condicao
  inicio=$SECONDS
  while :; do
    # Só as condições com status True; o Job pode ter várias ao mesmo tempo
    # (ex.: "SuccessCriteriaMet Complete", "FailureTarget Failed"). Erro de leitura
    # (rede piscou) não decide nada: tenta de novo até o prazo.
    condicoes="$(kpoco -n "$NAMESPACE" get job "$job" \
      -o jsonpath='{.status.conditions[?(@.status=="True")].type}' 2>/dev/null || true)"
    for condicao in $condicoes; do
      # Tipo exato: "FailureTarget" ainda não é a falha final, só "Failed" é.
      case "$condicao" in
        Complete) return 0 ;;
        Failed) return 1 ;;
      esac
    done
    if [ $((SECONDS - inicio)) -ge "$prazo" ]; then
      return 2
    fi
    sleep "$intervalo"
  done
}

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

# --- 1. Árvore limpa: a tag da imagem tem de corresponder a um commit ---
# Só é tolerada a troca de newTag feita por um deploy anterior.
# Arquivos não rastreados não entram na checagem (o repositório tem arquivos soltos de uso pessoal).
sujos="$(git status --porcelain --untracked-files=no | grep -v -E ' deploy/k8s/(migrate/)?kustomization\.yaml$' || true)"
if [ -n "$sujos" ]; then
  echo "A árvore do Git tem mudanças fora de deploy/k8s/kustomization.yaml e deploy/k8s/migrate/kustomization.yaml:" >&2
  echo "$sujos" >&2
  echo "Faça commit (ou descarte) antes de publicar: a tag da imagem precisa corresponder a um commit." >&2
  exit 1
fi
TAG="$(git rev-parse --short HEAD)"
echo "Tag desta publicação: $TAG"

# --- 2. Cluster e celular acessíveis? (antes do build, que é demorado) ---
if ! kpoco get ns --request-timeout=15s >/dev/null 2>&1; then
  echo "Cluster inacessível: kubectl não falou com o k3s do celular." >&2
  echo "Confira o Tailscale/Wi-Fi, se o celular está ligado e o kubeconfig em $KUBECONFIG_FILE." >&2
  exit 1
fi
for segredo in streaks-db streaks-jwt streaks-admin; do
  if ! kpoco -n "$NAMESPACE" get secret "$segredo" >/dev/null 2>&1; then
    echo "Secret $segredo não encontrado no namespace $NAMESPACE." >&2
    echo "Rode antes: deploy/secrets/create-secrets.sh" >&2
    exit 1
  fi
done
if ! ssh -o BatchMode=yes -o ConnectTimeout=10 -p "$PHONE_PORT" "$PHONE_USER@$PHONE_HOST" true; then
  echo "Celular inacessível por SSH ($PHONE_USER@$PHONE_HOST, porta $PHONE_PORT)." >&2
  echo "Confira o Wi-Fi, se o sshd do Termux está rodando e se a chave SSH entra sem senha." >&2
  exit 1
fi

# --- 3. Build (linux/arm64), só se a imagem desta tag ainda não existir no Mac ---
if imagem_local_existe "streaks-backend:$TAG"; then
  echo "Imagem streaks-backend:$TAG já existe no Docker do Mac; reaproveitando (sem compilar)."
else
  echo "Compilando o backend nativo (leva vários minutos e usa muita RAM)..."
  (
    cd backend
    ./mvnw -pl bootstrap -am package -DskipTests \
      -Dquarkus.native.enabled=true -Dquarkus.package.jar.enabled=false \
      -Dquarkus.native.native-image-xmx=3g
    docker build --platform linux/arm64 \
      -f bootstrap/src/main/docker/Dockerfile.native \
      -t "streaks-backend:$TAG" bootstrap
  )
fi
if imagem_local_existe "streaks-frontend:$TAG"; then
  echo "Imagem streaks-frontend:$TAG já existe no Docker do Mac; reaproveitando (sem construir)."
else
  echo "Construindo a imagem do frontend..."
  docker build --platform linux/arm64 -f frontend/Dockerfile -t "streaks-frontend:$TAG" frontend
fi

# --- 4. Envio para o celular (sempre: o Docker do celular pode não ter a imagem) ---
for img in "streaks-backend:$TAG" "streaks-frontend:$TAG"; do
  echo "Enviando $img para o celular..."
  docker save "$img" | ssh -p "$PHONE_PORT" "$PHONE_USER@$PHONE_HOST" "$REMOTE_DOCKER_LOAD"
done

# --- 5. Atualiza a tag nos kustomizations ---
# Guarda o conteúdo anterior: se algo falhar antes de a migração terminar, os arquivos voltam
# para a tag de antes. Assim eles nunca ficam apontando para uma tag cuja migração não rodou
# (um `apply -k deploy/k8s` à mão subiria um backend com o banco sem migrar).
copia_tags="$(mktemp -d "${TMPDIR:-/tmp}/streaks-deploy.XXXXXX")"
cp deploy/k8s/kustomization.yaml "$copia_tags/raiz.yaml"
cp deploy/k8s/migrate/kustomization.yaml "$copia_tags/migrate.yaml"
restaurar_tags_se_falhar() {
  local codigo=$?
  if [ "$codigo" -ne 0 ]; then
    cp "$copia_tags/raiz.yaml" deploy/k8s/kustomization.yaml
    cp "$copia_tags/migrate.yaml" deploy/k8s/migrate/kustomization.yaml
    echo "Os kustomization.yaml voltaram para a tag anterior (a tag $TAG não foi migrada)." >&2
  fi
  rm -rf "$copia_tags"
  exit "$codigo"
}
trap restaurar_tags_se_falhar EXIT
# `sed -i ''` é a sintaxe do sed do macOS (este script só roda no Mac do dono).
sed -i '' "s/newTag: .*/newTag: $TAG/" deploy/k8s/kustomization.yaml deploy/k8s/migrate/kustomization.yaml

# --- 6. Migração (Job de execução única) ---
echo "Aplicando o banco e a configuração do backend (pré-requisitos da migração)..."
kpoco apply -k deploy/k8s/prereqs
if ! kpoco -n "$NAMESPACE" rollout status statefulset/postgres --timeout=300s; then
  echo "O Postgres não ficou pronto. Veja:" >&2
  echo "  kubectl --kubeconfig $KUBECONFIG_FILE -n $NAMESPACE describe pod postgres-0" >&2
  echo "  kubectl --kubeconfig $KUBECONFIG_FILE -n $NAMESPACE logs postgres-0" >&2
  echo "Se o postgres-0 ficou preso no template antigo (o StatefulSet não troca um pod que nunca" >&2
  echo "ficou Ready), apague o pod; os dados ficam no PVC:" >&2
  echo "  kubectl --kubeconfig $KUBECONFIG_FILE -n $NAMESPACE delete pod postgres-0" >&2
  exit 1
fi
echo "Rodando a migração..."
# Foreground: só volta depois que os pods do Job antigo sumiram, para não sobrepor o novo.
kpoco -n "$NAMESPACE" delete job backend-migrate --ignore-not-found --cascade=foreground
kpoco apply -k deploy/k8s/migrate
resultado=0
esperar_job backend-migrate 300 3 || resultado=$?
if [ "$resultado" -ne 0 ]; then
  if [ "$resultado" -eq 1 ]; then
    echo "A migração falhou. Logs do Job:" >&2
  else
    echo "A migração não terminou em 300 s. Pods do Job (um pod Pending não tem logs):" >&2
    kpoco -n "$NAMESPACE" get pods -l job-name=backend-migrate >&2 || true
    kpoco -n "$NAMESPACE" describe pod -l job-name=backend-migrate >&2 || true
    echo "Logs do Job:" >&2
  fi
  kpoco -n "$NAMESPACE" logs job/backend-migrate >&2 || true
  exit 1
fi
# Migração ok: daqui em diante a tag nova fica nos arquivos, mesmo se o rollout falhar.
trap - EXIT
rm -rf "$copia_tags"

# --- 7. Rollout ---
echo "Aplicando os manifests..."
kpoco apply -k deploy/k8s
kpoco -n "$NAMESPACE" rollout status deploy/backend --timeout=300s
kpoco -n "$NAMESPACE" rollout status deploy/frontend --timeout=300s

# --- 8. Lembrete ---
echo
echo "Deploy da tag $TAG concluído."
echo "Lembrete: commite a mudança de newTag:"
echo "  git add deploy/k8s/kustomization.yaml deploy/k8s/migrate/kustomization.yaml"
echo "  git commit -m \"chore(deploy): deploy $TAG\""
