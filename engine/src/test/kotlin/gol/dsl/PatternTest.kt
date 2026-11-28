package gol.dsl

import gol.dsl.Rotation.CW180
import gol.dsl.Rotation.CW90
import gol.model.Point
import kotlin.test.Test
import kotlin.test.assertEquals

class PatternTest {
    private val glider = Pattern(listOf(Point(1, 0), Point(2, 1), Point(0, 2), Point(1, 2), Point(2, 2)))

    @Test
    fun normalises() {
        assertEquals(Pattern(listOf(Point(0, 0), Point(1, 1))), Pattern(listOf(Point(5, 7), Point(6, 8))))
    }

    @Test
    fun rotateFourTimesIsIdentity() {
        assertEquals(glider, glider.rotate(CW90).rotate(CW90).rotate(CW90).rotate(CW90))
    }

    @Test
    fun rotateSwapsDimensions() {
        val r = Pattern(listOf(Point(0, 0), Point(2, 0))).rotate(CW90)
        assertEquals(1, r.width)
        assertEquals(3, r.height)
    }

    @Test
    fun flipTwiceIsIdentity() {
        assertEquals(glider, glider.flip(Axis.X).flip(Axis.X))
    }

    @Test
    fun duplicatesCollapse() {
        assertEquals(1, Pattern(listOf(Point(0, 0), Point(0, 0))).size)
    }

    @Test
    fun cw180EqualsCw90Twice() {
        assertEquals(glider.rotate(CW90).rotate(CW90), glider.rotate(CW180))
    }

    @Test
    fun cw270EqualsCw90ThreeTimes() {
        assertEquals(glider.rotate(CW90).rotate(CW90).rotate(CW90), glider.rotate(Rotation.CW270))
    }

    @Test
    fun emptyIsZeroByZero() {
        assertEquals(0, Pattern.EMPTY.width)
        assertEquals(0, Pattern.EMPTY.height)
        assertEquals(0, Pattern.EMPTY.size)
        assertEquals(Pattern.EMPTY, Pattern(emptyList()))
    }

    @Test
    fun flipYTwiceIsIdentity() {
        assertEquals(glider, glider.flip(Axis.Y).flip(Axis.Y))
    }

    @Test
    fun translateIsNoOpBecausePatternsAreNormalised() {
        assertEquals(glider, glider.translate(3, 4))
    }
}
