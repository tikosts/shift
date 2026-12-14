package com.shiftpuzzle.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.R
import com.shiftpuzzle.tv.ui.components.ShiftLogo
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftFonts

/** App root. M0: an empty themed screen; navigation arrives in later milestones. */
@Composable
fun ShiftApp() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShiftColors.Background)
            // Overscan-safe area: 48 dp left/right, 27 dp top/bottom (the design spec §1).
            .padding(horizontal = 48.dp, vertical = 27.dp)
            .testTag(TestTags.ROOT),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShiftLogo(modifier = Modifier.testTag(TestTags.LOGO))
            Text(
                text = stringResource(R.string.tagline),
                style = TextStyle(
                    fontFamily = ShiftFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = ShiftColors.OnBackgroundMuted,
                ),
            )
        }
    }
}

object TestTags {
    const val ROOT = "root"
    const val LOGO = "logo"
}

@Preview(device = "id:tv_1080p", showBackground = true, backgroundColor = 0xFF12131C)
@Composable
private fun ShiftAppPreview() {
    ShiftApp()
}
