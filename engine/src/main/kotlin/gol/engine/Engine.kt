package gol.engine

import gol.model.Grid

/** Advances a [Grid] by one generation per [step] call. */
interface Engine {
    suspend fun step(grid: Grid)
}
