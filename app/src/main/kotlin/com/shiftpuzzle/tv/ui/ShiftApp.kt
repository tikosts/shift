package com.shiftpuzzle.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import com.shiftpuzzle.tv.ui.components.ShiftLogo
import com.shiftpuzzle.tv.ui.game.BoardPreviewScreen
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import com.shiftpuzzle.tv.ui.theme.ShiftType

/** App root. M3: the temporary board screen; navigation and the real screens arrive in later milestones. */
@Composable
fun ShiftApp() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShiftColors.Background)
            .testTag(TestTags.ROOT),
    ) {
        BoardPreviewScreen(level = 1)
        ShiftLogo(
            textSize = ShiftType.LogoSmall.fontSize,
            modifier = Modifier
                .align(Alignment.TopEnd)
                // Overscan-safe area (the design spec §1).
                .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical)
                .testTag(TestTags.LOGO),
        )
    }
}

object TestTags {
    const val ROOT = "root"
    const val LOGO = "logo"
}

@Preview(device = "id:tv_1080p", showBackground = true, backgroundColor = 0xFF12131C)
@Composable
private fun ShiftAppPreview() {
    ShiftTheme { ShiftApp() }
}
