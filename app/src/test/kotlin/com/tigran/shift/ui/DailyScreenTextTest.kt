package com.tigran.shift.ui

import com.tigran.shift.domain.DailyRecord
import com.tigran.shift.model.GameMode
import com.tigran.shift.ui.daily.dailyStatusText
import com.tigran.shift.ui.game.displayName
import com.tigran.shift.ui.home.ContinueInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DailyScreenTextTest {
    private val today = LocalDate.of(2026, 12, 14)

    @Test
    fun `status for a fresh Daily`() {
        assertEquals("Not played yet · new puzzle every day at 00:00 UTC", dailyStatusText(null, null))
    }

    @Test
    fun `status for a Daily in progress`() {
        assertEquals("In progress · 7 moves · 1:05", dailyStatusText(null, ContinueInfo(GameMode.Daily(today), 7, 65_000)))
    }

    @Test
    fun `status for a solved Daily shows the official result`() {
        assertEquals(
            "Solved today · ★★★ · 12 moves · 0:45 · official result",
            dailyStatusText(DailyRecord(3, 12, 45_000), null),
        )
    }

    @Test
    fun `puzzles are named for titles and dialogs`() {
        assertEquals("Level 7", GameMode.Campaign(7).displayName())
        assertEquals("Daily #348", GameMode.Daily(today).displayName())
        assertEquals("Daily #1", GameMode.Daily(LocalDate.of(2027, 1, 1)).displayName())
    }
}
