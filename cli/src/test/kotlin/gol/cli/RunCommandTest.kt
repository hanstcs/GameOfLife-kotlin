package gol.cli

import com.github.ajalt.clikt.testing.test
import gol.model.Boundary
import gol.model.Rule
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RunCommandTest {
    private val glider = "x = 3, y = 3, rule = B3/S23\nbo\$2bo\$3o!\n"

    private fun rleFile(text: String = glider): File =
        File.createTempFile("gol", ".rle").also { it.deleteOnExit(); it.writeText(text) }

    @Test fun rulePrecedence() {
        val file = rleFile()
        val flag = RunCommand.buildGrid(Config(width = 20, height = 20, patternFile = file, rule = "B36/S23"))
        assertEquals(Rule.parse("B36/S23"), flag.rule)
        val header = RunCommand.buildGrid(Config(width = 20, height = 20, patternFile = file))
        assertEquals(Rule.parse("B3/S23"), header.rule)
        val none = RunCommand.buildGrid(Config(width = 20, height = 20, preset = "glider"))
        assertEquals(Rule.CONWAY, none.rule)
    }

    @Test fun headerRuleAppliesWhenDifferentFromConway() {
        val file = rleFile("x = 3, y = 3, rule = B36/S23\nbo\$2bo\$3o!\n")
        assertEquals(Rule.parse("B36/S23"), RunCommand.buildGrid(Config(width = 20, height = 20, patternFile = file)).rule)
        assertEquals(Rule.CONWAY, RunCommand.buildGrid(Config(width = 20, height = 20, patternFile = file, rule = "B3/S23")).rule)
    }

    @Test fun parsesFlags() {
        var captured: Config? = null
        val result = RunCommand(runner = { captured = it })
            .test("--width 64 --height 32 --no-wrap --engine sequential --tps 10")
        assertEquals(0, result.statusCode)
        val cfg = captured!!
        assertEquals(64, cfg.width)
        assertEquals(32, cfg.height)
        assertEquals(false, cfg.wrap)
        assertEquals("sequential", cfg.engine)
        assertEquals(10, cfg.tps)
        assertEquals(30, cfg.fps)
        assertEquals(42L, cfg.seed)
    }

    @Test fun defaults() {
        var captured: Config? = null
        RunCommand(runner = { captured = it }).test("")
        val cfg = captured!!
        assertEquals(2000, cfg.width)
        assertEquals("parallel", cfg.engine)
        assertEquals(60, cfg.tps)
        assertEquals(true, cfg.wrap)
    }

    @Test fun patternAndPresetAreMutuallyExclusive() {
        var ran = false
        val file = rleFile()
        val result = RunCommand(runner = { ran = true }).test("--pattern ${file.path} --preset glider")
        assertNotEquals(0, result.statusCode)
        assertTrue(!ran)
    }

    @Test fun presetIsPlacedCentred() {
        val g = RunCommand.buildGrid(Config(width = 20, height = 20, preset = "glider", wrap = false))
        assertEquals(Boundary.DEAD, g.boundary)
        assertEquals(5, g.population())
        assertTrue(g[8, 8] || g[9, 8] || g[8, 9] || g[9, 9])
    }

    @Test fun defaultsToRandomFill() {
        val g = RunCommand.buildGrid(Config(width = 50, height = 50))
        assertTrue(g.population() in 400..900)
    }

    private fun assertCleanError(args: String, contains: String) {
        val result = RunCommand().test(args)
        assertNotEquals(0, result.statusCode, "status for: $args")
        assertTrue(result.output.contains(contains), "output for '$args' was: ${result.output}")
        assertTrue(!result.output.contains("Exception"), "no exception name in: ${result.output}")
        assertTrue(!result.output.contains("\tat "), "no stack trace in: ${result.output}")
    }

    @Test fun badRuleIsACleanError() {
        assertCleanError("--rule foo --width 10 --height 10", "foo")
    }

    @Test fun badRleFileIsACleanError() {
        val file = rleFile("x = 3, y = 1\n99o!\n")
        assertCleanError("--pattern ${file.path} --width 10 --height 10", "exceeds")
    }

    @Test fun patternTooBigForDeadBoardIsACleanError() {
        assertCleanError("--no-wrap --preset gosper-gun --width 2 --height 2", "exceeds")
    }

    @Test fun randomDensityMustBeInRange() {
        for (bad in listOf("1.5", "-0.1")) {
            val result = RunCommand(runner = { }).test("--random $bad")
            assertNotEquals(0, result.statusCode, "status for --random $bad")
        }
        assertEquals(0, RunCommand(runner = { }).test("--random 0.5").statusCode)
    }
}
