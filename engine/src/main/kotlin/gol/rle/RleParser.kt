package gol.rle

import gol.dsl.Pattern
import gol.model.Point
import gol.model.Rule

/** Single-pass RLE parser: a regex for the header, a character state machine for the body. */
internal class RleParser(private val text: String) {
    private companion object {
        val HEADER = Regex("""x\s*=\s*(\d+)\s*,\s*y\s*=\s*(\d+)(?:\s*,\s*rule\s*=\s*(\S+))?""")
    }

    fun parse(): RlePattern {
        val lines = text.split('\n')
        var name: String? = null
        var i = 0
        var headerLine = -1
        var header: MatchResult? = null
        while (i < lines.size) {
            val raw = lines[i].trimEnd('\r')
            val trimmed = raw.trim()
            i++
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("#")) {
                if (trimmed.startsWith("#N")) name = trimmed.substring(2).trim()
                continue
            }
            headerLine = i
            header = HEADER.matchAt(trimmed, 0)
                ?: throw RleParseException(headerLine, 1, "expected header 'x = <n>, y = <n>' but found '$trimmed'")
            break
        }
        if (header == null) throw RleParseException(maxOf(lines.size, 1), 1, "missing header 'x = <n>, y = <n>'")

        val width = header.groupValues[1].toIntOrNull()
            ?: throw RleParseException(headerLine, 1, "x is too large: ${header.groupValues[1]}")
        val height = header.groupValues[2].toIntOrNull()
            ?: throw RleParseException(headerLine, 1, "y is too large: ${header.groupValues[2]}")
        val rule = header.groups[3]?.value?.let {
            try {
                Rule.parse(it)
            } catch (e: IllegalArgumentException) {
                throw RleParseException(headerLine, 1, "invalid rule: ${e.message}")
            }
        }
        return RlePattern(name, width, height, rule, parseBody(lines, i, width, height))
    }

    private fun parseBody(lines: List<String>, firstIndex: Int, width: Int, height: Int): Pattern {
        val maxCount = maxOf(width, height)
        val cells = ArrayList<Point>()
        var x = 0
        var y = 0
        var count = 0
        var hasCount = false
        var countLine = 0
        var countCol = 0

        for (li in firstIndex until lines.size) {
            val line = lines[li].trimEnd('\r')
            val lineNo = li + 1
            for (ci in line.indices) {
                val c = line[ci]
                val col = ci + 1
                when {
                    c.isWhitespace() -> {}
                    c in '0'..'9' -> {
                        if (!hasCount) {
                            hasCount = true
                            countLine = lineNo
                            countCol = col
                        }
                        count = count * 10 + (c - '0')
                        if (count > maxCount) {
                            throw RleParseException(countLine, countCol, "count exceeds $maxCount")
                        }
                    }
                    c == '!' -> return Pattern(cells)
                    c == '$' || c.isLetter() -> {
                        val n = if (hasCount) count else 1
                        val tLine = if (hasCount) countLine else lineNo
                        val tCol = if (hasCount) countCol else col
                        hasCount = false
                        count = 0
                        if (c == '$') {
                            y += n
                            x = 0
                        } else {
                            // Only live cells are content; dead runs and `$` just move the cursor.
                            if (c != 'b') {
                                if (x + n > width) throw RleParseException(tLine, tCol, "run extends beyond x = $width")
                                if (y >= height) throw RleParseException(tLine, tCol, "row $y is beyond y = $height")
                                for (k in 0 until n) cells.add(Point(x + k, y))
                            }
                            x += n
                        }
                    }
                    else -> throw RleParseException(lineNo, col, "unexpected character '$c'")
                }
            }
        }
        return Pattern(cells)
    }
}
