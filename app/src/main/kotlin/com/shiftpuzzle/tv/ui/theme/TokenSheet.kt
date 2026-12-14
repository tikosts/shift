package com.shiftpuzzle.tv.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.model.MotionMode

/**
 * Design-review sheet for the M1 tokens: colours, type ramp, tile shape and motion values.
 * Preview-only; not reachable from the app's navigation.
 */
@Composable
internal fun TokenSheet(modifier: Modifier = Modifier) {
    val motion = LocalMotionSpec.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ShiftColors.Background)
            .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Tokens", style = ShiftType.HeadingSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                ShiftColors.Background, ShiftColors.Surface, ShiftColors.Raised, ShiftColors.EmptyWell,
                ShiftColors.Muted, ShiftColors.OnBackgroundMuted, ShiftColors.OnBackground,
                ShiftColors.Daily, ShiftColors.Campaign, ShiftColors.TierNormal,
            ).forEach { Swatch(it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ShiftDimens.TileGap)) {
            (1..15).forEach { SampleTile(value = it, size = 44.dp) }
            Box(
                Modifier
                    .size(44.dp)
                    .clip(ShiftShapes.tile(44.dp))
                    .background(ShiftColors.EmptyWell)
                    .border(ShiftDimens.EmptyHairline, ShiftColors.EmptyHairline, ShiftShapes.tile(44.dp)),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Level 12", style = ShiftType.Heading)
                Text("Daily #42", style = ShiftType.DisplaySmall)
                Text("128", style = ShiftType.StatValue)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Continue · Level 12", style = ShiftType.CardTitle)
                Text("Resume", style = ShiftType.Button)
                Text("Slide tiles into order, 1 to 15.", style = ShiftType.Body)
                Text(
                    "Tile 8 · press OK to slide ▶",
                    style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
                )
                Text("▲▼◀▶ Move · OK Slide · BACK Pause", style = ShiftType.Hint.copy(color = ShiftColors.Muted))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Motion · ${motion.mode}", style = ShiftType.Caption)
                Text(
                    "slide ${motion.tileSlideMs} ms · focus ${motion.focusMs} ms · lift ${motion.tileLift}",
                    style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
                )
                Text(
                    "invalid ${motion.invalidMs} ms ±${motion.invalidWobbleDegrees}° · solved ${motion.solvedToResultsMs} ms",
                    style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
                )
            }
        }
    }
}

@Composable
private fun Swatch(color: Color) {
    Box(
        Modifier
            .size(34.dp)
            .background(color, ShiftShapes.IconTile)
            .border(1.dp, ShiftColors.EmptyHairline, ShiftShapes.IconTile),
    )
}

/** Preview stand-in for the M3 NumberTile: face, bottom lip, number. */
@Composable
private fun SampleTile(value: Int, size: Dp) {
    val shape = ShiftShapes.tile(size)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(ShiftColors.tileColor(value))
            .drawBehind {
                val lip = ShiftDimens.TileLip.toPx()
                drawRect(
                    color = Color.Black.copy(alpha = ShiftAlpha.TILE_LIP),
                    topLeft = Offset(0f, this.size.height - lip),
                    size = Size(this.size.width, lip),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(value.toString(), style = ShiftType.tileNumber(size))
    }
}

@Preview(name = "Tokens · full motion", device = "id:tv_1080p", showBackground = true, backgroundColor = 0xFF12131C)
@Composable
private fun TokenSheetFullPreview() {
    ShiftTheme { TokenSheet() }
}

@Preview(name = "Tokens · reduced motion", device = "id:tv_720p", showBackground = true, backgroundColor = 0xFF12131C)
@Composable
private fun TokenSheetReducedPreview() {
    ShiftTheme(motionMode = MotionMode.Reduced) { TokenSheet() }
}
