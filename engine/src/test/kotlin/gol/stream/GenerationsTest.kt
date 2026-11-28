package gol.stream

import gol.engine.SequentialEngine
import gol.model.Grid
import gol.testutil.glider10x10
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GenerationsTest {
    @Test fun blockingDrop4IsGeneration4() { val g = glider10x10(); val v = g.generationsBlocking(SequentialEngine()).drop(4).first(); assertEquals(4L, v.generation) }
    @Test fun flowEmitsSameLiveGrid() = runTest {
        val g = glider10x10(); val views = g.generations(SequentialEngine()).take(3).toList()
        assertTrue(views.all { it === g }); assertEquals(2L, views.first().generation)   // Review Focus #4: aliased
    }
    @Test fun snapshotsKeepEachGeneration() = runTest {
        val gens = glider10x10().generations(SequentialEngine()).take(3).map { (it as Grid).snapshot().generation }.toList()
        assertEquals(listOf(0L, 1L, 2L), gens)
    }
    @Test fun cancellationStopsBetweenTicks() = runTest { val g = glider10x10(); g.generations(SequentialEngine()).take(5).collect {}; assertEquals(4L, g.generation) }
}
