package gol.rle

import gol.dsl.Pattern
import gol.model.Rule

/** RLE writer: run-length encodes each row, then wraps the body at [MAX_LINE] characters without splitting tokens. */
internal object RleWriter {
    private const val MAX_LINE = 70

    fun write(pattern: Pattern, rule: Rule, name: String?): String {
        val out = StringBuilder()
        if (name != null) out.append("#N ").append(name).append('\n')
        out.append("x = ").append(pattern.width).append(", y = ").append(pattern.height)
            .append(", rule = ").append(rule).append('\n')
        appendWrapped(out, tokens(pattern))
        return out.toString()
    }

    // Every run count is at most max(width, height), which the strict parser accepts: a `b`/`o` run lies within
    // one row (<= width) and an `n$` gap spans at most height - 1 row ends (< height).
    private fun tokens(pattern: Pattern): List<String> {
        val rows = pattern.points().groupBy({ it.y }, { it.x }).toSortedMap()
        val tokens = ArrayList<String>()
        var previousY = -1
        for ((y, xs) in rows) {
            if (previousY >= 0) tokens.add(token(y - previousY, '$'))
            previousY = y
            val sorted = xs.sorted()
            var cursor = 0
            var i = 0
            while (i < sorted.size) {
                val start = sorted[i]
                var end = i
                while (end + 1 < sorted.size && sorted[end + 1] == sorted[end] + 1) end++
                if (start > cursor) tokens.add(token(start - cursor, 'b'))
                tokens.add(token(end - i + 1, 'o'))
                cursor = sorted[end] + 1
                i = end + 1
            }
        }
        tokens.add("!")
        return tokens
    }

    private fun token(count: Int, tag: Char): String = if (count == 1) tag.toString() else "$count$tag"

    private fun appendWrapped(out: StringBuilder, tokens: List<String>) {
        var lineLength = 0
        for (t in tokens) {
            if (lineLength > 0 && lineLength + t.length > MAX_LINE) {
                out.append('\n')
                lineLength = 0
            }
            out.append(t)
            lineLength += t.length
        }
        out.append('\n')
    }
}
