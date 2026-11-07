# Game of Life engine (Kotlin)

A high-performance Conway's Game of Life engine with a parallel stepper, a pattern DSL, RLE import/export and a terminal renderer. On an Apple M1 Pro a 2000x2000 board steps in about 0.9 ms with the parallel engine.

Modules: `:engine` (pure Kotlin library), `:cli` (the `gol` command), `:benchmark` (JMH).

## Build and test

```
./gradlew build
```

Requires JDK 21 (the Gradle wrapper handles the rest).

## Run

```
./gradlew :cli:installDist
cli/build/install/gol/bin/gol run [flags]
```

| Flag | Meaning | Default |
|---|---|---|
| `--width`, `--height` | board size | 2000 |
| `--pattern FILE` | RLE file, placed centred | none |
| `--preset NAME` | `glider`, `lwss`, `gosper-gun`, `pulsar`, `r-pentomino`, `acorn`; placed centred | none |
| `--random D` | random fill density; used at 0.25 when no pattern or preset is given | none |
| `--seed N` | seed for the random fill | 42 |
| `--rule R` | rule such as `B3/S23`; overrides an RLE header | `B3/S23` |
| `--wrap` / `--no-wrap` | torus or dead edges | torus |
| `--engine` | `parallel` or `sequential` | parallel |
| `--tps N` | ticks per second, clamped to 1..240 | 60 |
| `--fps N` | render frame cap | 30 |
| `--generations N` | quit after N ticks (non-interactive) | run until quit |

`--pattern` and `--preset` are mutually exclusive. `--random` must be in 0.0..1.0. Bad input (an unparsable RLE file, an invalid rule, a pattern that does not fit a `--no-wrap` board) prints `Error: <message>` and exits with status 1.

`gol` targets JDK 21. Its launcher passes `-XX:+UseZGC -XX:+ZGenerational` (with `-XX:+IgnoreUnrecognizedVMOptions`, so JDK 24+ still starts); on JDK 23 and later `-XX:+UseZGC` is generational by default.

### Keys

| Key | Action |
|---|---|
| Space | pause / resume |
| `n` | step once (while paused) |
| `+` / `=`, `-` | faster, slower |
| arrows or `h` `j` `k` `l` | pan |
| `z`, `Z` | zoom in, zoom out (half-block, braille, overview) |
| `c` | centre the viewport |
| `r` | reseed |
| `q`, Ctrl+C | quit |

## Pattern DSL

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
grid.generations(engine).take(100).collect { view -> /* valid until this lambda returns */ }
```

`rle(x, y, text)` anchors the normalised pattern at (x, y), not the RLE header's `x`/`y` box, so leading blank rows or columns in a hand-written RLE are dropped.

The DSL lives in `engine/src/main/kotlin/gol/dsl/`. A pattern placed off a DEAD board throws an `IllegalArgumentException` naming the pattern and position.

## Benchmarks

Headless throughput:

```
cli/build/install/gol/bin/gol bench --size 2000 --ticks 1000 --engine parallel
```

JMH (average time and the p99 configuration):

```
./gradlew :benchmark:mainBenchmark :benchmark:mainP99Benchmark
```

Results and method: `docs/notes/benchmarks.md`.

## Manual acceptance checklist

The interactive checks need a real terminal and have not been run by an agent. In a 200x60 terminal, run `gol run` (2000x2000, random 0.25, the defaults) and confirm:

- [ ] The status line holds at least 60 ticks/s at 30 fps.
- [ ] `z` / `Z` cycle through all three zoom levels (half-block, braille, overview) and each renders.
- [ ] Arrow keys pan, Space pauses, `n` steps once while paused.
- [ ] Ctrl+C restores the terminal (cursor visible, normal screen, echo on).

## Documentation

Docs live in `docs/`; start at `docs/README.md`. The design decision record is `docs/adr/001-parallel-engine-and-pattern-dsl.md`.
