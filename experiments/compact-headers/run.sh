#!/usr/bin/env bash
# Experimento: o backend na JVM 25 com e sem compact object headers (JEP 519).
#
# Para cada rodada e cada modo (off/on): banco zerado, backend novo, mesma massa de dados,
# aquecimento, medição com o mesmo número de requisições, e coleta de GC, heap vivo e RSS.
#
# Variáveis opcionais: ROUNDS=2 WARMUP=5000 REQUESTS=30000 CONCURRENCY=32 HEAP=512m PORT=18080 PG_PORT=55432
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
BACKEND="$ROOT/backend"
JAR="$BACKEND/bootstrap/target/quarkus-app/quarkus-run.jar"
RAW="$HERE/results/raw"
PORT="${PORT:-18080}"
PG_PORT="${PG_PORT:-55432}"
PG=streaks-lab-pg
ROUNDS="${ROUNDS:-2}"
WARMUP="${WARMUP:-5000}"
REQUESTS="${REQUESTS:-30000}"
CONCURRENCY="${CONCURRENCY:-32}"
HEAP="${HEAP:-512m}"
# Usuário e banco existem só neste experimento local.
EMAIL=lab@streaks.local
PASSWORD=lab-password-123

java -version 2>&1 | grep -q '"25' || { echo "precisa do JDK 25 no PATH"; exit 1; }
rm -rf "$RAW" && mkdir -p "$RAW"

echo "== empacotando o backend (jar da JVM)"
(cd "$BACKEND" && ./mvnw -q -pl bootstrap -am package -DskipTests)

echo "== Postgres descartável (dados em memória) na porta $PG_PORT"
if ! docker ps --format '{{.Names}}' | grep -qx "$PG"; then
  docker rm -f "$PG" >/dev/null 2>&1 || true
  docker run -d --name "$PG" -e POSTGRES_PASSWORD=lab -p "$PG_PORT:5432" \
    --tmpfs /var/lib/postgresql/data postgres:17-alpine >/dev/null
  until docker exec "$PG" pg_isready -U postgres >/dev/null 2>&1; do sleep 1; done
fi

# Soma todas as séries de uma métrica do /q/metrics (formato Prometheus).
metric() {
  curl -s "localhost:$PORT/q/metrics" |
    awk -v n="$1" 'index($0, n"{")==1 || index($0, n" ")==1 { s += $NF } END { printf "%.6f", s + 0 }'
}

run_one() {
  local mode="$1" round="$2" tag="$1-$2" flag
  if [ "$mode" = on ]; then flag=-XX:+UseCompactObjectHeaders; else flag=-XX:-UseCompactObjectHeaders; fi
  echo "== rodada $round, compact headers $mode ($flag)"

  docker exec "$PG" psql -q -U postgres -c "drop database if exists streaks with (force)" -c "create database streaks"

  QUARKUS_DATASOURCE_JDBC_URL="jdbc:postgresql://localhost:$PG_PORT/streaks" \
  QUARKUS_DATASOURCE_USERNAME=postgres QUARKUS_DATASOURCE_PASSWORD=lab \
  JWT_PRIVATE_KEY_LOCATION="$BACKEND/bootstrap/dev-keys/privateKey.pem" \
  JWT_PUBLIC_KEY_LOCATION="$BACKEND/bootstrap/dev-keys/publicKey.pem" \
  STREAKS_COOKIE_SECURE=false STREAKS_ADMIN_EMAIL="$EMAIL" STREAKS_ADMIN_PASSWORD="$PASSWORD" \
  QUARKUS_LOG_CONSOLE_JSON_ENABLED=false QUARKUS_HTTP_PORT="$PORT" \
    java -Xms"$HEAP" -Xmx"$HEAP" -XX:+UseG1GC "$flag" -Xlog:gc:file="$RAW/$tag-gc.log" \
      -jar "$JAR" > "$RAW/$tag-app.log" 2>&1 &
  local pid=$!
  trap 'kill '"$pid"' 2>/dev/null || true' EXIT

  for _ in $(seq 1 60); do curl -sf "localhost:$PORT/q/health/ready" >/dev/null && break; sleep 1; done
  curl -sf "localhost:$PORT/q/health/ready" >/dev/null || { echo "backend não subiu; veja $RAW/$tag-app.log"; exit 1; }

  local active startup
  active=$(jcmd "$pid" VM.flags | tr ' ' '\n' | grep -o '.UseCompactObjectHeaders' || echo '-UseCompactObjectHeaders')
  startup=$(grep -o 'started in [0-9.]*s' "$RAW/$tag-app.log" | grep -o '[0-9.]*' | head -1)
  echo "   flag ativa na JVM: $active, subiu em ${startup}s"

  java "$HERE/LoadGen.java" seed "http://localhost:$PORT" "$EMAIL" "$PASSWORD" | sed 's/^/   /'
  java "$HERE/LoadGen.java" load "http://localhost:$PORT" "$EMAIL" "$PASSWORD" "$WARMUP" "$CONCURRENCY" > /dev/null
  jcmd "$pid" GC.run > /dev/null

  local alloc0 count0 sum0 line alloc1 count1 sum1
  alloc0=$(metric jvm_gc_memory_allocated_bytes_total)
  count0=$(metric jvm_gc_pause_seconds_count)
  sum0=$(metric jvm_gc_pause_seconds_sum)
  line=$(java "$HERE/LoadGen.java" load "http://localhost:$PORT" "$EMAIL" "$PASSWORD" "$REQUESTS" "$CONCURRENCY")
  alloc1=$(metric jvm_gc_memory_allocated_bytes_total)
  count1=$(metric jvm_gc_pause_seconds_count)
  sum1=$(metric jvm_gc_pause_seconds_sum)
  echo "   $line"

  # O histograma força um GC completo: o total é o heap vivo, e cada linha mostra bytes por instância.
  jcmd "$pid" GC.class_histogram > "$RAW/$tag-histo.txt"
  local live rss
  live=$(awk '/^Total/ { print $3 }' "$RAW/$tag-histo.txt")
  rss=$(ps -o rss= -p "$pid" | tr -d ' ')

  kill "$pid"; wait "$pid" 2>/dev/null || true
  trap - EXIT

  # Uma linha por execução: modo rodada startup + saída do LoadGen + medidas da JVM.
  echo "mode=$mode round=$round startup=$startup $line" \
       "alloc_bytes=$(echo "$alloc1 - $alloc0" | bc)" \
       "gc_pauses=$(echo "$count1 - $count0" | bc)" \
       "gc_pause_s=$(echo "$sum1 - $sum0" | bc)" \
       "live_bytes=$live rss_kb=$rss" >> "$RAW/results.txt"
}

for round in $(seq 1 "$ROUNDS"); do
  # Alterna a ordem a cada rodada, para o aquecimento da máquina não favorecer um modo.
  if [ $((round % 2)) -eq 1 ]; then run_one off "$round"; run_one on "$round"
  else run_one on "$round"; run_one off "$round"; fi
done

docker rm -f "$PG" >/dev/null
python3 "$HERE/compare.py" "$RAW" > "$HERE/results/summary.md"
echo "== pronto: $HERE/results/summary.md"
cat "$HERE/results/summary.md"
