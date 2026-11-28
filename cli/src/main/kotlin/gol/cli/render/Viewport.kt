package gol.cli.render

import gol.model.BoardView
import gol.model.Boundary

enum class ZoomMode(val cellsX: Int, val cellsY: Int) {
    HALF_BLOCK(1, 2),
    BRAILLE(2, 4),
    OVERVIEW(0, 0),
}

/**
 * The drawable board area, in terminal characters. [originX]/[originY] are the board coordinates of
 * the top-left visible cell; [ZoomMode.OVERVIEW] ignores them.
 */
class Viewport(var cols: Int, var rows: Int) {
    var originX: Int = 0
    var originY: Int = 0
    var mode: ZoomMode = ZoomMode.HALF_BLOCK

    /** Moves the origin by board cells: wraps on a torus, clamps on a dead board. */
    fun pan(dx: Int, dy: Int, board: BoardView) {
        if (mode == ZoomMode.OVERVIEW) return
        if (board.boundary == Boundary.TORUS) {
            originX = Math.floorMod(originX + dx, board.width)
            originY = Math.floorMod(originY + dy, board.height)
        } else {
            val maxX = maxOf(0, board.width - cols * mode.cellsX)
            val maxY = maxOf(0, board.height - rows * mode.cellsY)
            originX = (originX + dx).coerceIn(0, maxX)
            originY = (originY + dy).coerceIn(0, maxY)
        }
    }

    /** Centres the origin so the visible area is centred on the board. */
    fun centre(board: BoardView) {
        if (mode == ZoomMode.OVERVIEW) return
        val x = (board.width - cols * mode.cellsX) / 2
        val y = (board.height - rows * mode.cellsY) / 2
        if (board.boundary == Boundary.TORUS) {
            originX = Math.floorMod(x, board.width)
            originY = Math.floorMod(y, board.height)
        } else {
            originX = maxOf(0, x)
            originY = maxOf(0, y)
        }
    }

    fun zoomOut() {
        mode = when (mode) {
            ZoomMode.HALF_BLOCK -> ZoomMode.BRAILLE
            else -> ZoomMode.OVERVIEW
        }
    }

    fun zoomIn() {
        mode = when (mode) {
            ZoomMode.OVERVIEW -> ZoomMode.BRAILLE
            else -> ZoomMode.HALF_BLOCK
        }
    }
}
