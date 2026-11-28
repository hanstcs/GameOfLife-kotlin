package gol.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.parameters.options.convert
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.restrictTo
import com.github.ajalt.clikt.parameters.types.choice
import com.github.ajalt.clikt.parameters.types.double
import com.github.ajalt.clikt.parameters.types.file
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.clikt.parameters.types.long
import gol.dsl.Pattern
import gol.dsl.Patterns
import gol.dsl.board
import gol.model.Boundary
import gol.model.Grid
import gol.model.Rule
import gol.rle.Rle
import java.io.IOException

val PRESETS: Map<String, Pattern> = linkedMapOf(
    "glider" to Patterns.GLIDER,
    "lwss" to Patterns.LWSS,
    "gosper-gun" to Patterns.GOSPER_GUN,
    "pulsar" to Patterns.PULSAR,
    "r-pentomino" to Patterns.R_PENTOMINO,
    "acorn" to Patterns.ACORN,
)

const val DEFAULT_DENSITY = 0.25

class RunCommand(private val runner: (Config) -> Unit = ::launchGame) : CliktCommand(name = "run") {
    override fun help(context: com.github.ajalt.clikt.core.Context) = "Run the simulation in the terminal."

    private val width by option("--width").int().restrictTo(min = 1).default(2000)
    private val height by option("--height").int().restrictTo(min = 1).default(2000)
    private val pattern by option("--pattern", help = "RLE file, placed centred").file(mustExist = true, canBeDir = false)
    private val preset by option("--preset", help = "Built-in pattern, placed centred").choice(*PRESETS.keys.toTypedArray())
    private val random by option("--random", help = "Random fill density (default 0.25 without a pattern)").double().restrictTo(0.0..1.0)
    private val seed by option("--seed").long().default(42L)
    private val rule by option("--rule", help = "Rule such as B3/S23; overrides an RLE header").convert { Rule.parse(it); it }
    private val wrap by option("--wrap", help = "Torus (default) or dead edges").flag("--no-wrap", default = true)
    private val engine by option("--engine").choice("parallel", "sequential").default("parallel")
    private val tps by option("--tps", help = "Ticks per second, clamped to 1..240").int().default(60)
    private val fps by option("--fps", help = "Render frames per second cap").int().restrictTo(min = 1).default(30)
    private val generations by option("--generations", help = "Quit after N ticks (non-interactive runs)").int().restrictTo(min = 1)

    override fun run() {
        if (pattern != null && preset != null) throw UsageError("--pattern and --preset are mutually exclusive")
        val cfg = Config(width, height, pattern, preset, random, seed, rule, wrap, engine, tps, fps, generations)
        try {
            runner(cfg)
        } catch (e: IllegalArgumentException) { // bad RLE, pattern that does not fit, oversized board
            throw UsageError(e.message ?: e.toString())
        } catch (e: IOException) {
            throw UsageError("Cannot read pattern file: ${e.message}")
        }
    }

    companion object {
        /** Builds the start board. Rule precedence: `--rule`, then the RLE header, then Conway. */
        fun buildGrid(cfg: Config): Grid {
            val boundary = if (cfg.wrap) Boundary.TORUS else Boundary.DEAD
            return board(cfg.width, cfg.height, boundary) {
                // rule() first: an explicit rule stops rle() from applying the header rule.
                cfg.rule?.let { rule(it) }
                val density = cfg.random ?: if (cfg.patternFile == null && cfg.preset == null) DEFAULT_DENSITY else null
                if (density != null) random(density, cfg.seed)
                cfg.preset?.let { name ->
                    val p = PRESETS.getValue(name)
                    pattern((cfg.width - p.width) / 2, (cfg.height - p.height) / 2) { include(p) }
                }
                cfg.patternFile?.let { file ->
                    val text = file.readText()
                    val p = Rle.parse(text).pattern
                    rle((cfg.width - p.width) / 2, (cfg.height - p.height) / 2, text)
                }
            }
        }
    }
}
