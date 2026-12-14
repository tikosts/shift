package com.shiftpuzzle.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.shiftpuzzle.tv.data.FileGameStore
import com.shiftpuzzle.tv.data.FileProgressStore
import com.shiftpuzzle.tv.data.GameStore
import com.shiftpuzzle.tv.data.ProgressStore
import java.io.File

/** The unfinished-game file in the app's private storage. */
@Composable
fun rememberGameStore(): GameStore {
    val context = LocalContext.current.applicationContext
    return remember { FileGameStore(File(context.filesDir, "current_game.txt")) }
}

/** The campaign-progress file in the app's private storage. */
@Composable
fun rememberProgressStore(): ProgressStore {
    val context = LocalContext.current.applicationContext
    return remember { FileProgressStore(File(context.filesDir, "progress.txt")) }
}
