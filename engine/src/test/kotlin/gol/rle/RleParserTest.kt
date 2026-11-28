package gol.rle

import gol.model.Point
import gol.model.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class RleParserTest {
    private fun resource(name: String): String =
        checkNotNull(javaClass.getResource("/rle/$name")) { "missing resource $name" }.readText()

    private fun cells(rle: String): Set<Point> = Rle.parse(rle).pattern.points().toSet()

    @Test
    fun glider() {
        assertEquals(
            setOf(Point(1, 0), Point(2, 1), Point(0, 2), Point(1, 2), Point(2, 2)),
            cells("x = 3, y = 3\nbo\$2bo\$3o!"),
        )
    }

    @Test
    fun block() {
        assertEquals(setOf(Point(0, 0), Point(1, 0), Point(0, 1), Point(1, 1)), cells("x = 2, y = 2\n2o\$2o!"))
    }

    @Test
    fun blinker() {
        assertEquals(setOf(Point(0, 0), Point(1, 0), Point(2, 0)), cells("x = 3, y = 1\n3o!"))
    }

    @Test
    fun gosperGun() {
        val it = Rle.parse(resource("gosper-gun.rle"))
        assertEquals(36, it.pattern.size)
        assertEquals(36, it.width)
        assertEquals(9, it.height)
    }

    @Test
    fun pulsar() {
        val it = Rle.parse(resource("pulsar.rle"))
        assertEquals(48, it.pattern.size)
        assertEquals(13, it.width)
        assertEquals(13, it.height)
    }

    @Test
    fun keepsNameAndRule() {
        val it = Rle.parse("#N Glider\n#C x\nx = 3, y = 3, rule = b36/s23\nbo\$2bo\$3o!")
        assertEquals("Glider", it.name)
        assertEquals(Rule.parse("B36/S23"), it.rule)
    }

    @Test
    fun noNameNoRule() {
        val it = Rle.parse("x = 1, y = 1\no!")
        assertNull(it.name)
        assertNull(it.rule)
    }

    @Test
    fun multiRowSkip() {
        assertEquals(setOf(Point(0, 0), Point(0, 2)), cells("x = 1, y = 3\no2\$o!"))
    }

    @Test
    fun runSplitAcrossLines() {
        assertEquals(12, Rle.parse("x = 12, y = 1\n1\n2o!").pattern.size)
    }

    @Test
    fun missingBangIsEof() {
        assertEquals(3, Rle.parse("x = 3, y = 1\n3o").pattern.size)
    }

    @Test
    fun textAfterBangIsIgnored() {
        assertEquals(1, Rle.parse("x = 1, y = 1\no! ???").pattern.size)
    }

    @Test
    fun otherLettersAreAlive() {
        assertEquals(2, Rle.parse("x = 2, y = 1\nAB!").pattern.size)
    }

    @Test
    fun tooWideReportsPosition() {
        val e = assertFailsWith<RleParseException> { Rle.parse("x = 2, y = 1\n3o!") }
        assertEquals(2, e.line)
        assertEquals(1, e.column)
    }

    @Test
    fun rowsBeyondYAreAnError() {
        val e = assertFailsWith<RleParseException> { Rle.parse("x = 1, y = 2\no\$o\$o!") }
        assertEquals(2, e.line)
        assertEquals(5, e.column)
        assertFailsWith<RleParseException> { Rle.parse("x = 1, y = 2\no2\$o!") }
    }

    @Test
    fun cursorOnlyOverflowIsTolerated() {
        assertEquals(1, Rle.parse("x = 1, y = 1\no\$!").pattern.size)
        assertEquals(1, Rle.parse("x = 1, y = 3\no3b!").pattern.size)
    }

    @Test
    fun badTokenReportsPosition() {
        val e = assertFailsWith<RleParseException> { Rle.parse("x = 3, y = 1\no?o!") }
        assertEquals(2, e.line)
        assertEquals(2, e.column)
    }

    @Test
    fun hugeCountIsAnError() {
        assertFailsWith<RleParseException> { Rle.parse("x = 3, y = 1\n99999999999o!") }
    }

    @Test
    fun missingHeader() {
        val e = assertFailsWith<RleParseException> { Rle.parse("bo\$2bo!") }
        assertEquals(1, e.line)
    }

    @Test
    fun badHeaderRuleIsAnError() {
        val e = assertFailsWith<RleParseException> { Rle.parse("#N x\nx = 1, y = 1, rule = nonsense\no!") }
        assertEquals(2, e.line)
    }
}
