package gol.model

/** Read-only view of a board at one generation. */
interface BoardView {
    val width: Int
    val height: Int
    val boundary: Boundary
    val generation: Long

    /** Whether the cell at ([x], [y]) is alive. Throws [IllegalArgumentException] if out of range. */
    operator fun get(x: Int, y: Int): Boolean

    /** Number of live cells. */
    fun population(): Int
}
