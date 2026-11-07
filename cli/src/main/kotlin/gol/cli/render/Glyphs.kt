package gol.cli.render

object Glyphs {
    private const val BRAILLE_BASE = 0x2800

    fun halfBlock(top: Boolean, bottom: Boolean): Char = when {
        top && bottom -> '█'
        top -> '▀'
        bottom -> '▄'
        else -> ' '
    }

    /** [bits] is the 8-dot braille pattern; bit n is dot n+1. */
    fun braille(bits: Int): Char = (BRAILLE_BASE + (bits and 0xFF)).toChar()
}
