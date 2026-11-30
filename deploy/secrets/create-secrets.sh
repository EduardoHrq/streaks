#!/usr/bin/env bash
# Cria os Secrets de produção (namespace "streaks") no cluster do celular.
# Os valores ficam só em ~/.streaks-secrets/ (fora do repositório) e nunca são impressos.
# Idempotente: o que já existe em disco é reaproveitado; os Secrets são reaplicados.
set -euo pipefail

KUBECONFIG_FILE="${KUBECONFIG_FILE:-$HOME/.kube/poco.yaml}"
SECRETS_DIR="${SECRETS_DIR:-$HOME/.streaks-secrets}"
NAMESPACE="streaks"

kpoco() { kubectl --kubeconfig "$KUBECONFIG_FILE" "$@"; }

# Tudo que for criado aqui nasce legível só pelo dono.
umask 077
mkdir -p "$SECRETS_DIR"
chmod 700 "$SECRETS_DIR"

# Senha do banco: gerada uma vez só.
if [ ! -s "$SECRETS_DIR/db-password" ]; then
  echo "Gerando a senha do banco..."
  openssl rand -base64 24 | tr -d '\n' >"$SECRETS_DIR/db-password"
fi

# Chaves JWT (RSA 2048, PKCS#8): geradas uma vez só.
if [ ! -s "$SECRETS_DIR/privateKey.pem" ] || [ ! -s "$SECRETS_DIR/publicKey.pem" ]; then
  echo "Gerando o par de chaves JWT..."
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$SECRETS_DIR/privateKey.pem"
  openssl pkey -in "$SECRETS_DIR/privateKey.pem" -pubout -out "$SECRETS_DIR/publicKey.pem"
fi

# Admin inicial: pergunta só se ainda não existir.
if [ ! -s "$SECRETS_DIR/admin-email" ]; then
  read -r -p "E-mail do admin: " admin_email
  printf '%s' "$admin_email" >"$SECRETS_DIR/admin-email"
fi
if [ ! -s "$SECRETS_DIR/admin-password" ]; then
  read -r -s -p "Senha do admin: " admin_password
  echo
  printf '%s' "$admin_password" >"$SECRETS_DIR/admin-password"
fi

chmod 600 "$SECRETS_DIR"/*

# Namespace (idempotente).
kpoco create namespace "$NAMESPACE" --dry-run=client -o yaml | kpoco apply -f -

# Secrets: valores lidos de arquivo, nunca da linha de comando.
kpoco -n "$NAMESPACE" create secret generic streaks-db \
  --from-literal=username=streaks \
  --from-file=password="$SECRETS_DIR/db-password" \
  --dry-run=client -o yaml | kpoco apply -f -

kpoco -n "$NAMESPACE" create secret generic streaks-jwt \
  --from-file=privateKey.pem="$SECRETS_DIR/privateKey.pem" \
  --from-file=publicKey.pem="$SECRETS_DIR/publicKey.pem" \
  --dry-run=client -o yaml | kpoco apply -f -

kpoco -n "$NAMESPACE" create secret generic streaks-admin \
  --from-file=email="$SECRETS_DIR/admin-email" \
  --from-file=password="$SECRETS_DIR/admin-password" \
  --dry-run=client -o yaml | kpoco apply -f -

echo "Pronto: streaks-db, streaks-jwt e streaks-admin aplicados no namespace $NAMESPACE."
