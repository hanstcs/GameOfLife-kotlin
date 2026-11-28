package gol.dsl

import gol.rle.Rle

/** Built-in patterns, parsed once from canonical RLE text. */
object Patterns {
    val GLIDER: Pattern = Rle.parse("x = 3, y = 3\nbo\$2bo\$3o!").pattern
    val LWSS: Pattern = Rle.parse("x = 5, y = 4\nbo2bo\$o4b\$o3bo\$4o!").pattern
    val GOSPER_GUN: Pattern = Rle.parse("x = 36, y = 9\n24bo\$22bobo\$12b2o6b2o12b2o\$11bo3bo4b2o12b2o\$2o8bo5bo3b2o\$2o8bo3bob2o4bobo\$10bo5bo7bo\$11bo3bo\$12b2o!").pattern
    val PULSAR: Pattern = Rle.parse("x = 13, y = 13\n2b3o3b3o2\$o4bobo4bo\$o4bobo4bo\$o4bobo4bo\$2b3o3b3o2\$2b3o3b3o\$o4bobo4bo\$o4bobo4bo\$o4bobo4bo2\$2b3o3b3o!").pattern
    val R_PENTOMINO: Pattern = Rle.parse("x = 3, y = 3\nb2o\$2o\$bo!").pattern
    val ACORN: Pattern = Rle.parse("x = 7, y = 3\nbo\$3bo\$2o2b3o!").pattern
}

fun PatternBuilder.glider() = include(Patterns.GLIDER)
fun PatternBuilder.lwss() = include(Patterns.LWSS)
fun PatternBuilder.gosperGliderGun() = include(Patterns.GOSPER_GUN)
fun PatternBuilder.pulsar() = include(Patterns.PULSAR)
fun PatternBuilder.rPentomino() = include(Patterns.R_PENTOMINO)
fun PatternBuilder.acorn() = include(Patterns.ACORN)
