package com.shiftpuzzle.tv.ui.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.shiftpuzzle.tv.R

/**
 * Plays effects with a [SoundPool] and the two music loops with [MediaPlayer]s, all from `res/raw`; changing
 * track crossfades.
 * Audio problems (no output device, a failed decode) never reach the game: they are swallowed here.
 */
class AndroidSoundPlayer(private val context: Context) : SoundPlayer {
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
    private val ids: Map<SoundCue, Int> = SoundCue.entries.associateWith { pool.load(context, resourceOf(it), 1) }
    private val players = mutableMapOf<MusicTrack, MediaPlayer>()
    private val gains = mutableMapOf<MusicTrack, Float>()
    private val handler = Handler(Looper.getMainLooper())
    private var active: MusicScene? = null
    private var fading = false
    private var stepFraction = 1f

    override fun play(cue: SoundCue) {
        val id = ids[cue] ?: return
        runCatching { pool.play(id, volumeOf(cue), volumeOf(cue), 1, 0, 1f) }
    }

    override fun setMusic(scene: MusicScene?) {
        if (scene == active) return
        val fadeMs = fadeMillis(active, scene)
        active = scene
        scene?.let { prepare(it.track) }
        handler.removeCallbacks(fadeStep)
        stepFraction = if (fadeMs == 0) 1f else TICK_MS / fadeMs.toFloat() // 1 = reach the target in one step
        fading = true
        fadeStep.run()
    }

    /** Creates the loop for [track] on first use, silent until the fade raises it. */
    private fun prepare(track: MusicTrack) {
        if (players.containsKey(track)) return
        runCatching {
            MediaPlayer.create(context, resourceOf(track), attributes, 0)?.also {
                it.isLooping = true
                it.setVolume(0f, 0f)
                players[track] = it
                gains[track] = 0f
            }
        }
    }

    /** One tick of the crossfade: every track steps toward its target; a track at zero is paused. */
    private val fadeStep = object : Runnable {
        override fun run() {
            var moving = false
            for ((track, player) in players) {
                val now = gains[track] ?: 0f
                val next = stepGain(now, gainTarget(track, active, MUSIC_VOLUME), MUSIC_VOLUME * stepFraction)
                gains[track] = next
                runCatching {
                    if (next > 0f && !player.isPlaying) player.start()
                    player.setVolume(next, next)
                    if (next == 0f && player.isPlaying) player.pause()
                }
                if (next != gainTarget(track, active, MUSIC_VOLUME)) moving = true
            }
            if (moving) handler.postDelayed(this, TICK_MS) else fading = false
        }
    }

    override fun release() {
        handler.removeCallbacks(fadeStep)
        fading = false
        players.values.forEach { runCatching { it.release() } }
        players.clear()
        pool.release()
    }

    private companion object {
        const val EFFECT_VOLUME = 0.8f

        /** The tile effects (a slide, an undo, a blocked press) play quieter than the rest, which stay at [EFFECT_VOLUME]. */
        const val TILE_EFFECT_VOLUME = 0.5f

        fun volumeOf(cue: SoundCue): Float = when (cue) {
            SoundCue.Slide, SoundCue.Undo, SoundCue.Blocked -> TILE_EFFECT_VOLUME
            else -> EFFECT_VOLUME
        }
        /** Scale applied to every [MusicScene.level]; 1 = the levels are the player volumes. */
        const val MUSIC_VOLUME = 1f
        const val TICK_MS = 40L

        fun resourceOf(track: MusicTrack): Int = when (track) {
            // Swapped on request: the livelier loop (music_game) is on the menus, the calm one (music_loop) in games.
            MusicTrack.Menu -> R.raw.music_game
            MusicTrack.Game -> R.raw.music_loop
        }

        fun resourceOf(cue: SoundCue): Int = when (cue) {
            SoundCue.Slide -> R.raw.sfx_slide
            SoundCue.Blocked -> R.raw.sfx_blocked
            SoundCue.Undo -> R.raw.sfx_undo
            SoundCue.Solved -> R.raw.sfx_solved
            SoundCue.ThreeStars -> R.raw.sfx_three_stars
            SoundCue.Chapter -> R.raw.sfx_chapter
            SoundCue.Tick -> R.raw.sfx_tick
            SoundCue.Select -> R.raw.sfx_select
        }
    }
}
