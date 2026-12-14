package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.AppSettings
import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.Totals
import com.shiftpuzzle.tv.model.MotionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val file get() = File(folder.root, "settings.txt")

    private fun assertBad(text: String) = assertTrue("expected Bad:\n$text", SettingsCodec.decode(text) is SettingsDecoded.Bad)

    @Test
    fun `defaults follow the system animation setting and keep music off`() {
        assertEquals(AppSettings(soundEffects = true, music = false, animations = true, reducedMotion = false), AppSettings.defaults(false))
        assertFalse(AppSettings.defaults(systemAnimationsRemoved = true).animations)
        assertFalse(AppSettings.defaults(false).music)
    }

    @Test
    fun `animations off beats reduced motion, which beats full`() {
        assertEquals(MotionMode.Full, AppSettings().motionMode)
        assertEquals(MotionMode.Reduced, AppSettings(reducedMotion = true).motionMode)
        assertEquals(MotionMode.Off, AppSettings(animations = false).motionMode)
        assertEquals(MotionMode.Off, AppSettings(animations = false, reducedMotion = true).motionMode)
    }

    @Test
    fun `settings round trip through the codec`() {
        val s = AppSettings(soundEffects = false, music = true, animations = false, reducedMotion = true)
        assertEquals(SettingsDecoded.Ok(s), SettingsCodec.decode(SettingsCodec.encode(s)))
    }

    @Test
    fun `welcome is unseen by default and round trips`() {
        assertFalse(AppSettings().welcomeSeen)
        val seen = AppSettings(welcomeSeen = true)
        assertEquals(SettingsDecoded.Ok(seen), SettingsCodec.decode(SettingsCodec.encode(seen)))
    }

    @Test
    fun `a version 1 file is read as already seen`() {
        val v1 = "SHIFT-SETTINGS 1\nsfx off\nmusic on\nanimations on\nreducedMotion off\n"
        assertEquals(
            SettingsDecoded.Ok(AppSettings(soundEffects = false, music = true, welcomeSeen = true)),
            SettingsCodec.decode(v1),
        )
        assertBad(v1 + "welcomeSeen on\n") // v1 may not carry the v2 key
    }

    @Test
    fun `malformed settings are rejected`() {
        val good = SettingsCodec.encode(AppSettings())
        assertBad("")
        assertBad("SHIFT-SETTINGS 3\nsfx on\nmusic off\nanimations on\nreducedMotion off\nwelcomeSeen on\n")
        assertBad(good.replace("sfx on", "sfx maybe"))
        assertBad(good.replace("music off\n", ""))
        assertBad(good + "extra on\n")
        assertBad(good + "sfx off\n")
    }

    @Test
    fun `no file means no stored settings`() {
        assertNull(FileSettingsStore(file).read())
    }

    @Test
    fun `a damaged file is set aside and defaults are used`() {
        file.writeText("garbage")
        val repo = SettingsRepository(FileSettingsStore(file), AppSettings.defaults(false))
        assertEquals(AppSettings(), repo.settings.value)
        assertFalse(file.exists())
        assertEquals("garbage", File(folder.root, "settings.txt.corrupt").readText())
    }

    @Test
    fun `a change applies at once and is written to the file`() {
        val repo = SettingsRepository(FileSettingsStore(file), AppSettings())
        repo.update { it.copy(music = true) }
        assertTrue(repo.settings.value.music)
        repo.flush()
        assertTrue(FileSettingsStore(file).read()!!.music)
        // A new repository starts from what was stored, not the defaults.
        assertTrue(SettingsRepository(FileSettingsStore(file), AppSettings.defaults(true)).settings.value.music)
    }

    @Test
    fun `reset clears progress and totals but leaves settings alone`() {
        val progressFile = File(folder.root, "progress.txt")
        val settings = SettingsRepository(FileSettingsStore(file), AppSettings())
        settings.update { it.copy(music = true) }
        FileProgressStore(progressFile).write(PlayerProgress(mapOf(1 to LevelRecord(3, 9, 40_000)), Totals(9, 40_000, 1)))
        val repo = ProgressRepository(FileProgressStore(progressFile))
        repo.reset()
        repo.flush()
        settings.flush()
        assertEquals(PlayerProgress(), repo.progress.value)
        assertEquals(PlayerProgress(), FileProgressStore(progressFile).read())
        assertTrue(FileSettingsStore(file).read()!!.music)
    }
}
