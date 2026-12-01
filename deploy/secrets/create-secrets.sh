#!/usr/bin/env bash
# Cria os Secrets de produção (namespace "streaks") no cluster do celular.
# Os valores ficam só em ~/.streaks-secrets/ (fora do repositório) e nunca são impressos.
# Idempotente: o que já existe em disco é reaproveitado; os Secrets são reaplicados.
set -euo pipefail

KUBECONFIG_FILE="${KUBECONFIG_FILE:-$HOME/.kube/poco.yaml}"
SECRETS_DIR="${SECRETS_DIR:-$HOME/.streaks-secrets}"
NAMESPACE="streaks"

# Mesmo mínimo do backend: MIN_PASSWORD em
# backend/application/src/main/kotlin/app/streaks/application/user/UserUseCases.kt.
# Com menos, o Job de migração falha ao criar o admin (e só falha no cluster).
MIN_ADMIN_PASSWORD=12

kpoco() { kubectl --kubeconfig "$KUBECONFIG_FILE" "$@"; }

# --- Validação do admin (nunca imprime os valores) ---

# E-mail: algo antes e depois de um @.
email_valido() {
  case "$1" in
    ?*@?*) return 0 ;;
    *) return 1 ;;
  esac
}

senha_valida() {
  [ "${#1}" -ge "$MIN_ADMIN_PASSWORD" ]
}

# `read` chegou ao fim da entrada (Ctrl-D ou stdin sem terminal): para com aviso, sem gravar nada.
fim_da_entrada() {
  echo >&2
  echo "A entrada acabou antes de informar $1; o admin não foi gravado." >&2
  echo "Rode o script de novo num terminal interativo." >&2
  exit 1
}

# Arquivo já existente e inválido: não dá para consertar sozinho sem perguntar de novo.
# $1 = nome do arquivo em SECRETS_DIR, $2 = função de validação, $3 = regra (texto).
conferir_arquivo_existente() {
  local arquivo="$SECRETS_DIR/$1" linhas
  [ -s "$arquivo" ] || return 0
  linhas="$(wc -l <"$arquivo")"
  # Quebra de linha (comum ao salvar num editor) viraria parte do valor no Secret.
  if [ "$((linhas))" -ne 0 ] || ! "$2" "$(cat "$arquivo")"; then
    echo "O arquivo $arquivo existe, mas é inválido ($3, sem quebra de linha)." >&2
    echo "Apague esse arquivo e rode este script de novo; ele vai perguntar o valor outra vez:" >&2
    echo "  rm \"$arquivo\"" >&2
    exit 1
  fi
}

pedir_email() {
  local email
  while :; do
    IFS= read -r -p "E-mail do admin: " email || fim_da_entrada "o e-mail do admin"
    if email_valido "$email"; then
      printf '%s' "$email" >"$SECRETS_DIR/admin-email"
      return 0
    fi
    echo "E-mail inválido: precisa ter um @ (ex.: voce@exemplo.com). Tente de novo." >&2
  done
}

pedir_senha() {
  local senha confirmacao
  while :; do
    IFS= read -r -s -p "Senha do admin (mínimo $MIN_ADMIN_PASSWORD caracteres): " senha || fim_da_entrada "a senha do admin"
    echo >&2
    if ! senha_valida "$senha"; then
      echo "Senha curta demais: precisa de pelo menos $MIN_ADMIN_PASSWORD caracteres. Tente de novo." >&2
      continue
    fi
    IFS= read -r -s -p "Repita a senha: " confirmacao || fim_da_entrada "a confirmação da senha"
    echo >&2
    if [ "$senha" != "$confirmacao" ]; then
      echo "As duas senhas não conferem. Tente de novo." >&2
      continue
    fi
    printf '%s' "$senha" >"$SECRETS_DIR/admin-password"
    return 0
  done
}

# Tudo que for criado aqui nasce legível só pelo dono.
umask 077
mkdir -p "$SECRETS_DIR"
chmod 700 "$SECRETS_DIR"

# Antes de gerar ou perguntar qualquer coisa: um admin já salvo e inválido para aqui.
conferir_arquivo_existente admin-email email_valido "precisa ter um @"
conferir_arquivo_existente admin-password senha_valida "precisa de pelo menos $MIN_ADMIN_PASSWORD caracteres"

# Senha do banco: gerada uma vez só. Nunca a regere depois do primeiro deploy: o Postgres
# guarda a senha do initdb no volume e o backend deixaria de autenticar.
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

# Admin inicial: pergunta só se ainda não existir. Só vale para o banco VAZIO (o Job de
# migração cria o primeiro usuário); mudar depois não altera usuário nenhum.
if [ ! -s "$SECRETS_DIR/admin-email" ]; then
  pedir_email
fi
if [ ! -s "$SECRETS_DIR/admin-password" ]; then
  pedir_senha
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
