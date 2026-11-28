package gol.engine

import gol.model.Boundary
import gol.model.Grid
import gol.model.Point
import gol.model.Rule
import gol.testutil.gridOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

abstract class KnownPatternsTest {
    abstract fun engine(): Engine

    private fun Grid.step(n: Int) {
        val e = engine()
        runBlocking { repeat(n) { e.step(this@step) } }
    }

    private fun cells(vararg c: Pair<Int, Int>): Set<Point> = c.map { (x, y) -> Point(x, y) }.toSet()

    private val glider = arrayOf(1 to 0, 2 to 1, 0 to 2, 1 to 2, 2 to 2)

    @Test
    fun blockIsStill() {
        val g = gridOf(6, 6, Boundary.TORUS, 1 to 1, 2 to 1, 1 to 2, 2 to 2)
        val start = g.liveCells()
        g.step(1)
        assertEquals(start, g.liveCells())
    }

    @Test
    fun beehiveIsStill() {
        val live = arrayOf(1 to 0, 2 to 0, 0 to 1, 3 to 1, 1 to 2, 2 to 2).map { (x, y) -> x + 1 to y + 1 }
        val g = gridOf(8, 8, Boundary.TORUS, *live.toTypedArray())
        val start = g.liveCells()
        g.step(1)
        assertEquals(start, g.liveCells())
    }

    @Test
    fun blinkerHasPeriod2() {
        val g = gridOf(5, 5, Boundary.TORUS, 1 to 2, 2 to 2, 3 to 2)
        val start = g.liveCells()
        g.step(1)
        assertEquals(cells(2 to 1, 2 to 2, 2 to 3), g.liveCells())
        g.step(1)
        assertEquals(start, g.liveCells())
    }

    @Test
    fun gliderShiftsAfter4() {
        val g = gridOf(10, 10, Boundary.TORUS, *glider)
        g.step(4)
        assertEquals(cells(*glider.map { (x, y) -> x + 1 to y + 1 }.toTypedArray()), g.liveCells())
    }

    @Test
    fun gliderWrapsTorus16() {
        val g = gridOf(16, 16, Boundary.TORUS, *glider)
        val start = g.liveCells()
        g.step(64)
        assertEquals(start, g.liveCells())
    }

    @Test
    fun gliderDiesAtDeadEdge() {
        val live = glider.map { (x, y) -> x + 13 to y + 13 }
        val g = gridOf(16, 16, Boundary.DEAD, *live.toTypedArray())
        g.step(60)
        assertEquals(cells(14 to 14, 15 to 14, 14 to 15, 15 to 15), g.liveCells())
    }

    @Test
    fun highLifeReplicatorBirth() {
        val ring = arrayOf(1 to 1, 2 to 1, 3 to 1, 1 to 2, 3 to 2, 1 to 3) // 6 neighbours of (2,2)
        val highLife = gridOf(5, 5, Boundary.TORUS, *ring)
        highLife.rule = Rule.parse("B36/S23")
        highLife.step(1)
        assertTrue(highLife[2, 2])

        val conway = gridOf(5, 5, Boundary.TORUS, *ring)
        conway.step(1)
        assertFalse(conway[2, 2])
    }
}

class NaiveKnownPatternsTest : KnownPatternsTest() {
    override fun engine(): Engine = NaiveEngine()
}
