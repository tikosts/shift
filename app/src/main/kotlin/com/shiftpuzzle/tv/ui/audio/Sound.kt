package com.shiftpuzzle.tv.ui.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.ui.game.BoardEvent

/** A short sound effect. Every cue also has a visual equivalent (the design spec §7, "No audio"). */
enum class SoundCue { Slide, Blocked, Undo, Solved, ThreeStars, Chapter, Tick, Select }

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

/**
 * Tells a focus change made by the D-pad from one made by code (a screen asking for its first focus, a
 * dialog closing). A short soft tick plays only for the first kind, so entering a screen is silent.
 * Fed by the root's key preview; scoped to the composition, not a global.
 */
class FocusSoundGate(private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private var lastDirectionAt = Long.MIN_VALUE

    fun noteDirectionKey() {
        lastDirectionAt = nowMillis()
    }

    /** True when a D-pad key went down within [WINDOW_MS], i.e. a focus change right now was probably its result. */
    fun isDirectionDriven(): Boolean = lastDirectionAt != Long.MIN_VALUE && nowMillis() - lastDirectionAt <= WINDOW_MS

    companion object {
        const val WINDOW_MS = 300L
    }
}

val LocalFocusSoundGate = staticCompositionLocalOf { FocusSoundGate() }

/** What a focusable control calls: [focusGained] when it receives focus, [selected] when OK activates it. */
class FocusFeedback(private val player: SoundPlayer, private val gate: FocusSoundGate) {
    fun focusGained() {
        if (gate.isDirectionDriven()) player.play(SoundCue.Tick)
    }

    fun selected() = player.play(SoundCue.Select)
}

@Composable
fun rememberFocusFeedback(): FocusFeedback {
    val player = LocalSoundPlayer.current
    val gate = LocalFocusSoundGate.current
    return remember(player, gate) { FocusFeedback(player, gate) }
}
