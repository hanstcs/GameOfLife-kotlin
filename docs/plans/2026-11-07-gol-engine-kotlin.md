# Game of Life Engine (Kotlin) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Kotlin/JVM Game of Life engine that sustains ≥ 60 ticks/s on a 2000×2000 torus, with an RLE parser/writer, a pattern DSL and a Mordant terminal front-end.

**Architecture:** Three Gradle modules. `:engine` is a pure library: a padded double-buffered `ByteArray` grid stepped by one branch-free kernel, wrapped by a naive oracle engine, a sequential engine and a coroutine row-band parallel engine. `:cli` (Clikt + Mordant) and `:benchmark` (kotlinx-benchmark/JMH) depend on it; nothing in `:engine` knows a terminal exists.

**Tech Stack:** JDK 21 toolchain, Kotlin 2.x, Gradle (wrapper) with a version catalog, kotlinx-coroutines, JUnit 5 + kotlin-test + Kotest property, Clikt, Mordant + mordant-coroutines, kotlinx-benchmark.

**Spec:** [Game of Life Engine — Kotlin Implementation Plan](https://claude.ai/artifact/LZBp3ZCPM5unNveUbDRuJa) (Claude Docs), which implements ADR 001. Where this plan and the spec disagree, this plan wins; every deviation is listed in *Changes from the spec*.

## Global Constraints

- JVM toolchain 21; current stable Kotlin 2.x; versions pinned once in `gradle/libs.versions.toml` in Task 1, never inline.
- `:engine` depends only on `kotlinx-coroutines-core`. Mordant and Clikt appear only in `:cli`.
- Public surface of `:engine`: `Point`, `BoardView`, `Grid`, `Rule`, `Boundary`, `Engine`, `NaiveEngine`, `SequentialEngine`, `ParallelEngine`, `generations()`, `generationsBlocking()`, `board { }`, `Pattern`, `Rotation`, `Axis`, `Patterns`, `Rle`, `RlePattern`, `RleParseException`. Everything else is `internal`.
- Default boundary is `Boundary.TORUS`. Default rule is B3/S23.
- No `Point`, lambdas, `Sequence`, boxing or allocation inside the kernel loop.
- Allocation: < 1 KB per tick for `SequentialEngine` after warm-up; at most O(bands) objects per tick for `ParallelEngine`.
- Performance target: a 2000×2000 tick ≤ 8 ms at p99 on the reference machine (Apple M1 Pro, 8P + 2E cores, 32 GB). Sub-millisecond is a stretch goal.
- The renderer caps at 30 FPS by default; tick rate and render rate are independent.
- Packages: `gol.model`, `gol.engine`, `gol.stream`, `gol.dsl`, `gol.rle` in `:engine`; `gol.cli` in `:cli`; `gol.bench` in `:benchmark`.
- Every commit leaves `./gradlew build` green.

## Changes from the spec

Found while reviewing the spec against the code it implies. Each is applied in the task named.

| # | Spec says | Problem | This plan does | Task |
|---|---|---|---|---|
| 1 | Oracle test runs `ParallelEngine` on boards up to 257×129 | Default `parallelThreshold` is 256×256 = 65 536 cells; 257×129 = 33 153, so every oracle case takes the sequential path and band splitting is never tested | Oracle tests construct `ParallelEngine(bands = b, parallelThreshold = 0)` | 7 |
| 2 | `board { rule("B3/S23") }`, RLE headers carry `rule =` | `Grid` has no rule; the rule lives in engine constructors, so the DSL and RLE rule have nowhere to go | `Grid` carries `var rule: Rule`; engines take no rule and read `grid.rule` | 4–7, 13 |
| 3 | `Grid.get/set` index `front[index(x, y)]` | No bounds check: `grid[-1, 0]` reads a ghost cell, `grid[width + 1, y]` writes into the next row. Silent corruption | `get`/`set` `require` in-range coordinates (they are off the hot path) | 4 |
| 4 | Bands = cores; "over-decomposition buys nothing" | The reference M1 Pro has 2 efficiency cores; with 10 equal bands the two E-core bands set the tick time | Default `bands = 4 × cores` so `Dispatchers.Default` work-stealing balances; the benchmark matrix decides the final value | 7, 9 |
| 5 | `NaiveEngine(rule)` | If the oracle uses the same lookup table as the kernel, a wrong table passes every oracle test | `NaiveEngine` evaluates `rule.birth` / `rule.survive` sets, never `rule.table` | 3, 5 |
| 6 | `Rule.parse` accepts `B3/S23` and `23/3` | RLE files in the wild write `rule = b3/s23`, and the Golly bounded-grid suffix `B3/S23:T100,100` | Case-insensitive; a `:` suffix is rejected with a message naming it | 3 |
| 7 | `+`/`-` change the tick rate | `1.seconds / 0` and negative rates break the scheduler | Tick rate clamped to `1..240` | 15 |
| 8 | Open question: which machine is the reference? | — | This machine (M1 Pro, 10 cores) | Global |
| 9 | No repo or build tool assumed | Folder is not a git repo; no Gradle installed | Task 1 runs `git init` and bootstraps the wrapper | 1 |

## Review Focus

1. **Viewport larger than the board, or panned past its edge** (a 64×64 board in a 200×60 terminal): blank cells under DEAD, wrapped cells under TORUS, never an exception. Test in Task 14.
2. **Out-of-range `Grid` access** from user code or the DSL: a clear `IllegalArgumentException`, never a write into a ghost cell or the neighbouring row. Test in Task 4.
3. **Rule strings as RLE files really write them** (`b3/s23`, `B36/S23`, `23/3`, `B3/S23:T100,100`): the first three parse; the last fails with a message naming `:T100,100`. Test in Task 3.
4. **Collecting `generations()` into a list**: every element is the same live `Grid`, so `take(5).toList()` gives five copies of the last generation. Snapshots must be explicit. Test in Task 8.
5. **Pressing `-` until the tick rate hits zero**, or `+` without limit: the rate clamps at 1 and 240 and the loop keeps running. Test in Task 15.

---

## File structure

```
settings.gradle.kts  build.gradle.kts  gradle/libs.versions.toml  gradlew  .gitignore
engine/src/main/kotlin/gol/
  model/   Point.kt  Boundary.kt  BoardView.kt  Grid.kt  Rule.kt
  engine/  Engine.kt  Kernel.kt  NaiveEngine.kt  SequentialEngine.kt  ParallelEngine.kt
  stream/  Generations.kt
  dsl/     Pattern.kt  LifeDsl.kt  BoardBuilder.kt  PatternBuilder.kt  Patterns.kt
  rle/     Rle.kt  RleParser.kt  RleWriter.kt
engine/src/test/kotlin/gol/  (mirrors main; plus testutil/Boards.kt)
cli/src/main/kotlin/gol/cli/
  Main.kt  RunCommand.kt  BenchCommand.kt  Config.kt  GameLoop.kt  LoopState.kt  KeyBindings.kt
  render/  Viewport.kt  Glyphs.kt  FrameEncoder.kt  FrameDiff.kt  TerminalRenderer.kt
cli/src/test/kotlin/gol/cli/  (LoopState, KeyBindings, render/*)
benchmark/src/main/kotlin/gol/bench/  StepBenchmark.kt
docs/notes/benchmarks.md  docs/adr/001-parallel-engine-and-pattern-dsl.md
```

---

### Task 1: Repository and build scaffold

**Files:**
- Create: `.gitignore`, `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `engine/build.gradle.kts`, `cli/build.gradle.kts`, `benchmark/build.gradle.kts`, Gradle wrapper files
- Test: `engine/src/test/kotlin/gol/SmokeTest.kt`

**Interfaces:**
- Produces: modules `:engine`, `:cli`, `:benchmark`; catalog aliases `kotlinx-coroutines-core`, `kotlinx-coroutines-test`, `kotest-property`, `clikt`, `mordant`, `mordant-coroutines`, `kotlinx-benchmark-runtime`; plugin aliases `kotlin-jvm`, `kotlin-allopen`, `kotlinx-benchmark`.

- [ ] **Step 1: Initialise git and the wrapper**

```bash
git init && git checkout -b main
brew install gradle            # only if `gradle` is missing; used once to create the wrapper
gradle wrapper --gradle-version <current stable>
```

- [ ] **Step 2: Write the build.** `.gitignore` covers `.gradle/`, `build/`, `.idea/`, `*.iml`, `*.jfr`, `.kotlin/`. Every module applies `kotlin-jvm` with `jvmToolchain(21)` and `useJUnitPlatform()`. `:cli` applies `application` with `mainClass = "gol.cli.MainKt"` and `applicationName = "gol"`. `:benchmark` applies `kotlinx-benchmark` and `kotlin-allopen` with `allOpen { annotation("org.openjdk.jmh.annotations.State") }`. Pin every version in the catalog at today's stable release.

- [ ] **Step 3: Write the smoke test** `SmokeTest.smokeTest()` asserting `assertEquals(2, 1 + 1)`. It exists only to prove that JUnit runs.

- [ ] **Step 4: Verify.** Run `./gradlew build`. Expected: `BUILD SUCCESSFUL` with 1 test run.

- [ ] **Step 5: Commit** `chore: scaffold three-module Gradle build`.

---

### Task 2: Point

**Files:** Create `engine/src/main/kotlin/gol/model/Point.kt`; Test `engine/src/test/kotlin/gol/model/PointTest.kt`

**Interfaces:**
- Produces: `@JvmInline value class Point(val packed: Long)` with `constructor(x: Int, y: Int)`, `val x: Int`, `val y: Int`, `operator fun plus(o: Point): Point`, `toString() = "(x, y)"`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun roundTripsEdgeValues() {
    for ((x, y) in listOf(0 to 0, -1 to -1, Int.MIN_VALUE to Int.MAX_VALUE, Int.MAX_VALUE to Int.MIN_VALUE, 5 to -7)) {
        val p = Point(x, y); assertEquals(x, p.x); assertEquals(y, p.y)
    }
}
@Test fun roundTripsRandomPairs() = runBlocking { checkAll(Arb.int(), Arb.int()) { x, y -> Point(x, y).let { assertEquals(x, it.x); assertEquals(y, it.y) } } }
@Test fun plusAdds() = assertEquals(Point(3, -1), Point(1, 2) + Point(2, -3))
```

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.model.PointTest'`. Expected: compilation failure, `Unresolved reference: Point`.
- [ ] **Step 3: Implement.** Pack as `(x.toLong() shl 32) or (y.toLong() and 0xFFFF_FFFFL)`. Unpack `x = (packed shr 32).toInt()` and `y = packed.toInt()`.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** `feat(engine): add packed Point value class`.

---

### Task 3: Rule

**Files:** Create `engine/src/main/kotlin/gol/model/Rule.kt`; Test `engine/src/test/kotlin/gol/model/RuleTest.kt`

**Interfaces:**
- Produces: `class Rule private constructor(val birth: Set<Int>, val survive: Set<Int>)` with `internal val table: ByteArray` (32 entries, index `(alive shl 4) or n`, value 0/1), `override fun toString()` = canonical `"B3/S23"`, `equals`/`hashCode` on the two sets, and `companion object { val CONWAY: Rule; fun parse(spec: String): Rule }`. `parse` throws `IllegalArgumentException` whose message contains the input.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun conwayTable() {
    val t = Rule.CONWAY.table
    for (n in 0..8) {
        assertEquals(if (n == 3) 1 else 0, t[n].toInt(), "dead n=$n")
        assertEquals(if (n == 2 || n == 3) 1 else 0, t[16 + n].toInt(), "alive n=$n")
    }
}
@Test fun highLife() = Rule.parse("B36/S23").let { assertEquals(setOf(3, 6), it.birth); assertEquals(setOf(2, 3), it.survive) }
@Test fun legacySlashForm() = assertEquals(Rule.CONWAY, Rule.parse("23/3"))
@Test fun lowercase() = assertEquals(Rule.CONWAY, Rule.parse("b3/s23"))
@Test fun canonicalToString() = assertEquals("B36/S23", Rule.parse("b63/s32").toString())
@Test fun rejectsGollySuffix() = assertFailsWith<IllegalArgumentException> { Rule.parse("B3/S23:T100,100") }
    .also { assertContains(it.message!!, ":T100,100") }
@Test fun rejectsBadDigitsAndGarbage() { for (s in listOf("B9/S23", "B3/S2a", "", "B3", "hello")) assertFailsWith<IllegalArgumentException>(s) { Rule.parse(s) } }
```

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.model.RuleTest'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement.** Trim and uppercase the input. Match `B([0-8]*)/S([0-8]*)`, else `([0-8]*)/([0-8]*)` as survive/birth. A `:` anywhere fails with `"unsupported rule suffix '<suffix>' in '<input>'"`.
- [ ] **Step 4: Run** again. Expected: PASS.
- [ ] **Step 5: Commit** `feat(engine): add Rule with B/S parsing and lookup table`.

---

### Task 4: Grid, Boundary, BoardView

**Files:** Create `gol/model/Boundary.kt`, `BoardView.kt`, `Grid.kt`; Test `engine/src/test/kotlin/gol/model/GridTest.kt`; Create `engine/src/test/kotlin/gol/testutil/Boards.kt`

**Interfaces:**
- Consumes: `Rule` (Task 3).
- Produces:
  - `enum class Boundary { TORUS, DEAD }`
  - `interface BoardView { val width: Int; val height: Int; val boundary: Boundary; val generation: Long; operator fun get(x: Int, y: Int): Boolean; fun population(): Int }`
  - `class Grid(width: Int, height: Int, boundary: Boundary = Boundary.TORUS, rule: Rule = Rule.CONWAY) : BoardView` with `var rule: Rule` (settable, so the DSL and the CLI can override it), `operator fun set(x: Int, y: Int, alive: Boolean)`, `fun snapshot(): Grid`, `fun liveCells(): Set<Point>`, `fun clear()`, plus internals `stride`, `front`, `back`, `index(x, y)`, `syncGhosts()`, `swap()`.
  - Test helpers: `fun gridOf(w: Int, h: Int, boundary: Boundary, vararg live: Pair<Int, Int>): Grid` and `fun randomGrid(w: Int, h: Int, density: Double, seed: Long, boundary: Boundary): Grid`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun rejectsNonPositiveSize() { assertFailsWith<IllegalArgumentException> { Grid(0, 5) } }
@Test fun outOfRangeAccessThrows() {
    val g = Grid(4, 3)
    for ((x, y) in listOf(-1 to 0, 4 to 0, 0 to -1, 0 to 3)) {
        assertFailsWith<IllegalArgumentException> { g[x, y] }
        assertFailsWith<IllegalArgumentException> { g[x, y] = true }
    }
    assertEquals(0, g.population())
}
@Test fun torusGhostsMirrorOppositeEdges() {
    val g = gridOf(4, 3, Boundary.TORUS, 0 to 0, 3 to 2)
    g.syncGhosts()
    assertEquals(1, g.front[g.index(4, 0)].toInt())   // right ghost of row 0 = (0, 0)
    assertEquals(1, g.front[g.index(0, 3)].toInt())   // bottom ghost of col 0 = (0, 0)
    assertEquals(1, g.front[g.index(-1, -1)].toInt()) // top-left corner = (3, 2)
}
@Test fun deadGhostsStayZero() { val g = gridOf(3, 3, Boundary.DEAD, 0 to 0); g.syncGhosts(); assertEquals(0, g.front[g.index(-1, -1)].toInt()) }
@Test fun torusOneByOne() { val g = gridOf(1, 1, Boundary.TORUS, 0 to 0); g.syncGhosts(); assertEquals(9, g.front.sum()) }
@Test fun swapAdvancesGeneration() { val g = Grid(2, 2); g.swap(); assertEquals(1L, g.generation) }
@Test fun snapshotIsIndependent() { val g = gridOf(3, 3, Boundary.TORUS, 1 to 1); val s = g.snapshot(); g[1, 1] = false; assertTrue(s[1, 1]); assertEquals(g.generation, s.generation) }
```

`index(x, y)` stays callable with -1 and `width` / `height` because it is internal and unchecked. Only `get`/`set` check bounds.

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.model.GridTest'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement.** Buffers are `ByteArray(stride * (height + 2))` with `stride = width + 2` and `index = (y + 1) * stride + (x + 1)`. Under TORUS, `syncGhosts()` first copies padded row `height` into row 0 and padded row 1 into row `height + 1`. Then, over all `height + 2` padded rows, it copies col `width` into col 0 and col 1 into col `width + 1`, which fills the corners. Under DEAD it does nothing. `population()` sums the interior only.
- [ ] **Step 4: Run** again. Expected: PASS.
- [ ] **Step 5: Commit** `feat(engine): add padded double-buffered Grid with bounds-checked access`.

---

### Task 5: Engine interface and NaiveEngine (the oracle)

**Files:** Create `gol/engine/Engine.kt`, `NaiveEngine.kt`; Test `engine/src/test/kotlin/gol/engine/KnownPatternsTest.kt`

**Interfaces:**
- Consumes: `Grid`, `Rule.birth`/`Rule.survive`.
- Produces: `interface Engine { suspend fun step(grid: Grid) }`, `class NaiveEngine : Engine` (no constructor args). It reads cells through `grid[x, y]` with modulo wrap under TORUS and treats out-of-range neighbours as dead under DEAD. It writes `grid.back` through `index()`, then calls `grid.swap()`. It never calls `syncGhosts()` or reads `rule.table`.

Write the known-pattern tests once as an abstract class, `abstract class KnownPatternsTest { abstract fun engine(): Engine }`, with a `NaiveKnownPatternsTest` subclass. Tasks 6 and 7 add one subclass each.

- [ ] **Step 1: Write failing tests** (in the abstract class; `step(n)` is a helper that calls `runBlocking { repeat(n) { engine.step(g) } }`)

```kotlin
@Test fun blockIsStill()        // 2×2 block at (1,1) on 6×6 TORUS: liveCells unchanged after 1 step
@Test fun beehiveIsStill()      // (1,0)(2,0)(0,1)(3,1)(1,2)(2,2) offset by (1,1) on 8×8
@Test fun blinkerHasPeriod2()   // (1,2)(2,2)(3,2) on 5×5: after 1 step == (2,1)(2,2)(2,3); after 2 == start
@Test fun gliderShiftsAfter4()  // (1,0)(2,1)(0,2)(1,2)(2,2) on 10×10: after 4 == each cell + (1,1)
@Test fun gliderWrapsTorus16()  // same glider on 16×16 TORUS: after 64 steps liveCells == start
@Test fun gliderDiesAtDeadEdge()// glider at (13,13) on 16×16 DEAD: after 60 steps it has become a 2×2 block at (14,14)
@Test fun highLifeReplicatorBirth() // grid.rule = B36/S23; 6 live neighbours around (2,2) with (2,2) dead → alive after 1 step; under CONWAY → dead
```

Each comment gives the exact board and assertion. Write the assertions against `grid.liveCells()`.

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.engine.NaiveKnownPatternsTest'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement `NaiveEngine.step`.** Do it the slow, obvious way: for each cell, count 8 neighbours through `get` with `Math.floorMod` wrap, then apply `alive && n in survive || !alive && n in birth`.
- [ ] **Step 4: Run** again. Expected: 7 PASS. If `gliderDiesAtDeadEdge` fails, run 60 steps by hand and print the result. Fix the expected cells to what the naive engine produces only once you've confirmed it by hand: a glider hitting a corner leaves a block.
- [ ] **Step 5: Commit** `feat(engine): add Engine interface and NaiveEngine oracle`.

---

### Task 6: Kernel and SequentialEngine

**Files:** Create `gol/engine/Kernel.kt`, `SequentialEngine.kt`; Test `SequentialKnownPatternsTest.kt`, `OracleTest.kt`, `AllocationTest.kt` in `engine/src/test/kotlin/gol/engine/`

**Interfaces:**
- Consumes: `Grid` internals, `Rule.table`, `NaiveEngine`, `randomGrid`.
- Produces: `internal fun stepRows(src: ByteArray, dst: ByteArray, stride: Int, width: Int, rowFrom: Int, rowTo: Int, table: ByteArray)` computes interior rows `[rowFrom, rowTo)`. `class SequentialEngine : Engine` has `fun stepBlocking(grid: Grid)`, which does `syncGhosts()`, then `stepRows` over all rows, then `swap()`. `step` delegates to it.

- [ ] **Step 1: Write failing tests**

```kotlin
class SequentialKnownPatternsTest : KnownPatternsTest() { override fun engine() = SequentialEngine() }

@Test fun sequentialMatchesNaive() {            // OracleTest
    for (size in listOf(1 to 1, 3 to 3, 7 to 13, 64 to 64, 257 to 129))
    for (density in listOf(0.1, 0.5, 0.9))
    for (boundary in Boundary.entries) {
        val a = randomGrid(size.first, size.second, density, seed = 1, boundary); val b = a.snapshot()
        repeat(50) { gen -> runBlocking { NaiveEngine().step(a) }; SequentialEngine().stepBlocking(b)
            assertEquals(a.liveCells(), b.liveCells(), "$size d=$density $boundary gen=$gen") }
    }
}

@Test fun sequentialAllocatesUnder1KbPerTick() { // AllocationTest
    val mx = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    val g = randomGrid(512, 512, 0.25, 7, Boundary.TORUS); val e = SequentialEngine()
    repeat(2_000) { e.stepBlocking(g) }                      // warm-up / JIT
    val before = mx.getThreadAllocatedBytes(Thread.currentThread().id)
    repeat(100) { e.stepBlocking(g) }
    val perTick = (mx.getThreadAllocatedBytes(Thread.currentThread().id) - before) / 100
    assertTrue(perTick < 1024, "allocated $perTick B/tick")
}
```

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.engine.*'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement `stepRows`.** This is the spec's loop, which the signature alone doesn't determine:

```kotlin
for (y in rowFrom + 1..rowTo) {            // padded row index
    var i = y * stride + 1; val end = i + width
    while (i < end) {
        val n = src[i - stride - 1] + src[i - stride] + src[i - stride + 1] +
                src[i - 1] + src[i + 1] +
                src[i + stride - 1] + src[i + stride] + src[i + stride + 1]
        dst[i] = table[(src[i].toInt() shl 4) or n]; i++
    }
}
```

- [ ] **Step 4: Run** again. Expected: all PASS.
- [ ] **Step 5: Commit** `feat(engine): add branch-free kernel and SequentialEngine`.

---

### Task 7: ParallelEngine

**Files:** Create `gol/engine/ParallelEngine.kt`; Modify `engine/src/test/kotlin/gol/engine/OracleTest.kt`; Test `ParallelKnownPatternsTest.kt`

**Interfaces:**
- Consumes: `stepRows`, `Grid`.
- Produces: `class ParallelEngine(bands: Int = 4 * Runtime.getRuntime().availableProcessors(), parallelThreshold: Int = 256 * 256, dispatcher: CoroutineDispatcher = Dispatchers.Default) : Engine`, with `require(bands >= 1)`.

- [ ] **Step 1: Write failing tests**

```kotlin
class ParallelKnownPatternsTest : KnownPatternsTest() { override fun engine() = ParallelEngine(bands = 3, parallelThreshold = 0) }

@Test fun parallelMatchesNaive() {    // same matrix as sequentialMatchesNaive, plus:
    val cores = Runtime.getRuntime().availableProcessors()
    for (bands in listOf(1, 2, 3, 7, cores, 4 * cores)) { /* ParallelEngine(bands, parallelThreshold = 0) vs NaiveEngine, 50 gens */ }
}
@Test fun moreBandsThanRows() = /* 5×3 board, bands = 16, threshold 0: 50 gens equal NaiveEngine */
@Test fun belowThresholdUsesSequentialPath() = /* 8×8 board, threshold = Int.MAX_VALUE: same result as naive */
```

`parallelThreshold = 0` is the whole point of change #1: without it, the matrix never splits a band.

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.engine.*'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement.** Call `syncGhosts()`. If `bands == 1 || width * height < parallelThreshold`, run one `stepRows` over all rows. Otherwise set `rowsPerBand = ceil(h / bands)` and, inside `coroutineScope`, `launch(dispatcher)` a `stepRows(from, to)` for each band with `from < to`. Use `launch`, not `async`. Call `swap()` after the scope returns.
- [ ] **Step 4: Run** again. Expected: all PASS.
- [ ] **Step 5: Commit** `feat(engine): add coroutine row-band ParallelEngine`.

---

### Task 8: Generation streams

**Files:** Create `gol/stream/Generations.kt`; Test `engine/src/test/kotlin/gol/stream/GenerationsTest.kt`

**Interfaces:**
- Produces: `fun Grid.generations(engine: Engine): Flow<BoardView>` and `fun Grid.generationsBlocking(engine: SequentialEngine): Sequence<BoardView>`. Both emit generation 0 first, then each generation after one step. KDoc carries the spec's warning: the view is valid until the collector returns, so never use `buffer()`/`conflate()`/`flowOn()`, and call `snapshot()` to keep a generation.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun blockingDrop4IsGeneration4() { val g = glider10x10(); val v = g.generationsBlocking(SequentialEngine()).drop(4).first(); assertEquals(4L, v.generation) }
@Test fun flowEmitsSameLiveGrid() = runTest {
    val g = glider10x10(); val views = g.generations(SequentialEngine()).take(3).toList()
    assertTrue(views.all { it === g }); assertEquals(2L, views.first().generation)   // Review Focus #4: aliased
}
@Test fun snapshotsKeepEachGeneration() = runTest {
    val gens = glider10x10().generations(SequentialEngine()).take(3).map { (it as Grid).snapshot().generation }.toList()
    assertEquals(listOf(0L, 1L, 2L), gens)
}
@Test fun cancellationStopsBetweenTicks() = runTest { val g = glider10x10(); g.generations(SequentialEngine()).take(5).collect {}; assertEquals(4L, g.generation) }
```

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.stream.*'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement** with `flow { emit(this); while (true) { engine.step(this); emit(this) } }`, plus the `sequence { }` mirror that calls `stepBlocking`.
- [ ] **Step 4: Run** again. Expected: PASS.
- [ ] **Step 5: Commit** `feat(engine): add Flow and Sequence generation streams`.

---

### Task 9: Benchmark matrix and threshold

**Files:** Create `benchmark/src/main/kotlin/gol/bench/StepBenchmark.kt`, `docs/notes/benchmarks.md`; Modify `ParallelEngine.kt` (defaults), `docs/README.md`

**Interfaces:**
- Consumes: `SequentialEngine`, `ParallelEngine`, `Grid`. `:benchmark` needs access to a fixed-seed board, so use the public `Grid` API and seed it with `kotlin.random.Random(42)` at 25% density in `@Setup`.

- [ ] **Step 1: Write the benchmark.** Use `@State(Scope.Benchmark)` with `@Param("128", "512", "1000", "2000", "4000") size` and `@Param("seq", "par1", "par2", "par4", "parC", "par2C", "par4C") engine`. `C` is the core count; `parN` means `ParallelEngine(bands = N, parallelThreshold = 0)`. Add one `@Benchmark fun step()`. Set `warmups = 5`, `iterations = 10`, `forks = 2`, and `outputTimeUnit` in ms.
- [ ] **Step 2: Run** `./gradlew :benchmark:benchmark`. Expected: a JSON report under `benchmark/build/reports/benchmarks/`.
- [ ] **Step 3: Record results.** In `docs/notes/benchmarks.md`, put a table of ms/tick and ns/cell per size × engine, the machine (M1 Pro 8P+2E), the JDK version and the date. State the crossover size where `par*` first beats `seq`, and the best band count at 2000².
- [ ] **Step 4: Update defaults.** Set `ParallelEngine`'s defaults for `parallelThreshold` (the crossover) and `bands` (the best multiple of the core count) from the results. Then run `./gradlew build`. Expected: green.
- [ ] **Step 5: Commit** `perf: add JMH step matrix and set parallel defaults from measurements`.

**Gate:** if 2000² is above 8 ms/tick at the best setting, stop. Profile with `-prof perfasm` (spec risk row 2) before going further.

---

### Task 10: Pattern

**Files:** Create `gol/dsl/Pattern.kt`; Test `engine/src/test/kotlin/gol/dsl/PatternTest.kt`

**Interfaces:**
- Consumes: `Point`.
- Produces: `enum class Rotation { CW90, CW180, CW270 }`, `enum class Axis { X, Y }`, and `class Pattern(cells: Iterable<Point>)`. A `Pattern` is immutable and normalised so its bounding box starts at (0, 0). It holds an internal sorted `LongArray`, with `val width`, `val height`, `val size`, `fun points(): List<Point>`, `rotate(r: Rotation)`, `flip(axis: Axis)`, `translate(dx: Int, dy: Int): Pattern`, and `equals`/`hashCode` on contents. Its empty form is `Pattern.EMPTY` with 0×0 size.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun normalises() = assertEquals(Pattern(listOf(Point(0, 0), Point(1, 1))), Pattern(listOf(Point(5, 7), Point(6, 8))))
@Test fun rotateFourTimesIsIdentity() = glider.let { assertEquals(it, it.rotate(CW90).rotate(CW90).rotate(CW90).rotate(CW90)) }
@Test fun rotateSwapsDimensions() = Pattern(listOf(Point(0, 0), Point(2, 0))).rotate(CW90).let { assertEquals(1, it.width); assertEquals(3, it.height) }
@Test fun flipTwiceIsIdentity() = assertEquals(glider, glider.flip(Axis.X).flip(Axis.X))
@Test fun duplicatesCollapse() = assertEquals(1, Pattern(listOf(Point(0, 0), Point(0, 0))).size)
```

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.dsl.PatternTest'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement.** `CW90` maps (x, y) to (h−1−y, x), then renormalise. `Flip X` mirrors horizontally, (w−1−x, y).
- [ ] **Step 4: Run** again. Expected: PASS.
- [ ] **Step 5: Commit** `feat(engine): add immutable Pattern with transforms`.

---

### Task 11: RLE parser

**Files:** Create `gol/rle/Rle.kt`, `RleParser.kt`; Test `engine/src/test/kotlin/gol/rle/RleParserTest.kt`; Test resources `engine/src/test/resources/rle/gosper-gun.rle`, `pulsar.rle`

**Interfaces:**
- Consumes: `Pattern`, `Point`, `Rule.parse`.
- Produces: `data class RlePattern(val name: String?, val width: Int, val height: Int, val rule: Rule?, val pattern: Pattern)`, `class RleParseException(val line: Int, val column: Int, message: String) : IllegalArgumentException("$line:$column: $message")`, and `object Rle { fun parse(text: String): RlePattern }`. `Rle.write` is added in Task 12.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun glider() = assertEquals(setOf(Point(1,0), Point(2,1), Point(0,2), Point(1,2), Point(2,2)), Rle.parse("x = 3, y = 3\nbo\$2bo\$3o!").pattern.points().toSet())
@Test fun gosperGun() = Rle.parse(resource("gosper-gun.rle")).let { assertEquals(36, it.pattern.size); assertEquals(36, it.width); assertEquals(9, it.height) }
@Test fun keepsNameAndRule() = Rle.parse("#N Glider\n#C x\nx = 3, y = 3, rule = b36/s23\nbo\$2bo\$3o!").let { assertEquals("Glider", it.name); assertEquals(Rule.parse("B36/S23"), it.rule) }
@Test fun multiRowSkip() = assertEquals(setOf(Point(0, 0), Point(0, 2)), Rle.parse("x = 1, y = 3\no2\$o!").pattern.points().toSet())
@Test fun runSplitAcrossLines() = assertEquals(12, Rle.parse("x = 12, y = 1\n1\n2o!").pattern.size)
@Test fun missingBangIsEof() = assertEquals(3, Rle.parse("x = 3, y = 1\n3o").pattern.size)
@Test fun otherLettersAreAlive() = assertEquals(2, Rle.parse("x = 2, y = 1\nAB!").pattern.size)
@Test fun tooWideReportsPosition() = assertFailsWith<RleParseException> { Rle.parse("x = 2, y = 1\n3o!") }.let { assertEquals(2, it.line); assertEquals(2, it.column) }
@Test fun badTokenReportsPosition() = assertFailsWith<RleParseException> { Rle.parse("x = 3, y = 1\no?o!") }.let { assertEquals(2, it.line); assertEquals(2, it.column) }
@Test fun hugeCountIsAnError() = assertFailsWith<RleParseException> { Rle.parse("x = 3, y = 1\n99999999999o!") }
@Test fun missingHeader() = assertFailsWith<RleParseException> { Rle.parse("bo\$2bo!") }.let { assertEquals(1, it.line) }
```

The column is 1-based and points at the start of the offending token (the count, if it has one).

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.rle.*'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement.** Skip `#` lines, keeping `#N`. Match the header with the spec's regex: `x\s*=\s*(\d+)\s*,\s*y\s*=\s*(\d+)(?:\s*,\s*rule\s*=\s*(\S+))?`. Parse the body in one pass as a state machine over characters, tracking line and column. Counts accumulate across line breaks, and a count above `max(width, height)` is an error.
- [ ] **Step 4: Run** again. Expected: PASS.
- [ ] **Step 5: Commit** `feat(engine): add strict single-pass RLE parser`.

---

### Task 12: RLE writer *(cut-list item 2)*

**Files:** Create `gol/rle/RleWriter.kt`; Modify `Rle.kt`; Test `engine/src/test/kotlin/gol/rle/RleWriterTest.kt`

**Interfaces:**
- Produces: `Rle.write(pattern: Pattern, rule: Rule = Rule.CONWAY, name: String? = null): String`. It writes `#N name` if given and the header `x = w, y = h, rule = B3/S23`, then the body wrapped at ≤ 70 characters, with trailing `b` runs dropped, multi-row gaps written as `n$`, and a final `!`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun writesGlider() = assertEquals("x = 3, y = 3, rule = B3/S23\nbo\$2bo\$3o!\n", Rle.write(Rle.parse("x = 3, y = 3\nbo\$2bo\$3o!").pattern))
@Test fun linesAtMost70() = Rle.write(randomPattern(200, 50, seed = 3)).lines().forEach { assertTrue(it.length <= 70, it) }
@Test fun roundTrip() = runBlocking { checkAll(arbPattern(maxW = 80, maxH = 40)) { p -> assertEquals(p, Rle.parse(Rle.write(p)).pattern) } }
@Test fun emptyPattern() = assertEquals(Pattern.EMPTY, Rle.parse(Rle.write(Pattern.EMPTY)).pattern)
```

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.rle.*'`. Expected: FAIL.
- [ ] **Step 3: Implement** by run-length encoding each row and emitting tokens into a line buffer. Never split a token across lines.
- [ ] **Step 4: Run** again. Expected: PASS.
- [ ] **Step 5: Commit** `feat(engine): add RLE writer with round-trip property`.

---

### Task 13: Pattern DSL and built-in patterns

**Files:** Create `gol/dsl/LifeDsl.kt`, `BoardBuilder.kt`, `PatternBuilder.kt`, `Patterns.kt`; Test `engine/src/test/kotlin/gol/dsl/DslTest.kt`

**Interfaces:**
- Consumes: `Grid`, `Pattern`, `Rle.parse`, `Rule.parse`.
- Produces:
  - `@DslMarker annotation class LifeDsl`
  - `@LifeDsl class BoardBuilder` with `rule(spec)`, `cell(x, y)`, `pattern(x, y, block: PatternBuilder.() -> Unit)`, `rle(x, y, text)` (which also applies the RLE header's rule unless `rule()` was called) and `random(density, seed)`
  - `@LifeDsl class PatternBuilder` with `cell`, `cells(picture)` and `include(p, dx = 0, dy = 0)`
  - `fun board(width: Int, height: Int, boundary: Boundary = Boundary.TORUS, block: BoardBuilder.() -> Unit): Grid`
  - `object Patterns { GLIDER, LWSS, GOSPER_GUN, PULSAR, R_PENTOMINO, ACORN }`, all parsed from RLE string constants
  - extensions `PatternBuilder.glider()`, `lwss()`, `gosperGliderGun()`, `pulsar()`, `rPentomino()`, `acorn()`

Operations apply in declaration order. `random` only sets cells alive and never clears one. Under TORUS, placement wraps. Under DEAD, a pattern running off the board throws `IllegalArgumentException("pattern <name or WxH> at (x, y) exceeds WxH board")`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun specSampleBoardBuilds()       // the spec's 2000×2000 sample, with rle() fed resource("pulsar.rle"): population == 5 + 36 + 9 + 5 + 48 + random part; generation 0; rule == CONWAY
@Test fun patternIsRelative() = board(10, 10) { pattern(3, 4) { cell(1, 1) } }.let { assertTrue(it[4, 5]); assertEquals(1, it.population()) }
@Test fun cellsPicture() = board(5, 5) { pattern(0, 0) { cells("""
        .O.
        ..O
        OOO
    """) } }.let { assertEquals(Patterns.GLIDER.points().toSet(), it.liveCells()) }
@Test fun torusWraps() = board(4, 4) { pattern(3, 3) { cell(1, 1) } }.let { assertTrue(it[0, 0]) }
@Test fun deadOverflowThrows() = assertFailsWith<IllegalArgumentException> { board(4, 4, Boundary.DEAD) { pattern(3, 3) { glider() } } }
@Test fun ruleFromRle() = assertEquals(Rule.parse("B36/S23"), board(10, 10) { rle(0, 0, "x = 1, y = 1, rule = B36/S23\no!") }.rule)
@Test fun explicitRuleWins() = assertEquals(Rule.CONWAY, board(10, 10) { rule("B3/S23"); rle(0, 0, "x = 1, y = 1, rule = B36/S23\no!") }.rule)
@Test fun randomIsDeterministic() = assertEquals(board(50, 50) { random(0.25, 42) }.liveCells(), board(50, 50) { random(0.25, 42) }.liveCells())
@Test fun builtInSizes() { assertEquals(9, Patterns.LWSS.size); assertEquals(36, Patterns.GOSPER_GUN.size); assertEquals(48, Patterns.PULSAR.size); assertEquals(5, Patterns.R_PENTOMINO.size); assertEquals(7, Patterns.ACORN.size) }
@Test fun builtInsRoundTrip() = listOf(Patterns.GLIDER, Patterns.LWSS, Patterns.GOSPER_GUN, Patterns.PULSAR, Patterns.R_PENTOMINO, Patterns.ACORN).forEach { assertEquals(it, Rle.parse(Rle.write(it)).pattern) }
```

For `specSampleBoardBuilds`, compute the expected population from a separate build without `random()` (call it `base`). Then assert `base.population() <= full.population()`, and that every live cell of `base` is live in `full`.

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'gol.dsl.*'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement.** `@LifeDsl` on both builders makes an unqualified `cell()` inside `pattern { }` a compile error rather than a silent call on the outer builder.
- [ ] **Step 4: Run** again. Expected: PASS. Then run `./gradlew :engine:build`. Expected: green.
- [ ] **Step 5: Commit** `feat(engine): add board/pattern DSL and RLE-backed pattern library`.

---

### Task 14: Terminal renderer

**Files:** Create `cli/src/main/kotlin/gol/cli/render/Viewport.kt`, `Glyphs.kt`, `FrameEncoder.kt`, `FrameDiff.kt`, `TerminalRenderer.kt`; Test `cli/src/test/kotlin/gol/cli/render/{ViewportTest,GlyphsTest,FrameEncoderTest,FrameDiffTest}.kt`

**Interfaces:**
- Consumes: `BoardView`, `Boundary`.
- Produces:
  - `enum class ZoomMode(val cellsX: Int, val cellsY: Int) { HALF_BLOCK(1, 2), BRAILLE(2, 4), OVERVIEW(0, 0) }`
  - `class Viewport(var cols: Int, var rows: Int)` with `var originX`, `var originY`, `var mode`, `fun pan(dx: Int, dy: Int, board: BoardView)`, `fun centre(board: BoardView)` and `fun zoomIn()`/`zoomOut()`
  - `object Glyphs { fun halfBlock(top: Boolean, bottom: Boolean): Char; fun braille(bits: Int): Char }`
  - `class FrameEncoder { fun encode(board: BoardView, vp: Viewport, out: CharArray) }`, which fills `cols × rows`
  - `object FrameDiff { fun write(prev: CharArray?, cur: CharArray, cols: Int, rows: Int, out: StringBuilder) }`
  - `class TerminalRenderer(terminal: Terminal) : AutoCloseable` with `fun draw(board: BoardView, status: String)`, `val viewport` and `fun invalidate()`, used on resize

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun halfBlockGlyphs() = assertEquals(listOf(' ', '▀', '▄', '█'), listOf(Glyphs.halfBlock(false, false), Glyphs.halfBlock(true, false), Glyphs.halfBlock(false, true), Glyphs.halfBlock(true, true)))
@Test fun brailleDots() { assertEquals('⠀', Glyphs.braille(0)); assertEquals('⣿', Glyphs.braille(0xFF)) }
@Test fun brailleLayout()   // FrameEncoder in BRAILLE: a single live cell at board (1, 3) → dot 8 (bit 7) → '⢀'
@Test fun viewportLargerThanBoardDead()  // 4×4 DEAD board, 200×60 viewport, HALF_BLOCK: no throw; chars beyond col 3 / row 1 are ' '
@Test fun viewportLargerThanBoardTorus() // same on TORUS: column 4 repeats column 0
@Test fun panPastEdgeWrapsOnTorus()      // pan(-1, 0) from origin 0 on 10-wide TORUS → originX == 9
@Test fun panPastEdgeClampsOnDead()      // pan(-1, 0) from origin 0 on DEAD → originX == 0
@Test fun overviewOrReduces()            // 2000×2000 board, one live cell at (1999, 1999), 200×60 OVERVIEW → last char is non-blank
@Test fun diffFirstFrameIsFull()         // prev = null → output starts with "\u001b[1;1H" and contains every char
@Test fun diffEmitsOnlyChangedRuns()     // prev/cur 10×2 differing at (3,0)-(4,0) and (7,1) → exactly "\u001b[1;4H" + 2 chars + "\u001b[2;8H" + 1 char
@Test fun diffIdenticalIsEmpty()
```

Braille bit mapping, which the signatures don't fix: dots 1, 2, 3 and 7 are the left column at rows 0–3 (bits 0, 1, 2, 6), and dots 4, 5, 6 and 8 are the right column (bits 3, 4, 5, 7). In OVERVIEW the block size is `ceil(boardW / (cols * 2))` × `ceil(boardH / (rows * 4))`, and a dot lights if any cell in its block is alive.

- [ ] **Step 2: Run** `./gradlew :cli:test --tests 'gol.cli.render.*'`. Expected: FAIL to compile.
- [ ] **Step 3: Implement.** `TerminalRenderer` writes `ESC[?1049h` and `ESC[?25l` on start, and `ESC[?25h` then `ESC[?1049l` in `close()`, which also runs from a JVM shutdown hook that is removed on a normal close. It renders into two reused `CharArray`s and one reused `StringBuilder`, uses a single `terminal.rawPrint`-style write per frame, and puts the status line on the last row. It doesn't use Mordant widgets.
- [ ] **Step 4: Run** again. Expected: PASS.
- [ ] **Step 5: Commit** `feat(cli): add viewport renderer with half-block, braille and overview modes`.

---

### Task 15: CLI and game loop

**Files:** Create `cli/src/main/kotlin/gol/cli/{Main,RunCommand,BenchCommand,Config,LoopState,KeyBindings,GameLoop}.kt`; Test `cli/src/test/kotlin/gol/cli/{LoopStateTest,KeyBindingsTest,RunCommandTest}.kt`

**Interfaces:**
- Consumes: everything in `:engine`; `TerminalRenderer`, `Viewport`.
- Produces:
  - `data class Config(width, height, patternFile: File?, preset: String?, random: Double?, seed: Long, rule: String?, wrap: Boolean, engine: String, tps: Int, fps: Int, generations: Int?)`
  - `sealed interface Command`, with members `TogglePause`, `StepOnce`, `Faster`, `Slower`, `Pan(dx, dy)`, `ZoomIn`, `ZoomOut`, `Centre`, `Reseed`, `Quit`
  - `class LoopState(tps: Int)` with `paused`, `stepOnce`, `quit` and `tps` (clamped to `1..240`), plus `fun apply(cmd: Command, vp: Viewport, board: BoardView)`
  - `fun keyMap(ev: KeyboardEvent): Command?`
  - `suspend fun runGame(grid: Grid, engine: Engine, renderer: TerminalRenderer, terminal: Terminal, cfg: Config)`
  - the commands `gol run` and `gol bench`, with flags exactly as in the spec plus `--generations N` for non-interactive runs

Rule precedence when building the grid is: `--rule` flag, then the RLE header, then Conway.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun tpsClampsLow() { val s = LoopState(tps = 1); repeat(5) { s.apply(Slower, vp, board) }; assertEquals(1, s.tps) }   // Review Focus #5
@Test fun tpsClampsHigh() { val s = LoopState(tps = 200); repeat(100) { s.apply(Faster, vp, board) }; assertEquals(240, s.tps) }
@Test fun spaceTogglesPause()      // keyMap(" ") == TogglePause; apply twice → paused == false
@Test fun nOnlyStepsWhenPaused()   // StepOnce while running → stepOnce == false
@Test fun ctrlCQuits()             // keyMap(KeyboardEvent("c", ctrl = true)) == Quit; also 'q'
@Test fun keysForPanZoom()         // arrows and hjkl → Pan; z/Z → ZoomIn/ZoomOut; c → Centre; r → Reseed
@Test fun rulePrecedence()         // RunCommand.buildGrid(cfg with rule="B36/S23", pattern file header B3/S23) → grid.rule == B36/S23
@Test fun parsesFlags()            // RunCommand().test("--width 64 --height 32 --no-wrap --engine sequential --tps 10") → Config fields match
```

- [ ] **Step 2: Run** `./gradlew :cli:test`. Expected: FAIL to compile.
- [ ] **Step 3: Implement.** `runGame` follows the spec's fixed-timestep loop: it reads commands from an `UNLIMITED` channel, recomputes `1.seconds / state.tps` each tick, and drops debt once more than 5 ticks behind. If `enterRawMode` throws, it runs without input for `cfg.generations ?: 1000` ticks. `Main` uses `runBlocking`. `gol bench` runs N ticks headless and prints ticks/s; it's a smoke check, and JMH remains authoritative.
- [ ] **Step 4: Run** `./gradlew :cli:test`. Expected: PASS. Then run `./gradlew :cli:installDist && cli/build/install/gol/bin/gol run --width 200 --height 120 --preset gosper-gun --generations 300`. Expected: it renders, exits by itself, and leaves the terminal usable.
- [ ] **Step 5: Commit** `feat(cli): add Clikt commands and fixed-timestep game loop`.

---

### Task 16: Verify and document

**Files:** Create `README.md`, `docs/adr/001-parallel-engine-and-pattern-dsl.md`; Modify `docs/notes/benchmarks.md`, `docs/README.md`

- [ ] **Step 1: JFR run.** Add `gol bench --size 2000 --ticks 3600 --engine parallel` under `-XX:StartFlightRecording=duration=60s,filename=build/gol.jfr`, then `jfr print --events jdk.GarbageCollection build/gol.jfr`. Expected: no pause above 1 ms. Record allocation by thread and the GC summary in `benchmarks.md`.
- [ ] **Step 2: Final JMH run** with the final defaults (Task 9 command). Update `benchmarks.md` with p99 ms/tick at 2000². Expected: ≤ 8 ms.
- [ ] **Step 3: Manual acceptance.** In a 200×60 terminal, `gol run` (2000×2000, random 0.25) holds ≥ 60 ticks/s on the status line at 30 FPS. All three zooms render. Ctrl+C restores the terminal.
- [ ] **Step 4: Write the docs.** In the ADR, mark status ACCEPTED and give the measured numbers and the deviations: the spec's six fixes plus this plan's *Changes from the spec*. If the original ADR text is supplied, start from it; otherwise write the decision record from the spec's verdict. `README.md` covers build, run, keys and the DSL example. Add each new doc to the `docs/README.md` index.
- [ ] **Step 5: Run** `./gradlew build`. Expected: green. Then commit `docs: record measurements and accept ADR 001`.

**Gate:** every acceptance criterion in the spec is met or explicitly waived in the ADR.

---

## Cut list (unchanged from the spec, in order)

1. Braille zoom (Task 14): keep half-block and overview.
2. RLE writer (Task 12): `builtInsRoundTrip` becomes golden-file tests.
3. Diff rendering (Task 14): full redraw each frame.
4. `random()` in the DSL (Task 13).
5. `gol bench` (Task 15): JMH stays; Task 16 Step 1 then uses a small `main` in `:benchmark`.

Never cut the oracle tests, the ghost-border kernel or the parallel engine.

## Still open

- Is an unbounded plane needed? That would change storage to tiles or HashLife and invalidate Decision 1.
- Is Windows terminal support in scope? This plan assumes macOS/Linux terminals only.
- ADR 001's original text isn't in the repo yet (Task 16 Step 4).
