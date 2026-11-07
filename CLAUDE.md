# Game of Life Engine (Kotlin)

High-performance Game of Life engine with a pattern DSL, RLE support and a terminal renderer.

## Documentation convention

All project documentation lives in `docs/` at the repository root. Never create docs elsewhere
(no stray `NOTES.md`, `PLAN.md`, etc. at the root or inside modules).

- `docs/README.md` — index of every doc. Add a line here whenever a doc is added, renamed or removed.
- `docs/adr/` — Architecture Decision Records, named `NNN-short-title.md` (e.g. `001-parallel-engine-and-pattern-dsl.md`).
  Status line at the top: `PROPOSED` | `ACCEPTED` | `SUPERSEDED by NNN`.
- `docs/plans/` — implementation plans, named `YYYY-MM-DD-short-title.md`.
- `docs/notes/` — anything else (benchmark results, investigations, how-tos).

Rules:
- Markdown only, kebab-case file names.
- Docs reference code by path (`engine/src/main/kotlin/...`), not by copying it.
- When code changes invalidate a doc, update the doc in the same change.

Exceptions: `CLAUDE.md` and the top-level `README.md` stay at the root.
