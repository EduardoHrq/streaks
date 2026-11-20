"""Lê results/raw e escreve um resumo em Markdown comparando compact headers off e on."""
import re
import statistics
import sys
from pathlib import Path

raw = Path(sys.argv[1])

runs = []
for line in (raw / "results.txt").read_text().splitlines():
    runs.append(dict(kv.split("=", 1) for kv in line.split()))


def median(mode, key, scale=1.0):
    return statistics.median(float(r[key]) * scale for r in runs if r["mode"] == mode)


rows = [
    ("Subida (s)", "startup", 1, "menor"),
    ("Vazão (req/s)", "rps", 1, "maior"),
    ("Latência p50 (ms)", "p50ms", 1, "menor"),
    ("Latência p99 (ms)", "p99ms", 1, "menor"),
    ("Memória alocada na medição (MB)", "alloc_bytes", 1 / 2**20, "menor"),
    ("Pausas de GC na medição", "gc_pauses", 1, "menor"),
    ("Tempo total de pausa (ms)", "gc_pause_s", 1000, "menor"),
    ("Heap vivo após GC completo (MB)", "live_bytes", 1 / 2**20, "menor"),
    ("RSS do processo (MB)", "rss_kb", 1 / 1024, "menor"),
]

rounds = len([r for r in runs if r["mode"] == "off"])
errors = sum(int(r["errors"]) for r in runs)
out = [
    "# Compact object headers: resultado",
    "",
    f"Mediana de {rounds} rodada(s) por modo. Requisições com erro em todas as execuções: {errors}.",
    "",
    "| Medida | off | on | diferença |",
    "|---|---:|---:|---:|",
]
for label, key, scale, better in rows:
    off, on = median("off", key, scale), median("on", key, scale)
    delta = (on - off) / off * 100 if off else 0.0
    out.append(f"| {label} ({better} é melhor) | {off:,.2f} | {on:,.2f} | {delta:+.1f}% |")

# Tamanho de cada instância, lido do histograma de classes (só objetos, não arrays).
ROW = re.compile(r"^\s*\d+:\s+(\d+)\s+(\d+)\s+(\S+)")


def histogram(path):
    classes = {}
    for line in path.read_text().splitlines():
        m = ROW.match(line)
        if m and not m.group(3).startswith("["):
            classes[m.group(3)] = (int(m.group(1)), int(m.group(2)))
    return classes


off_h, on_h = histogram(raw / "off-1-histo.txt"), histogram(raw / "on-1-histo.txt")
common = sorted((c for c in off_h if c in on_h), key=lambda c: -off_h[c][1])[:15]
out += [
    "",
    "## Bytes por instância (rodada 1, heap vivo)",
    "",
    "| Classe | off | on | bytes vivos off → on |",
    "|---|---:|---:|---:|",
]
for c in common:
    (n0, b0), (n1, b1) = off_h[c], on_h[c]
    out.append(f"| `{c}` | {b0 // n0} | {b1 // n1} | {b0 / 1024:,.0f} KB → {b1 / 1024:,.0f} KB |")

print("\n".join(out))
