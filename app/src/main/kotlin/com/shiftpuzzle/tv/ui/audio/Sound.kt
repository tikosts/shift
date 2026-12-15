package com.shiftpuzzle.tv.ui.audio

import androidx.compose.runtime.staticCompositionLocalOf
import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.ui.game.BoardEvent

/** A short sound effect. Every cue also has a visual equivalent (the design spec §7, "No audio"). */
enum class SoundCue { Slide, Blocked, Undo, Solved, ThreeStars, Chapter }

/** The cue for a board event, or null when it is silent (the "Nothing to undo" toast has its own text). */
fun BoardEvent.toCue(): SoundCue? = when (this) {
    is BoardEvent.Slid -> if (solved) SoundCue.Solved else SoundCue.Slide
    is BoardEvent.Invalid -> SoundCue.Blocked
    BoardEvent.Undone -> SoundCue.Undo
    BoardEvent.NothingToUndo -> null
}

/** Background music plays only when the player turned it on and the app is on screen. */
fun shouldPlayMusic(settings: AppSettings, appVisible: Boolean): Boolean = settings.music && appVisible

interface SoundPlayer {
    fun play(cue: SoundCue)
    fun setMusic(playing: Boolean)
    fun release()
}

/** Used by previews and tests, and when nothing is provided: no output at all. */
object SilentSoundPlayer : SoundPlayer {
    override fun play(cue: SoundCue) = Unit
    override fun setMusic(playing: Boolean) = Unit
    override fun release() = Unit
}

/** Drops effects while "Sound effects" is off. Music is driven separately by [shouldPlayMusic]. */
class SettingsGatedSoundPlayer(
    private val delegate: SoundPlayer,
    private val settings: () -> AppSettings,
) : SoundPlayer by delegate {
    override fun play(cue: SoundCue) {
        if (settings().soundEffects) delegate.play(cue)
    }
}

val LocalSoundPlayer = staticCompositionLocalOf<SoundPlayer> { SilentSoundPlayer }
