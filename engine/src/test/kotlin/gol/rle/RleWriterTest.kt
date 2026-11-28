package gol.rle

import gol.dsl.Pattern
import gol.model.Point
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun randomPattern(w: Int, h: Int, seed: Long): Pattern {
    val rnd = Random(seed)
    val cells = ArrayList<Point>()
    for (y in 0 until h) for (x in 0 until w) if (rnd.nextDouble() < 0.3) cells.add(Point(x, y))
    return Pattern(cells)
}

private fun arbPattern(maxW: Int, maxH: Int): Arb<Pattern> = arbitrary { rs ->
    val r = rs.random
    val w = r.nextInt(0, maxW + 1)
    val h = r.nextInt(0, maxH + 1)
    val density = r.nextDouble()
    val cells = ArrayList<Point>()
    for (y in 0 until h) for (x in 0 until w) if (r.nextDouble() < density) cells.add(Point(x, y))
    Pattern(cells)
}

class RleWriterTest {
    @Test
    fun writesGlider() {
        assertEquals(
            "x = 3, y = 3, rule = B3/S23\nbo\$2bo\$3o!\n",
            Rle.write(Rle.parse("x = 3, y = 3\nbo\$2bo\$3o!").pattern),
        )
    }

    @Test
    fun linesAtMost70() {
        Rle.write(randomPattern(200, 50, seed = 3)).lines().forEach { assertTrue(it.length <= 70, it) }
    }

    @Test
    fun roundTrip() {
        runBlocking {
            checkAll(arbPattern(maxW = 80, maxH = 40)) { p ->
                assertEquals(p, Rle.parse(Rle.write(p)).pattern)
            }
        }
    }

    @Test
    fun emptyPattern() {
        assertEquals("x = 0, y = 0, rule = B3/S23\n!\n", Rle.write(Pattern.EMPTY))
        assertEquals(Pattern.EMPTY, Rle.parse(Rle.write(Pattern.EMPTY)).pattern)
    }

    @Test
    fun blankMiddleRowWritesGap() {
        val p = Pattern(listOf(Point(0, 0), Point(0, 2)))
        assertEquals("x = 1, y = 3, rule = B3/S23\no2\$o!\n", Rle.write(p))
        assertEquals(p, Rle.parse(Rle.write(p)).pattern)
    }

    @Test
    fun nameRoundTrips() {
        val p = Pattern(listOf(Point(0, 0), Point(1, 1)))
        val text = Rle.write(p, name = "Diag")
        assertTrue(text.startsWith("#N Diag\n"), text)
        assertEquals("Diag", Rle.parse(text).name)
        assertEquals(p, Rle.parse(text).pattern)
    }
}
