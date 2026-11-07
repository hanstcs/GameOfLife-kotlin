package gol.engine

/**
 * Computes the next state of interior rows `[rowFrom, rowTo)` (0-based interior indices) of a padded
 * board, reading [src] and writing [dst]. Ghost cells of [src] must already be up to date.
 *
 * Branch-free and allocation-free: no boxing, lambdas or sequences in the loop. The rule is a
 * 32-entry lookup indexed by `(alive shl 4) or neighbourCount`.
 */
internal fun stepRows(
    src: ByteArray,
    dst: ByteArray,
    stride: Int,
    width: Int,
    rowFrom: Int,
    rowTo: Int,
    table: ByteArray,
) {
    for (y in rowFrom + 1..rowTo) {            // padded row index
        var i = y * stride + 1
        val end = i + width
        while (i < end) {
            val n = src[i - stride - 1] + src[i - stride] + src[i - stride + 1] +
                    src[i - 1] + src[i + 1] +
                    src[i + stride - 1] + src[i + stride] + src[i + stride + 1]
            dst[i] = table[(src[i].toInt() shl 4) or n]
            i++
        }
    }
}
