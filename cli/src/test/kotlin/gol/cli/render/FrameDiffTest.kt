package gol.cli.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FrameDiffTest {
    @Test
    fun diffFirstFrameIsFull() {
        val cur = CharArray(6) { 'a' + it }
        val sb = StringBuilder()
        FrameDiff.write(null, cur, 3, 2, sb)
        val s = sb.toString()
        assertTrue(s.startsWith("\u001b[1;1H"))
        assertEquals("\u001b[1;1Habc\u001b[2;1Hdef", s)
    }

    @Test
    fun diffEmitsOnlyChangedRuns() {
        val prev = CharArray(20) { '.' }
        val cur = prev.copyOf()
        cur[3] = 'x'; cur[4] = 'y'; cur[10 + 7] = 'z'
        val sb = StringBuilder()
        FrameDiff.write(prev, cur, 10, 2, sb)
        assertEquals("\u001b[1;4Hxy\u001b[2;8Hz", sb.toString())
    }

    @Test
    fun diffIdenticalIsEmpty() {
        val a = CharArray(12) { 'q' }
        val sb = StringBuilder()
        FrameDiff.write(a, a.copyOf(), 4, 3, sb)
        assertEquals("", sb.toString())
    }
}
