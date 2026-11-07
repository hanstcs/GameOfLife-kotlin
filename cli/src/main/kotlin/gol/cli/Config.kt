package gol.cli

import java.io.File

/** Everything `gol run` needs to build a board and drive the loop. */
data class Config(
    val width: Int = 2000,
    val height: Int = 2000,
    val patternFile: File? = null,
    val preset: String? = null,
    /** Random fill density; null means 0.25 when neither a pattern nor a preset is given. */
    val random: Double? = null,
    val seed: Long = 42,
    val rule: String? = null,
    val wrap: Boolean = true,
    val engine: String = "parallel",
    val tps: Int = 60,
    val fps: Int = 30,
    /** Stop after this many ticks; null runs until the user quits. */
    val generations: Int? = null,
)
