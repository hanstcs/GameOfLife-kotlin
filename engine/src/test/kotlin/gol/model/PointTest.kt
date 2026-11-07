package gol.model

import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class PointTest {
    @Test
    fun roundTripsEdgeValues() {
        for ((x, y) in listOf(0 to 0, -1 to -1, Int.MIN_VALUE to Int.MAX_VALUE, Int.MAX_VALUE to Int.MIN_VALUE, 5 to -7)) {
            val p = Point(x, y)
            assertEquals(x, p.x)
            assertEquals(y, p.y)
        }
    }

    @Test
    fun roundTripsRandomPairs() {
        runBlocking {
            checkAll(Arb.int(), Arb.int()) { x, y ->
                Point(x, y).let {
                    assertEquals(x, it.x)
                    assertEquals(y, it.y)
                }
            }
        }
    }

    @Test
    fun plusAdds() {
        assertEquals(Point(3, -1), Point(1, 2) + Point(2, -3))
    }
}
