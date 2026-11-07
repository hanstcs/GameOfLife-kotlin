package gol.rle

import gol.dsl.Pattern
import gol.model.Rule

/** A parsed RLE file: header size, optional name and rule, and the live cells. */
data class RlePattern(val name: String?, val width: Int, val height: Int, val rule: Rule?, val pattern: Pattern)

/** Thrown for malformed RLE text. [line] and [column] are 1-based and point at the offending token. */
class RleParseException(val line: Int, val column: Int, message: String) :
    IllegalArgumentException("$line:$column: $message")

object Rle {
    /** Parses RLE [text]. Strict about bad tokens, lenient about a missing `!`. */
    fun parse(text: String): RlePattern = RleParser(text).parse()

    /** Writes [pattern] as RLE text that [parse] reads back to an equal pattern. */
    fun write(pattern: Pattern, rule: Rule = Rule.CONWAY, name: String? = null): String =
        RleWriter.write(pattern, rule, name)
}
