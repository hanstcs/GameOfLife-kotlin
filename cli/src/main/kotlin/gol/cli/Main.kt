package gol.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.mordant.terminal.Terminal
import gol.cli.render.TerminalRenderer
import kotlinx.coroutines.runBlocking

class Gol : CliktCommand(name = "gol") {
    override fun help(context: com.github.ajalt.clikt.core.Context) = "Game of Life engine."
    override fun run() = Unit
}

/** Default runner for `gol run`: builds the board and drives the loop on the main thread. */
fun launchGame(cfg: Config) {
    val grid = RunCommand.buildGrid(cfg)
    val engine = createEngine(cfg.engine)
    val terminal = Terminal()
    val renderer = TerminalRenderer(terminal)
    runBlocking { runGame(grid, engine, renderer, terminal, cfg) }
}

fun main(args: Array<String>) = Gol().subcommands(RunCommand(), BenchCommand()).main(args)
