package com.shiftpuzzle.tv.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.ui.audio.rememberFocusFeedback
import com.shiftpuzzle.tv.ui.board.drawOutsideRing
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.LocalScreenColors
import com.shiftpuzzle.tv.ui.theme.MotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens

/**
 * A large focusable surface (hub cards, the Daily hero, a level node): the focus ring is a gap in the
 * screen colour plus a [ringWidth] ring, with a small lift and optional [focusScale]. As with
 * [PillButton], all key handling is explicit: [onDirection] decides where each D-pad press goes and
 * should return true to consume it; OK runs [onClick] once per press.
 */
@Composable
fun FocusCard(
    onClick: () -> Unit,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocusChange: (Boolean) -> Unit = {},
    onDirection: (Direction) -> Boolean = { false },
    /** False when OK already plays its own cue (Undo), so the generic select sound doesn't double up. */
    selectSound: Boolean = true,
    ringGap: Dp = ShiftDimens.HubRingGap,
    ringWidth: Dp = ShiftDimens.HubRingWidth,
    focusScale: Float = 1f,
    /** False when the content draws its own focus indication (the Levels path highlights one node). */
    showRing: Boolean = true,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val screenColors = LocalScreenColors.current
    val motion = LocalMotionSpec.current
    var focused by remember { mutableStateOf(false) }
    val feedback = rememberFocusFeedback()
    val scale by animateFloatAsState(
        if (focused) focusScale else 1f,
        if (motion.focusMs > 0) tween(motion.focusMs, easing = MotionSpec.EaseOut) else snap(),
        label = "card-scale",
    )
    val lift by animateDpAsState(
        if (focused) motion.focusLift else Dp(0f),
        if (motion.focusMs > 0) tween(motion.focusMs, easing = MotionSpec.EaseOut) else snap(),
        label = "card-lift",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = -lift.toPx()
            }
            .drawBehind {
                if (focused && showRing) {
                    drawOutsideRing(
                        cornerRadius = cornerRadius,
                        gap = ringGap,
                        width = ringWidth,
                        color = ShiftColors.Focus,
                        gapColor = screenColors.background,
                    )
                }
            }
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .onFocusChanged {
                if (it.isFocused && !focused) feedback.focusGained()
                focused = it.isFocused
                onFocusChange(it.isFocused)
            }
            .onKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionUp -> Direction.Up
                    Key.DirectionDown -> Direction.Down
                    Key.DirectionLeft -> Direction.Left
                    Key.DirectionRight -> Direction.Right
                    else -> null
                }
                when {
                    direction != null -> event.type == KeyEventType.KeyDown && onDirection(direction)
                    event.key in OkKeys -> {
                        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                            if (selectSound) feedback.selected()
                            onClick()
                        }
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick { onClick(); true }
            },
    ) { content(focused) }
}
