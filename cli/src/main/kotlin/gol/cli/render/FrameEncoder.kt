package gol.cli.render

import gol.model.BoardView
import gol.model.Boundary

/** Renders the visible part of a board into a caller-supplied `cols * rows` character buffer. */
class FrameEncoder {
    fun encode(board: BoardView, vp: Viewport, out: CharArray) {
        require(out.size >= vp.cols * vp.rows) { "Frame buffer too small" }
        when (vp.mode) {
            ZoomMode.HALF_BLOCK -> halfBlock(board, vp, out)
            ZoomMode.BRAILLE -> braille(board, vp, out)
            ZoomMode.OVERVIEW -> overview(board, vp, out)
        }
    }

    private fun halfBlock(board: BoardView, vp: Viewport, out: CharArray) {
        var i = 0
        for (r in 0 until vp.rows) {
            val y = vp.originY + 2 * r
            for (c in 0 until vp.cols) {
                val x = vp.originX + c
                out[i++] = Glyphs.halfBlock(alive(board, x, y), alive(board, x, y + 1))
            }
        }
    }

    private fun braille(board: BoardView, vp: Viewport, out: CharArray) {
        var i = 0
        for (r in 0 until vp.rows) {
            val y = vp.originY + 4 * r
            for (c in 0 until vp.cols) {
                val x = vp.originX + 2 * c
                var bits = 0
                for (dy in 0 until 4) {
                    if (alive(board, x, y + dy)) bits = bits or LEFT[dy]
                    if (alive(board, x + 1, y + dy)) bits = bits or RIGHT[dy]
                }
                out[i++] = Glyphs.braille(bits)
            }
        }
    }

    private fun overview(board: BoardView, vp: Viewport, out: CharArray) {
        val w = board.width
        val h = board.height
        val blockW = ceilDiv(w, vp.cols * 2)
        val blockH = ceilDiv(h, vp.rows * 4)
        var i = 0
        for (r in 0 until vp.rows) {
            for (c in 0 until vp.cols) {
                var bits = 0
                for (dy in 0 until 4) {
                    val y0 = (4 * r + dy) * blockH
                    val y1 = minOf(h, y0 + blockH)
                    for (dx in 0 until 2) {
                        val x0 = (2 * c + dx) * blockW
                        if (blockAlive(board, x0, minOf(w, x0 + blockW), y0, y1)) {
                            bits = bits or (if (dx == 0) LEFT[dy] else RIGHT[dy])
                        }
                    }
                }
                out[i++] = Glyphs.braille(bits)
            }
        }
    }

    private fun blockAlive(board: BoardView, x0: Int, x1: Int, y0: Int, y1: Int): Boolean {
        for (y in y0 until y1) for (x in x0 until x1) if (board[x, y]) return true
        return false
    }

    private fun alive(board: BoardView, x: Int, y: Int): Boolean {
        if (board.boundary == Boundary.TORUS) {
            return board[Math.floorMod(x, board.width), Math.floorMod(y, board.height)]
        }
        return x >= 0 && y >= 0 && x < board.width && y < board.height && board[x, y]
    }

    private fun ceilDiv(a: Int, b: Int): Int = (a + b - 1) / b

    private companion object {
        val LEFT = intArrayOf(1 shl 0, 1 shl 1, 1 shl 2, 1 shl 6)
        val RIGHT = intArrayOf(1 shl 3, 1 shl 4, 1 shl 5, 1 shl 7)
    }
}
