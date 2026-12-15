package com.shiftpuzzle.tv.ui.board

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import com.shiftpuzzle.tv.model.Direction

/**
 * Draws a ring outside this element's bounds, like CSS `box-shadow: 0 0 0 <gap> gapColor, 0 0 0 <gap+width> color`:
 * a band of [gapColor] [gap] wide hugging the element, then a [width]-wide band of [color].
 * [cornerRadius] is the element's own corner radius; the bands follow it outward.
 */
internal fun DrawScope.drawOutsideRing(
    cornerRadius: Dp,
    gap: Dp,
    width: Dp,
    color: Color,
    gapColor: Color?,
    alpha: Float = 1f,
) {
    if (alpha <= 0f) return
    val r = cornerRadius.toPx()
    val g = gap.toPx()
    val w = width.toPx()
    if (gapColor != null && g > 0f) band(inset = g / 2f, stroke = g, radius = r, color = gapColor, alpha = alpha)
    band(inset = g + w / 2f, stroke = w, radius = r, color = color, alpha = alpha)
}

private fun DrawScope.band(inset: Float, stroke: Float, radius: Float, color: Color, alpha: Float) {
    drawRoundRect(
        color = color,
        topLeft = Offset(-inset, -inset),
        size = Size(size.width + 2 * inset, size.height + 2 * inset),
        cornerRadius = CornerRadius(radius + inset),
        style = Stroke(width = stroke),
        alpha = alpha,
    )
}

/**
 * The small "can move" triangle, [inset] from the tile edge facing the empty cell, centred on that edge.
 * Drawn pointing right, then rotated about the tile centre for the other directions.
 */
internal fun DrawScope.drawMovableArrow(direction: Direction, width: Dp, height: Dp, inset: Dp, color: Color) {
    val degrees = when (direction) {
        Direction.Right -> 0f
        Direction.Down -> 90f
        Direction.Left -> 180f
        Direction.Up -> -90f
    }
    val w = width.toPx()
    val h = height.toPx()
    val right = size.width - inset.toPx()
    val top = size.height / 2f - h / 2f
    val path = Path().apply {
        moveTo(right - w, top)
        lineTo(right, top + h / 2f)
        lineTo(right - w, top + h)
        close()
    }
    rotate(degrees) { drawPath(path, color) }
}

/**
 * The tile's bottom lip, like CSS `box-shadow: inset 0 -<lip> 0 <color>`: the part of the rounded tile that is not
 * covered by the same rounded shape moved up by [lip]. Its outer edge follows the tile's rounded corners, and its
 * top edge curves up into them, instead of being a flat band across the bottom.
 */
fun DrawScope.drawTileLip(cornerRadius: Float, lip: Float, color: Color) {
    val corner = CornerRadius(cornerRadius)
    val tile = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) }
    val face = Path().apply { addRoundRect(RoundRect(0f, -lip, size.width, size.height - lip, corner)) }
    clipPath(tile) {
        clipPath(face, ClipOp.Difference) { drawRect(color) }
    }
}
