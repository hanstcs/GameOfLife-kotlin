package gol.cli

import gol.cli.render.Viewport
import gol.cli.render.ZoomMode
import gol.model.BoardView

sealed interface Command
data object TogglePause : Command
data object StepOnce : Command
data object Faster : Command
data object Slower : Command
data class Pan(val dx: Int, val dy: Int) : Command
data object ZoomIn : Command
data object ZoomOut : Command
data object Centre : Command
data object Reseed : Command
data object Quit : Command

/**
 * Mutable loop state, touched only from the loop thread. [tps] is always within [MIN_TPS]..[MAX_TPS].
 */
class LoopState(tps: Int) {
    var paused = false
    var stepOnce = false
    var quit = false

    /** Set by [Reseed]; the loop clears the grid, refills it and resets the flag between ticks. */
    var reseed = false

    var tps: Int = tps.coerceIn(MIN_TPS, MAX_TPS)
        set(value) {
            field = value.coerceIn(MIN_TPS, MAX_TPS)
        }

    fun apply(cmd: Command, vp: Viewport, board: BoardView) {
        when (cmd) {
            TogglePause -> paused = !paused
            StepOnce -> if (paused) stepOnce = true
            // Rate step is max(1, tps / 4): about 25% per key press, at least 1 tick/s.
            Faster -> tps += maxOf(1, tps / 4)
            Slower -> tps -= maxOf(1, tps / 4)
            // A pan key press moves max(1, visible cells / 8) board cells along that axis.
            is Pan -> if (vp.mode != ZoomMode.OVERVIEW) {
                val stepX = maxOf(1, vp.cols * vp.mode.cellsX / 8)
                val stepY = maxOf(1, vp.rows * vp.mode.cellsY / 8)
                vp.pan(cmd.dx * stepX, cmd.dy * stepY, board)
            }
            ZoomIn -> vp.zoomIn()
            ZoomOut -> vp.zoomOut()
            Centre -> vp.centre(board)
            Reseed -> reseed = true
            Quit -> quit = true
        }
    }

    companion object {
        const val MIN_TPS = 1
        const val MAX_TPS = 240
    }
}
