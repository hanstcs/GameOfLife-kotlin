package gol.cli.render

import gol.model.Boundary
import gol.model.Grid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class FrameEncoderTest {
    private fun encode(board: Grid, vp: Viewport): CharArray {
        val out = CharArray(vp.cols * vp.rows)
        FrameEncoder().encode(board, vp, out)
        return out
    }

    @Test
    fun brailleLayout() {
        val g = Grid(8, 8, Boundary.DEAD)
        g[1, 3] = true
        val vp = Viewport(4, 2).also { it.mode = ZoomMode.BRAILLE }
        val out = encode(g, vp)
        assertEquals('⢀', out[0])
        assertTrue((1 until out.size).all { out[it] == '⠀' })
    }

    @Test
    fun viewportLargerThanBoardDead() {
        val g = Grid(4, 4, Boundary.DEAD)
        for (x in 0 until 4) for (y in 0 until 4) g[x, y] = true
        val vp = Viewport(200, 60)
        val out = encode(g, vp)
        for (r in 0 until 60) for (c in 0 until 200) {
            if (c >= 4 || r >= 2) assertEquals(' ', out[r * 200 + c], "($c,$r)")
        }
        assertEquals('█', out[0])
    }

    @Test
    fun viewportLargerThanBoardTorus() {
        val g = Grid(4, 4, Boundary.TORUS)
        g[0, 0] = true
        val vp = Viewport(200, 60)
        val out = encode(g, vp)
        assertEquals(out[0], out[4])
        assertEquals('▀', out[4])
        assertEquals(out[0], out[8])
    }

    @Test
    fun overviewOrReduces() {
        val g = Grid(2000, 2000, Boundary.DEAD)
        g[1999, 1999] = true
        val vp = Viewport(200, 60).also { it.mode = ZoomMode.OVERVIEW }
        val out = encode(g, vp)
        assertNotEquals('⠀', out[55 * 200 + 199])
        assertTrue((0 until 60).any { out[it * 200 + 199] != '⠀' })
    }
}
