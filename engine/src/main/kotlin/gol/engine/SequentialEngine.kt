package gol.engine

import gol.model.Grid

/** Single-threaded branch-free engine built on [stepRows]. Allocates nothing per tick. */
class SequentialEngine : Engine {
    override suspend fun step(grid: Grid) {
        stepBlocking(grid)
    }

    internal fun stepBlocking(grid: Grid) {
        grid.syncGhosts()
        stepRows(grid.front, grid.back, grid.stride, grid.width, 0, grid.height, grid.rule.table)
        grid.swap()
    }
}
