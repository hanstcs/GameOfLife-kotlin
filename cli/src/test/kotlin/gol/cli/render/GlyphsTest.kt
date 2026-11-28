package gol.cli.render

import kotlin.test.Test
import kotlin.test.assertEquals

class GlyphsTest {
    @Test
    fun halfBlockGlyphs() {
        assertEquals(
            listOf(' ', '▀', '▄', '█'),
            listOf(
                Glyphs.halfBlock(false, false),
                Glyphs.halfBlock(true, false),
                Glyphs.halfBlock(false, true),
                Glyphs.halfBlock(true, true),
            ),
        )
    }

    @Test
    fun brailleDots() {
        assertEquals('⠀', Glyphs.braille(0))
        assertEquals('⣿', Glyphs.braille(0xFF))
    }
}
