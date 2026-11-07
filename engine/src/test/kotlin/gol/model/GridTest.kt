package gol.model

import gol.testutil.gridOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GridTest {
    @Test fun rejectsNonPositiveSize() {
        assertFailsWith<IllegalArgumentException> { Grid(0, 5) }
    }

    @Test fun outOfRangeAccessThrows() {
        val g = Grid(4, 3)
        for ((x, y) in listOf(-1 to 0, 4 to 0, 0 to -1, 0 to 3)) {
            assertFailsWith<IllegalArgumentException> { g[x, y] }
            assertFailsWith<IllegalArgumentException> { g[x, y] = true }
        }
        assertEquals(0, g.population())
    }

    @Test fun torusGhostsMirrorOppositeEdges() {
        val g = gridOf(4, 3, Boundary.TORUS, 0 to 0, 3 to 2)
        g.syncGhosts()
        assertEquals(1, g.front[g.index(4, 0)].toInt())
        assertEquals(1, g.front[g.index(0, 3)].toInt())
        assertEquals(1, g.front[g.index(-1, -1)].toInt())
    }

    @Test fun deadGhostsStayZero() {
        val g = gridOf(3, 3, Boundary.DEAD, 0 to 0)
        g.syncGhosts()
        assertEquals(0, g.front[g.index(-1, -1)].toInt())
    }

    @Test fun torusOneByOne() {
        val g = gridOf(1, 1, Boundary.TORUS, 0 to 0)
        g.syncGhosts()
        assertEquals(9, g.front.sum())
    }

    @Test fun swapAdvancesGeneration() {
        val g = Grid(2, 2)
        g.swap()
        assertEquals(1L, g.generation)
    }

    @Test fun snapshotIsIndependent() {
        val g = gridOf(3, 3, Boundary.TORUS, 1 to 1)
        val s = g.snapshot()
        g[1, 1] = false
        assertTrue(s[1, 1])
        assertEquals(g.generation, s.generation)
    }

    @Test fun rejectsBoardsWhoseBufferWouldOverflowInt() {
        val e = kotlin.test.assertFailsWith<IllegalArgumentException> { Grid(50_000, 50_000) }
        assertTrue(e.message!!.contains("too large"), e.message)
    }
}
