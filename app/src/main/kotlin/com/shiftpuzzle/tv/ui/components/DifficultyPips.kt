package com.shiftpuzzle.tv.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.MotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.tierColor
import androidx.compose.foundation.shape.RoundedCornerShape

object PipTags {
    const val PIPS = "difficulty-pips"
}

/** A tier's difficulty from 1 (Beginner) to 5 (Expert). */
val Tier.difficulty: Int get() = ordinal + 1

/** What the indicator says out loud, wherever it is shown. */
fun difficultyDescription(tier: Tier): String = "Difficulty ${tier.difficulty} of ${Tier.entries.size}"

/** Where the five squares are used; each has its own size and colours (the v1.1 spec §4). */
enum class PipStyle { TopBar, Chapter, Results }

/**
 * Five small squares plus a text label, so difficulty never relies on colour alone: [Tier.difficulty] squares
 * are filled. The whole indicator is one accessibility element, "Difficulty N of 5". On the chapter card the
 * newest square can pop in ([popNewest], the first level of a tier): scale and fade, or fade only with
 * reduced motion, and no animation at all with animations off.
 */
@Composable
fun DifficultyPips(
    tier: Tier,
    style: PipStyle,
    modifier: Modifier = Modifier,
    popNewest: Boolean = false,
) {
    val look = pipLook(style, tier)
    val total = Tier.entries.size
    val filled = tier.difficulty
    val motion = LocalMotionSpec.current
    Row(
        modifier = modifier
            .testTag(PipTags.PIPS)
            .clearAndSetSemantics { contentDescription = difficultyDescription(tier) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(look.labelGap),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(look.gap), verticalAlignment = Alignment.CenterVertically) {
            for (index in 0 until total) {
                val on = index < filled
                val color = if (on) look.filled else look.empty
                if (on && popNewest && index == filled - 1) {
                    PoppingPip(look, color, motion)
                } else {
                    Pip(look, color)
                }
            }
        }
        Text(look.label(tier), style = look.labelStyle)
    }
}

@Composable
private fun Pip(look: PipLook, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.size(look.size).background(color, RoundedCornerShape(look.radius))) {}
}

/** The newest square: scale 0 to 1 with a fade after a delay; fade only with reduced motion; none with animations off. */
@Composable
private fun PoppingPip(look: PipLook, color: Color, motion: MotionSpec) {
    if (motion.mode == MotionMode.Off) {
        Pip(look, color)
        return
    }
    val scales = motion.mode == MotionMode.Full
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(POP_DELAY_MS.toLong())
        progress.animateTo(1f, tween(POP_MS, easing = MotionSpec.EaseOut))
    }
    Pip(
        look,
        color,
        Modifier.graphicsLayer {
            alpha = progress.value
            if (scales) {
                scaleX = progress.value
                scaleY = progress.value
            }
        },
    )
}

/** The pop starts 380 ms in and takes 520 ms (the v1.1 spec §4). */
const val POP_DELAY_MS = 380
const val POP_MS = 520

private class PipLook(
    val size: Dp,
    val radius: Dp,
    val gap: Dp,
    val labelGap: Dp,
    val filled: Color,
    val empty: Color,
    val labelStyle: TextStyle,
    val label: (Tier) -> String,
)

private fun pipLook(style: PipStyle, tier: Tier): PipLook = when (style) {
    PipStyle.TopBar -> PipLook(
        size = 8.dp, radius = 2.5.dp, gap = 3.dp, labelGap = 6.dp,
        filled = tierColor(tier),
        empty = ShiftColors.OnBackground.copy(alpha = 0.18f),
        labelStyle = ShiftType.Caption.copy(color = ShiftColors.OnBackgroundMuted),
        label = { "${it.difficulty} of 5" },
    )
    PipStyle.Chapter -> PipLook(
        size = 15.dp, radius = 4.5.dp, gap = 5.dp, labelGap = 9.dp,
        filled = ShiftColors.OnColor,
        empty = ShiftColors.OnColor.copy(alpha = 0.22f),
        labelStyle = ShiftType.Caption.copy(fontSize = 12.sp, color = ShiftColors.OnColor),
        label = { "${it.difficulty} of 5" },
    )
    PipStyle.Results -> PipLook(
        size = 8.dp, radius = 2.5.dp, gap = 3.dp, labelGap = 7.dp,
        filled = ShiftColors.OnColor,
        empty = ShiftColors.OnColor.copy(alpha = 0.22f),
        labelStyle = ShiftType.Caption.copy(fontSize = 11.5.sp, color = ShiftColors.OnColor),
        label = { "${it.label} · difficulty ${it.difficulty} of 5" },
    )
}
