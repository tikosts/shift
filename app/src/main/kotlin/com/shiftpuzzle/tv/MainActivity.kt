package com.shiftpuzzle.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.shiftpuzzle.tv.ui.ShiftApp
import com.shiftpuzzle.tv.ui.theme.ShiftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShiftTheme {
                ShiftApp()
            }
        }
    }
}
