package gol.cli.render

import com.github.ajalt.mordant.terminal.Terminal
import gol.model.BoardView
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Draws a [Viewport] of a board onto the alternate screen with one buffered write per frame.
 * The last terminal row is reserved for the status line.
 */
class TerminalRenderer(private val terminal: Terminal) : AutoCloseable {
    val viewport = Viewport(1, 1)

    private val encoder = FrameEncoder()
    private val sb = StringBuilder()
    private var front = CharArray(0)
    private var back = CharArray(0)
    private var havePrev = false
    private var termWidth = -1
    private var termHeight = -1
    private val closed = AtomicBoolean(false)
    private val hook = Thread({ restore() }, "gol-terminal-restore")

    init {
        terminal.rawPrint("\u001b[?1049h\u001b[?25l")
        Runtime.getRuntime().addShutdownHook(hook)
        resizeToTerminal()
    }

    /** Forces a full redraw on the next frame and resizes the buffers to the viewport. */
    fun invalidate() {
        val n = viewport.cols * viewport.rows
        if (front.size != n) {
            front = CharArray(n)
            back = CharArray(n)
        }
        havePrev = false
    }

    fun draw(board: BoardView, status: String) {
        val size = terminal.updateSize()
        if (size.width != termWidth || size.height != termHeight) resizeToTerminal()

        val cols = viewport.cols
        val rows = viewport.rows
        encoder.encode(board, viewport, back)
        sb.setLength(0)
        if (!havePrev) sb.append("\u001b[2J")
        FrameDiff.write(if (havePrev) front else null, back, cols, rows, sb)
        val t = front; front = back; back = t
        havePrev = true

        sb.append("\u001b[").append(rows + 1).append(";1H")
        sb.append(status, 0, minOf(status.length, termWidth))
        sb.append("\u001b[K")
        terminal.rawPrint(sb)
    }

    override fun close() {
        restore()
        try {
            Runtime.getRuntime().removeShutdownHook(hook)
        } catch (_: IllegalStateException) {
            // JVM is already shutting down; the hook is running or about to.
        }
    }

    /** Idempotent: shows the cursor, then leaves the alternate screen. Safe from the shutdown hook. */
    private fun restore() {
        if (!closed.compareAndSet(false, true)) return
        terminal.rawPrint("\u001b[?25h\u001b[?1049l")
    }

    private fun resizeToTerminal() {
        val size = terminal.size
        termWidth = size.width
        termHeight = size.height
        viewport.cols = maxOf(1, termWidth)
        viewport.rows = maxOf(1, termHeight - 1)
        invalidate()
    }
}
