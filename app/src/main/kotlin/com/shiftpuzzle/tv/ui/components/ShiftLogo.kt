package com.shiftpuzzle.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftFonts

/**
 * SHIFT logo: 2×2 mark (coral, sun, mint, empty well) + wordmark.
 * Proportions from the prototype `.logo` / `.lmark`: cell 13, gap 2.5, radius 3, mark-to-text 12, text 32.
 */
@Composable
fun ShiftLogo(
    modifier: Modifier = Modifier,
    textSize: TextUnit = 32.sp,
) {
    val unit = textSize.value / 32f
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "SHIFT" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((12 * unit).dp),
    ) {
        LogoMark(cell = (13 * unit).dp, gap = (2.5f * unit).dp, radius = (3 * unit).dp)
        Text(
            text = "SHIFT",
            style = TextStyle(
                fontFamily = ShiftFonts.SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = textSize,
                letterSpacing = 0.06.em,
                color = ShiftColors.OnBackground,
            ),
        )
    }
}

@Composable
private fun LogoMark(cell: Dp, gap: Dp, radius: Dp) {
    val shape = RoundedCornerShape(radius)
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            MarkCell(cell, shape, ShiftColors.Row1Coral)
            MarkCell(cell, shape, ShiftColors.Row2Sun)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            MarkCell(cell, shape, ShiftColors.Row3Mint)
            Box(Modifier.size(cell).border(1.dp, ShiftColors.LogoHairline, shape))
        }
    }
}

@Composable
private fun MarkCell(size: Dp, shape: RoundedCornerShape, color: Color) {
    Box(Modifier.size(size).background(color, shape))
}
