package gol.model

/** How the board treats cells beyond its edges. */
enum class Boundary {
    /** Edges wrap around: the board is a torus. */
    TORUS,

    /** Everything outside the board is permanently dead. */
    DEAD,
}
