package gol.dsl

import gol.model.Point

/** Clockwise rotation by a multiple of 90 degrees. */
enum class Rotation { CW90, CW180, CW270 }

/** Mirror axis: [X] mirrors horizontally (x becomes w-1-x), [Y] mirrors vertically (y becomes h-1-y). */
enum class Axis { X, Y }

/**
 * An immutable set of live cells, normalised so its bounding box starts at (0, 0).
 *
 * Cells are stored as a sorted, de-duplicated array of packed [Point]s (x-major, then y).
 * Equality and hashing are on cell contents.
 */
class Pattern(cells: Iterable<Point>) {
    private val packed: LongArray
    val width: Int
    val height: Int

    init {
        val raw = cells.map { it.packed }.toLongArray()
        if (raw.isEmpty()) {
            packed = raw
            width = 0
            height = 0
        } else {
            var minX = Int.MAX_VALUE
            var minY = Int.MAX_VALUE
            var maxX = Int.MIN_VALUE
            var maxY = Int.MIN_VALUE
            for (p in raw) {
                val pt = Point(p)
                if (pt.x < minX) minX = pt.x
                if (pt.x > maxX) maxX = pt.x
                if (pt.y < minY) minY = pt.y
                if (pt.y > maxY) maxY = pt.y
            }
            val shifted = LongArray(raw.size) { Point(Point(raw[it]).x - minX, Point(raw[it]).y - minY).packed }
            // After normalisation x, y >= 0, so the signed Long order is x-major then y.
            shifted.sort()
            packed = shifted.distinctSorted()
            width = maxX - minX + 1
            height = maxY - minY + 1
        }
    }

    val size: Int get() = packed.size

    /** The cells in internal (x-major, then y) order. */
    fun points(): List<Point> = packed.map { Point(it) }

    fun rotate(r: Rotation): Pattern = when (r) {
        Rotation.CW90 -> map { x, y -> Point(height - 1 - y, x) }
        Rotation.CW180 -> map { x, y -> Point(width - 1 - x, height - 1 - y) }
        Rotation.CW270 -> map { x, y -> Point(y, width - 1 - x) }
    }

    fun flip(axis: Axis): Pattern = when (axis) {
        Axis.X -> map { x, y -> Point(width - 1 - x, y) }
        Axis.Y -> map { x, y -> Point(x, height - 1 - y) }
    }

    /**
     * Shifts every cell by (dx, dy). Patterns are always normalised to start at (0, 0), so the
     * shift is undone by renormalisation and the result equals this pattern. Placing a pattern at
     * an offset is the job of the board DSL, not of [Pattern].
     */
    fun translate(dx: Int, dy: Int): Pattern = Pattern(points().map { it + Point(dx, dy) })

    private inline fun map(f: (Int, Int) -> Point): Pattern =
        Pattern(packed.map { val p = Point(it); f(p.x, p.y) })

    override fun equals(other: Any?): Boolean =
        this === other || (other is Pattern && packed.contentEquals(other.packed))

    override fun hashCode(): Int = packed.contentHashCode()

    override fun toString(): String = "Pattern(${width}x$height, $size cells)"

    companion object {
        val EMPTY = Pattern(emptyList())
    }
}

private fun LongArray.distinctSorted(): LongArray {
    if (isEmpty()) return this
    var n = 1
    for (i in 1 until size) if (this[i] != this[n - 1]) this[n++] = this[i]
    return copyOf(n)
}
