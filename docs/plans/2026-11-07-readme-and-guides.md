# README and Run/Test Guides Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A newcomer can learn what the project is, run it and test it from the docs alone. A short root `README.md` links to a run guide and a test guide.

**Architecture:** CLAUDE.md allows only `CLAUDE.md` and the top-level `README.md` at the root, and bans docs inside modules. So "README files" becomes three files:
- the root `README.md`: overview and quickstart;
- `docs/notes/how-to-run.md`;
- `docs/notes/how-to-test.md`.

Each detailed fact (flag table, key table, manual checklist) lives in exactly one file, and the others link to it.

**Tech Stack:** Markdown; Gradle 9.8.0 wrapper; JDK 21; the `gol` CLI (`cli/build/install/gol/bin/gol`).

**Spec:** The user's request (2026-11-07): "Add README files for overview of this project, how to run, how to test instructions". The documentation convention in `CLAUDE.md` binds. The facts come from the code as merged on `feat/gol-engine-kotlin` (head 12941b3).

## Global Constraints

- Markdown only, kebab-case file names. All docs live in `docs/` except the root `README.md` (CLAUDE.md).
- `docs/README.md` gets a line for every doc added, renamed or removed, in the same commit (CLAUDE.md).
- Docs reference code by path (`engine/src/main/kotlin/...`). They never copy code, apart from shell commands and the existing short DSL usage example.
- Every command printed in a doc is run as written during its task, and the plan states the output that counts as passing.
- No fact appears in two docs. A second mention is a link.
- No test counts or benchmark figures that will go stale. Link `docs/notes/benchmarks.md` for numbers, with the one headline figure in the README as the only exception.
- If a doc stops matching the code, update it in the same change (CLAUDE.md).

## Review Focus

1. **A printed command that doesn't work as written** (stale Gradle task name, wrong path, wrong flag). The reader expects to copy and paste every block. Each task runs every command it prints.
2. **Guide and code drift**: a flag, default or key in the guide that `RunCommand.kt` or `KeyBindings.kt` doesn't have, or the reverse. The reader expects the guide to be complete. Task 1 Step 3 checks every option name mechanically.
3. **Running `gol run` without a real terminal** (IDE run console, `./gradlew :cli:run`, piped stdin). The reader expects to be told it falls back to a fixed-length run without key input. Task 1 documents this and runs it.
4. **Wrong JDK on PATH**, or no JDK 21 at all. The reader expects a prerequisite line and a troubleshooting entry. This is in Task 1 and in the README quickstart.
5. **A long-running command started by surprise.** The full JMH matrix takes about 20 minutes and the oracle tests take seconds. The reader expects the duration up front. Task 2 puts approximate durations next to each slow command.

---

## File structure

```
README.md                      rewrite: overview, quickstart, DSL example, links (Task 3)
docs/notes/how-to-run.md       create: everything about running gol (Task 1)
docs/notes/how-to-test.md      create: everything about testing and verifying (Task 2)
docs/README.md                 modify: index lines (Tasks 1–2), stale ADR status fix (Task 3)
docs/adr/001-parallel-engine-and-pattern-dsl.md   modify: checklist location, lines 5 and 88 (Task 2)
```

---

### Task 1: Run guide

**Files:**
- Create: `docs/notes/how-to-run.md`
- Modify: `docs/README.md` (Notes section)

**Interfaces:**
- Consumes: the flags in `cli/src/main/kotlin/gol/cli/RunCommand.kt`, the `gol bench` flags in `BenchCommand.kt`, the keys in `KeyBindings.kt`, the status line in `GameLoop.kt`, the JVM args in `cli/build.gradle.kts`, the zoom modes in `cli/src/main/kotlin/gol/cli/render/Viewport.kt`, and the presets in `RunCommand.kt`.
- Produces: the headings `## Flags`, `## Keys` and `## Troubleshooting` in `docs/notes/how-to-run.md`, with exactly these titles, so the anchors `#flags`, `#keys` and `#troubleshooting` resolve. Task 3's README links to them.

- [ ] **Step 1: Write the guide.** Use these sections, in this order:
  1. Prerequisites: JDK 21 on PATH; a terminal of at least 80×24, 200×60 recommended.
  2. Install: `./gradlew :cli:installDist`, then `cli/build/install/gol/bin/gol`.
  3. `## Flags`: the `gol run` flag table, moved from the README and re-checked against the code.
  4. Presets and RLE files: rule precedence is `--rule`, then the RLE header, then B3/S23. The `rle()` anchoring note. Point to `engine/src/test/resources/rle/` for samples.
  5. Zoom modes: half-block, braille, overview, and what each shows.
  6. `## Keys`: the key table, moved from the README.
  7. Status line fields.
  8. Non-interactive runs: `--generations N`, IDE consoles, piped stdin, and `./gradlew :cli:run --args='run …'`. Without a TTY there is no key input and the run lasts `--generations` or 1000 ticks.
  9. `gol bench`.
  10. JVM options: ZGC flags and `JAVA_OPTS`.
  11. `## Troubleshooting`: `Error: …` messages and exit status 1; a terminal left raw after `kill -9`, fixed with `reset` or `stty sane`; the wrong JDK.

- [ ] **Step 2: Add the index line.** Under Notes in `docs/README.md`: `- [How to run](notes/how-to-run.md): installing and running gol — flags, presets, keys, zoom modes, non-interactive runs, bench, troubleshooting.`

- [ ] **Step 3: Check flag coverage.** Run:

```bash
grep -oE '"--[a-z-]+' cli/src/main/kotlin/gol/cli/RunCommand.kt cli/src/main/kotlin/gol/cli/BenchCommand.kt \
  | cut -d'"' -f2 | sort -u | while read f; do grep -q -- "\`$f" docs/notes/how-to-run.md || echo "MISSING $f"; done
```

Expected: no output. Also check by hand that every key mapped in `KeyBindings.kt` appears in the key table.

- [ ] **Step 4: Run every printed command.**
  - Run `./gradlew :cli:installDist` and `cli/build/install/gol/bin/gol --help`. Each must exit 0.
  - `gol run --width 200 --height 120 --preset gosper-gun --generations 300 </dev/null` must exit 0.
  - `gol run --rule foo` must print `Error:` and exit 1.
  - `gol bench --size 500 --ticks 200 --engine sequential` must print ticks/s and exit 0.
  - The `./gradlew :cli:run --args=…` example must exit 0 with `--generations 50`.

  Record the exit codes in the commit body.

- [ ] **Step 5: Commit.** Message: `docs: add how-to-run guide`.

---

### Task 2: Test guide

**Files:**
- Create: `docs/notes/how-to-test.md`
- Modify: `docs/README.md` (Notes section), `docs/adr/001-parallel-engine-and-pattern-dsl.md:5` and `:88`

**Interfaces:**
- Consumes: the test files under `engine/src/test/kotlin/gol/` and `cli/src/test/kotlin/gol/cli/`; the benchmark tasks `:benchmark:mainBenchmark` and `:benchmark:mainP99Benchmark` (configurations `main`/`p99` in `benchmark/build.gradle.kts`); the JFR method in `docs/notes/benchmarks.md`; the "Manual acceptance checklist" section currently in `README.md`.
- Produces: the anchor `#manual-acceptance-checklist` in `docs/notes/how-to-test.md`. The ADR (this task) and the README (Task 3) link to it.

- [ ] **Step 1: Write the guide.** Use these sections, in this order:
  1. Everything: `./gradlew build`.
  2. Tests only: `./gradlew test`.
  3. One module: `./gradlew :engine:test`, `./gradlew :cli:test`.
  4. One class: `./gradlew :engine:test --tests 'gol.engine.OracleTest'`.
  5. One test: `./gradlew :engine:test --tests 'gol.rle.RleParserTest.tooWideReportsPosition'`.
  6. Forcing a re-run: `--rerun-tasks`, or `./gradlew :engine:cleanTest :engine:test`.
  7. Reports: `*/build/reports/tests/test/index.html` and `*/build/test-results/test/*.xml`.
  8. A suite map: a table with one row per test file under `engine/src/test` and `cli/src/test`, giving its path and the one-line claim it proves. For example, `OracleTest` checks every fast engine against `NaiveEngine` across sizes, densities, boundaries and band counts, and `AllocationTest` checks < 1 KB/tick.
  9. Writing tests:
     - `@Test` functions return Unit, using block bodies, because JUnit skips non-void tests.
     - A new `Engine` gets a `KnownPatternsTest` subclass and an `OracleTest` case.
     - Helpers live in `engine/src/test/kotlin/gol/testutil/Boards.kt`.
  10. Performance checks: the JMH commands, with approximate durations (`mainBenchmark` about 20 min, `mainP99Benchmark` about 3 min). The JFR recipe is a link to `docs/notes/benchmarks.md`, not a copy.
  11. `## Manual acceptance checklist`: move the section from `README.md` verbatim.

- [ ] **Step 2: Repoint the ADR.** In `docs/adr/001-parallel-engine-and-pattern-dsl.md`, change "the manual acceptance checklist in README.md" (line 5) and "the interactive checklist is in `README.md`" (line 88) to point to `docs/notes/how-to-test.md#manual-acceptance-checklist`.

- [ ] **Step 3: Add the index line.** Under Notes in `docs/README.md`: `- [How to test](notes/how-to-test.md): running the whole suite, one module, class or test; reports; what each suite proves; benchmarks and the manual acceptance checklist.`

- [ ] **Step 4: Check the suite map is complete.** Run:

```bash
find engine/src/test/kotlin cli/src/test/kotlin -name '*Test.kt' -exec basename {} .kt \; | sort -u \
  | while read t; do grep -q "$t" docs/notes/how-to-test.md || echo "MISSING $t"; done
```

Expected: no output.

- [ ] **Step 5: Run every printed command except the two JMH tasks.**
  - `./gradlew build`, `./gradlew test`, both module commands, the class command and `--rerun-tasks` must each print `BUILD SUCCESSFUL`.
  - For the single-test command, check that `engine/build/test-results/test/TEST-gol.rle.RleParserTest.xml` reports `tests="1"`.
  - The reports path must exist after `./gradlew test`.
  - For JMH, only check that the task names exist: `./gradlew :benchmark:tasks --all | grep -E 'mainBenchmark|mainP99Benchmark'` must list both.

- [ ] **Step 6: Commit.** Message: `docs: add how-to-test guide and move the manual checklist`.

---

### Task 3: Root README as overview and quickstart

**Files:**
- Modify: `README.md` (rewrite), `docs/README.md` (line 7)

**Interfaces:**
- Consumes: the anchors `#flags`, `#keys` and `#troubleshooting` from Task 1, and `#manual-acceptance-checklist` from Task 2.

- [ ] **Step 1: Rewrite `README.md`.** Use these sections, in this order:
  1. What it is: two sentences, and the headline figure "2000×2000 in about 0.9 ms per tick on an M1 Pro" linking to `docs/notes/benchmarks.md`.
  2. Modules: `:engine`, `:cli` and `:benchmark`, one line each with its path.
  3. Quickstart: prerequisite JDK 21, then:

     ```
     ./gradlew build
     ./gradlew :cli:installDist
     cli/build/install/gol/bin/gol run --preset gosper-gun --width 200 --height 60
     ```

     Then "Press `q` to quit."
  4. Running: one paragraph and a link to `docs/notes/how-to-run.md`.
  5. Testing: one paragraph and a link to `docs/notes/how-to-test.md`, including the manual checklist link.
  6. Using the engine as a library: keep the existing DSL example and the `generations()` lifetime comment.
  7. Documentation: link `docs/README.md` and the ADR, noting the ADR status is PROPOSED pending the manual checklist.

  Remove the flag table, key table, benchmark commands and checklist; they now live in the guides.

- [ ] **Step 2: Fix the stale index entry.** In `docs/README.md:7`, change the ADR entry's status from "ACCEPTED" to "PROPOSED (moves to ACCEPTED after the manual acceptance checklist)".

- [ ] **Step 3: Check the links.** Run:

```bash
for f in README.md docs/README.md docs/notes/how-to-run.md docs/notes/how-to-test.md docs/adr/001-parallel-engine-and-pattern-dsl.md; do
  grep -oE '\]\(([^)#]+)' "$f" | sed 's/](//' | grep -v '^https\?:' | while read l; do
    [ -e "$(dirname "$f")/$l" ] || echo "BROKEN $f -> $l"; done; done
```

Expected: no output. Also check that every `#anchor` used matches a heading in its target file.

- [ ] **Step 4: Check for duplication.** `grep -c -- '--generations' README.md` must be 0, and `grep -c '^## Manual acceptance checklist' README.md` must be 0. A link to the checklist is fine. Then run the three quickstart commands. The `gol run` line takes the no-TTY fallback under an agent, so use `--generations 50 </dev/null`. It must exit 0.

- [ ] **Step 5: Commit.** Message: `docs: slim README to overview and quickstart linking the guides`.
