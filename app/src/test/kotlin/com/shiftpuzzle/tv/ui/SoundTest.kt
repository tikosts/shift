package com.shiftpuzzle.tv.ui

import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Move
import com.shiftpuzzle.tv.ui.audio.SettingsGatedSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SilentSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SoundCue
import com.shiftpuzzle.tv.ui.audio.SoundPlayer
import com.shiftpuzzle.tv.ui.audio.shouldPlayMusic
import com.shiftpuzzle.tv.ui.audio.toCue
import com.shiftpuzzle.tv.ui.game.BoardEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundTest {
    private val move = Move(Cell(0), Cell(1))

    @Test
    fun boardEventsMapToCues() {
        assertEquals(SoundCue.Slide, BoardEvent.Slid(move, solved = false).toCue())
        assertEquals(SoundCue.Solved, BoardEvent.Slid(move, solved = true).toCue())
        assertEquals(SoundCue.Blocked, BoardEvent.Invalid(Cell(5)).toCue())
        assertEquals(SoundCue.Undo, BoardEvent.Undone.toCue())
        assertNull(BoardEvent.NothingToUndo.toCue())
    }

    private class Recorder : SoundPlayer {
        val played = mutableListOf<SoundCue>()
        override fun play(cue: SoundCue) { played += cue }
        override fun setMusic(playing: Boolean) = Unit
        override fun release() = Unit
    }

    @Test
    fun effectsFollowTheSoundEffectsSetting() {
        var settings = AppSettings(soundEffects = true)
        val recorder = Recorder()
        val gated = SettingsGatedSoundPlayer(recorder) { settings }
        gated.play(SoundCue.Slide)
        settings = settings.copy(soundEffects = false)
        gated.play(SoundCue.Undo)
        settings = settings.copy(soundEffects = true)
        gated.play(SoundCue.Chapter)
        assertEquals(listOf(SoundCue.Slide, SoundCue.Chapter), recorder.played)
    }

    @Test
    fun musicNeedsTheSettingAndAVisibleApp() {
        assertFalse(shouldPlayMusic(AppSettings(music = false), appVisible = true)) // off by default
        assertTrue(shouldPlayMusic(AppSettings(music = true), appVisible = true))
        assertFalse(shouldPlayMusic(AppSettings(music = true), appVisible = false))
    }

    @Test
    fun silentPlayerDoesNothing() {
        SilentSoundPlayer.play(SoundCue.Solved)
        SilentSoundPlayer.setMusic(true)
        SilentSoundPlayer.release()
    }
}

class FocusFeedbackTest {
    private class Recorder : SoundPlayer {
        val played = mutableListOf<SoundCue>()
        override fun play(cue: SoundCue) { played += cue }
        override fun setMusic(playing: Boolean) = Unit
        override fun release() = Unit
    }

    @Test
    fun gateSeesOnlyFocusRightAfterADirectionKey() {
        var now = 1_000L
        val gate = com.shiftpuzzle.tv.ui.audio.FocusSoundGate { now }
        assertFalse("no key yet", gate.isDirectionDriven())
        gate.noteDirectionKey()
        now += 100
        assertTrue(gate.isDirectionDriven())
        now += 500
        assertFalse("focus long after the key was set by code", gate.isDirectionDriven())
    }

    @Test
    fun tickPlaysOnlyForDirectionDrivenFocusAndSelectAlwaysPlays() {
        var now = 0L
        val gate = com.shiftpuzzle.tv.ui.audio.FocusSoundGate { now }
        val player = Recorder()
        val feedback = com.shiftpuzzle.tv.ui.audio.FocusFeedback(player, gate)
        feedback.focusGained() // screen asked for its first focus
        gate.noteDirectionKey()
        feedback.focusGained() // D-pad moved focus
        feedback.selected()
        assertEquals(listOf(SoundCue.Tick, SoundCue.Select), player.played)
    }

    @Test
    fun everyCueHasASoundFile() {
        val raw = java.io.File("src/main/res/raw")
        val names = raw.listFiles().orEmpty().map { it.nameWithoutExtension }.toSet()
        listOf("sfx_slide", "sfx_blocked", "sfx_undo", "sfx_solved", "sfx_three_stars", "sfx_chapter", "sfx_tick", "sfx_select")
            .forEach { assertTrue("missing $it", it in names) }
        assertEquals(8, SoundCue.entries.size)
    }
}
