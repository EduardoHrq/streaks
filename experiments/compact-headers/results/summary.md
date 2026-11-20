# Compact object headers: resultado

Mediana de 3 rodada(s) por modo. Requisições com erro em todas as execuções: 0.

| Medida | off | on | diferença |
|---|---:|---:|---:|
| Subida (s) (menor é melhor) | 1.90 | 1.78 | -6.2% |
| Vazão (req/s) (maior é melhor) | 488.50 | 474.10 | -2.9% |
| Latência p50 (ms) (menor é melhor) | 54.07 | 56.37 | +4.3% |
| Latência p99 (ms) (menor é melhor) | 225.45 | 218.47 | -3.1% |
| Memória alocada na medição (MB) (menor é melhor) | 75,083.00 | 64,368.00 | -14.3% |
| Pausas de GC na medição (menor é melhor) | 249.00 | 213.00 | -14.5% |
| Tempo total de pausa (ms) (menor é melhor) | 826.00 | 705.00 | -14.6% |
| Heap vivo após GC completo (MB) (menor é melhor) | 26.58 | 24.63 | -7.3% |
| RSS do processo (MB) (menor é melhor) | 511.62 | 507.88 | -0.7% |

## Bytes por instância (rodada 1, heap vivo)

| Classe | off | on | bytes vivos off → on |
|---|---:|---:|---:|
| `java.lang.String` | 24 | 24 | 1,595 KB → 1,591 KB |
| `java.lang.Class` | 126 | 118 | 1,546 KB → 1,448 KB |
| `java.util.ArrayList` | 24 | 24 | 1,121 KB → 1,089 KB |
| `kotlin.reflect.jvm.internal.impl.metadata.ProtoBuf$Type` | 96 | 88 | 959 KB → 879 KB |
| `java.util.HashMap$Node` | 32 | 24 | 685 KB → 514 KB |
| `kotlin.reflect.jvm.internal.impl.protobuf.SmallSortedMap$1` | 40 | 40 | 593 KB → 593 KB |
| `java.util.concurrent.ConcurrentHashMap$Node` | 32 | 24 | 532 KB → 399 KB |
| `kotlin.reflect.jvm.internal.impl.protobuf.FieldSet` | 24 | 16 | 356 KB → 237 KB |
| `java.lang.reflect.Method` | 88 | 88 | 292 KB → 295 KB |
| `kotlin.reflect.jvm.internal.impl.metadata.ProtoBuf$Type$Argument` | 48 | 40 | 234 KB → 195 KB |
| `kotlin.reflect.jvm.internal.impl.metadata.ProtoBuf$Function` | 112 | 112 | 218 KB → 218 KB |
| `java.util.Collections$UnmodifiableRandomAccessList` | 24 | 16 | 209 KB → 139 KB |
| `io.netty.buffer.PoolSubpage` | 72 | 72 | 200 KB → 200 KB |
| `java.util.LinkedHashMap` | 64 | 56 | 200 KB → 170 KB |
| `java.lang.invoke.MemberName` | 48 | 40 | 170 KB → 142 KB |
