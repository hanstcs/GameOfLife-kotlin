package gol.engine

import gol.model.Boundary
import gol.model.Grid

/**
 * Slow, obviously-correct reference engine. Evaluates `rule.birth` / `rule.survive` directly,
 * never reads `rule.table` and never touches ghost cells, so it is independent of the fast kernels.
 */
class NaiveEngine : Engine {
    override suspend fun step(grid: Grid) {
        val w = grid.width
        val h = grid.height
        val birth = grid.rule.birth
        val survive = grid.rule.survive
        val torus = grid.boundary == Boundary.TORUS
        val back = grid.back
        for (y in 0 until h) {
            for (x in 0 until w) {
                var n = 0
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    var nx = x + dx
                    var ny = y + dy
                    if (torus) {
                        nx = Math.floorMod(nx, w)
                        ny = Math.floorMod(ny, h)
                    } else if (nx !in 0 until w || ny !in 0 until h) {
                        continue
                    }
                    if (grid[nx, ny]) n++
                }
                val alive = grid[x, y]
                val next = if (alive) n in survive else n in birth
                back[grid.index(x, y)] = if (next) 1 else 0
            }
        }
        grid.swap()
    }
}
