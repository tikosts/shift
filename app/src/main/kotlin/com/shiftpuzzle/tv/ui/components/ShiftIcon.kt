package com.shiftpuzzle.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import kotlin.math.cos
import kotlin.math.sin

/** Small line icons drawn in code (no icon library needed). Decorative: the button label carries the meaning. */
enum class ShiftIcon { Undo, Restart, Pause, Play, Home }

@Composable
fun ShiftIconGlyph(icon: ShiftIcon, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        // Draw on a 24-unit grid, like the prototype's SVG icons.
        scale(this.size.width / GRID, pivot = Offset.Zero) {
            when (icon) {
                ShiftIcon.Pause -> {
                    drawRoundRect(color, Offset(6f, 5f), Size(4f, 14f), CornerRadius(1.2f))
                    drawRoundRect(color, Offset(14f, 5f), Size(4f, 14f), CornerRadius(1.2f))
                }
                ShiftIcon.Play -> drawPath(
                    Path().apply {
                        moveTo(8f, 5f)
                        lineTo(19f, 12f)
                        lineTo(8f, 19f)
                        close()
                    },
                    color,
                )
                ShiftIcon.Home -> drawPath(
                    Path().apply {
                        moveTo(4f, 11f)
                        lineTo(12f, 4f)
                        lineTo(20f, 11f)
                        lineTo(20f, 20f)
                        lineTo(14f, 20f)
                        lineTo(14f, 14f)
                        lineTo(10f, 14f)
                        lineTo(10f, 20f)
                        lineTo(4f, 20f)
                        close()
                    },
                    color,
                )
                ShiftIcon.Restart -> circularArrow(color, sweepDegrees = 270f, mirrored = false)
                ShiftIcon.Undo -> circularArrow(color, sweepDegrees = 200f, mirrored = true)
            }
        }
    }
}

private const val GRID = 24f
private const val ARC_RADIUS = 7.5f
private const val ARC_STROKE = 2.2f

/** An open arc with an arrowhead at its end; [mirrored] flips it left to right (counter-clockwise). */
private fun DrawScope.circularArrow(color: Color, sweepDegrees: Float, mirrored: Boolean) {
    val centre = Offset(GRID / 2f, GRID / 2f)
    val start = -45f
    val end = Math.toRadians((start + sweepDegrees).toDouble())
    scale(scaleX = if (mirrored) -1f else 1f, scaleY = 1f, pivot = centre) {
        drawArc(
            color = color,
            startAngle = start,
            sweepAngle = sweepDegrees,
            useCenter = false,
            topLeft = Offset(centre.x - ARC_RADIUS, centre.y - ARC_RADIUS),
            size = Size(ARC_RADIUS * 2, ARC_RADIUS * 2),
            style = Stroke(width = ARC_STROKE, cap = StrokeCap.Round),
        )
        // Arrowhead at the arc's end, pointing along the clockwise tangent.
        val tip = Offset(centre.x + ARC_RADIUS * cos(end).toFloat(), centre.y + ARC_RADIUS * sin(end).toFloat())
        val tangent = Offset(-sin(end).toFloat(), cos(end).toFloat())
        val normal = Offset(-tangent.y, tangent.x)
        val head = Path().apply {
            moveTo(tip.x + tangent.x * 4f, tip.y + tangent.y * 4f)
            lineTo(tip.x + normal.x * 3.6f, tip.y + normal.y * 3.6f)
            lineTo(tip.x - normal.x * 3.6f, tip.y - normal.y * 3.6f)
            close()
        }
        drawPath(head, color)
    }
}
