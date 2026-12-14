package com.shiftpuzzle.tv.model

/** A cell of the 4×4 board, by index 0..15 in reading order (row = index / 4, column = index % 4). */
@JvmInline
value class Cell(val index: Int) {
    init {
        require(index in 0 until Board.CELLS) { "Cell index must be 0..15, was $index" }
    }

    val row: Int get() = index / Board.SIZE
    val column: Int get() = index % Board.SIZE

    /** The neighbouring cell in [direction], or null at the board edge. */
    fun neighbour(direction: Direction): Cell? {
        val r = row + direction.dRow
        val c = column + direction.dColumn
        return if (r in 0 until Board.SIZE && c in 0 until Board.SIZE) at(r, c) else null
    }

    override fun toString(): String = "Cell(r$row,c$column)"

    companion object {
        fun at(row: Int, column: Int): Cell {
            require(row in 0 until Board.SIZE && column in 0 until Board.SIZE) { "($row, $column) is off the board" }
            return Cell(row * Board.SIZE + column)
        }

        val all: List<Cell> = (0 until Board.CELLS).map(::Cell)
    }
}

enum class Direction(val dRow: Int, val dColumn: Int) {
    Up(-1, 0),
    Down(1, 0),
    Left(0, -1),
    Right(0, 1),
    ;

    val opposite: Direction
        get() = when (this) {
            Up -> Down
            Down -> Up
            Left -> Right
            Right -> Left
        }
}

/**
 * Immutable 4×4 board. Tiles are 1..15; the empty cell is [EMPTY] (0).
 * Always holds each of 0..15 exactly once.
 */
class Board private constructor(private val cells: IntArray) {

    val emptyCell: Cell = Cell(cells.indexOf(EMPTY))

    operator fun get(cell: Cell): Int = cells[cell.index]

    /** Where [value] currently sits. */
    fun cellOf(value: Int): Cell {
        require(value in 0 until CELLS) { "Value must be 0..15, was $value" }
        return Cell(cells.indexOf(value))
    }

    val isSolved: Boolean get() = cells.contentEquals(SOLVED_CELLS)

    fun toList(): List<Int> = cells.toList()

    /** Board with the values in [a] and [b] exchanged. Only the engine may call this, for legal slides. */
    internal fun swap(a: Cell, b: Cell): Board {
        val next = cells.copyOf()
        next[a.index] = cells[b.index]
        next[b.index] = cells[a.index]
        return Board(next)
    }

    override fun equals(other: Any?): Boolean = other is Board && cells.contentEquals(other.cells)
    override fun hashCode(): Int = cells.contentHashCode()
    override fun toString(): String = cells.toList().chunked(SIZE).joinToString(" / ") { it.joinToString(",") }

    companion object {
        const val SIZE = 4
        const val CELLS = SIZE * SIZE
        const val EMPTY = 0

        private val SOLVED_CELLS = IntArray(CELLS) { if (it == CELLS - 1) EMPTY else it + 1 }

        val Solved: Board = Board(SOLVED_CELLS.copyOf())

        /** Board from 16 values in reading order; throws unless they are exactly 0..15. */
        fun of(values: List<Int>): Board {
            require(isPermutation(values)) { "A board needs each of 0..15 exactly once, got $values" }
            return Board(values.toIntArray())
        }

        fun of(vararg values: Int): Board = of(values.toList())

        fun isPermutation(values: List<Int>): Boolean =
            values.size == CELLS && values.toSet() == (0 until CELLS).toSet()

        /** Home cell of a numbered tile: tile v belongs at index v − 1. */
        fun homeOf(value: Int): Cell {
            require(value in 1 until CELLS) { "Tile must be 1..15, was $value" }
            return Cell(value - 1)
        }
    }
}
