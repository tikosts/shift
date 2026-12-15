package com.shiftpuzzle.tv.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.MotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftAlpha
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import kotlin.math.cos
import kotlin.math.sin

const val STAR_ROW_TAG = "star-row"

/**
 * Three stars, [filled] of them earned. Earned stars are solid sun-coloured with an ink outline, unearned
 * ones are an outline only, so the rating never relies on colour alone. The middle star is larger
 * (the design spec §3). With [animate] they pop in one by one (fade under reduced motion, static with
 * animations off), as on the Results screen.
 */
@Composable
fun StarRow(
    filled: Int,
    modifier: Modifier = Modifier,
    animate: Boolean = false,
    /** The fill of an earned star: sun on tier results, ink on the gold bonus results. */
    earnedColor: Color = ShiftColors.Star,
) {
    val motion = LocalMotionSpec.current
    Row(
        modifier = modifier
            .testTag(STAR_ROW_TAG)
            .semantics(mergeDescendants = true) { contentDescription = "$filled of 3 stars" },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        repeat(3) { index ->
            val side = if (index == 1) ShiftDimens.ResultsStarCentre else ShiftDimens.ResultsStarSide
            PoppingStar(
                filled = index < filled,
                side = side,
                delayMillis = if (animate) index * motion.starStaggerMs else 0,
                motion = motion,
                animate = animate,
                earnedColor = earnedColor,
            )
        }
    }
}

@Composable
private fun PoppingStar(filled: Boolean, side: Dp, delayMillis: Int, motion: MotionSpec, animate: Boolean, earnedColor: Color) {
    val pops = animate && motion.starPopMs > 0
    val scale = remember { Animatable(if (pops && motion.starPopScale) 0.4f else 1f) }
    val alpha = remember { Animatable(if (pops) 0f else 1f) }
    LaunchedEffect(pops) {
        if (!pops) return@LaunchedEffect
        kotlinx.coroutines.delay(delayMillis.toLong())
        val duration = motion.starPopMs
        if (motion.starPopScale) {
            // 0.4 → 1.12 at 70 % → 1, as the prototype's `pop` keyframes.
            scale.animateTo(
                1f,
                keyframes {
                    durationMillis = duration
                    0.4f at 0 using MotionSpec.EaseOut
                    1.12f at duration * 70 / 100 using MotionSpec.EaseOut
                    1f at duration
                },
            )
        }
        alpha.animateTo(1f, tween((duration * 70 / 100).coerceAtLeast(1), easing = LinearEasing))
    }
    Canvas(
        Modifier
            .size(side)
            .clearAndSetSemantics { }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            },
    ) {
        drawStar(filled, earnedColor)
    }
}

private fun DrawScope.drawStar(filled: Boolean, earnedColor: Color) {
    val stroke = 1.6.dp.toPx()
    val outer = size.minDimension / 2f - stroke
    val inner = outer * 0.46f
    val centre = Offset(size.width / 2f, size.height / 2f + outer * 0.06f)
    val path = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = Math.toRadians(-90.0 + i * 36.0)
        val x = centre.x + (radius * cos(angle)).toFloat()
        val y = centre.y + (radius * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, if (filled) earnedColor else ShiftColors.OnColor.copy(alpha = ShiftAlpha.STAR_OFF_FILL))
    drawPath(path, ShiftColors.OnColor, style = Stroke(width = stroke, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}
