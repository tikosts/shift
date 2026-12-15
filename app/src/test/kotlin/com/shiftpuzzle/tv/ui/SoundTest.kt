package com.shiftpuzzle.tv.ui

import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Move
import com.shiftpuzzle.tv.ui.audio.SettingsGatedSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SilentSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SoundCue
import com.shiftpuzzle.tv.ui.audio.SoundPlayer
import com.shiftpuzzle.tv.ui.audio.MusicScene
import com.shiftpuzzle.tv.ui.audio.MusicTrack
import com.shiftpuzzle.tv.ui.audio.crossfades
import com.shiftpuzzle.tv.ui.audio.gainTarget
import com.shiftpuzzle.tv.ui.audio.musicTrackFor
import com.shiftpuzzle.tv.ui.audio.stepGain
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
        override fun setMusic(track: MusicTrack?) = Unit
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
        val on = AppSettings(music = true)
        assertNull("off by default", musicTrackFor(AppSettings(music = false), true, MusicScene.Menu))
        assertNull(musicTrackFor(on, appVisible = false, scene = MusicScene.Game))
        assertEquals(MusicTrack.Menu, musicTrackFor(on, true, MusicScene.Menu))
    }

    @Test
    fun oneMusicSettingGovernsBothTracksAndTheSceneChoosesTheTrack() {
        val on = AppSettings(music = true)
        assertEquals(MusicTrack.Game, musicTrackFor(on, true, MusicScene.Game))
        assertNull(musicTrackFor(on.copy(music = false), true, MusicScene.Game))
    }

    @Test
    fun gameTrackIsLouderThanMenuTrack() {
        assertTrue(MusicTrack.Game.level > MusicTrack.Menu.level)
        assertEquals(0.65f, MusicTrack.Game.level, 0f)
        assertEquals(0.40f, MusicTrack.Menu.level, 0f)
        assertEquals(0.40f, gainTarget(MusicTrack.Menu, MusicTrack.Menu, 1f), 0f)
        assertEquals(0f, gainTarget(MusicTrack.Game, MusicTrack.Menu, 1f), 0f)
        assertEquals(0f, gainTarget(MusicTrack.Menu, null, 1f), 0f)
    }

    @Test
    fun onlyLeavingTheGameCutsInstantly() {
        assertFalse(crossfades(MusicTrack.Game, MusicTrack.Menu))
        assertTrue(crossfades(MusicTrack.Menu, MusicTrack.Game))
        assertTrue(crossfades(null, MusicTrack.Menu))
        assertTrue(crossfades(MusicTrack.Game, null))
    }

    @Test
    fun gainStepsTowardTheTargetWithoutOvershooting() {
        assertEquals(0.1f, stepGain(0f, 1f, 0.1f), 1e-6f)
        assertEquals(1f, stepGain(0.95f, 1f, 0.1f), 0f)
        assertEquals(0.4f, stepGain(0.5f, 0.2f, 0.1f), 1e-6f)
        assertEquals(0f, stepGain(0.05f, 0f, 0.1f), 0f)
        assertEquals(0.3f, stepGain(0.3f, 0.3f, 0.1f), 0f)
    }

    @Test
    fun silentPlayerDoesNothing() {
        SilentSoundPlayer.play(SoundCue.Solved)
        SilentSoundPlayer.setMusic(MusicTrack.Game)
        SilentSoundPlayer.release()
    }
}

class FocusFeedbackTest {
    private class Recorder : SoundPlayer {
        val played = mutableListOf<SoundCue>()
        override fun play(cue: SoundCue) { played += cue }
        override fun setMusic(track: MusicTrack?) = Unit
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
