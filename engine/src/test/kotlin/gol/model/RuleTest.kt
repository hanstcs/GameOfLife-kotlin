package gol.model

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RuleTest {
    @Test fun conwayTable() {
        val t = Rule.CONWAY.table
        for (n in 0..8) {
            assertEquals(if (n == 3) 1 else 0, t[n].toInt(), "dead n=$n")
            assertEquals(if (n == 2 || n == 3) 1 else 0, t[16 + n].toInt(), "alive n=$n")
        }
    }

    @Test fun highLife() = Rule.parse("B36/S23").let {
        assertEquals(setOf(3, 6), it.birth)
        assertEquals(setOf(2, 3), it.survive)
    }

    @Test fun legacySlashForm() = assertEquals(Rule.CONWAY, Rule.parse("23/3"))

    @Test fun lowercase() = assertEquals(Rule.CONWAY, Rule.parse("b3/s23"))

    @Test fun canonicalToString() = assertEquals("B36/S23", Rule.parse("b63/s32").toString())

    @Test fun rejectsGollySuffix() {
        val e = assertFailsWith<IllegalArgumentException> { Rule.parse("B3/S23:T100,100") }
        assertContains(e.message!!, ":T100,100")
    }

    @Test fun rejectsBadDigitsAndGarbage() {
        for (s in listOf("B9/S23", "B3/S2a", "", "B3", "hello")) assertFailsWith<IllegalArgumentException>(s) { Rule.parse(s) }
    }
}
