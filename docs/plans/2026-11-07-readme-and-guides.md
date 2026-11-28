# Root README Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One root `README.md` that explains the project, how to run it, how to test it, and how to add a new pattern from LifeWiki.

**Architecture:** A single file at the root, which CLAUDE.md allows. The user revised the scope on 2026-11-07 from a README plus two guides in `docs/notes/` to one README, so no new docs are added under `docs/`. The README references code by path and links `docs/` for depth: the ADR and the benchmark notes.

**Tech Stack:** Markdown; Gradle 9.8.0 wrapper; JDK 21; the `gol` CLI (`cli/build/install/gol/bin/gol`).

**Spec:** The user's requests (2026-11-07):
- "Add README files for overview of this project, how to run, how to test instructions"
- revised to "single README.md file at root project to explain the project, how to run, to test, to add new glider/pattern from life wiki".

The `CLAUDE.md` documentation convention binds. Facts come from the code on `feat/gol-engine-kotlin`.

## Global Constraints

- Markdown only. The README is the only doc outside `docs/` apart from `CLAUDE.md`.
- Reference code by path. The only code shown is shell commands, the existing DSL usage example, and the one-line `Patterns.kt` and `PRESETS` entries a contributor adds.
- Every printed command is run as written, and its pass condition is checked.
- No test counts. Benchmark figures appear only as the one headline number, linked to `docs/notes/benchmarks.md`.
- `docs/README.md` stays accurate: fix its stale ADR status (it says ACCEPTED; the ADR says PROPOSED).

## Review Focus

1. **A printed command that doesn't work as written.** Step 3 runs every one.
2. **Flag or key drift against `RunCommand.kt` / `BenchCommand.kt` / `KeyBindings.kt`.** Step 2 checks every flag mechanically.
3. **A LifeWiki RLE the parser rejects.** Golly's `:T` bounded-grid suffix, a non-Life rule, and a pattern bigger than the board under `--no-wrap` each get a troubleshooting line, with the real error text.
4. **Running without a TTY** (IDE console, `:cli:run`, piped stdin). The README says it falls back to a fixed-length run with no keys.
5. **LifeWiki blocking scripted downloads.** `curl` on conwaylife.com returned 403 during planning, so the README says to download through the browser.

---

### Task 1: Root README

**Files:**
- Modify: `README.md` (rewrite), `docs/README.md:7` (ADR status)

**Interfaces:**
- Consumes:
  - flags (`RunCommand.kt`, `BenchCommand.kt`), keys (`KeyBindings.kt`), the status line (`GameLoop.kt`), the JVM args (`cli/build.gradle.kts`);
  - `PRESETS` (`RunCommand.kt`), `Patterns` + `PatternBuilder.*()` extensions (`engine/src/main/kotlin/gol/dsl/Patterns.kt`);
  - the `DslTest.builtInSizes` / `builtInsRoundTrip` tests;
  - the test files under `engine/src/test` and `cli/src/test`, and the benchmark tasks `:benchmark:mainBenchmark` / `:benchmark:mainP99Benchmark`.
- Produces: the README heading `## Manual acceptance checklist`, which `docs/adr/001-parallel-engine-and-pattern-dsl.md:5,88` already point at.

- [ ] **Step 1: Write `README.md`.** Use these sections, in order:
  1. Overview: what it is, the modules with paths, and the headline figure linked to `docs/notes/benchmarks.md`.
  2. Prerequisites.
  3. Quickstart.
  4. Running:
     - flags table, presets, keys, zoom modes, status line;
     - non-interactive runs, `gol bench`, JVM options;
     - troubleshooting.
  5. Testing:
     - all, one module, one class, one test, forcing a re-run;
     - reports;
     - a suite map with one row per `*Test.kt`;
     - conventions for writing tests;
     - benchmarks with durations.
  6. Adding a pattern from LifeWiki:
     - (a) run a downloaded RLE with `--pattern`;
     - (b) place it in the DSL with `rle()`;
     - (c) make it a built-in. Add a `Patterns` val, a `PatternBuilder` extension and a `PRESETS` entry, then extend `DslTest.builtInSizes` and `builtInsRoundTrip`.
     - Also note what the parser accepts and rejects.
  7. Library usage: the existing DSL example.
  8. Manual acceptance checklist.
  9. Documentation links.

- [ ] **Step 2: Check flag and suite coverage.** Run:

```bash
grep -oE '"--[a-z-]+' cli/src/main/kotlin/gol/cli/RunCommand.kt cli/src/main/kotlin/gol/cli/BenchCommand.kt | cut -d'"' -f2 | sort -u \
  | while read f; do grep -q -- "\`$f" README.md || echo "MISSING $f"; done
find engine/src/test/kotlin cli/src/test/kotlin -name '*Test.kt' -exec basename {} .kt \; | sort -u \
  | while read t; do grep -q "$t" README.md || echo "MISSING $t"; done
```

Expected: no output. Before the rewrite, it lists every flag-less or suite-less gap (RED).

- [ ] **Step 3: Run every printed command.**
  - Each of `./gradlew build`, `test`, `:engine:test`, `:cli:test`, the `--tests` class and method forms, and `--rerun-tasks` must print `BUILD SUCCESSFUL`. The method form's XML must report `tests="1"`.
  - `./gradlew :benchmark:tasks --all` must list both JMH tasks.
  - `gol --help` must exit 0.
  - The quickstart `gol run`, with `--generations 50 </dev/null` under an agent, must exit 0.
  - `--pattern` on a LifeWiki-format RLE must exit 0.
  - `--rule foo` must print `Error:` and exit 1.
  - `gol bench --size 500 --ticks 200 --engine sequential` must exit 0.
  - `./gradlew :cli:run --args='run --width 40 --height 20 --generations 20'` must exit 0.

- [ ] **Step 4: Check links.** Every relative link in `README.md` resolves to an existing file.

- [ ] **Step 5: Commit.** Message: `docs: rewrite README with run, test and LifeWiki pattern guides`.
