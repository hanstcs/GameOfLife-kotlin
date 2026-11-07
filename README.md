# Game of Life engine (Kotlin)

A high-performance Conway's Game of Life engine. It has a parallel stepper, a pattern DSL, RLE import and export, and a terminal renderer. With the parallel engine, a 2000×2000 board steps in about 0.9 ms on an Apple M1 Pro ([measurements](docs/notes/benchmarks.md)).

| Module | Path | What it is |
|---|---|---|
| `:engine` | `engine/` | Pure Kotlin library. Its only dependency is kotlinx-coroutines. It holds the model, the engines, `generations()` streams, the DSL and RLE. |
| `:cli` | `cli/` | The `gol` command: `gol run` (terminal viewer) and `gol bench` (headless timing). |
| `:benchmark` | `benchmark/` | JMH benchmarks (kotlinx-benchmark) of the engines. |

The engine keeps the board as a padded double-buffered byte array. Every fast engine uses one branch-free kernel (`engine/src/main/kotlin/gol/engine/Kernel.kt`). `ParallelEngine` runs that kernel on row bands as coroutines. A deliberately naive `NaiveEngine` is the correctness oracle that the fast engines are tested against. The design rationale is in [ADR 001](docs/adr/001-parallel-engine-and-pattern-dsl.md).

## Prerequisites

- JDK 21 on `PATH`. The Gradle wrapper downloads everything else, so you don't need to install Gradle.
- A terminal of at least 80×24 for `gol run`. 200×60 or larger is better.
- macOS or Linux. Windows terminals are untested.

## Quickstart

```
./gradlew build                      # compile everything and run all tests
./gradlew :cli:installDist           # install the gol launcher
cli/build/install/gol/bin/gol run --preset gosper-gun --width 200 --height 120
```

In the default half-block zoom, each character shows 1×2 cells, so a 200×60 terminal shows a 200×120 board.

Press `q` to quit.

## Running

`gol` is installed to `cli/build/install/gol/bin/gol` by `./gradlew :cli:installDist`. Run `gol --help`, `gol run --help` or `gol bench --help` for the built-in help.

### `gol run` flags

| Flag | Meaning | Default |
|---|---|---|
| `--width`, `--height` | board size in cells | 2000 |
| `--pattern FILE` | RLE file, placed centred | none |
| `--preset NAME` | built-in pattern, placed centred: `glider`, `lwss`, `gosper-gun`, `pulsar`, `r-pentomino`, `acorn` | none |
| `--random D` | random fill density, 0.0–1.0 | 0.25 if neither `--pattern` nor `--preset` is given |
| `--seed N` | seed for the random fill and for reseeding | 42 |
| `--rule R` | rule such as `B3/S23` or `B36/S23` | the RLE header's rule, else `B3/S23` |
| `--wrap` / `--no-wrap` | torus (edges wrap) or dead edges | `--wrap` |
| `--engine` | `parallel` or `sequential` | `parallel` |
| `--tps N` | target ticks per second, clamped to 1–240 | 60 |
| `--fps N` | render frame cap | 30 |
| `--generations N` | quit by itself after N ticks | run until you quit |

`--pattern` and `--preset` can't be used together. The rule comes from `--rule` if given, then from the RLE file's header, and otherwise defaults to Conway (`B3/S23`). Tick rate and render rate are independent, so a slow terminal never slows the simulation. All of the above are defined in `cli/src/main/kotlin/gol/cli/RunCommand.kt`.

### Keys

| Key | Action |
|---|---|
| Space | pause / resume |
| `n` | step one generation (while paused) |
| `+` or `=`, `-` | about 25% faster or slower, within 1–240 ticks/s |
| arrows, or `h` `j` `k` `l` | pan by an eighth of the screen |
| `Z` | zoom out: half-block → braille → overview |
| `z` | zoom in: overview → braille → half-block |
| `c` | centre the view on the board |
| `r` | reseed with random cells (new seed each time) |
| `q`, Ctrl+C | quit and restore the terminal |

Key bindings are in `cli/src/main/kotlin/gol/cli/KeyBindings.kt`.

### Zoom modes

| Mode | Cells per character | Use |
|---|---|---|
| half-block (start) | 1×2, drawn with `▀ ▄ █` | watch patterns evolve cell by cell |
| braille | 2×4, drawn with braille dots | mid zoom; a 200×60 terminal shows about 400×240 cells |
| overview | scaled to fit | the whole board on screen; a dot lights if any cell in its block is alive |

The bottom row is the status line: `gen <n> | pop <live cells> | <measured>/<target> ticks/s | <n> fps | <engine> | <zoom>`, plus `| PAUSED` while paused.

### Non-interactive runs

Without a real terminal (an IDE run console, piped stdin, CI or `./gradlew :cli:run`), `gol run` can't read keys. It runs without input for `--generations N` ticks, or 1000 if you don't set it, then exits.

```
cli/build/install/gol/bin/gol run --preset acorn --width 200 --height 120 --generations 300 </dev/null
./gradlew :cli:run --args='run --width 40 --height 20 --generations 20'
```

### `gol bench`

This times N ticks headless on a random board at density 0.25:

```
cli/build/install/gol/bin/gol bench --size 2000 --ticks 1000 --engine parallel
```

| Flag | Meaning | Default |
|---|---|---|
| `--size N` | board is N×N | 2000 |
| `--ticks N` | ticks to time (after 20 warm-up ticks) | 1000 |
| `--engine` | `parallel` or `sequential` | `parallel` |

It prints ticks/s and ms/tick. It's a smoke check; use the JMH benchmarks under [Testing](#testing) for real numbers.

### JVM options

The launcher runs on generational ZGC (`-XX:+UseZGC -XX:+ZGenerational`, set in `cli/build.gradle.kts`). That keeps GC pauses well under 1 ms. It also passes `-XX:+IgnoreUnrecognizedVMOptions`, so newer JDKs that dropped `-XX:+ZGenerational` still start. Add your own options with `JAVA_OPTS` or `GOL_OPTS`, for example `JAVA_OPTS="-Xmx2g" gol run`.

### Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `Error: …` and exit status 1 | Bad input. Typical causes are an RLE parse error (reported as `line:column: …`), an invalid `--rule`, `--random` outside 0–1, or a pattern bigger than a `--no-wrap` board. The message says which. |
| `Error: … unsupported rule suffix ':T…'` | The RLE comes from Golly with a bounded-grid suffix (`B3/S23:T100,100`). Delete the `:T…` part from the file's `rule =` line, and use `--width`/`--height` (and `--no-wrap`) for the board instead. Passing `--rule` doesn't help, because the header is still parsed. |
| `Error: … invalid rule …` | Only outer-totalistic `B…/S…` rules with digits 0–8 are supported, plus the legacy `23/3` form. Multi-state rules such as `LifeHistory`, Generations rules and non-totalistic (Hensel) rules such as `B2-a/S12` aren't. For a two-state Life pattern, changing the file's `rule =` line to `B3/S23` is enough. |
| `Error: … unexpected character '.'` | It's a multi-state RLE, which uses `.` for dead cells. Use the two-state RLE instead. |
| The terminal stays in raw mode or has no cursor after a crash or `kill -9` | Type `reset` (or `stty sane`) and press Enter. A normal quit (`q` or Ctrl+C) restores the terminal. |
| `UnsupportedClassVersionError` or a toolchain error | You're not on JDK 21. Point `JAVA_HOME` at a JDK 21 install. |
| Fewer than 60 ticks/s on a large board | Check that you're on `--engine parallel` (the default). Compare with `gol bench --size <n>`. |

## Testing

```
./gradlew build                     # compile + all tests + checks
./gradlew test                      # tests only, all modules
./gradlew :engine:test              # one module (:engine or :cli)
./gradlew :engine:test --tests 'gol.engine.OracleTest'                          # one class
./gradlew :engine:test --tests 'gol.rle.RleParserTest.tooWideReportsPosition'   # one test
./gradlew test --rerun-tasks        # re-run even if nothing changed
```

Reports are written to `engine/build/reports/tests/test/index.html` and `cli/build/reports/tests/test/index.html`, as HTML. Raw JUnit XML is in `*/build/test-results/test/`. The whole suite runs in well under a minute; `OracleTest` is the slowest at a few seconds.

### What each suite proves

| Test | Path | Proves |
|---|---|---|
| `SmokeTest` | `engine/src/test/kotlin/gol/` | JUnit runs at all |
| `PointTest` | `engine/src/test/kotlin/gol/model/` | packed coordinates round-trip, including negative and extreme values |
| `RuleTest` | `engine/src/test/kotlin/gol/model/` | `B3/S23`, `B36/S23`, legacy `23/3` and lowercase rules parse; bad rules and Golly suffixes fail |
| `GridTest` | `engine/src/test/kotlin/gol/model/` | out-of-range access throws; torus ghost cells mirror the opposite edges; snapshots are independent |
| `KnownPatternsTest` | `engine/src/test/kotlin/gol/engine/` | abstract: block, beehive, blinker, glider, wrap and dead-edge behaviour, and the HighLife rule, for any engine |
| `NaiveKnownPatternsTest`, `SequentialKnownPatternsTest`, `ParallelKnownPatternsTest` | `engine/src/test/kotlin/gol/engine/` | the known-pattern suite run on each engine (`NaiveKnownPatternsTest` is declared inside `KnownPatternsTest.kt`) |
| `OracleTest` | `engine/src/test/kotlin/gol/engine/` | the sequential and parallel engines match `NaiveEngine` over 50 generations. It covers sizes 1×1 to 257×129, three densities, both boundaries, and 1 to 4×cores bands, including more bands than rows |
| `AllocationTest` | `engine/src/test/kotlin/gol/engine/` | `SequentialEngine` allocates under 1 KB per tick after warm-up |
| `GenerationsTest` | `engine/src/test/kotlin/gol/stream/` | `generations()` streams emit generation 0 first and reuse the same live grid; snapshots keep a generation |
| `PatternTest` | `engine/src/test/kotlin/gol/dsl/` | patterns normalise, rotate and flip correctly, and drop duplicate cells |
| `DslTest` | `engine/src/test/kotlin/gol/dsl/` | board/pattern DSL placement, wrapping and overflow errors, rule precedence; built-in pattern sizes and RLE round-trips |
| `RleParserTest` | `engine/src/test/kotlin/gol/rle/` | real RLE files parse (Gosper gun, pulsar); errors carry line and column |
| `RleWriterTest` | `engine/src/test/kotlin/gol/rle/` | written RLE wraps at 70 columns and parses back to the same pattern (property test) |
| `GlyphsTest`, `FrameEncoderTest` | `cli/src/test/kotlin/gol/cli/render/` | half-block, braille and overview encoding; a viewport larger than the board never throws |
| `ViewportTest` | `cli/src/test/kotlin/gol/cli/render/` | panning wraps on a torus and clamps on dead edges |
| `FrameDiffTest` | `cli/src/test/kotlin/gol/cli/render/` | only changed character runs are redrawn |
| `LoopStateTest`, `KeyBindingsTest` | `cli/src/test/kotlin/gol/cli/` | tick-rate clamping, pause and step, key mapping including Ctrl+C |
| `RunCommandTest` | `cli/src/test/kotlin/gol/cli/` | flag parsing, rule precedence, preset placement, clean `Error:` messages for bad input |

### Writing tests

- `@Test` functions must return `Unit`. Use a block body `{ … }`: JUnit 5 silently skips a test whose expression body returns a value (`= assertFailsWith { … }`).
- A new `Engine` gets a `KnownPatternsTest` subclass and a case in `OracleTest`, so it is checked against `NaiveEngine`.
- Shared board helpers (`gridOf`, `randomGrid`, `glider10x10`) are in `engine/src/test/kotlin/gol/testutil/Boards.kt`. Sample RLE files are in `engine/src/test/resources/rle/`.

### Benchmarks

```
./gradlew :benchmark:mainBenchmark       # full matrix: 5 sizes × 7 engine settings, about 20 minutes
./gradlew :benchmark:mainP99Benchmark    # p99 at 2000×2000 only, about 5 minutes
```

JSON results land under `benchmark/build/reports/benchmarks/`. The method, the results and how to take a 60-second JFR recording are in [docs/notes/benchmarks.md](docs/notes/benchmarks.md).

## Adding a pattern from LifeWiki

[LifeWiki](https://conwaylife.com/wiki/) publishes nearly every known pattern in RLE format. On a pattern's page, open the RLE file from the pattern files box; files are served from `https://conwaylife.com/patterns/<name>.rle`. Save it from your browser. The site rejects many scripted downloads (`curl` gets HTTP 403). Alternatively, copy the RLE text from the page into a `.rle` file.

A LifeWiki RLE file looks like this:

```
#N Glider
#O Richard K. Guy
#C The smallest, most common, and first discovered spaceship.
x = 3, y = 3, rule = B3/S23
bob$2bo$3o!
```

### 1. Run it directly

```
cli/build/install/gol/bin/gol run --pattern copperhead.rle --width 300 --height 120
```

The pattern is placed centred. The `rule =` in its header applies unless you pass `--rule`. The header must still be a rule the parser can read, though: for a `:T…` suffix or a `LifeHistory` rule, edit the `rule =` line itself (see [Troubleshooting](#troubleshooting)). Make the board comfortably larger than the pattern (the header's `x`/`y`), especially with `--no-wrap`, where a pattern that doesn't fit is an error.

### 2. Use it from code

```kotlin
val grid = board(width = 500, height = 500) {
    rle(x = 100, y = 100, text = File("copperhead.rle").readText())
}
```

`rle()` places the pattern's live cells with their top-left at (x, y). Leading blank rows or columns in a hand-written file are dropped. To keep it as a value, use `Rle.parse(text).pattern`. That gives a `Pattern` you can `rotate`, `flip` and `include` inside `pattern(x, y) { … }`.

### 3. Make it a built-in preset

1. In `engine/src/main/kotlin/gol/dsl/Patterns.kt`, add a val to `object Patterns`. Keep the header line, and use a tight bounding box: no leading blank rows or columns. To fit the RLE body in the Kotlin string:
   - join its lines into one line, because a `"…"` string can't span lines and the parser doesn't need the breaks;
   - escape each `$` as `\$`.
   ```kotlin
   val COPPERHEAD: Pattern = Rle.parse("x = <x>, y = <y>\n<RLE body from LifeWiki>!").pattern
   ```
   Then add a DSL shortcut next to the others: `fun PatternBuilder.copperhead() = include(Patterns.COPPERHEAD)`.
2. In `cli/src/main/kotlin/gol/cli/RunCommand.kt`, add `"copperhead" to Patterns.COPPERHEAD` to `PRESETS`. `--preset` accepts the new name automatically.
3. In `engine/src/test/kotlin/gol/dsl/DslTest.kt`:
   - add `assertEquals(<live-cell count from LifeWiki>, Patterns.COPPERHEAD.size)` to `builtInSizes`;
   - add `Patterns.COPPERHEAD` to the list in `builtInsRoundTrip`.
4. Add the name to the `--preset` row of the flags table in this README.
5. Run `./gradlew build`. The size test catches a mis-copied RLE body, and the round-trip test catches an RLE the writer can't reproduce.

### What the parser accepts

The parser is in `engine/src/main/kotlin/gol/rle/RleParser.kt`.

- `#N` sets the pattern name. Other `#` lines (`#C`, `#O`, `#R`, …) are ignored.
- The header is `x = …, y = …` with an optional `rule = …`. The rule is case-insensitive, so `b3/s23` works.
- Runs may span line breaks. A missing final `!` is tolerated. Any letter other than `b` counts as alive.
- Multi-state files (`.` for dead cells, rules such as `LifeHistory` or `Generations`) are rejected. Use a plain two-state B3/S23 RLE of the pattern instead.
- These are rejected, each with a `line:column` message:
  - a header rule the parser can't read. `--rule` doesn't get around this, because the file's header is still parsed;
  - a `.` or any other unknown character in the body;
  - a live cell outside the header's `x`×`y`;
  - a run count larger than the header's `x` or `y`;
  - a missing header.

## Using the engine as a library

```kotlin
val grid = board(width = 2000, height = 2000, boundary = Boundary.TORUS) {
    rule("B3/S23")
    pattern(x = 10, y = 10) { glider() }
    pattern(x = 100, y = 40) { gosperGliderGun() }
    pattern(x = 500, y = 500) {
        include(Patterns.LWSS.rotate(Rotation.CW90))
        cells("""
            .O.
            ..O
            OOO
        """)
    }
    rle(x = 800, y = 800, text = File("pulsar.rle").readText())
    random(density = 0.25, seed = 42)
}

val engine = ParallelEngine()
grid.generations(engine).take(100).collect { view -> /* view is valid only until this lambda returns */ }
```

`generations()` emits the same live grid every time, so it allocates nothing per generation. To keep a generation, cast the view to `Grid` and call `snapshot()`. Under `Boundary.DEAD`, a pattern placed off the board throws an `IllegalArgumentException` naming the pattern and its position. The DSL is in `engine/src/main/kotlin/gol/dsl/`.

## Manual acceptance checklist

The interactive checks need a real terminal, and no agent has run them. In a 200×60 terminal, run `gol run` with the defaults (2000×2000, random 0.25) and confirm:

- [ ] The status line holds at least 60 ticks/s at 30 fps.
- [ ] `Z` / `z` cycle through all three zoom levels (half-block, braille, overview), and each renders.
- [ ] Arrow keys pan, Space pauses, and `n` steps once while paused.
- [ ] Ctrl+C restores the terminal: cursor visible, normal screen, echo on.

When all four pass, change ADR 001's status from PROPOSED to ACCEPTED.

## Documentation

Project docs live in `docs/`. Start at [docs/README.md](docs/README.md). The design decision record is [ADR 001](docs/adr/001-parallel-engine-and-pattern-dsl.md), and performance measurements are in [docs/notes/benchmarks.md](docs/notes/benchmarks.md).
