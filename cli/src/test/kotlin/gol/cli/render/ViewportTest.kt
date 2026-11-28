package gol.cli.render

import gol.model.Boundary
import gol.model.Grid
import kotlin.test.Test
import kotlin.test.assertEquals

class ViewportTest {
    @Test
    fun panPastEdgeWrapsOnTorus() {
        val vp = Viewport(5, 5)
        vp.pan(-1, 0, Grid(10, 10, Boundary.TORUS))
        assertEquals(9, vp.originX)
    }

    @Test
    fun panPastEdgeClampsOnDead() {
        val vp = Viewport(5, 5)
        vp.pan(-1, 0, Grid(10, 10, Boundary.DEAD))
        assertEquals(0, vp.originX)
    }
}
