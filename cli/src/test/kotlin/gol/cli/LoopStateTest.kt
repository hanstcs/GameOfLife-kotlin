package gol.cli

import gol.cli.render.Viewport
import gol.cli.render.ZoomMode
import gol.model.Boundary
import gol.model.Grid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoopStateTest {
    private val vp = Viewport(80, 24)
    private val board = Grid(200, 200, Boundary.TORUS)

    @Test fun tpsClampsLow() {
        val s = LoopState(tps = 1)
        repeat(5) { s.apply(Slower, vp, board) }
        assertEquals(1, s.tps)
    }

    @Test fun tpsClampsHigh() {
        val s = LoopState(tps = 200)
        repeat(100) { s.apply(Faster, vp, board) }
        assertEquals(240, s.tps)
    }

    @Test fun constructorClamps() {
        assertEquals(240, LoopState(tps = 1000).tps)
        assertEquals(1, LoopState(tps = 0).tps)
    }

    @Test fun spaceTogglesPause() {
        assertEquals(TogglePause, keyMap(com.github.ajalt.mordant.input.KeyboardEvent(" ")))
        val s = LoopState(tps = 60)
        s.apply(TogglePause, vp, board)
        assertTrue(s.paused)
        s.apply(TogglePause, vp, board)
        assertFalse(s.paused)
    }

    @Test fun nOnlyStepsWhenPaused() {
        val s = LoopState(tps = 60)
        s.apply(StepOnce, vp, board)
        assertFalse(s.stepOnce)
        s.apply(TogglePause, vp, board)
        s.apply(StepOnce, vp, board)
        assertTrue(s.stepOnce)
    }

    @Test fun reseedAndQuitSetFlags() {
        val s = LoopState(tps = 60)
        s.apply(Reseed, vp, board)
        s.apply(Quit, vp, board)
        assertTrue(s.reseed)
        assertTrue(s.quit)
    }

    @Test fun panMovesByEighthOfVisibleCells() {
        val v = Viewport(80, 24).also { it.mode = ZoomMode.HALF_BLOCK }
        val s = LoopState(tps = 60)
        s.apply(Pan(1, 1), v, board)
        assertEquals(10, v.originX) // 80 * 1 / 8
        assertEquals(6, v.originY) // 24 * 2 / 8
    }
}
