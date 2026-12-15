package com.shiftpuzzle.tv.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The faint decoration behind a themed screen (the v1.1 spec §3), in the tier accent at [opacity] (read while
 * drawing, so animating it never recomposes). Sizes are dp on the 960 x 540 dp canvas.
 *
 * Performance: each repeating pattern is rasterised once into a small tile (at most ~230 px square) and filled
 * across the screen with a repeating shader, so a frame is one or two rectangle fills and the opacity is only
 * paint alpha. The cache is rebuilt only when the size, density, tier or accent changes. Soft circles are three
 * circles and are drawn directly.
 */
fun Modifier.tierPattern(theme: ScreenTheme, opacity: () -> Float): Modifier = drawWithCache {
    val accent = theme.colors.accent
    val u = density
    val fills: List<ShaderBrush> = when (theme.pattern) {
        TierPattern.SoftCircles -> emptyList()
        TierPattern.DotGrid -> listOf(dotGridTile(u, accent))
        TierPattern.DotsAndDiagonals -> listOf(dotGridTile(u, accent), diagonalTile(u, accent, perpendicular = 40f, both = false))
        TierPattern.LineGrid -> listOf(lineGridAndDotsTile(u, accent))
        TierPattern.CrossingLines -> listOf(
            gridTile(u, accent, spacing = 14f),
            diagonalTile(u, accent, perpendicular = 28f, both = true),
        )
        TierPattern.GoldBonus -> listOf(
            bonusDotsTile(u, accent),
            diagonalTile(u, accent, perpendicular = 48f, both = false, mirrored = true, widthDp = 1f),
        )
    }
    val circles = theme.pattern == TierPattern.SoftCircles
    onDrawBehind {
        val alpha = opacity().coerceIn(0f, 1f)
        if (alpha > 0f) {
            if (circles) drawSoftCircles(accent, alpha, u) else fills.forEach { drawRect(it, alpha = alpha) }
        }
    }
}

private fun DrawScope.drawSoftCircles(color: Color, alpha: Float, u: Float) {
    // Centres are fractions of the screen, radii are dp (the spec's three circles).
    drawCircle(color, 70f * u, Offset(size.width * 0.06f, size.height * 0.12f), alpha)
    drawCircle(color, 95f * u, Offset(size.width * 0.97f, size.height * 0.94f), alpha)
    drawCircle(color, 28f * u, Offset(size.width * 0.90f, size.height * 0.06f), alpha)
}

/** 24 dp tile, one dot (radius 1.8 dp) in the middle. */
private fun dotGridTile(u: Float, color: Color): ShaderBrush {
    val side = px(24f, u)
    return renderTile(side) {
        drawCircle(color, 1.8f * u, Offset(side / 2f, side / 2f))
    }
}

/** A tile of horizontal and vertical 1 dp lines every [spacing] dp. */
private fun gridTile(u: Float, color: Color, spacing: Float): ShaderBrush {
    val side = px(spacing, u)
    return renderTile(side) { drawGridLines(color, side.toFloat(), side.toFloat(), u) }
}

/** Line grid every 18 dp plus dots (radius 3.5 dp) every 54 dp, offset by 9 dp: a 54 dp tile holds both. */
private fun lineGridAndDotsTile(u: Float, color: Color): ShaderBrush {
    val side = px(54f, u)
    return renderTile(side) {
        drawGridLines(color, side / 3f, side.toFloat(), u)
        // The dots sit in the middle of a 54 dp cell whose origin is shifted by (9, 9).
        val centre = (9f + 27f) * u
        drawCircle(color, 3.5f * u, Offset(centre % side, centre % side))
    }
}

private fun DrawScope.drawGridLines(color: Color, step: Float, side: Float, u: Float) {
    val width = (1f * u).coerceAtLeast(1f)
    var at = 0f
    while (at < side - 0.5f) {
        drawLine(color, Offset(0f, at + width / 2f), Offset(side, at + width / 2f), width)
        drawLine(color, Offset(at + width / 2f, 0f), Offset(at + width / 2f, side), width)
        at += step
    }
}

/**
 * 45 degree lines, 1.2 dp thick, [perpendicular] dp apart (measured across the lines, like the reference
 * repeating gradient). Along an axis the period is perpendicular x sqrt(2); a tile holds four periods, so it
 * repeats without a seam. [both] adds the opposite diagonal.
 */
private fun diagonalTile(
    u: Float,
    color: Color,
    perpendicular: Float,
    both: Boolean,
    mirrored: Boolean = false,
    widthDp: Float = 1.2f,
): ShaderBrush {
    val side = px(perpendicular * SQRT2 * 4f, u)
    val period = side / 4f
    val width = widthDp * u
    return renderTile(side) {
        for (k in -4..4) {
            val x = k * period
            if (!mirrored) drawLine(color, Offset(x, 0f), Offset(x + side, side.toFloat()), width, StrokeCap.Butt)
            if (both || mirrored) {
                val mirror = k * period + side
                drawLine(color, Offset(mirror, 0f), Offset(mirror - side, side.toFloat()), width, StrokeCap.Butt)
            }
        }
    }
}

/**
 * The gold bonus dots (the v1.2 spec §2): small dots (radius 1.7 dp) every 36 dp and larger ones (radius 3 dp)
 * every 72 dp offset by 18 dp, so a 72 dp tile holds both and repeats without a seam.
 */
private fun bonusDotsTile(u: Float, color: Color): ShaderBrush {
    val side = px(72f, u)
    return renderTile(side) {
        for (row in 0..1) for (column in 0..1) {
            drawCircle(color, 1.7f * u, Offset((18f + 36f * column) * u, (18f + 36f * row) * u))
        }
        drawCircle(color, 3f * u, Offset(18f * u, 18f * u))
    }
}

private val SQRT2 = sqrt(2f)

private fun px(dp: Float, u: Float): Int = (dp * u).roundToInt().coerceAtLeast(2)

private fun renderTile(side: Int, draw: DrawScope.() -> Unit): ShaderBrush {
    val bitmap = ImageBitmap(side, side)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(side.toFloat(), side.toFloat()), draw)
    return ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
}
