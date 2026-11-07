package gol.bench

import gol.engine.ParallelEngine
import gol.engine.SequentialEngine
import gol.model.Grid
import kotlinx.benchmark.Benchmark
import kotlinx.benchmark.BenchmarkMode
import kotlinx.benchmark.BenchmarkTimeUnit
import kotlinx.benchmark.Mode
import kotlinx.benchmark.OutputTimeUnit
import kotlinx.benchmark.Param
import kotlinx.benchmark.Scope
import kotlinx.benchmark.Setup
import kotlinx.benchmark.State
import kotlinx.coroutines.runBlocking
import kotlin.random.Random

/**
 * One generation step per op, across board sizes and engine variants. `seq` is [SequentialEngine];
 * `parN` is [ParallelEngine] with `bands = N` and `parallelThreshold = 0` (always parallel).
 * The grid mutates in place, so the board evolves during a trial; the kernel is branch-free, so cost
 * per cell does not depend on density. Results: `docs/notes/benchmarks.md`.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(BenchmarkTimeUnit.MILLISECONDS)
open class StepBenchmark {
    @Param("128", "512", "1000", "2000", "4000")
    var size: Int = 0

    @Param("seq", "par1", "par2", "par4", "par10", "par20", "par40")
    var engine: String = ""

    private lateinit var grid: Grid
    private var sequential: SequentialEngine? = null
    private var parallel: ParallelEngine? = null

    @Setup
    fun setUp() {
        grid = Grid(size, size)
        val random = Random(42)
        for (y in 0 until size) for (x in 0 until size) {
            if (random.nextInt(100) < 25) grid.set(x, y, true)
        }
        if (engine == "seq") {
            sequential = SequentialEngine()
        } else {
            parallel = ParallelEngine(bands = engine.removePrefix("par").toInt(), parallelThreshold = 0)
        }
    }

    @Benchmark
    fun step() {
        val seq = sequential
        if (seq != null) seq.stepBlocking(grid) else runBlocking { parallel!!.step(grid) }
    }
}

/** Same workload in SampleTime mode, used by the `p99` configuration for tail latency. */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.SampleTime)
@OutputTimeUnit(BenchmarkTimeUnit.MILLISECONDS)
open class StepSampleBenchmark : StepBenchmark()
