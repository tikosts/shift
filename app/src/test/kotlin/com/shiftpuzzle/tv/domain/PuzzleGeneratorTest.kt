package com.shiftpuzzle.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleGeneratorTest {

    private val seeds = (0L until 300L).map { ShiftRandom.hash("test/$it") }

    @Test
    fun `same seed and depth give the same board`() {
        seeds.take(50).forEach { seed ->
            assertEquals(PuzzleGenerator.generate(seed, 40), PuzzleGenerator.generate(seed, 40))
        }
    }

    @Test
    fun `generate matches the last board of the reference shuffle`() {
        for (depth in listOf(1, 2, 8, 15, 40, 90)) {
            seeds.forEach { seed ->
                assertEquals(
                    "seed $seed depth $depth",
                    PuzzleGenerator.shuffle(seed, depth).last(),
                    PuzzleGenerator.generate(seed, depth),
                )
            }
        }
    }

    @Test
    fun `different seeds give different boards`() {
        val boards = seeds.map { PuzzleGenerator.generate(it, 40) }.toSet()
        assertTrue("only ${boards.size} distinct of ${seeds.size}", boards.size > seeds.size * 95 / 100)
    }

    @Test
    fun `every shuffle step is a legal slide`() {
        seeds.forEach { seed ->
            val path = PuzzleGenerator.shuffle(seed, 60)
            path.zipWithNext().forEach { (before, after) ->
                val moved = PuzzleEngine.movableCells(before).mapNotNull { PuzzleEngine.slide(before, it) }
                assertTrue("seed $seed made an illegal step", after in moved)
            }
        }
    }

    @Test
    fun `generated boards are solvable by replaying the shuffle backwards`() {
        seeds.forEach { seed ->
            val path = PuzzleGenerator.shuffle(seed, 45)
            var board = path.last()
            // Walk back along the recorded path using legal slides only.
            for (target in path.dropLast(1).asReversed()) {
                val previous = PuzzleEngine.movableCells(board).mapNotNull { PuzzleEngine.slide(board, it) }
                    .firstOrNull { it == target }
                assertNotNull("seed $seed: no legal slide back", previous)
                board = previous!!
            }
            assertTrue(board.isSolved)
            assertTrue(PuzzleEngine.isSolvable(path.last()))
        }
    }

    @Test
    fun `the shuffle never immediately reverses its previous move`() {
        seeds.forEach { seed ->
            val path = PuzzleGenerator.shuffle(seed, 90)
            for (i in 2 until path.size) {
                assertNotEquals("seed $seed step $i undid step ${i - 1}", path[i - 2], path[i])
            }
        }
    }

    @Test
    fun `generated boards are never solved and use exactly the requested depth`() {
        // The shortest non-reversing loop back to solved is 12 moves (three turns around a 2×2 block).
        (1..11).forEach { depth ->
            seeds.forEach { seed ->
                val path = PuzzleGenerator.shuffle(seed, depth)
                assertFalse(path.last().isSolved)
                assertEquals(depth + 1, path.size) // without reversals, the board can't return to solved this fast
            }
        }
    }

    @Test
    fun `depth below one is rejected`() {
        runCatching { PuzzleGenerator.generate(1, 0) }.also { assertTrue(it.isFailure) }
    }

    @Test
    fun `random reference values never change`() {
        // SplitMix64 reference outputs for seed 0; FNV-1a 64 reference hashes.
        val random = ShiftRandom(0)
        assertEquals(java.lang.Long.parseUnsignedLong("e220a8397b1dcdaf", 16), random.nextLong())
        assertEquals(java.lang.Long.parseUnsignedLong("6e789e6aa1b965f4", 16), random.nextLong())
        assertEquals(java.lang.Long.parseUnsignedLong("cbf29ce484222325", 16), ShiftRandom.hash(""))
        assertEquals(java.lang.Long.parseUnsignedLong("af63dc4c8601ec8c", 16), ShiftRandom.hash("a"))
    }

    @Test
    fun `fixed seed produces the recorded board`() {
        // Guards against accidental changes to the generator: this must only change with a new Ruleset.
        assertEquals(
            listOf(1, 2, 3, 4, 5, 6, 7, 8, 10, 11, 14, 12, 9, 0, 13, 15),
            PuzzleGenerator.generate(ShiftRandom.hash("shift/v1/campaign/1/0"), 8).toList(),
        )
    }
}
