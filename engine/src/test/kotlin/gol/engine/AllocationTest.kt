package gol.engine

import gol.model.Boundary
import gol.testutil.randomGrid
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertTrue

class AllocationTest {
    @Test
    fun sequentialAllocatesUnder1KbPerTick() {
        val mx = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val g = randomGrid(512, 512, 0.25, 7, Boundary.TORUS)
        val e = SequentialEngine()
        repeat(2_000) { e.stepBlocking(g) }
        val before = mx.getThreadAllocatedBytes(Thread.currentThread().threadId())
        repeat(100) { e.stepBlocking(g) }
        val perTick = (mx.getThreadAllocatedBytes(Thread.currentThread().threadId()) - before) / 100
        assertTrue(perTick < 1024, "allocated $perTick B/tick")
    }
}
