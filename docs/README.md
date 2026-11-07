# Documentation index

Every project doc lives in this folder. See the convention in `../CLAUDE.md`.

## ADRs (`adr/`)

_None yet._ ADR 001 (High-Performance Parallel Engine & Pattern DSL) is referenced by the plan but not yet in the repo.

## Plans (`plans/`)

- [2026-11-07 — GoL engine (Kotlin) task plan](plans/2026-11-07-gol-engine-kotlin.md): 16 TDD tasks; implements the spec below with 9 corrections.

Spec (Claude Docs): [Game of Life Engine — Kotlin Implementation Plan](https://claude.ai/artifact/LZBp3ZCPM5unNveUbDRuJa)

## Notes (`notes/`)

- [2026-11-07 — Step benchmark matrix](notes/benchmarks.md): Sequential vs Parallel engine across board sizes and band counts, p99 at 2000x2000, and the measured `ParallelEngine` defaults.
