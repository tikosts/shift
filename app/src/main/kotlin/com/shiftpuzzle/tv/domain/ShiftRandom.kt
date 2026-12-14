package com.shiftpuzzle.tv.domain

/**
 * Deterministic random numbers (SplitMix64). Our own implementation so that puzzles never change
 * because a platform or library RNG changed: the same seed gives the same sequence everywhere.
 */
class ShiftRandom(seed: Long) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    /** Uniform-enough integer in 0 until [bound] (bias < 2^-50 for the tiny bounds used here). */
    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        return ((nextLong() ushr 1) % bound).toInt()
    }

    companion object {
        private const val GOLDEN_GAMMA = -0x61c8864680b583ebL // 0x9E3779B97F4A7C15

        private const val FNV_OFFSET = -0x340d631b7bdddcdbL // 0xCBF29CE484222325
        private const val FNV_PRIME = 0x100000001b3L

        /** FNV-1a 64-bit hash of [text]'s UTF-8 bytes; turns readable seed keys into seeds. */
        fun hash(text: String): Long {
            var h = FNV_OFFSET
            for (b in text.encodeToByteArray()) {
                h = h xor (b.toLong() and 0xFF)
                h *= FNV_PRIME
            }
            return h
        }
    }
}
