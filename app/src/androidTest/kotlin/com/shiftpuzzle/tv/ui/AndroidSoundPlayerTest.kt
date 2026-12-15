package com.shiftpuzzle.tv.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.shiftpuzzle.tv.ui.audio.AndroidSoundPlayer
import com.shiftpuzzle.tv.ui.audio.MusicTrack
import com.shiftpuzzle.tv.ui.audio.SoundCue
import org.junit.Test
import org.junit.runner.RunWith

/** The real player must load its resources and take every call without throwing, with or without output. */
@RunWith(AndroidJUnit4::class)
class AndroidSoundPlayerTest {
    @Test
    fun playsEveryCueAndTogglesMusicWithoutThrowing() {
        val player = AndroidSoundPlayer(InstrumentationRegistry.getInstrumentation().targetContext)
        SoundCue.entries.forEach(player::play)
        player.setMusic(MusicTrack.Menu)
        player.setMusic(MusicTrack.Game)
        player.setMusic(MusicTrack.Game)
        player.setMusic(null)
        player.release()
    }
}
