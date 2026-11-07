package gol.stream

import gol.engine.Engine
import gol.engine.SequentialEngine
import gol.model.BoardView
import gol.model.Grid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Emits the live grid. The view is valid only until the collector returns.
 *  Do NOT apply buffer(), conflate() or flowOn() downstream: they let the engine
 *  overwrite a view that is still being read. Call snapshot() to keep a generation. */
fun Grid.generations(engine: Engine): Flow<BoardView> = flow {
    emit(this@generations)
    while (true) {
        engine.step(this@generations)
        emit(this@generations)
    }
}

/** Synchronous mirror of [generations]. The view is valid only until the next element is requested.
 *  Do NOT buffer or prefetch the sequence (for example by collecting it ahead of use): the engine
 *  overwrites the same grid on every step. Call snapshot() to keep a generation. */
fun Grid.generationsBlocking(engine: SequentialEngine): Sequence<BoardView> = sequence {
    yield(this@generationsBlocking)
    while (true) {
        engine.stepBlocking(this@generationsBlocking)
        yield(this@generationsBlocking)
    }
}
