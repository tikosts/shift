package com.shiftpuzzle.tv.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.ui.audio.rememberFocusFeedback
import com.shiftpuzzle.tv.ui.board.drawOutsideRing
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.LocalScreenColors
import com.shiftpuzzle.tv.ui.theme.ShiftAlpha
import com.shiftpuzzle.tv.ui.theme.MotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType

/**
 * Colours of a [PillButton] for one surface (the design spec §3 PillButton and the prototype's
 * `.tbtn` variants). [ringGap] is the colour of the surface behind the button, so the focus ring reads
 * as a ring with a gap.
 */
data class PillStyle(
    val container: Color,
    val content: Color,
    val focusedContainer: Color,
    val focusedContent: Color,
    val ringGap: Color,
    val ring: Color,
    val small: Color,
    val focusedSmall: Color,
) {
    companion object {
        /** On the ink screen background. */
        val Default = PillStyle(
            container = ShiftColors.Raised,
            content = ShiftColors.OnBackground,
            focusedContainer = ShiftColors.Focus,
            focusedContent = ShiftColors.OnColor,
            ringGap = ShiftColors.Background,
            ring = ShiftColors.Focus,
            small = ShiftColors.OnBackgroundMuted,
            focusedSmall = ShiftColors.FocusedSmallText,
        )

        /** On a full-colour screen such as Results: 14 % ink, inverting to solid ink when focused. */
        fun onColor(screen: Color) = PillStyle(
            container = ShiftColors.OnColor.copy(alpha = ShiftAlpha.ON_COLOR_PILL),
            content = ShiftColors.OnColor,
            focusedContainer = ShiftColors.OnColor,
            focusedContent = ShiftColors.Focus,
            ringGap = screen,
            ring = ShiftColors.OnColor,
            small = ShiftColors.OnColor,
            focusedSmall = ShiftColors.SheetBody,
        )

        /** On a light confirmation dialog or the pause sheet: focused buttons invert to ink with a cream gap. */
        val Dialog = PillStyle(
            container = ShiftColors.DialogButton,
            content = ShiftColors.OnColor,
            focusedContainer = ShiftColors.OnColor,
            focusedContent = ShiftColors.Focus,
            ringGap = ShiftColors.DialogSurface,
            ring = ShiftColors.OnColor,
            small = ShiftColors.DialogBody,
            focusedSmall = ShiftColors.SheetBody,
        )
    }
}

/**
 * A pill button for the remote. Focus is explicit: all key handling is here ([onDirection] decides where
 * each D-pad direction goes and should return true to consume it), OK/Enter runs [onClick] once per press.
 *
 * A disabled button ([enabled] = false) is dimmed but stays focusable and still reports OK to [onClick],
 * so the screen can explain why nothing happened (e.g. "Nothing to undo yet").
 */
@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ShiftIcon? = null,
    hint: String? = null,
    enabled: Boolean = true,
    centered: Boolean = false,
    /** Null: the screen's own colours (the ink theme, or a tier theme on a themed screen). */
    style: PillStyle? = null,
    focusRequester: FocusRequester? = null,
    onFocusChange: (Boolean) -> Unit = {},
    onDirection: (Direction) -> Boolean = { false },
    /** False when OK already plays its own cue (Undo), so the generic select sound doesn't double up. */
    selectSound: Boolean = true,
) {
    val screen = LocalScreenColors.current
    val style = remember(style, screen) { style ?: PillStyle.Default.copy(container = screen.raised, ringGap = screen.background) }
    val motion = LocalMotionSpec.current
    var focused by remember { mutableStateOf(false) }
    val feedback = rememberFocusFeedback()
    val spec: AnimationSpec<Float> = if (motion.focusMs > 0) tween(motion.focusMs, easing = MotionSpec.EaseOut) else snap()
    val scale by animateFloatAsState(if (focused) ShiftDimens.PILL_FOCUS_SCALE else 1f, spec, label = "pill-scale")
    val lift by animateDpAsState(
        if (focused) motion.focusLift else 0.dp,
        if (motion.focusMs > 0) tween(motion.focusMs, easing = MotionSpec.EaseOut) else snap(),
        label = "pill-lift",
    )
    val container = when {
        focused && !enabled -> ShiftColors.DisabledFocused
        focused -> style.focusedContainer
        else -> style.container
    }
    val content = when {
        focused && !enabled -> ShiftColors.FocusedSmallText
        focused -> style.focusedContent
        !enabled -> ShiftColors.DisabledText
        else -> style.content
    }
    val small = when {
        focused -> style.focusedSmall
        else -> style.small
    }
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = -lift.toPx()
            }
            .drawBehind {
                if (focused) {
                    drawOutsideRing(
                        cornerRadius = (size.height / 2f).toDp(),
                        gap = ShiftDimens.PillRingGap,
                        width = ShiftDimens.PillRingWidth,
                        color = style.ring,
                        gapColor = style.ringGap,
                    )
                }
            }
            .height(ShiftDimens.PillHeight)
            .background(container, ShiftShapes.Pill)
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
                            if (selectSound && enabled) feedback.selected()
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
                if (!enabled) {
                    disabled()
                    stateDescription = hint ?: "Unavailable"
                }
                onClick { onClick(); true }
            }
            .padding(horizontal = ShiftDimens.PillPaddingHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            ShiftDimens.PillIconGap,
            if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ),
    ) {
        if (icon != null) ShiftIconGlyph(icon, content, ShiftDimens.PillIcon)
        Text(label, style = ShiftType.ButtonSmall.copy(color = content))
        if (hint != null) {
            Spacer(Modifier.weight(1f).defaultMinSize(minWidth = 4.dp))
            Text(hint, style = ShiftType.Hint.copy(color = small))
        }
    }
}

internal val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA)
