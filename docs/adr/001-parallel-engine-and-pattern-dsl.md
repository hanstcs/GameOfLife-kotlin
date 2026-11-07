# ADR 001: High-performance parallel engine and pattern DSL

Status: PROPOSED

Moves to ACCEPTED once the manual acceptance checklist in README.md passes; every other criterion is met.

Date: 2026-11-07. The original ADR 001 text is not in the repo, so this record is written from the spec's "Verdict on ADR 001" and the implemented design. The interactive `gol run` criterion is still pending manual verification (see the acceptance table).

## Context

The project needs a Game of Life engine that sustains at least 60 ticks/s on a 2000x2000 board (about 4 million cells), plus a pattern DSL, RLE import/export and a terminal front end. The original ADR proposed a single parallel engine. Review found six specifics that break on the JVM or cannot be tested (listed under Deviations). The biggest risk is not speed but a fast engine that is quietly wrong at band edges and wrap edges, so a naive oracle engine is mandatory.

## Decision

- Three Gradle modules: `:engine` (pure Kotlin/JVM, depends only on `kotlinx-coroutines-core`), `:cli` (Clikt and Mordant), `:benchmark` (kotlinx-benchmark / JMH). See `settings.gradle.kts`.
- Storage: `Grid` holds a `ByteArray` of 0/1 cells with a one-cell ghost border and a double buffer (`engine/src/main/kotlin/gol/model/Grid.kt`). The default boundary is torus; the border is refreshed once per tick. The rule is a lookup table on `Rule`, and the grid carries its rule.
- Kernel: branch-free sum of 8 neighbour bytes over raw `Int` indices, no `Point`, lambdas or allocation in the loop (`engine/src/main/kotlin/gol/engine/Kernel.kt`).
- Engines: `NaiveEngine` (oracle, evaluates the birth/survive sets directly), `SequentialEngine`, and `ParallelEngine`, which splits rows into bands run on `Dispatchers.Default` (`engine/src/main/kotlin/gol/engine/`). Default `bands = 4 * cores` and `parallelThreshold = 512 * 512`, both chosen from the benchmark matrix.
- Streams: `generations()` returns a `Flow<BoardView>` over the double buffer; a view is valid until the collector returns. `generationsBlocking()` returns a `Sequence` for the sequential engine and tests (`engine/src/main/kotlin/gol/stream/Generations.kt`).
- RLE comes before the DSL: parser with positioned errors and a writer (`engine/src/main/kotlin/gol/rle/`). Built-in patterns are RLE strings parsed once (`engine/src/main/kotlin/gol/dsl/Patterns.kt`).
- DSL: `board(width, height, boundary) { rule(); pattern(x, y) { ... }; rle(); random() }` with `@LifeDsl` scoping (`engine/src/main/kotlin/gol/dsl/`). Placement that runs off a DEAD board throws, naming the pattern and position.
- Terminal front end: `gol run` and `gol bench` (`cli/src/main/kotlin/gol/cli/`). Tick rate and render rate are independent; the renderer is a zoomable viewport capped at 30 FPS.

## Measured numbers

Reference machine: Apple M1 Pro (8P + 2E cores), 32 GB, JDK 21. Details and methodology in `docs/notes/benchmarks.md`.

| Measure | Result |
|---|---|
| 2000x2000 average tick, `SequentialEngine` | 7.824 ms (Task 9 matrix) |
| 2000x2000 average tick, best parallel (4C = 40 bands) | 0.942 ms (Task 9 matrix) |
| 2000x2000 p99, final run 2026-11-07 | seq 8.177 ms, par10 1.380 ms, par20 1.260 ms, par40 1.535 ms (best par20) |
| Headless rate in the JFR run (default 40 bands) | 1127 ticks/s over 62 s (0.887 ms/tick) |
| JFR run, 63 s, 2000x2000 parallel, G1 | 4 young GCs, longest pause 1.84 ms (a second run: 2.47 ms) |
| JFR run, 63 s, generational ZGC (the `gol` default) | 1 GC, longest pause 0.0159 ms, 1128 ticks/s (no throughput cost) |
| JFR allocation (G1) | about 113 MB over 70,000 ticks (about 1.6 KB per tick), spread evenly over 10 workers; main thread 20.6 MB including setup. The ZGC per-thread total is not comparable (see `docs/notes/benchmarks.md`) |
| Non-interactive smoke run | `gol run --width 200 --height 120 --preset gosper-gun --generations 300 </dev/null` exit code 0, status line `60/60 ticks/s` |

G1 misses the 1 ms GC-pause bound; generational ZGC meets it by a wide margin.

## Deviations from the ADR and plan

The spec's six fixes to the ADR:

1. `Point` packs with `(x.toLong() shl 32) or (y.toLong() and 0xFFFF_FFFFL)` (Int `shl 32` is a no-op); round-trip test on negative coordinates. `Point` stays out of the kernel.
2. `ByteArray` of 0/1 with a ghost border instead of `BooleanArray`; torus by default, border copied once per tick.
3. `Flow<BoardView>` over a double buffer instead of `Sequence<Board>` with a suspending step; `Sequence` only for the sequential engine and tests.
4. "Zero allocation" redefined as zero per cell and at most O(bands) per tick, enforced by an allocation test (sequential) and a JFR profile (parallel).
5. The 60 FPS claim is split: the engine sustains at least 60 ticks/s at 2000x2000 headless, and the renderer draws a zoomable viewport capped at 30 FPS.
6. The 12-hour schedule gains a testing phase: oracle engine and property tests first, RLE before the DSL, last hour for verification.

The plan's "Changes from the spec" table (`docs/plans/2026-11-07-gol-engine-kotlin.md`):

1. Oracle tests construct `ParallelEngine(bands = b, parallelThreshold = 0)` so band splitting is really exercised.
2. `Grid` carries `var rule: Rule`; engines take no rule.
3. `Grid.get`/`set` require in-range coordinates.
4. Default `bands = 4 * cores` instead of one per core, so work stealing balances the E-cores.
5. `NaiveEngine` evaluates the birth/survive sets, never the lookup table.
6. `Rule.parse` is case-insensitive and rejects a `:` suffix with a message naming it.
7. Tick rate clamped to 1..240.
8. Reference machine is this M1 Pro.
9. Task 1 bootstraps the build around the existing wrapper.

Implementation rulings that changed behaviour or tests (`.superpowers/` progress log, not in the repo):

- G1: every `@Test` has a block body returning Unit, because JUnit 5 silently skips non-void tests.
- R2: `tooWideReportsPosition` asserts column 1, following the plan's rule that errors point at the start of the offending token (the count).
- R7: `overviewOrReduces` checks board cell (1999,1999) under the block formula and that the last column is non-blank, not "last char".
- R12: JMH matrix runs in AverageTime mode; a separate SampleTime `p99` configuration at size 2000 supplies p99.
- R14: only live cells outside the header box are RLE errors; stray `$` and `b` runs past it are tolerated.
- R15: `PatternBuilder` keeps raw relative coordinates, so `pattern(3, 4) { cell(1, 1) }` lands at (4, 5); `include(p, dx, dy)` adds the normalised cells at an offset.
- R16: Faster/Slower step by `max(1, tps / 4)` within the clamp; presets are placed centred; default random fill 0.25 only when no pattern or preset is given.
- R17: the JFR run uses 70,000 ticks (about 62 s) rather than the plan's literal 3600 ticks, to honour the spec's 60-second run.
- R18: the final JMH run re-ran only the `p99` configuration, since the benchmark sets bands and threshold explicitly.
- R19: the GC-pause criterion failed under G1 (1.84 ms), so `gol` runs on generational ZGC via `applicationDefaultJvmArgs` in `cli/build.gradle.kts`; no engine code changed.
- Task 15 polling input: raw mode with `readKeyOrNull(100 ms)` polling instead of the spec's key-event flow, for guaranteed cancellable shutdown and terminal restore (up to 100 ms shutdown latency).

## Acceptance criteria

| Criterion | Status | Evidence |
|---|---|---|
| `ParallelEngine` matches `NaiveEngine` across the property-test matrix | met | `OracleTest.parallelMatchesNaive` (bands 1, 2, 3, 7, C, 4C; threshold 0) in `engine/src/test/kotlin/gol/engine/OracleTest.kt` |
| 2000x2000 tick at most 8 ms at p99 | met | final p99 for every engine with 2+ bands is 1.26 to 4.19 ms (par20 1.260 ms); met by the default parallel engine (2+ bands); seq and par1 are 8.18 / 8.14 ms; `docs/notes/benchmarks.md` |
| Sub-millisecond on 8+ cores (stretch) | met on average only | par40 average 0.942 ms (matrix), 0.887 ms/tick in the JFR run; p99 is 1.26 to 1.54 ms |
| Sequential kernel allocates under 1 KB per tick after warm-up | met | `AllocationTest.sequentialAllocatesUnder1KbPerTick` in `engine/src/test/kotlin/gol/engine/AllocationTest.kt` |
| No GC pause longer than 1 ms in the 60-second JFR run | met | with `-XX:+UseZGC -XX:+ZGenerational` set in `cli/build.gradle.kts`: longest pause 0.0159 ms (G1 was 1.84 ms); `docs/notes/benchmarks.md` |
| All six built-in patterns round-trip through the RLE writer and parser | met | `DslTest.builtInsRoundTrip`, `DslTest.builtInSizes` in `engine/src/test/kotlin/gol/dsl/DslTest.kt` |
| `gol run` holds 60 ticks/s at 2000x2000 with 30 FPS rendering in a 200x60 terminal, and Ctrl+C restores the terminal | pending manual verification | headless engine rate is 1127 ticks/s (about 19x the target) and the non-interactive smoke run exits 0 with a `60/60 ticks/s` status line; the interactive checklist is in `README.md` |
| ADR 001 moves to ACCEPTED with measured numbers and deviations | pending manual verification | measured numbers and deviations are recorded here; the status stays PROPOSED until the interactive row passes |

The only open item is the interactive row, which needs a TTY that the implementing agent did not have; it is not waived.
