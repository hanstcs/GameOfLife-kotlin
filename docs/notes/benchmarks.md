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

All per-tick times in ms. p99 is the JMH sample p0.99 over all samples of both forks.

| engine | mean ms | p50 | p99 | max |
|---|---|---|---|---|
| seq | 7.801 | 7.774 | 8.176 | 14.139 |
| par1 | 7.720 | 7.700 | 8.061 | 8.421 |
| par2 | 3.209 | 3.052 | 3.777 | 65.864 |
| par4 | 1.528 | 1.522 | 1.640 | 4.719 |
| par10 | 1.122 | 1.104 | 1.290 | 2.978 |
| par20 | 0.971 | 0.968 | 1.026 | 4.260 |
| par40 | 0.841 | 0.818 | 1.112 | 7.283 |

## Findings

- Perf target (2000x2000 tick <= 8 ms at p99): met. Best p99 is `par20` at 1.026 ms (`par40` 1.112 ms, `par10` 1.290 ms). `seq` alone sits at 8.18 ms p99, just over the target.
- Best average at 2000x2000: `par40` (4C) at 0.942 ms (0.841 ms mean in the sample run), so the sub-millisecond stretch goal is met on average, not at p99. Gains flatten past 2C (`par20` 1.118 ms vs `par40` 0.942 ms, within overlapping error bars).
- Crossover: at 128x128 (16,384 cells) every `par*` with N >= 2 is slower than `seq`; at 512x512 (262,144 cells) every `par*` with N >= 2 is faster (`par2` 0.216 ms vs 0.382 ms). `par1` never beats `seq`; it only tracks it. The matrix has no size between, so the crossover is bracketed in (16,384, 262,144] cells. Rounded up to the first measured size where parallel wins: 512 * 512 = 262,144 cells.
- Parallel speedup at 2000x2000 with 4C bands is about 8.3x over `seq`, on 10 cores (8P + 2E).

## Defaults chosen

- `parallelThreshold = 512 * 512` (was 256 * 256, which was never measured).
- `bands = 4 * Runtime.getRuntime().availableProcessors()` (unchanged: 4C was already the best average at 2000x2000 and scales with the core count).

## Command

```
./gradlew :benchmark:mainBenchmark :benchmark:mainP99Benchmark --console=plain
```

Reports land in `benchmark/build/reports/benchmarks/{main,p99}/` (not committed).
