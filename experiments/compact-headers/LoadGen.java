// Gerador de carga do experimento de compact object headers.
//
// Este arquivo também é um pequeno tour do JDK 25:
//   - "compact source file" com main de instância (JEP 512): sem classe, sem static, sem String[] obrigatório;
//   - import de módulo (JEP 511): `import module java.net.http;` traz HttpClient, HttpRequest, HttpResponse...;
//   - IO.println (JEP 512) no lugar de System.out.println;
//   - threads virtuais (JEP 444, desde o 21) para segurar dezenas de requisições ao mesmo tempo.
//
// Roda direto do código-fonte, sem compilar:
//   java LoadGen.java seed <baseUrl> <email> <senha>
//   java LoadGen.java load <baseUrl> <email> <senha> <requisicoes> <concorrencia>

import module java.net.http;

static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo"); // fuso padrão do usuário inicial
static final int DAYS = 365;
static final Pattern ID = Pattern.compile("\"id\":\"([0-9a-f-]{36})\"");

final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
String base;
String cookie;

void main(String[] args) throws Exception {
    if (args.length < 4) {
        IO.println("uso: java LoadGen.java seed|load <baseUrl> <email> <senha> [requisicoes] [concorrencia]");
        System.exit(2);
    }
    base = args[1];
    cookie = login(args[2], args[3]);
    switch (args[0]) {
        case "seed" -> seed();
        case "load" -> load(Integer.parseInt(args[4]), Integer.parseInt(args[5]));
        default -> throw new IllegalArgumentException(args[0]);
    }
}

// ---------- HTTP ----------

String login(String email, String password) throws Exception {
    var body = "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    var res = http.send(HttpRequest.newBuilder(URI.create(base + "/api/auth/login"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    if (res.statusCode() != 204) throw new IllegalStateException("login falhou: " + res.statusCode());
    // O cookie vem como "streaks_token=...; Path=/; HttpOnly". Mandamos de volta só o par nome=valor.
    return res.headers().allValues("set-cookie").stream()
            .filter(c -> c.startsWith("streaks_token="))
            .map(c -> c.substring(0, c.indexOf(';')))
            .findFirst().orElseThrow();
}

HttpResponse<String> call(String method, String path, String json, String idempotencyKey) throws Exception {
    var req = HttpRequest.newBuilder(URI.create(base + path)).header("Cookie", cookie);
    if (idempotencyKey != null) req.header("Idempotency-Key", idempotencyKey);
    var publisher = json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json);
    if (json != null) req.header("Content-Type", "application/json");
    return http.send(req.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
}

String ok(HttpResponse<String> res) {
    if (res.statusCode() >= 300) throw new IllegalStateException(res.statusCode() + " " + res.body());
    return res.body();
}

List<String> ids(String json) {
    var m = ID.matcher(json);
    var out = new ArrayList<String>();
    while (m.find()) out.add(m.group(1));
    return out;
}

// ---------- Fase 1: dados ----------

/** Um molde de hábito e como preencher seus dias. */
record Template(String json, String kind) {}

static final List<Template> TEMPLATES = List.of(
        new Template("""
                {"name":"Água %d","icon":"drop","color":"#3b82f6","category":"saúde","kind":"QUANTITATIVE",
                 "schedule":{"type":"DAILY"},"goal":{"target":2000,"unit":"ml","increment":250,"mode":"REACH"}}""", "water"),
        new Template("""
                {"name":"Ler %d","icon":"book","color":"#000","category":"","kind":"POSITIVE",
                 "schedule":{"type":"DAILY"},"goal":{"target":1,"unit":"","increment":1,"mode":"REACH"}}""", "yes"),
        new Template("""
                {"name":"Treino %d","icon":"run","color":"#000","category":"","kind":"POSITIVE",
                 "schedule":{"type":"WEEKDAYS","weekdays":["MONDAY","WEDNESDAY","FRIDAY"]},
                 "goal":{"target":1,"unit":"","increment":1,"mode":"REACH"},
                 "checklist":{"steps":[{"title":"Alongar"},{"title":"Correr"},{"title":"Força"}],"required":2}}""", "steps"),
        new Template("""
                {"name":"Fumar %d","icon":"x","color":"#000","category":"","kind":"NEGATIVE",
                 "schedule":{"type":"DAILY"},"goal":{"target":1,"unit":"","increment":1,"mode":"REACH"}}""", "relapse"),
        new Template("""
                {"name":"Academia %d","icon":"gym","color":"#000","category":"","kind":"POSITIVE",
                 "schedule":{"type":"TIMES_PER_WEEK","times":3},"goal":{"target":1,"unit":"","increment":1,"mode":"REACH"}}""", "yes"),
        new Template("""
                {"name":"Regar %d","icon":"leaf","color":"#000","category":"","kind":"POSITIVE",
                 "schedule":{"type":"EVERY_N","every":2,"unit":"DAYS","start":"2025-01-01"},
                 "goal":{"target":1,"unit":"","increment":1,"mode":"REACH"}}""", "yes"),
        new Template("""
                {"name":"Estudo %d","icon":"pen","color":"#000","category":"","kind":"POSITIVE",
                 "schedule":{"type":"TIMES_PER_MONTH","times":10},"goal":{"target":1,"unit":"","increment":1,"mode":"REACH"}}""", "yes"),
        new Template("""
                {"name":"Café %d","icon":"cup","color":"#000","category":"","kind":"QUANTITATIVE",
                 "schedule":{"type":"DAILY"},"goal":{"target":3,"unit":"xícaras","increment":1,"mode":"AT_MOST"}}""", "atMost"));

void seed() throws Exception {
    var today = LocalDate.now(ZONE);
    var puts = new ArrayList<Callable<Void>>();
    for (int copy = 1; copy <= 3; copy++) {
        for (int k = 0; k < TEMPLATES.size(); k++) {
            var t = TEMPLATES.get(k);
            var created = ids(ok(call("POST", "/api/habits", t.json().formatted(copy), null)));
            var habit = created.getFirst();
            var steps = created.subList(1, created.size());
            // Semente pela posição do hábito, não pelo id (que é aleatório): toda execução gera os mesmos dias.
            var rnd = new Random(copy * 100L + k);
            for (int back = DAYS - 1; back >= 0; back--) {
                var day = today.minusDays(back);
                var body = entryFor(t.kind(), steps, rnd);
                if (body == null) continue;
                puts.add(() -> { ok(call("PUT", "/api/habits/" + habit + "/entries/" + day, body, null)); return null; });
            }
        }
    }
    try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
        var limit = new Semaphore(32);
        var futures = puts.stream().map(p -> pool.submit(() -> {
            limit.acquire();
            try { return p.call(); } finally { limit.release(); }
        })).toList();
        for (var f : futures) f.get();
    }
    IO.println("seed: %d hábitos, %d dias registrados".formatted(TEMPLATES.size() * 3, puts.size()));
}

/** O corpo do PUT de um dia, ou null para deixar o dia vazio. */
String entryFor(String kind, List<String> steps, Random rnd) {
    var r = rnd.nextInt(100);
    return switch (kind) {
        case "water" -> r < 15 ? null : "{\"value\":%d,\"steps\":[]}".formatted(250 * (2 + rnd.nextInt(8)));
        case "yes" -> r < 25 ? null : "{\"value\":1,\"steps\":[]}";
        case "relapse" -> r < 93 ? null : "{\"value\":1,\"steps\":[]}";
        case "atMost" -> r < 10 ? null : "{\"value\":%d,\"steps\":[]}".formatted(rnd.nextInt(6));
        case "steps" -> r < 20 ? null : "{\"value\":0,\"steps\":[\"%s\",\"%s\"]}".formatted(steps.get(0), steps.get(1 + rnd.nextInt(2)));
        default -> throw new IllegalArgumentException(kind);
    };
}

// ---------- Fase 2: carga ----------

void load(int total, int concurrency) throws Exception {
    var today = LocalDate.now(ZONE);
    // A lista traz também os ids dos passos de checklist; só ficam os que abrem como hábito.
    var habitIds = new ArrayList<String>();
    for (var id : ids(ok(call("GET", "/api/habits", null, null))))
        if (call("GET", "/api/habits/" + id, null, null).statusCode() == 200) habitIds.add(id);
    var waterIds = new ArrayList<String>();
    for (var id : habitIds) if (ok(call("GET", "/api/habits/" + id, null, null)).contains("\"unit\":\"ml\"")) waterIds.add(id);

    var next = new AtomicInteger();
    var errors = new AtomicInteger();
    var latencies = new long[total];
    var from = today.minusDays(DAYS - 1);
    long start = System.nanoTime();
    try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
        for (int w = 0; w < concurrency; w++) {
            var rnd = new Random(w);
            pool.submit(() -> {
                int i;
                while ((i = next.getAndIncrement()) < total) {
                    var habit = habitIds.get(rnd.nextInt(habitIds.size()));
                    var r = rnd.nextInt(100);
                    long t0 = System.nanoTime();
                    try {
                        // Mistura: 40% Hoje, 25% histórico de um ano, 20% estatísticas, 10% lista, 5% botão "+".
                        HttpResponse<String> res;
                        if (r < 40) res = call("GET", "/api/today", null, null);
                        else if (r < 65) res = call("GET", "/api/habits/%s/history?from=%s&to=%s".formatted(habit, from, today), null, null);
                        else if (r < 85) res = call("GET", "/api/habits/%s/stats".formatted(habit), null, null);
                        else if (r < 95) res = call("GET", "/api/habits", null, null);
                        else res = call("POST", "/api/habits/%s/entries/%s/increment".formatted(
                                waterIds.get(rnd.nextInt(waterIds.size())), today), null, UUID.randomUUID().toString());
                        if (res.statusCode() >= 300) errors.incrementAndGet();
                    } catch (Exception e) {
                        errors.incrementAndGet();
                    }
                    latencies[i] = System.nanoTime() - t0;
                }
                return null;
            });
        }
    }
    double seconds = (System.nanoTime() - start) / 1e9;
    Arrays.sort(latencies);
    IO.println("requests=%d seconds=%.2f rps=%.1f p50ms=%.2f p99ms=%.2f errors=%d".formatted(
            total, seconds, total / seconds, latencies[total / 2] / 1e6, latencies[(int) (total * 0.99)] / 1e6, errors.get()));
}
