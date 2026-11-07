package gol.engine

import gol.model.Boundary
import gol.testutil.randomGrid
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class OracleTest {
    @Test
    fun sequentialMatchesNaive() {
        for (size in listOf(1 to 1, 3 to 3, 7 to 13, 64 to 64, 257 to 129))
            for (density in listOf(0.1, 0.5, 0.9))
                for (boundary in Boundary.entries) {
                    val a = randomGrid(size.first, size.second, density, seed = 1, boundary)
                    val b = a.snapshot()
                    repeat(50) { gen ->
                        runBlocking { NaiveEngine().step(a) }
                        SequentialEngine().stepBlocking(b)
                        assertEquals(a.liveCells(), b.liveCells(), "$size d=$density $boundary gen=$gen")
                    }
                }
    }
}
