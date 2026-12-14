package com.shiftpuzzle.tv.data

import com.shiftpuzzle.tv.domain.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The on-disk settings: a versioned text file, one `key on|off` line each.
 * ```
 * SHIFT-SETTINGS 2
 * sfx on
 * music off
 * animations on
 * reducedMotion off
 * welcomeSeen on
 * ```
 * Version 1 files (no `welcomeSeen`) are still read, as already seen. Strict: a missing key, an unknown key or a bad value makes the whole file [SettingsDecoded.Bad].
 */
object SettingsCodec {
    private const val HEADER = "SHIFT-SETTINGS"
    private val KEYS_V1 = listOf("sfx", "music", "animations", "reducedMotion")
    private val KEYS_V2 = KEYS_V1 + "welcomeSeen"

    fun encode(s: AppSettings): String = buildString {
        appendLine("$HEADER 2")
        appendLine("sfx ${on(s.soundEffects)}")
        appendLine("music ${on(s.music)}")
        appendLine("animations ${on(s.animations)}")
        appendLine("reducedMotion ${on(s.reducedMotion)}")
        appendLine("welcomeSeen ${on(s.welcomeSeen)}")
    }

    fun decode(text: String): SettingsDecoded {
        val lines = text.lines().filter { it.isNotBlank() }
        val version = when (lines.firstOrNull()) {
            "$HEADER 1" -> 1
            "$HEADER 2" -> 2
            else -> return SettingsDecoded.Bad("unknown header or version")
        }
        val keys = if (version == 1) KEYS_V1 else KEYS_V2
        val values = HashMap<String, Boolean>()
        for (line in lines.drop(1)) {
            val parts = line.split(' ')
            if (parts.size != 2 || parts[0] !in keys || parts[0] in values) return SettingsDecoded.Bad("bad line '$line'")
            values[parts[0]] = when (parts[1]) {
                "on" -> true
                "off" -> false
                else -> return SettingsDecoded.Bad("bad value in '$line'")
            }
        }
        if (values.keys != keys.toSet()) return SettingsDecoded.Bad("missing keys")
        return SettingsDecoded.Ok(
            AppSettings(values.getValue("sfx"), values.getValue("music"), values.getValue("animations"), values.getValue("reducedMotion"),
                welcomeSeen = if (version == 1) true else values.getValue("welcomeSeen"),
            ),
        )
    }

    private fun on(value: Boolean) = if (value) "on" else "off"
}

sealed interface SettingsDecoded {
    data class Ok(val settings: AppSettings) : SettingsDecoded
    data class Bad(val reason: String) : SettingsDecoded
}

interface SettingsStore {
    /** The stored settings, or null if there are none yet (or they were damaged and set aside). */
    fun read(): AppSettings?
    fun write(settings: AppSettings)
}

/** A single file, written atomically. A damaged file is renamed to `<name>.corrupt` and defaults are used. */
class FileSettingsStore(private val file: File) : SettingsStore {
    @Synchronized
    override fun read(): AppSettings? {
        if (!file.exists()) return null
        val decoded = runCatching { SettingsCodec.decode(file.readText(Charsets.UTF_8)) }.getOrNull()
        if (decoded is SettingsDecoded.Ok) return decoded.settings
        runCatching {
            val backup = File(file.parentFile, file.name + ".corrupt")
            backup.delete()
            file.renameTo(backup)
        }
        return null
    }

    @Synchronized
    override fun write(settings: AppSettings) = writeAtomically(file, SettingsCodec.encode(settings))
}

/** Settings in memory, backed by a [SettingsStore]; changes apply at once and are written in the background. */
class SettingsRepository(
    private val store: SettingsStore,
    defaults: AppSettings,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "shift-settings").apply { isDaemon = true }
    },
) {
    private val _settings = MutableStateFlow(store.read() ?: defaults)
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    @Synchronized
    fun update(change: (AppSettings) -> AppSettings) {
        val next = change(_settings.value)
        if (next == _settings.value) return
        _settings.value = next
        executor.execute { runCatching { store.write(next) } }
    }

    fun flush() {
        runCatching { executor.submit {}.get(750, TimeUnit.MILLISECONDS) }
    }
}
