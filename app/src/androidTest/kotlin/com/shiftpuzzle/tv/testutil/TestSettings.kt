package com.shiftpuzzle.tv.testutil

import com.shiftpuzzle.tv.data.FileSettingsStore
import com.shiftpuzzle.tv.data.SettingsRepository
import com.shiftpuzzle.tv.domain.AppSettings
import java.io.File

/** A settings (Welcome already seen unless [initial] says otherwise) repository on an isolated temp file, so tests never touch the app's real settings. */
fun testSettings(dir: File, name: String, initial: AppSettings = AppSettings(welcomeSeen = true)): SettingsRepository =
    SettingsRepository(FileSettingsStore(File(dir, "$name.txt")), initial)
