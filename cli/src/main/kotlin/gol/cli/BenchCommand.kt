package gol.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.restrictTo
import com.github.ajalt.clikt.parameters.types.choice
import com.github.ajalt.clikt.parameters.types.int
import gol.dsl.board
import kotlinx.coroutines.runBlocking
import kotlin.time.TimeSource

/** Headless smoke benchmark. JMH in `:benchmark` stays authoritative. */
class BenchCommand : CliktCommand(name = "bench") {
    override fun help(context: com.github.ajalt.clikt.core.Context) = "Time N ticks headless (smoke check; JMH is authoritative)."

    private val size by option("--size").int().restrictTo(min = 1).default(2000)
    private val ticks by option("--ticks").int().restrictTo(min = 1).default(1000)
    private val engine by option("--engine").choice("parallel", "sequential").default("parallel")

    override fun run() {
        val grid = board(size, size) { random(DEFAULT_DENSITY, 42L) }
        val eng = createEngine(engine)
        val warmup = minOf(20, ticks)
        val elapsed = runBlocking {
            repeat(warmup) { eng.step(grid) }
            val start = TimeSource.Monotonic.markNow()
            repeat(ticks) { eng.step(grid) }
            start.elapsedNow()
        }
        val seconds = elapsed.inWholeNanoseconds / 1e9
        echo("%s %dx%d: %d ticks in %.3f s".format(engine, size, size, ticks, seconds))
        echo("%.1f ticks/s, %.3f ms/tick".format(ticks / seconds, seconds * 1000 / ticks))
    }
}
