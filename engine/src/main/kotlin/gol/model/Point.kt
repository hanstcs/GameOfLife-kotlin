package gol.model

/**
 * A cell coordinate packed into a single [Long]: `x` in the high 32 bits, `y` in the low 32 bits.
 * Being an inline value class, it carries no allocation on the JVM.
 */
@JvmInline
value class Point(val packed: Long) {
    constructor(x: Int, y: Int) : this((x.toLong() shl 32) or (y.toLong() and 0xFFFF_FFFFL))

    val x: Int get() = (packed shr 32).toInt()
    val y: Int get() = packed.toInt()

    operator fun plus(o: Point) = Point(x + o.x, y + o.y)

    override fun toString() = "($x, $y)"
}
