package gol.engine

import gol.model.Grid

/** Single-threaded branch-free engine built on [stepRows]. Allocates nothing per tick. */
class SequentialEngine : Engine {
    override suspend fun step(grid: Grid) {
        stepBlocking(grid)
    }

    /**
     * Synchronous single-generation step, used by `generationsBlocking` and benchmarks. Skips
     * coroutine dispatch, so it is the cheapest way to advance a [Grid] on the calling thread.
     */
    fun stepBlocking(grid: Grid) {
        grid.syncGhosts()
        stepRows(grid.front, grid.back, grid.stride, grid.width, 0, grid.height, grid.rule.table)
        grid.swap()
    }
}
