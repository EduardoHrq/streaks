#!/usr/bin/env bash
# Deploy do Streaks no celular: build das imagens (arm64) no Mac, envio por SSH,
# migração única e rollout. Rode a partir da raiz do repositório:
#
#   deploy/deploy.sh
#
# Pré-requisitos e passo a passo: deploy/README.md.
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

# --- 2. Segredos existem no cluster? ---
for segredo in streaks-db streaks-jwt streaks-admin; do
  if ! kpoco -n "$NAMESPACE" get secret "$segredo" >/dev/null 2>&1; then
    echo "Secret $segredo não encontrado no namespace $NAMESPACE." >&2
    echo "Rode antes: deploy/secrets/create-secrets.sh" >&2
    exit 1
  fi
done

# --- 3. Build (linux/arm64) ---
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
echo "Construindo a imagem do frontend..."
docker build --platform linux/arm64 -f frontend/Dockerfile -t "streaks-frontend:$TAG" frontend

# --- 4. Envio para o celular ---
for img in "streaks-backend:$TAG" "streaks-frontend:$TAG"; do
  echo "Enviando $img para o celular..."
  docker save "$img" | ssh -p "$PHONE_PORT" "$PHONE_USER@$PHONE_HOST" "$REMOTE_DOCKER_LOAD"
done

# --- 5. Atualiza a tag nos kustomizations ---
# `sed -i ''` é a sintaxe do sed do macOS (este script só roda no Mac do dono).
sed -i '' "s/newTag: .*/newTag: $TAG/" deploy/k8s/kustomization.yaml deploy/k8s/migrate/kustomization.yaml

# --- 6. Migração (Job de execução única) ---
echo "Aplicando o banco e a configuração do backend (pré-requisitos da migração)..."
kpoco apply -k deploy/k8s/prereqs
if ! kpoco -n "$NAMESPACE" rollout status statefulset/postgres --timeout=300s; then
  echo "O Postgres não ficou pronto. Veja:" >&2
  echo "  kubectl --kubeconfig $KUBECONFIG_FILE -n $NAMESPACE describe pod postgres-0" >&2
  echo "  kubectl --kubeconfig $KUBECONFIG_FILE -n $NAMESPACE logs postgres-0" >&2
  exit 1
fi
echo "Rodando a migração..."
kpoco -n "$NAMESPACE" delete job backend-migrate --ignore-not-found
kpoco apply -k deploy/k8s/migrate
if ! kpoco -n "$NAMESPACE" wait --for=condition=complete job/backend-migrate --timeout=300s; then
  echo "A migração falhou ou estourou o tempo. Logs do Job:" >&2
  kpoco -n "$NAMESPACE" logs job/backend-migrate >&2 || true
  exit 1
fi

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
