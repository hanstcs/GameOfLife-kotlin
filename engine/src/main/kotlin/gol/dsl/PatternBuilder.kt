package gol.dsl

import gol.model.Point

/**
 * Collects raw cell coordinates relative to the pattern's anchor, which the enclosing
 * [BoardBuilder.pattern] call places on the board. Coordinates are not normalised.
 */
@LifeDsl
class PatternBuilder internal constructor() {
    private val collected = ArrayList<Point>()

    internal val cells: List<Point> get() = collected

    fun cell(x: Int, y: Int) {
        collected += Point(x, y)
    }

    /**
     * Adds cells from an ASCII picture anchored at (0, 0): row index is y, column index is x.
     * `O`, `#` and `*` are alive; `.` and space are dead; anything else throws.
     */
    fun cells(picture: String) {
        picture.trimIndent().lines().forEachIndexed { y, line ->
            line.forEachIndexed { x, c ->
                when (c) {
                    'O', '#', '*' -> cell(x, y)
                    '.', ' ' -> Unit
                    else -> throw IllegalArgumentException("invalid character '$c' at row $y, column $x in cell picture")
                }
            }
        }
    }

    /** Adds [p]'s (normalised) cells shifted by ([dx], [dy]). */
    fun include(p: Pattern, dx: Int = 0, dy: Int = 0) {
        for (pt in p.points()) cell(pt.x + dx, pt.y + dy)
    }
}
