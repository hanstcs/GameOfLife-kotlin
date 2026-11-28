package gol.cli.render

object FrameDiff {
    private const val ESC = '\u001b'

    /**
     * Appends the cursor-positioned changes from [prev] to [cur] onto [out]. A null [prev] means a
     * full redraw, with every row positioned explicitly. Identical frames append nothing.
     */
    fun write(prev: CharArray?, cur: CharArray, cols: Int, rows: Int, out: StringBuilder) {
        for (r in 0 until rows) {
            val base = r * cols
            if (prev == null) {
                position(out, r, 0)
                out.append(cur, base, cols)
                continue
            }
            var c = 0
            while (c < cols) {
                if (cur[base + c] == prev[base + c]) {
                    c++
                    continue
                }
                val start = c
                while (c < cols && cur[base + c] != prev[base + c]) c++
                position(out, r, start)
                out.append(cur, base + start, c - start)
            }
        }
    }

    private fun position(out: StringBuilder, row: Int, col: Int) {
        out.append(ESC).append('[').append(row + 1).append(';').append(col + 1).append('H')
    }
}
