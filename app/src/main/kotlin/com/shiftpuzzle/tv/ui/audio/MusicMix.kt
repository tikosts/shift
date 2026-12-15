package com.shiftpuzzle.tv.ui.audio

import com.shiftpuzzle.tv.domain.AppSettings

/** The three loops (menus, campaign/Daily play, gold bonus play). One "Background music" setting governs all. */
enum class MusicTrack { Menu, Game, Bonus }

/**
 * What the player is doing, as far as music is concerned: which loop plays and how loud ([level] is the
 * player volume, 0..1). Entering a game lifts the level so the start is felt; a pause sheet or dialog over
 * the board keeps the same loop and only lowers it.
 */
enum class MusicScene(val track: MusicTrack, val level: Float) {
    Menu(MusicTrack.Menu, 0.40f),
    Game(MusicTrack.Game, 0.40f),
    GamePaused(MusicTrack.Game, 0.28f),
    Bonus(MusicTrack.Bonus, 0.40f),
    BonusPaused(MusicTrack.Bonus, 0.28f),
}

/** The scene to play, or null for silence: the setting must be on and the app on screen. */
fun musicFor(settings: AppSettings, appVisible: Boolean, scene: MusicScene): MusicScene? =
    if (settings.music && appVisible) scene else null

/** Moves [current] toward [target] by at most [maxStep]; the fades are made of these steps. */
fun stepGain(current: Float, target: Float, maxStep: Float): Float = when {
    current < target -> minOf(current + maxStep, target)
    else -> maxOf(current - maxStep, target)
}

/** [track]'s volume target while [active] is playing: its level if it is the active track, else zero. */
fun gainTarget(track: MusicTrack, active: MusicScene?, masterVolume: Float): Float =
    if (active?.track == track) active.level * masterVolume else 0f

const val CROSSFADE_MS = 1_200
const val DUCK_MS = 350

/**
 * How long the change from [from] to [to] takes. Into a game it crossfades; coming out of a game to the menu it
 * cuts at once (0); the same loop getting louder or quieter (pause sheet) is a short ease.
 */
fun fadeMillis(from: MusicScene?, to: MusicScene?): Int = when {
    from != null && from.track != MusicTrack.Menu && to?.track == MusicTrack.Menu -> 0
    from != null && to != null && from.track == to.track -> DUCK_MS
    else -> CROSSFADE_MS
}
