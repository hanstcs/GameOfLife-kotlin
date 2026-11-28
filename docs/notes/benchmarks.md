# Step benchmark matrix

Date: 2026-11-07. Machine: Apple M1 Pro (8 performance + 2 efficiency cores, C = 10), 32 GB RAM. JDK 21.0.10.
Source: `benchmark/src/main/kotlin/gol/bench/StepBenchmark.kt`, config in `benchmark/build.gradle.kts`.

## Method

- JMH via kotlinx-benchmark 0.5.0: 5 warmups, 10 measurement iterations of 1 s, 2 forks.
- `seq` is `SequentialEngine.stepBlocking`; `parN` is `ParallelEngine(bands = N, parallelThreshold = 0)` (always parallel), called as `runBlocking { engine.step(grid) }`. The `runBlocking` overhead is included in every `par*` number.
- Board: `kotlin.random.Random(42)`, 25% density, built through the public `Grid` API in `@Setup`.
- The grid mutates in place, so the board evolves during a trial and its density drifts down. The kernel is branch-free, so cost per cell does not depend on density.
- Bands: `par10` = C, `par20` = 2C, `par40` = 4C.

## Average time per tick (ms, ± 99.9% CI)

| size | seq | par1 | par2 | par4 | par10 | par20 | par40 |
|---|---|---|---|---|---|---|---|
| 128x128 | 0.025 ± 0.000 | 0.025 ± 0.000 | 0.031 ± 0.002 | 0.036 ± 0.001 | 0.051 ± 0.003 | 0.068 ± 0.006 | 0.094 ± 0.011 |
| 512x512 | 0.382 ± 0.005 | 0.388 ± 0.007 | 0.216 ± 0.003 | 0.144 ± 0.002 | 0.130 ± 0.011 | 0.119 ± 0.007 | 0.124 ± 0.011 |
| 1000x1000 | 1.607 ± 0.124 | 1.718 ± 0.017 | 0.735 ± 0.005 | 0.416 ± 0.028 | 0.344 ± 0.034 | 0.321 ± 0.052 | 0.279 ± 0.028 |
| 2000x2000 | 7.824 ± 0.112 | 7.700 ± 0.129 | 3.347 ± 0.227 | 1.585 ± 0.129 | 1.214 ± 0.064 | 1.118 ± 0.107 | 0.942 ± 0.140 |
| 4000x4000 | 27.431 ± 0.501 | 27.114 ± 0.107 | 15.741 ± 0.050 | 6.752 ± 0.485 | 5.057 ± 0.660 | 4.265 ± 0.454 | 3.681 ± 0.403 |
## Average time per cell (ns/cell)

| size | seq | par1 | par2 | par4 | par10 | par20 | par40 |
|---|---|---|---|---|---|---|---|
| 128x128 | 1.513 | 1.547 | 1.891 | 2.219 | 3.102 | 4.125 | 5.719 |
| 512x512 | 1.458 | 1.478 | 0.823 | 0.550 | 0.495 | 0.454 | 0.473 |
| 1000x1000 | 1.607 | 1.718 | 0.735 | 0.416 | 0.344 | 0.321 | 0.279 |
| 2000x2000 | 1.956 | 1.925 | 0.837 | 0.396 | 0.304 | 0.279 | 0.235 |
| 4000x4000 | 1.714 | 1.695 | 0.984 | 0.422 | 0.316 | 0.267 | 0.230 |
## 2000x2000 tail latency (SampleTime, `p99` configuration)

Final run, 2026-11-07 (Task 16, re-run of the `p99` configuration only; the matrix above is from Task 9). All per-tick times in ms. p99 is the JMH sample p0.99 over all samples of both forks.

| engine | mean ms | p50 | p99 | max |
|---|---|---|---|---|
| seq | 7.770 | 7.750 | 8.177 | 8.536 |
| par1 | 7.719 | 7.700 | 8.143 | 8.454 |
| par2 | 3.519 | 3.490 | 4.194 | 5.169 |
| par4 | 1.525 | 1.507 | 1.870 | 3.965 |
| par10 | 1.170 | 1.169 | 1.380 | 9.028 |
| par20 | 0.955 | 0.952 | 1.260 | 2.400 |
| par40 | 0.872 | 0.828 | 1.535 | 3.355 |

The Task 9 run of the same configuration gave par20 p99 1.026 ms and par40 1.112 ms; run-to-run spread at p99 is a few tenths of a millisecond.

## JFR run (60 s, parallel engine, 2000x2000)

Date 2026-11-07. Command: `JAVA_OPTS="-XX:StartFlightRecording=duration=75s,filename=build/gol.jfr" cli/build/install/gol/bin/gol bench --size 2000 --ticks 70000 --engine parallel` (default bands = 4C = 40). Measured first with `--ticks 1000`: 984 ticks/s, so 70,000 ticks was chosen to last over 60 s. Result: 70,000 ticks in 62.096 s, 1127.3 ticks/s, 0.887 ms/tick. Recording duration 63 s. The `.jfr` file is `build/gol.jfr` (not committed).

GC (`jfr print --events jdk.GarbageCollection`): 4 collections, all `G1New` (young).

| # | start (local) | longest pause |
|---|---|---|
| 1 | 21:05:35.965 | 1.45 ms |
| 2 | 21:05:38.313 | 1.50 ms |
| 3 | 21:06:00.153 | 1.64 ms |
| 4 | 21:06:21.066 | 1.84 ms |

Max GC pause 1.84 ms. **With G1 the bound (no pause above 1 ms) is not met**: all 4 young collections paused for 1.45 to 1.84 ms. A second G1 run (identical command, before the ZGC change) gave 4 young GCs at 1.58, 1.63, 1.69 and 2.47 ms, 1101.7 ticks/s, so the miss is repeatable.

Allocation by thread (`jdk.ThreadAllocationStatistics`, last sample, total allocated over the process life):

| thread | allocated |
|---|---|
| main | 20.6 MB (includes building the two 2000x2000 buffers and the random fill) |
| DefaultDispatcher-worker-1 to -10 | 9.1 to 9.3 MB each (about 92 MB in total) |
| JFR Periodic Tasks | 0.04 MB |
| total | about 113 MB over 70,000 ticks, about 1.6 KB per tick |

Allocation is spread evenly over the ten workers (the coroutine fan-out: O(bands) small objects per tick, no per-cell allocation), consistent with the spec's redefined "zero per cell, O(bands) per tick".

### Generational ZGC (R19)

`cli/build.gradle.kts` now sets `applicationDefaultJvmArgs = listOf("-XX:+UseZGC", "-XX:+ZGenerational", "-XX:+IgnoreUnrecognizedVMOptions")`; the start script carries them as `DEFAULT_JVM_OPTS` alongside the `JAVA_OPTS` JFR flag. Same command as the G1 run: 70,000 ticks in 62.054 s, 1128.0 ticks/s, 0.886 ms/tick, recording 63 s.

- GC: 1 collection (`ZGC Major`), longest pause 0.0159 ms. The `jdk.GCPhasePause` events (5) are 0.008 to 0.016 ms. **Criterion met** (bound 1 ms; margin about 60x).
- Allocation by thread: main 26.7 MB, each of 10 workers 8 to 13.7 MB, total about 163 MB (JFR's per-thread counter is TLAB-granular under ZGC, so this is not directly comparable with the G1 total of about 113 MB; allocation is still O(bands) per tick with none per cell).
- Throughput: 1128.0 ticks/s against 1127.3 (G1 run 1) and 1101.7 (G1 run 2); no measurable cost.

| collector | ticks/s | GCs | max pause |
|---|---|---|---|
| G1 (run 1) | 1127.3 | 4 | 1.84 ms |
| G1 (run 2) | 1101.7 | 4 | 2.47 ms |
| generational ZGC | 1128.0 | 1 | 0.016 ms |

The JMH p99 figures above were measured under the JMH fork's default collector, not ZGC.

## Findings

- Perf target (2000x2000 tick <= 8 ms at p99): met by every engine with 2 or more bands. In the final run the best p99 is `par20` at 1.260 ms (`par10` 1.380 ms, `par40` 1.535 ms); in the Task 9 run it was `par20` at 1.026 ms. `seq` and `par1` sit at 8.18 and 8.14 ms p99, just over the target, which is why the default engine is parallel.
- Best average at 2000x2000: `par40` (4C) at 0.942 ms (0.872 ms in the table above; 0.841 ms was the mean in the Task 9 sample run), so the sub-millisecond stretch goal is met on average, not at p99. Gains flatten past 2C (`par20` 1.118 ms vs `par40` 0.942 ms, within overlapping error bars).
- Crossover: at 128x128 (16,384 cells) every `par*` with N >= 2 is slower than `seq`; at 512x512 (262,144 cells) every `par*` with N >= 2 is faster (`par2` 0.216 ms vs 0.382 ms). `par1` never beats `seq`; it only tracks it. The matrix has no size between, so the crossover is bracketed in (16,384, 262,144] cells. Rounded up to the first measured size where parallel wins: 512 * 512 = 262,144 cells.
- Parallel speedup at 2000x2000 with 4C bands is about 8.3x over `seq`, on 10 cores (8P + 2E).

## Defaults chosen

- `parallelThreshold = 512 * 512` (was 256 * 256, which was never measured).
- `bands = 4 * Runtime.getRuntime().availableProcessors()` (unchanged: 4C was already the best average at 2000x2000 and scales with the core count).

## Command

```
./gradlew :benchmark:mainBenchmark :benchmark:mainP99Benchmark --console=plain   # Task 9 matrix and p99
./gradlew :benchmark:mainP99Benchmark --console=plain                            # Task 16 final p99 only
```

Reports land in `benchmark/build/reports/benchmarks/{main,p99}/` (not committed).
