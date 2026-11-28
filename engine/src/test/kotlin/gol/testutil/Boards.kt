package gol.testutil

import gol.model.Boundary
import gol.model.Grid
import kotlin.random.Random

fun gridOf(w: Int, h: Int, boundary: Boundary, vararg live: Pair<Int, Int>): Grid {
    val g = Grid(w, h, boundary)
    for ((x, y) in live) g[x, y] = true
    return g
}

fun randomGrid(w: Int, h: Int, density: Double, seed: Long, boundary: Boundary): Grid {
    val rnd = Random(seed)
    val g = Grid(w, h, boundary)
    for (y in 0 until h) for (x in 0 until w) if (rnd.nextDouble() < density) g[x, y] = true
    return g
}

fun glider10x10(): Grid =
    gridOf(10, 10, Boundary.TORUS, 1 to 0, 2 to 1, 0 to 2, 1 to 2, 2 to 2)
