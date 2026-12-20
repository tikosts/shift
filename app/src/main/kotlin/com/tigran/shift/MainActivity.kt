package com.tigran.shift

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.tigran.shift.domain.LevelCatalog
import com.tigran.shift.ui.ShiftRoot
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Building the 50 levels is the heaviest start-up work; do it off the main thread so the first
        // game or Levels screen doesn't freeze the UI (slow TVs took ~18 s on the main thread, an ANR).
        thread(name = "level-catalog-warmup", isDaemon = true) { LevelCatalog.levels }
        setContent {
            ShiftRoot()
        }
    }
}
