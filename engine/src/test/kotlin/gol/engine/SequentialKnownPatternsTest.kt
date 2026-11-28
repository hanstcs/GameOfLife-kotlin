package gol.engine

class SequentialKnownPatternsTest : KnownPatternsTest() {
    override fun engine(): Engine = SequentialEngine()
}
