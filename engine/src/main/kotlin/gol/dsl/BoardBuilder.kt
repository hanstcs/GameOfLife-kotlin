package gol.dsl

import gol.model.Boundary
import gol.model.Grid
import gol.model.Point
import gol.model.Rule
import gol.rle.Rle
import kotlin.random.Random

@LifeDsl
class BoardBuilder internal constructor(val width: Int, val height: Int, val boundary: Boundary) {
    private val grid = Grid(width, height, boundary)
    private var ruleExplicit = false

    internal fun build(): Grid = grid

    fun rule(spec: String) {
        grid.rule = Rule.parse(spec)
        ruleExplicit = true
    }

    fun cell(x: Int, y: Int) {
        place(listOf(Point(0, 0)), x, y, null)
    }

    fun pattern(x: Int, y: Int, block: PatternBuilder.() -> Unit) {
        place(PatternBuilder().apply(block).cells, x, y, null)
    }

    /**
     * Places an RLE pattern; its header rule applies unless [rule] was called.
     *
     * The normalised pattern is anchored at ([x], [y]), not the RLE header's `x`/`y` box, so leading
     * blank rows or columns in a hand-written RLE are dropped.
     */
    fun rle(x: Int, y: Int, text: String) {
        val parsed = Rle.parse(text)
        place(parsed.pattern.points(), x, y, parsed.name)
        if (!ruleExplicit) parsed.rule?.let { grid.rule = it }
    }

    /** Sets each cell alive with probability [density], in row-major order; never clears a cell. */
    fun random(density: Double, seed: Long) {
        require(density in 0.0..1.0) { "density must be in 0.0..1.0, got $density" }
        val rnd = Random(seed)
        for (y in 0 until height) for (x in 0 until width) {
            if (rnd.nextDouble() < density) grid[x, y] = true
        }
    }

    private fun place(cells: List<Point>, px: Int, py: Int, name: String?) {
        if (cells.isEmpty()) return
        if (boundary == Boundary.DEAD) {
            var minX = Int.MAX_VALUE
            var minY = Int.MAX_VALUE
            var maxX = Int.MIN_VALUE
            var maxY = Int.MIN_VALUE
            var outside = false
            for (c in cells) {
                if (c.x < minX) minX = c.x
                if (c.x > maxX) maxX = c.x
                if (c.y < minY) minY = c.y
                if (c.y > maxY) maxY = c.y
                val gx = c.x.toLong() + px
                val gy = c.y.toLong() + py
                if (gx !in 0 until width || gy !in 0 until height) outside = true
            }
            if (outside) {
                val label = name ?: "${maxX.toLong() - minX + 1}x${maxY.toLong() - minY + 1}"
                throw IllegalArgumentException("pattern $label at ($px, $py) exceeds ${width}x$height board")
            }
        }
        for (c in cells) {
            grid[Math.floorMod(c.x + px, width), Math.floorMod(c.y + py, height)] = true
        }
    }
}
