package com.shiftpuzzle.tv.domain

import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StarPaceTest {

    @Test
    fun `limits come from the star rules with the same rounding`() {
        val pace = StarRules.Default.pace(moves = 0, initialDistance = 7)
        assertEquals(8, pace.threeStarLimit) // 8.75 rounded down
        assertEquals(12, pace.twoStarLimit) // 12.25 rounded down
    }

    @Test
    fun `pace flags agree with the star rating at every move count`() {
        val rules = StarRules.Default
        val d = 10
        for (moves in 0..30) {
            val pace = rules.pace(moves, d)
            val stars = rules.stars(moves, d)
            assertEquals("3 stars at $moves", stars == 3, pace.onPaceForThree)
            assertEquals("2+ stars at $moves", stars >= 2, pace.onPaceForTwo)
        }
    }

    @Test
    fun `using exactly the limit is still on pace`() {
        val pace = StarRules.Default.pace(moves = 8, initialDistance = 7)
        assertTrue(pace.onPaceForThree)
        assertFalse(StarRules.Default.pace(moves = 9, initialDistance = 7).onPaceForThree)
    }

    @Test
    fun `the pace bar fills toward the three-star limit and stops at full`() {
        assertEquals(0f, StarRules.Default.pace(0, 8).threeStarUsed, 0.0001f)
        assertEquals(0.5f, StarRules.Default.pace(5, 8).threeStarUsed, 0.0001f) // limit 10
        assertEquals(1f, StarRules.Default.pace(40, 8).threeStarUsed, 0.0001f)
    }

    // Empty at (2,2). Movable: 7 (1,2) slides down, 15 (3,2) up, 10 (2,1) right, 11 (2,3) left.
    private val board = Board.of(
        1, 2, 3, 4,
        5, 6, 7, 8,
        9, 10, 0, 11,
        13, 14, 15, 12,
    )

    @Test
    fun `selection status describes the cell under the highlight`() {
        assertEquals(SelectionStatus.Empty, selectionStatus(board, Cell.at(2, 2), solved = false))
        assertEquals(
            SelectionStatus.Movable(7, Direction.Down),
            selectionStatus(board, Cell.at(1, 2), solved = false),
        )
        assertEquals(
            SelectionStatus.Movable(11, Direction.Left),
            selectionStatus(board, Cell.at(2, 3), solved = false),
        )
        assertEquals(SelectionStatus.Blocked(1), selectionStatus(board, Cell.at(0, 0), solved = false))
    }

    @Test
    fun `a solved board always reads solved`() {
        assertEquals(SelectionStatus.Solved, selectionStatus(Board.Solved, Cell.at(0, 0), solved = true))
    }
}
