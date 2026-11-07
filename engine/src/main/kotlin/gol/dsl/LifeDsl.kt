package gol.dsl

import gol.model.Boundary
import gol.model.Grid

/** Scope marker: stops `cell()` inside `pattern { }` silently resolving to the outer [BoardBuilder]. */
@DslMarker
annotation class LifeDsl

/** Builds a [Grid] at generation 0. Operations in [block] apply in declaration order. */
fun board(
    width: Int,
    height: Int,
    boundary: Boundary = Boundary.TORUS,
    block: BoardBuilder.() -> Unit,
): Grid = BoardBuilder(width, height, boundary).apply(block).build()
