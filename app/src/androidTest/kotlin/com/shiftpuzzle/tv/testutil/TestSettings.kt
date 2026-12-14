package com.shiftpuzzle.tv.testutil

import com.shiftpuzzle.tv.data.FileSettingsStore
import com.shiftpuzzle.tv.data.SettingsRepository
import com.shiftpuzzle.tv.domain.AppSettings
import java.io.File

/** A settings repository on an isolated temp file, so tests never touch the app's real settings. */
fun testSettings(dir: File, name: String, initial: AppSettings = AppSettings()): SettingsRepository =
    SettingsRepository(FileSettingsStore(File(dir, "$name.txt")), initial)
