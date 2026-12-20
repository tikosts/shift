package com.tigran.shift.testutil

import com.tigran.shift.data.FileSettingsStore
import com.tigran.shift.data.SettingsRepository
import com.tigran.shift.domain.AppSettings
import java.io.File

/** A settings (Welcome already seen unless [initial] says otherwise) repository on an isolated temp file, so tests never touch the app's real settings. */
fun testSettings(dir: File, name: String, initial: AppSettings = AppSettings(welcomeSeen = true)): SettingsRepository =
    SettingsRepository(FileSettingsStore(File(dir, "$name.txt")), initial)
