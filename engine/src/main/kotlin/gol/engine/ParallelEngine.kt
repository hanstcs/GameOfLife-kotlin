package gol.engine

import gol.model.Grid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Splits the board into disjoint row bands and steps each on [dispatcher]. Workers read the shared
 * source buffer and write disjoint row ranges of the destination, so no locking is needed.
 * Boards smaller than [parallelThreshold] cells (or `bands == 1`) take the single-band path.
 *
 * Defaults come from measurements in `docs/notes/benchmarks.md`: `bands` is 4 per core (best average at
 * 2000x2000) and `parallelThreshold` is 512x512, the first measured size where parallel beats sequential.
 */
class ParallelEngine(
    private val bands: Int = 4 * Runtime.getRuntime().availableProcessors(),
    private val parallelThreshold: Int = 512 * 512,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : Engine {
    init {
        require(bands >= 1) { "bands must be >= 1, was $bands" }
        require(parallelThreshold >= 0) { "parallelThreshold must be >= 0, was $parallelThreshold" }
    }

    override suspend fun step(grid: Grid) {
        grid.syncGhosts()
        // Capture everything once: workers use only these locals, never the Grid.
        val table = grid.rule.table
        val src = grid.front
        val dst = grid.back
        val stride = grid.stride
        val width = grid.width
        val height = grid.height
        if (bands == 1 || width * height < parallelThreshold) {
            stepRows(src, dst, stride, width, 0, height, table)
        } else {
            val rowsPerBand = (height + bands - 1) / bands
            coroutineScope {
                for (b in 0 until bands) {
                    val from = b * rowsPerBand
                    val to = minOf(height, from + rowsPerBand)
                    if (from < to) launch(dispatcher) {
                        stepRows(src, dst, stride, width, from, to, table)
                    }
                }
            }
        }
        grid.swap()
    }
}
