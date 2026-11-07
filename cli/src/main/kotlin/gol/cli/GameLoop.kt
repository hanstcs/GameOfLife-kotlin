package gol.cli

import com.github.ajalt.mordant.input.KeyboardEvent
import com.github.ajalt.mordant.input.enterRawMode
import com.github.ajalt.mordant.terminal.Terminal
import gol.cli.render.TerminalRenderer
import gol.engine.Engine
import gol.engine.ParallelEngine
import gol.engine.SequentialEngine
import gol.model.Grid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

fun createEngine(name: String): Engine = when (name) {
    "sequential" -> SequentialEngine()
    else -> ParallelEngine()
}

/** Clears [grid] and refills it at [density] with a generator seeded by [seed]. */
internal fun refill(grid: Grid, density: Double, seed: Long) {
    grid.clear()
    val rnd = Random(seed)
    for (y in 0 until grid.height) for (x in 0 until grid.width) {
        if (rnd.nextDouble() < density) grid[x, y] = true
    }
}

/**
 * Fixed-timestep loop: ticks run at `state.tps`, frames at `cfg.fps`, independently. When input is
 * unavailable (no TTY) it runs without it for `cfg.generations ?: 1000` ticks.
 */
suspend fun runGame(grid: Grid, engine: Engine, renderer: TerminalRenderer, terminal: Terminal, cfg: Config) {
    try {
        coroutineScope {
            val commands = Channel<Command>(Channel.UNLIMITED)
            val raw = try {
                terminal.enterRawMode()
            } catch (_: RuntimeException) {
                null
            }
            val interactive = raw != null
            val input = raw?.let {
                // Poll with a timeout rather than a blocking flow so cancellation can end the read and
                // the finally below restores the tty mode.
                launch(Dispatchers.IO) {
                    it.use {
                        while (isActive) {
                            val ev: KeyboardEvent = it.readKeyOrNull(100.milliseconds) ?: continue
                            keyMap(ev)?.let { c -> commands.trySend(c) }
                        }
                    }
                }
            }
            val state = LoopState(tps = cfg.tps)
            val tickLimit = cfg.generations ?: if (interactive) Int.MAX_VALUE else 1000
            var ticks = 0
            var reseedCount = 0L

            renderer.viewport.centre(grid)
            var nextTick = TimeSource.Monotonic.markNow()
            var nextFrame = nextTick
            var statsStart = nextTick
            var statsTicks = 0
            var statsFrames = 0
            var tickRate = 0.0
            var frameRate = 0.0
            try {
                while (!state.quit) {
                    while (true) state.apply(commands.tryReceive().getOrNull() ?: break, renderer.viewport, grid)
                    if (state.reseed) {
                        state.reseed = false
                        reseedCount++
                        refill(grid, cfg.random ?: DEFAULT_DENSITY, cfg.seed + reseedCount)
                    }
                    if (nextTick.hasPassedNow()) {
                        if (!state.paused || state.stepOnce) {
                            engine.step(grid)
                            state.stepOnce = false
                            ticks++
                            statsTicks++
                        }
                        nextTick += 1.seconds / state.tps
                        if (nextTick.elapsedNow() > 5.seconds / state.tps) nextTick = TimeSource.Monotonic.markNow() // drop debt
                    }
                    if (nextFrame.hasPassedNow()) {
                        val window = statsStart.elapsedNow()
                        if (window >= 500.milliseconds) {
                            val s = window.inWholeNanoseconds / 1e9
                            tickRate = statsTicks / s
                            frameRate = statsFrames / s
                            statsTicks = 0
                            statsFrames = 0
                            statsStart = TimeSource.Monotonic.markNow()
                        }
                        renderer.draw(grid, status(grid, cfg, renderer, state, tickRate, frameRate))
                        statsFrames++
                        nextFrame += 1.seconds / cfg.fps
                        if (nextFrame.elapsedNow() > 5.seconds / cfg.fps) nextFrame = TimeSource.Monotonic.markNow()
                    }
                    if (ticks >= tickLimit) break
                    delay((-minOf(nextTick, nextFrame).elapsedNow()).coerceAtLeast(Duration.ZERO))
                }
            } finally {
                withContext(NonCancellable) { input?.cancelAndJoin() }
            }
        }
    } finally {
        renderer.close() // leave the alternate screen, show the cursor
    }
}

private fun status(
    grid: Grid,
    cfg: Config,
    renderer: TerminalRenderer,
    state: LoopState,
    tickRate: Double,
    frameRate: Double,
): String = buildString {
    append("gen ").append(grid.generation)
    append(" | pop ").append(grid.population())
    append(" | ").append("%.0f".format(tickRate)).append("/").append(state.tps).append(" ticks/s")
    append(" | ").append("%.0f".format(frameRate)).append(" fps")
    append(" | ").append(cfg.engine)
    append(" | ").append(renderer.viewport.mode.name.lowercase())
    if (state.paused) append(" | PAUSED")
}
