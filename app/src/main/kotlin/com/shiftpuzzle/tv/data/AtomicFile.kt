package com.shiftpuzzle.tv.data

import java.io.File
import java.io.IOException

/**
 * Writes [text] to [file] so a crash or power cut mid-write can't leave a half-written file: the text goes
 * to `<name>.tmp` first and is then renamed over the real file.
 */
internal fun writeAtomically(file: File, text: String) {
    file.parentFile?.mkdirs()
    val temp = File(file.parentFile, file.name + ".tmp")
    temp.writeText(text, Charsets.UTF_8)
    if (!temp.renameTo(file)) {
        // Some file systems refuse to rename over an existing file.
        file.delete()
        if (!temp.renameTo(file)) throw IOException("Couldn't replace ${file.name}")
    }
}
