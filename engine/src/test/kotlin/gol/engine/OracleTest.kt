package gol.engine

import gol.model.Boundary
import gol.testutil.randomGrid
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class OracleTest {
    @Test
    fun sequentialMatchesNaive() {
        forEachCase { size, density, boundary ->
            val a = randomGrid(size.first, size.second, density, seed = 1, boundary)
            val b = a.snapshot()
            val sequential = SequentialEngine()
            repeat(50) { gen ->
                runBlocking { NaiveEngine().step(a) }
                sequential.stepBlocking(b)
                assertEquals(a.liveCells(), b.liveCells(), "$size d=$density $boundary gen=$gen")
            }
        }
    }

    @Test
    fun parallelMatchesNaive() {
        val cores = Runtime.getRuntime().availableProcessors()
        for (bands in listOf(1, 2, 3, 7, cores, 4 * cores))
            forEachCase { size, density, boundary ->
                assertParallelMatchesNaive(
                    randomGrid(size.first, size.second, density, seed = 1, boundary),
                    ParallelEngine(bands, parallelThreshold = 0),
                    "$size d=$density $boundary bands=$bands",
                )
            }
    }

    @Test
    fun moreBandsThanRows() {
        val grid = randomGrid(5, 3, 0.5, seed = 1, Boundary.TORUS)
        assertParallelMatchesNaive(grid, ParallelEngine(bands = 16, parallelThreshold = 0), "5x3 bands=16")
    }

    @Test
    fun belowThresholdUsesSequentialPath() {
        val grid = randomGrid(8, 8, 0.5, seed = 1, Boundary.TORUS)
        assertParallelMatchesNaive(grid, ParallelEngine(bands = 4, parallelThreshold = Int.MAX_VALUE), "8x8 threshold=MAX")
    }

    private fun forEachCase(block: (size: Pair<Int, Int>, density: Double, boundary: Boundary) -> Unit) {
        for (size in listOf(1 to 1, 3 to 3, 7 to 13, 64 to 64, 257 to 129))
            for (density in listOf(0.1, 0.5, 0.9))
                for (boundary in Boundary.entries) block(size, density, boundary)
    }

    private fun assertParallelMatchesNaive(initial: gol.model.Grid, engine: Engine, label: String) {
        val expected = initial
        val actual = initial.snapshot()
        repeat(50) { gen ->
            runBlocking {
                NaiveEngine().step(expected)
                engine.step(actual)
            }
            assertEquals(expected.liveCells(), actual.liveCells(), "$label gen=$gen")
        }
    }
}
