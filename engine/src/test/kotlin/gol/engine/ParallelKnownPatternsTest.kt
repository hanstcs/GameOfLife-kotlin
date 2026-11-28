package gol.engine

class ParallelKnownPatternsTest : KnownPatternsTest() {
    override fun engine(): Engine = ParallelEngine(bands = 3, parallelThreshold = 0)
}
