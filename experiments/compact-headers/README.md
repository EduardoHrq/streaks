# Experimento: compact object headers (JDK 25)

O backend roda na JVM duas vezes, com e sem `-XX:+UseCompactObjectHeaders`, sob a mesma carga.
O experimento compara memória, GC e latência entre os dois modos.

## O que muda na JVM

Na HotSpot 64 bits, todo objeto começa com um cabeçalho:

| | Sem compact headers | Com compact headers (JEP 519) |
|---|---|---|
| Cabeçalho | 12 bytes: mark word (8) + ponteiro de classe comprimido (4) | 8 bytes: o ponteiro de classe (22 bits) vai para dentro da mark word |
| `new Object()` | 16 bytes (12 alinhados a 8) | 8 bytes |
| Objeto com um `int` | 16 bytes | 16 bytes (8 + 4 = 12, alinhado a 16) |
| Objeto com dois `int` | 24 bytes | 16 bytes |

Os objetos são alinhados a 8 bytes. Por isso o ganho varia por classe: algumas perdem 8 bytes e outras ficam iguais.

- **JDK 24:** experimental (JEP 450), exigia `-XX:+UnlockExperimentalVMOptions`.
- **JDK 25:** recurso de produto. Basta `-XX:+UseCompactObjectHeaders`, mas ainda vem desligado por padrão.
- **Bytecode:** não precisa ser 25. É uma opção da JVM na hora de rodar.
- **Imagem nativa:** não se aplica. O executável do Mandrel não tem HotSpot e usa o layout de objetos do próprio Native Image.

## Como rodar

Requisitos: JDK 25 no `PATH`, Docker rodando, porta 18080 e 55432 livres.

```bash
experiments/compact-headers/run.sh
```

Variáveis opcionais: `ROUNDS=2 WARMUP=5000 REQUESTS=30000 CONCURRENCY=32 HEAP=512m`.

Cada execução (por modo e rodada):

1. Zera o banco num Postgres descartável (`streaks-lab-pg`, dados em memória).
2. Sobe o jar do Quarkus com `-Xms512m -Xmx512m -XX:+UseG1GC` e a opção ligada ou desligada. Confere com `jcmd VM.flags` que a JVM aceitou a opção.
3. Cria a mesma massa de dados: 24 hábitos de 8 tipos, com um ano de registros.
4. Aquece com 5.000 requisições e força um GC.
5. Mede 30.000 requisições com 32 clientes simultâneos. A mistura é 40% Hoje, 25% histórico de um ano, 20% estatísticas, 10% lista e 5% botão "+".
6. Coleta:
   - pelo `/q/metrics`: bytes alocados, número e tempo das pausas de GC;
   - pelo `jcmd GC.class_histogram`: o heap vivo, que força um GC completo;
   - pelo `ps`: a memória residente (RSS).

As rodadas alternam a ordem (off/on, depois on/off) para o aquecimento da máquina não favorecer um lado.
O resumo sai em `results/summary.md`. Os logs, logs de GC e histogramas ficam em `results/raw/` e não vão para o git.

## Resultado (2026-11-19, Mac M2, 3 rodadas por modo)

A tabela completa está em [`results/summary.md`](results/summary.md).

| Medida | off | on | diferença |
|---|---:|---:|---:|
| Memória alocada em 30 mil requisições | 75,1 GB | 64,4 GB | **−14%** |
| Pausas de GC | 249 | 213 | **−14%** |
| Tempo total de pausa | 826 ms | 705 ms | −15% |
| Heap vivo após GC completo | 26,6 MB | 24,6 MB | −7% |
| RSS do processo | 512 MB | 508 MB | ~0 |
| Vazão e latência | | | dentro do ruído |

**O que ficou claro**
- **Alocação e GC caíram 14%, de forma estável.** O modo `on` alocou 67,4 a 67,5 GB nas três rodadas. O `off` alocou de 74,5 a 78,8 GB. Com menos bytes por requisição, a geração jovem enche mais devagar e o G1 coleta menos vezes.
- **O heap vivo caiu 7%.** É menos que a alocação, porque o heap vivo tem mais arrays (`byte[]` das strings, `Object[]`), e arrays grandes quase não sentem 4 bytes a menos.
- **O ganho depende da classe.**

  | Classe | Conta sem compact headers | Conta com compact headers |
  |---|---|---|
  | `HashMap$Node` (int + 3 referências = 16 bytes de campos) | 12 + 16 = 28, alinhado a 32 | 8 + 16 = 24 |
  | `String` | 12 + 10 = 22, alinhado a 24 | 8 + 10 = 18, alinhado a 24 |

  `String` não muda: o alinhamento de 8 bytes engole os 4 economizados.

**O que não deu para afirmar**
- **RSS:** com `-Xms512m` a JVM reserva e toca o heap inteiro, então a memória do processo quase não muda. Para ver isso no RSS, rode com `HEAP=256m`, ou sem `-Xms`, e um heap que cresce sob demanda.
- **Vazão e latência:** a vazão variou de 404 a 704 req/s entre rodadas, só pela carga da máquina. A diferença entre os modos (±3%) é menor que esse ruído. Comparando dentro de cada rodada, o `on` ganhou em duas (+9% e +2%) e perdeu em uma (−3%).
- **Subida:** o `on` subiu mais rápido nas três rodadas (1,3 a 1,9 s contra 1,5 a 2,2 s). Três amostras são poucas para atribuir isso aos cabeçalhos.

**Achados de passagem**
- Cada requisição aloca uns 2,5 MB. O domínio recalcula histórico, sequência e força a cada leitura, com muitos `LocalDate` e `BigDecimal`. É por isso que os cabeçalhos menores pesam tanto aqui.
- No heap vivo aparecem uns 2 MB de metadados do `kotlin-reflect` (`ProtoBuf$Type` e outros), carregados pelo `jackson-module-kotlin`.

## Arquivos

- `run.sh`: orquestra tudo.
- `LoadGen.java`: cria os dados e gera a carga. Roda direto do código-fonte (`java LoadGen.java ...`) e usa recursos do JDK 25:
  - arquivo-fonte compacto com `void main()` (JEP 512);
  - `import module java.net.http` (JEP 511);
  - `IO.println`;
  - threads virtuais.
- `compare.py`: lê `results/raw` e monta a tabela.

## Como ler o resultado

- **Bytes por instância:** é o efeito direto da JEP. Classes pequenas e muito numerosas (nós de `HashMap`, `LocalDate`, `BigDecimal`, objetos do Jackson) são onde aparece a diferença.
- **Heap vivo e memória alocada:** é a soma desse efeito no app inteiro. Menos bytes alocados por requisição significa menos coletas jovens.
- **Latência e vazão:** num app pequeno, preso no banco e na rede, a diferença tende a ficar dentro do ruído. Isso também é um resultado.
- **RSS:** inclui código, metaspace, threads e o heap que a JVM já reservou. Por isso muda menos que o heap vivo.
