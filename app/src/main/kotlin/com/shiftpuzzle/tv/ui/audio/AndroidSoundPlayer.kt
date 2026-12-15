package com.shiftpuzzle.tv.ui.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.shiftpuzzle.tv.R

/**
 * Plays effects with a [SoundPool] and the music loop with a [MediaPlayer], both from `res/raw`.
 * Audio problems (no output device, a failed decode) never reach the game: they are swallowed here.
 */
class AndroidSoundPlayer(private val context: Context) : SoundPlayer {
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
    private val ids: Map<SoundCue, Int> = SoundCue.entries.associateWith { pool.load(context, resourceOf(it), 1) }
    private var music: MediaPlayer? = null

    override fun play(cue: SoundCue) {
        val id = ids[cue] ?: return
        runCatching { pool.play(id, EFFECT_VOLUME, EFFECT_VOLUME, 1, 0, 1f) }
    }

    override fun setMusic(playing: Boolean) {
        runCatching {
            if (playing) {
                val player = music ?: MediaPlayer.create(context, R.raw.music_loop, attributes, 0)?.also {
                    it.isLooping = true
                    it.setVolume(MUSIC_VOLUME, MUSIC_VOLUME)
                    music = it
                }
                if (player?.isPlaying == false) player.start()
            } else {
                music?.takeIf { it.isPlaying }?.pause()
            }
        }
    }

    override fun release() {
        runCatching { music?.release() }
        music = null
        pool.release()
    }

    private companion object {
        const val EFFECT_VOLUME = 0.8f
        const val MUSIC_VOLUME = 0.35f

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
