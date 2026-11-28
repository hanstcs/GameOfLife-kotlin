package gol.cli

import com.github.ajalt.mordant.input.KeyboardEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KeyBindingsTest {
    private fun key(k: String, ctrl: Boolean = false) = keyMap(KeyboardEvent(k, ctrl = ctrl))

    @Test fun ctrlCQuits() {
        assertEquals(Quit, key("c", ctrl = true))
        assertEquals(Quit, key("q"))
    }

    @Test fun plainCCentres() {
        assertEquals(Centre, key("c"))
    }

    @Test fun keysForPanZoom() {
        assertEquals(Pan(-1, 0), key("ArrowLeft"))
        assertEquals(Pan(1, 0), key("ArrowRight"))
        assertEquals(Pan(0, -1), key("ArrowUp"))
        assertEquals(Pan(0, 1), key("ArrowDown"))
        assertEquals(Pan(-1, 0), key("h"))
        assertEquals(Pan(0, 1), key("j"))
        assertEquals(Pan(0, -1), key("k"))
        assertEquals(Pan(1, 0), key("l"))
        assertEquals(ZoomIn, key("z"))
        assertEquals(ZoomOut, key("Z"))
        assertEquals(Centre, key("c"))
        assertEquals(Reseed, key("r"))
    }

    @Test fun rateAndStepKeys() {
        assertEquals(Faster, key("+"))
        assertEquals(Faster, key("="))
        assertEquals(Slower, key("-"))
        assertEquals(StepOnce, key("n"))
        assertNull(key("x"))
    }
}
