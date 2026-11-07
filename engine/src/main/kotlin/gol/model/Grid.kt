package gol.model

/**
 * A double-buffered board with a one-cell ghost border around the interior.
 *
 * Buffers hold `stride * (height + 2)` bytes, `stride = width + 2`, one byte per cell (0 or 1).
 * Engines read [front] and write only interior cells of [back], then call [swap].
 * Under [Boundary.TORUS] the ghost border is refreshed from the opposite edges by [syncGhosts];
 * under [Boundary.DEAD] ghosts stay zero in both buffers forever, and nothing public writes one.
 */
class Grid(
    override val width: Int,
    override val height: Int,
    override val boundary: Boundary = Boundary.TORUS,
    var rule: Rule = Rule.CONWAY,
) : BoardView {
    init {
        require(width > 0 && height > 0) { "Grid size must be positive, got ${width}x$height" }
        require((width + 2L) * (height + 2L) <= Int.MAX_VALUE) {
            "Grid ${width}x$height is too large: a cell buffer is limited to ${Int.MAX_VALUE} bytes"
        }
    }

    internal val stride: Int = width + 2
    internal var front: ByteArray = ByteArray(stride * (height + 2))
    internal var back: ByteArray = ByteArray(stride * (height + 2))

    override var generation: Long = 0L
        private set

    /** Unchecked index into a buffer; accepts -1 and [width] / [height] to address ghosts. */
    internal fun index(x: Int, y: Int): Int = (y + 1) * stride + (x + 1)

    private fun checkBounds(x: Int, y: Int) {
        require(x in 0 until width && y in 0 until height) {
            "Cell ($x, $y) is outside the ${width}x$height board"
        }
    }

    override operator fun get(x: Int, y: Int): Boolean {
        checkBounds(x, y)
        return front[index(x, y)].toInt() != 0
    }

    operator fun set(x: Int, y: Int, alive: Boolean) {
        checkBounds(x, y)
        front[index(x, y)] = if (alive) 1 else 0
    }

    override fun population(): Int {
        var n = 0
        for (y in 0 until height) {
            val row = index(0, y)
            for (x in 0 until width) n += front[row + x]
        }
        return n
    }

    /** All live cells, in row-major order. */
    fun liveCells(): Set<Point> {
        val out = LinkedHashSet<Point>()
        for (y in 0 until height) for (x in 0 until width) if (front[index(x, y)].toInt() != 0) out.add(Point(x, y))
        return out
    }

    /**
     * Kills every cell. The [generation] counter is deliberately left unchanged: clearing edits the
     * current board, it does not rewind time.
     */
    fun clear() {
        front.fill(0)
        back.fill(0)
    }

    /** Independent deep copy of the cells, keeping [generation], [rule] and [boundary]. */
    fun snapshot(): Grid {
        val copy = Grid(width, height, boundary, rule)
        front.copyInto(copy.front)
        back.copyInto(copy.back)
        copy.generation = generation
        return copy
    }

    /** Refreshes the ghost border of [front] from the opposite edges (torus only; no-op when dead). */
    internal fun syncGhosts() {
        if (boundary != Boundary.TORUS) return
        val f = front
        System.arraycopy(f, index(0, height - 1) - 1, f, index(0, -1) - 1, stride)
        System.arraycopy(f, index(0, 0) - 1, f, index(0, height) - 1, stride)
        for (y in -1..height) {
            val row = index(0, y)
            f[row - 1] = f[row + width - 1]
            f[row + width] = f[row]
        }
    }

    /** Makes [back] the new [front] and advances [generation]. */
    internal fun swap() {
        val t = front
        front = back
        back = t
        generation++
    }
}
