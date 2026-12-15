package com.shiftpuzzle.tv.ui

import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.complete
import com.shiftpuzzle.tv.domain.completeDaily
import com.shiftpuzzle.tv.domain.formatPlayTime
import com.shiftpuzzle.tv.ui.progress.movesTotalText
import com.shiftpuzzle.tv.ui.settings.SettingsItem
import com.shiftpuzzle.tv.ui.settings.resetBody
import com.shiftpuzzle.tv.ui.settings.settingSubtitle
import com.shiftpuzzle.tv.ui.settings.settingValue
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SettingsProgressTextTest {

    @Test
    fun `toggles read On or Off and links read an arrow`() {
        val s = AppSettings(soundEffects = true, music = false)
        assertEquals("On", settingValue(SettingsItem.SoundEffects, s))
        assertEquals("Off", settingValue(SettingsItem.Music, s))
        assertEquals("›", settingValue(SettingsItem.HowToPlay, s))
        assertEquals("›", settingValue(SettingsItem.Reset, s))
    }

    @Test
    fun `reduced motion explains itself when animations are off`() {
        assertEquals("Shorter moves, no wobble", settingSubtitle(SettingsItem.ReducedMotion, AppSettings()))
        assertEquals(
            "Not needed while animations are off",
            settingSubtitle(SettingsItem.ReducedMotion, AppSettings(animations = false)),
        )
    }

    @Test
    fun `the reset warning states what would be lost`() {
        val p = PlayerProgress().complete(1, 14, 1, 12).first.complete(2, 18, 1, 12).first // 2 levels, 5 stars
        assertEquals(
            "This clears 2 solved levels, 5 stars and all best records. Your settings are kept. This can't be undone.",
            resetBody(p, hasUnfinishedGame = false),
        )
        val withDaily = p.completeDaily(LocalDate.of(2026, 12, 14), 14, 1, 12).first
        assertEquals(
            "This clears 2 solved levels, 5 stars and all best records, including Daily results, " +
                "and discards your unfinished game. Your settings are kept. This can't be undone.",
            resetBody(withDaily, hasUnfinishedGame = true),
        )
        assertEquals(
            "This clears 1 solved level, 3 stars and all best records. Your settings are kept. This can't be undone.",
            resetBody(PlayerProgress().complete(1, 14, 1, 12).first, false),
        )
    }

    @Test
    fun `play time reads hours and minutes`() {
        assertEquals("0m", formatPlayTime(0))
        assertEquals("12m", formatPlayTime(12 * 60_000L))
        assertEquals("1h 05m", formatPlayTime(65 * 60_000L))
        assertEquals("3h 07m", formatPlayTime((3 * 60 + 7) * 60_000L))
        assertEquals("1m", formatPlayTime(31_000)) // rounds to the nearest minute
    }

    @Test
    fun `move totals have thousands separators`() {
        assertEquals("1,234 moves", movesTotalText(1234))
        assertEquals("56 moves", movesTotalText(56))
    }
}

class NoAudioNoteTest {
    @org.junit.Test
    fun `the no-audio note keeps the approved copy`() {
        org.junit.Assert.assertEquals(
            "No audio output detected. Sound settings are kept and apply when audio is available. " +
                "Every sound has a visual equivalent.",
            com.shiftpuzzle.tv.ui.audio.NO_AUDIO_NOTE,
        )
    }
}
