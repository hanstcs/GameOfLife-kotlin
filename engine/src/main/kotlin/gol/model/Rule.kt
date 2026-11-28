package gol.model

/**
 * A life-like cellular automaton rule in B/S notation (e.g. `B3/S23`).
 *
 * [birth] and [survive] are the source of truth; [table] is derived from them in one place and is
 * what the fast kernel reads. A naive engine can evaluate the sets directly as an independent oracle.
 */
class Rule private constructor(val birth: Set<Int>, val survive: Set<Int>) {
    /** 32 entries indexed by `(alive shl 4) or neighbourCount`; value is the next state (0 or 1). */
    internal val table: ByteArray = ByteArray(32).also { t ->
        for (n in 0..8) {
            if (n in birth) t[n] = 1
            if (n in survive) t[(1 shl 4) or n] = 1
        }
    }

    override fun toString(): String =
        "B${birth.sorted().joinToString("")}/S${survive.sorted().joinToString("")}"

    override fun equals(other: Any?): Boolean =
        other is Rule && birth == other.birth && survive == other.survive

    override fun hashCode(): Int = 31 * birth.hashCode() + survive.hashCode()

    companion object {
        val CONWAY: Rule = Rule(setOf(3), setOf(2, 3))

        private val BS = Regex("B([0-8]*)/S([0-8]*)")
        private val LEGACY = Regex("([0-8]*)/([0-8]*)")

        /** Parses `B3/S23` (case-insensitive) or the legacy `S/B` form `23/3`. */
        fun parse(spec: String): Rule {
            val s = spec.trim().uppercase()
            val colon = s.indexOf(':')
            require(colon < 0) { "unsupported rule suffix '${s.substring(colon)}' in '$spec'" }
            BS.matchEntire(s)?.let { return Rule(digits(it.groupValues[1]), digits(it.groupValues[2])) }
            LEGACY.matchEntire(s)?.let { return Rule(digits(it.groupValues[2]), digits(it.groupValues[1])) }
            throw IllegalArgumentException("invalid rule '$spec', expected e.g. B3/S23")
        }

        private fun digits(s: String): Set<Int> = s.map { it - '0' }.toSet()
    }
}
