package com.tigran.shift.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tigran.shift.ui.audio.AndroidSoundPlayer
import com.tigran.shift.ui.audio.MusicScene
import com.tigran.shift.ui.audio.SoundCue
import org.junit.Test
import org.junit.runner.RunWith

/** The real player must load its resources and take every call without throwing, with or without output. */
@RunWith(AndroidJUnit4::class)
class AndroidSoundPlayerTest {
    @Test
    fun playsEveryCueAndTogglesMusicWithoutThrowing() {
        val player = AndroidSoundPlayer(InstrumentationRegistry.getInstrumentation().targetContext)
        SoundCue.entries.forEach(player::play)
        player.setMusic(MusicScene.Menu)
        player.setMusic(MusicScene.Game)
        player.setMusic(MusicScene.GamePaused)
        player.setMusic(MusicScene.Game)
        player.setMusic(MusicScene.Menu)
        player.setMusic(null)
        player.release()
    }
}
