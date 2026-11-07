package gol.dsl

import gol.model.Boundary
import gol.model.Point
import gol.model.Rule
import gol.rle.Rle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DslTest {
    private fun resource(name: String): String =
        checkNotNull(javaClass.getResource("/rle/$name")) { "missing resource $name" }.readText()

    @Test
    fun specSampleBoardBuilds() {
        val pulsarText = resource("pulsar.rle")
        val base = board(width = 2000, height = 2000, boundary = Boundary.TORUS) {
            rule("B3/S23")
            pattern(x = 10, y = 10) { glider() }
            pattern(x = 100, y = 40) { gosperGliderGun() }
            pattern(x = 500, y = 500) {
                include(Patterns.LWSS.rotate(Rotation.CW90))
                cells(
                    """
                    .O.
                    ..O
                    OOO
                    """,
                )
            }
            rle(x = 800, y = 800, text = pulsarText)
        }
        val full = board(width = 2000, height = 2000, boundary = Boundary.TORUS) {
            rule("B3/S23")
            pattern(x = 10, y = 10) { glider() }
            pattern(x = 100, y = 40) { gosperGliderGun() }
            pattern(x = 500, y = 500) {
                include(Patterns.LWSS.rotate(Rotation.CW90))
                cells(
                    """
                    .O.
                    ..O
                    OOO
                    """,
                )
            }
            rle(x = 800, y = 800, text = pulsarText)
            random(density = 0.25, seed = 42)
        }

        fun shifted(cells: Iterable<Point>, dx: Int, dy: Int) = cells.map { Point(it.x + dx, it.y + dy) }
        val expected = HashSet<Point>()
        expected += shifted(Patterns.GLIDER.points(), 10, 10)
        expected += shifted(Patterns.GOSPER_GUN.points(), 100, 40)
        expected += shifted(Patterns.LWSS.rotate(Rotation.CW90).points(), 500, 500)
        expected += shifted(listOf(Point(1, 0), Point(2, 1), Point(0, 2), Point(1, 2), Point(2, 2)), 500, 500)
        expected += shifted(Rle.parse(pulsarText).pattern.points(), 800, 800)

        assertEquals(expected, base.liveCells())
        assertEquals(expected.size, base.population())
        assertTrue(full.liveCells().containsAll(base.liveCells()))
        assertTrue(base.population() <= full.population())
        assertEquals(0L, full.generation)
        assertEquals(Rule.CONWAY, full.rule)
    }

    @Test
    fun patternIsRelative() = board(10, 10) { pattern(3, 4) { cell(1, 1) } }.let {
        assertTrue(it[4, 5])
        assertEquals(1, it.population())
    }

    @Test
    fun cellsPicture() = board(5, 5) {
        pattern(0, 0) {
            cells(
                """
                .O.
                ..O
                OOO
                """,
            )
        }
    }.let { assertEquals(Patterns.GLIDER.points().toSet(), it.liveCells()) }

    @Test
    fun cellsPictureRejectsUnknownCharacter() {
        val e = assertFailsWith<IllegalArgumentException> {
            board(5, 5) { pattern(0, 0) { cells(".O.\n.X.") } }
        }
        val msg = e.message.orEmpty()
        assertTrue("'X'" in msg && "row 1" in msg && "column 1" in msg, msg)
    }

    @Test
    fun torusWraps() = board(4, 4) { pattern(3, 3) { cell(1, 1) } }.let { assertTrue(it[0, 0]) }

    @Test
    fun boardCellWrapsUnderTorus() {
        val g = board(4, 4) { cell(-1, 5) }
        assertTrue(g[3, 1])
        assertEquals(1, g.population())
    }

    @Test
    fun boardCellOutsideDeadBoardThrows() {
        assertFailsWith<IllegalArgumentException> { board(4, 4, Boundary.DEAD) { cell(4, 0) } }
    }

    @Test
    fun deadOverflowThrows() {
        assertFailsWith<IllegalArgumentException> { board(4, 4, Boundary.DEAD) { pattern(3, 3) { glider() } } }
    }

    @Test
    fun deadOverflowMessageNamesPatternPositionAndBoard() {
        val e = assertFailsWith<IllegalArgumentException> {
            board(4, 4, Boundary.DEAD) { pattern(3, 3) { glider() } }
        }
        assertEquals("pattern 3x3 at (3, 3) exceeds 4x4 board", e.message)
    }

    @Test
    fun deadOverflowWritesNothing() {
        val g = board(4, 4, Boundary.DEAD) {
            cell(0, 0)
            runCatching { pattern(1, 1) { cell(0, 0); cell(5, 5) } }
        }
        assertEquals(1, g.population())
    }

    @Test
    fun deadRleOverflowUsesRleName() {
        val e = assertFailsWith<IllegalArgumentException> {
            board(4, 4, Boundary.DEAD) { rle(2, 2, "#N Blinker3\nx = 3, y = 1\n3o!") }
        }
        assertEquals("pattern Blinker3 at (2, 2) exceeds 4x4 board", e.message)
    }

    @Test
    fun ruleFromRle() = assertEquals(
        Rule.parse("B36/S23"),
        board(10, 10) { rle(0, 0, "x = 1, y = 1, rule = B36/S23\no!") }.rule,
    )

    @Test
    fun explicitRuleWins() = assertEquals(
        Rule.CONWAY,
        board(10, 10) { rule("B3/S23"); rle(0, 0, "x = 1, y = 1, rule = B36/S23\no!") }.rule,
    )

    @Test
    fun randomIsDeterministic() = assertEquals(
        board(50, 50) { random(0.25, 42) }.liveCells(),
        board(50, 50) { random(0.25, 42) }.liveCells(),
    )

    @Test
    fun randomNeverClearsCells() {
        val g = board(20, 20) { cell(3, 3); random(0.0, 1) }
        assertEquals(1, g.population())
    }

    @Test
    fun builtInSizes() {
        assertEquals(9, Patterns.LWSS.size)
        assertEquals(36, Patterns.GOSPER_GUN.size)
        assertEquals(48, Patterns.PULSAR.size)
        assertEquals(5, Patterns.R_PENTOMINO.size)
        assertEquals(7, Patterns.ACORN.size)
    }

    @Test
    fun builtInsRoundTrip() = listOf(
        Patterns.GLIDER, Patterns.LWSS, Patterns.GOSPER_GUN, Patterns.PULSAR, Patterns.R_PENTOMINO, Patterns.ACORN,
    ).forEach { assertEquals(it, Rle.parse(Rle.write(it)).pattern) }

    @Test
    fun randomRejectsDensityOutsideUnitInterval() {
        for (bad in listOf(-0.1, 1.5, Double.NaN)) {
            val e = assertFailsWith<IllegalArgumentException> { board(5, 5) { random(bad, 1) } }
            assertTrue(e.message!!.contains("density"), e.message)
        }
        board(5, 5) { random(0.0, 1); random(1.0, 1) }
    }
}
