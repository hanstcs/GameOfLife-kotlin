# Documentation index

Every project doc lives in this folder. See the convention in `../CLAUDE.md`.

## ADRs (`adr/`)

- [001 — Parallel engine and pattern DSL](adr/001-parallel-engine-and-pattern-dsl.md): ACCEPTED; decision, measured numbers, deviations and acceptance criteria.

## Plans (`plans/`)

- [2026-11-07 — GoL engine (Kotlin) task plan](plans/2026-11-07-gol-engine-kotlin.md): 16 TDD tasks; implements the spec below with 9 corrections.
- [2026-11-07 — README and run/test guides](plans/2026-11-07-readme-and-guides.md): 3 tasks; slim root README plus `docs/notes/how-to-run.md` and `docs/notes/how-to-test.md`.

Spec (Claude Docs): [Game of Life Engine — Kotlin Implementation Plan](https://claude.ai/artifact/LZBp3ZCPM5unNveUbDRuJa)

## Notes (`notes/`)

- [2026-11-07 — Step benchmark matrix](notes/benchmarks.md): Sequential vs Parallel engine across board sizes and band counts, p99 at 2000x2000, the 60 s JFR GC/allocation result, and the measured `ParallelEngine` defaults.
