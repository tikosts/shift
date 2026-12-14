package com.shiftpuzzle.tv.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ShiftColorsTest {

    @Test
    fun `tile colour follows the home row`() {
        val expected = mapOf(
            ShiftColors.Row1Coral to 1..4,
            ShiftColors.Row2Sun to 5..8,
            ShiftColors.Row3Mint to 9..12,
            ShiftColors.Row4Sky to 13..15,
        )
        expected.forEach { (color, values) ->
            values.forEach { value -> assertEquals("tile $value", color, ShiftColors.tileColor(value)) }
        }
    }

    @Test
    fun `row colours match the handoff hex values`() {
        assertEquals(Color(0xFFFF7A6B), ShiftColors.Row1Coral)
        assertEquals(Color(0xFFFFC94A), ShiftColors.Row2Sun)
        assertEquals(Color(0xFF43D6A1), ShiftColors.Row3Mint)
        assertEquals(Color(0xFF5CB8FF), ShiftColors.Row4Sky)
        assertEquals(Color(0xFF12131C), ShiftColors.Background)
    }

    @Test
    fun `empty cell and out-of-range values have no tile colour`() {
        listOf(0, 16, -1).forEach { value ->
            assertThrows(IllegalArgumentException::class.java) { ShiftColors.tileColor(value) }
        }
    }
}
