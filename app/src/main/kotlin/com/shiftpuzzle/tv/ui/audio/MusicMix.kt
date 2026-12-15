package com.shiftpuzzle.tv.ui.audio

import com.shiftpuzzle.tv.domain.AppSettings

/** Which background track is wanted. One "Background music" setting governs both. */
enum class MusicTrack(
    /** Share of the full music level this track plays at, so entering a game is felt as a lift. */
    val level: Float,
) {
    /** Calm loop for the home, levels and settings screens, results and the like. */
    Menu(0.65f),

    /** Livelier loop for the board, including its pause sheet and dialogs (no change of track there). */
    Game(1.0f),
}

/** What the player is doing, as far as music is concerned. */
enum class MusicScene { Menu, Game }

/**
 * The track to play, or null for silence: the setting must be on and the app on screen. The track follows
 * the scene, not the clock, so it changes when the board opens and not when the first move starts.
 */
fun musicTrackFor(settings: AppSettings, appVisible: Boolean, scene: MusicScene): MusicTrack? = when {
    !settings.music || !appVisible -> null
    scene == MusicScene.Game -> MusicTrack.Game
    else -> MusicTrack.Menu
}

/** Moves [current] toward [target] by at most [maxStep]; the crossfade is made of these steps. */
fun stepGain(current: Float, target: Float, maxStep: Float): Float = when {
    current < target -> minOf(current + maxStep, target)
    else -> maxOf(current - maxStep, target)
}

/** Each track's volume target given the wanted [active] one: the active track at its level, the rest at zero. */
fun gainTarget(track: MusicTrack, active: MusicTrack?, masterVolume: Float): Float =
    if (track == active) track.level * masterVolume else 0f

/**
 * Whether a change of track crossfades. Going into a game eases in; coming back out to the menu cuts at once
 * (the player's decision), so leaving a board never keeps its livelier loop running under the menu.
 */
fun crossfades(from: MusicTrack?, to: MusicTrack?): Boolean = !(from == MusicTrack.Game && to == MusicTrack.Menu)
