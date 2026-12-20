package com.tigran.shift.ui

import com.tigran.shift.domain.AppSettings
import com.tigran.shift.model.Cell
import com.tigran.shift.model.Move
import com.tigran.shift.ui.audio.SettingsGatedSoundPlayer
import com.tigran.shift.ui.audio.SilentSoundPlayer
import com.tigran.shift.ui.audio.SoundCue
import com.tigran.shift.ui.audio.SoundPlayer
import com.tigran.shift.ui.audio.MusicScene
import com.tigran.shift.ui.audio.MusicTrack
import com.tigran.shift.ui.audio.fadeMillis
import com.tigran.shift.ui.audio.gainTarget
import com.tigran.shift.ui.audio.musicFor
import com.tigran.shift.ui.audio.stepGain
import com.tigran.shift.ui.audio.toCue
import com.tigran.shift.ui.game.BoardEvent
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
        override fun setMusic(scene: MusicScene?) = Unit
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
        assertTrue("on by default", AppSettings().music)
        assertNull("off when switched off", musicFor(AppSettings(music = false), true, MusicScene.Menu))
        assertNull(musicFor(on, appVisible = false, scene = MusicScene.Game))
        assertEquals(MusicScene.Menu, musicFor(on, true, MusicScene.Menu))
    }

    @Test
    fun oneMusicSettingGovernsBothTracks() {
        val on = AppSettings(music = true)
        assertEquals(MusicScene.Game, musicFor(on, true, MusicScene.Game))
        assertNull(musicFor(on.copy(music = false), true, MusicScene.Game))
        assertNull(musicFor(on.copy(music = false), true, MusicScene.GamePaused))
    }

    @Test
    fun levelsAre40ForMenu40ForGameAndAPauseSheetKeepsTheGameTrackAt28() {
        assertEquals(0.40f, MusicScene.Menu.level, 0f)
        assertEquals(0.40f, MusicScene.Game.level, 0f)
        assertEquals(MusicTrack.Game, MusicScene.GamePaused.track)
        assertEquals(0.28f, MusicScene.GamePaused.level, 0f)
        assertEquals(MusicScene.Game.level, MusicScene.Bonus.level, 0f) // the bonus track plays at the game volume
        assertEquals(MusicScene.GamePaused.level, MusicScene.BonusPaused.level, 0f)
        assertEquals(0.40f, gainTarget(MusicTrack.Menu, MusicScene.Menu, 1f), 0f)
        assertEquals(0.28f, gainTarget(MusicTrack.Game, MusicScene.GamePaused, 1f), 0f)
        assertEquals(0f, gainTarget(MusicTrack.Menu, MusicScene.GamePaused, 1f), 0f)
        assertEquals(0f, gainTarget(MusicTrack.Game, null, 1f), 0f)
    }

    @Test
    fun leavingTheGameCutsInstantlyEnteringCrossfadesAndPausingOnlyEases() {
        assertEquals(0, fadeMillis(MusicScene.Game, MusicScene.Menu))
        assertEquals(0, fadeMillis(MusicScene.GamePaused, MusicScene.Menu))
        assertEquals(1_200, fadeMillis(MusicScene.Menu, MusicScene.Game))
        assertEquals(1_200, fadeMillis(null, MusicScene.Menu))
        assertEquals(1_200, fadeMillis(MusicScene.Game, null))
        assertEquals(350, fadeMillis(MusicScene.Game, MusicScene.GamePaused))
        assertEquals(350, fadeMillis(MusicScene.GamePaused, MusicScene.Game))
        assertEquals(0, fadeMillis(MusicScene.Bonus, MusicScene.Menu))
        assertEquals(0, fadeMillis(MusicScene.BonusPaused, MusicScene.Menu))
        assertEquals(1_200, fadeMillis(MusicScene.Menu, MusicScene.Bonus))
        assertEquals(350, fadeMillis(MusicScene.Bonus, MusicScene.BonusPaused))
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
        SilentSoundPlayer.setMusic(MusicScene.Game)
        SilentSoundPlayer.release()
    }
}

class FocusFeedbackTest {
    private class Recorder : SoundPlayer {
        val played = mutableListOf<SoundCue>()
        override fun play(cue: SoundCue) { played += cue }
        override fun setMusic(scene: MusicScene?) = Unit
        override fun release() = Unit
    }

    @Test
    fun gateSeesOnlyFocusRightAfterADirectionKey() {
        var now = 1_000L
        val gate = com.tigran.shift.ui.audio.FocusSoundGate { now }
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
        val gate = com.tigran.shift.ui.audio.FocusSoundGate { now }
        val player = Recorder()
        val feedback = com.tigran.shift.ui.audio.FocusFeedback(player, gate)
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
        listOf("sfx_slide", "sfx_blocked", "sfx_undo", "sfx_solved", "sfx_three_stars", "sfx_chapter", "sfx_tick", "sfx_select", "sfx_time_up")
            .forEach { assertTrue("missing $it", it in names) }
        assertEquals(9, SoundCue.entries.size)
    }
}
