package com.shiftpuzzle.tv.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.ui.theme.ShiftAlpha
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType

object OverlayTags {
    const val PAUSE_SHEET = "pause-sheet"
    const val PAUSE_RESUME = "pause-resume"
    const val PAUSE_RESTART = "pause-restart"
    const val PAUSE_MENU = "pause-menu"
    const val CONFIRM_DIALOG = "confirm-dialog"
    const val CONFIRM_CANCEL = "confirm-cancel"
    const val CONFIRM_OK = "confirm-ok"
    const val INFO_DIALOG = "info-dialog"
    const val INFO_OK = "info-ok"
    const val TOAST = "toast"
}

/** Dimmed screen behind a sheet or dialog (the design spec §2: scrim 74 %). */
@Composable
private fun Scrim(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ShiftColors.Background.copy(alpha = ShiftAlpha.SCRIM)),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/**
 * The pause sheet: a light card like the confirmation dialogs, with stacked buttons. Resume is focused first; Up/Down move between
 * the buttons, Left/Right do nothing (focus can't escape to the board underneath).
 */
@Composable
fun PauseSheet(
    summary: String,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Paused",
    message: String? = null,
) {
    val resume = remember { FocusRequester() }
    val restart = remember { FocusRequester() }
    val menu = remember { FocusRequester() }
    LaunchedEffect(Unit) { resume.requestFocus() }
    Scrim(modifier) {
        Column(
            modifier = Modifier
                .testTag(OverlayTags.PAUSE_SHEET)
                .semantics { paneTitle = title }
                .width(ShiftDimens.PauseSheetWidth)
                .background(ShiftColors.DialogSurface, ShiftShapes.Dialog)
                .padding(ShiftDimens.PauseSheetPadding),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text(title, style = ShiftType.DialogTitle.copy(color = ShiftColors.OnColor))
            if (message != null) Text(message, style = ShiftType.BodySmall.copy(color = ShiftColors.DialogBody))
            Text(summary, style = ShiftType.BodySmall.copy(color = ShiftColors.DialogBody))
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                PillButton(
                    label = "Resume",
                    icon = ShiftIcon.Play,
                    onClick = onResume,
                    style = PillStyle.Dialog,
                    focusRequester = resume,
                    onDirection = consuming(Direction.Down to restart),
                    modifier = Modifier.fillMaxWidth().testTag(OverlayTags.PAUSE_RESUME),
                )
                PillButton(
                    label = "Restart level",
                    icon = ShiftIcon.Restart,
                    onClick = onRestart,
                    style = PillStyle.Dialog,
                    focusRequester = restart,
                    onDirection = consuming(Direction.Up to resume, Direction.Down to menu),
                    modifier = Modifier.fillMaxWidth().testTag(OverlayTags.PAUSE_RESTART),
                )
                PillButton(
                    label = "Main menu",
                    icon = ShiftIcon.Home,
                    onClick = onMainMenu,
                    style = PillStyle.Dialog,
                    focusRequester = menu,
                    onDirection = consuming(Direction.Up to restart),
                    modifier = Modifier.fillMaxWidth().testTag(OverlayTags.PAUSE_MENU),
                )
            }
        }
    }
}

/**
 * A light confirmation dialog with a safe action ([cancelLabel], focused first) and a [confirmLabel].
 * Left/Right switch between the two; Up/Down do nothing. Back is the safe action ([onCancel]).
 */
@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    cancelLabel: String,
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cancel = remember { FocusRequester() }
    val confirm = remember { FocusRequester() }
    LaunchedEffect(Unit) { cancel.requestFocus() }
    BackHandler(onBack = onCancel)
    Scrim(modifier) {
        Column(
            modifier = Modifier
                .testTag(OverlayTags.CONFIRM_DIALOG)
                .semantics { paneTitle = title }
                .width(ShiftDimens.ConfirmDialogWidth)
                .background(ShiftColors.DialogSurface, ShiftShapes.Dialog)
                .padding(
                    horizontal = ShiftDimens.ConfirmDialogPaddingHorizontal,
                    vertical = ShiftDimens.ConfirmDialogPaddingVertical,
                ),
        ) {
            Text(title, style = ShiftType.DialogTitle.copy(color = ShiftColors.OnColor))
            Text(
                body,
                style = ShiftType.BodySmall.copy(color = ShiftColors.DialogBody),
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                PillButton(
                    label = cancelLabel,
                    onClick = onCancel,
                    style = PillStyle.Dialog,
                    focusRequester = cancel,
                    onDirection = consuming(Direction.Right to confirm),
                    modifier = Modifier.width(140.dp).testTag(OverlayTags.CONFIRM_CANCEL),
                    centered = true,
                )
                PillButton(
                    label = confirmLabel,
                    onClick = onConfirm,
                    style = PillStyle.Dialog,
                    focusRequester = confirm,
                    onDirection = consuming(Direction.Left to cancel),
                    modifier = Modifier.width(140.dp).testTag(OverlayTags.CONFIRM_OK),
                    centered = true,
                )
            }
        }
    }
}

/** A light dialog with one button, for notices the player only has to acknowledge. Back dismisses it too. */
@Composable
fun InfoDialog(
    title: String,
    body: String,
    buttonLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val button = remember { FocusRequester() }
    LaunchedEffect(Unit) { button.requestFocus() }
    BackHandler(onBack = onDismiss)
    Scrim(modifier) {
        Column(
            modifier = Modifier
                .testTag(OverlayTags.INFO_DIALOG)
                .semantics { paneTitle = title }
                .width(ShiftDimens.ConfirmDialogWidth)
                .background(ShiftColors.DialogSurface, ShiftShapes.Dialog)
                .padding(
                    horizontal = ShiftDimens.ConfirmDialogPaddingHorizontal,
                    vertical = ShiftDimens.ConfirmDialogPaddingVertical,
                ),
        ) {
            Text(title, style = ShiftType.DialogTitle.copy(color = ShiftColors.OnColor))
            Text(
                body,
                style = ShiftType.BodySmall.copy(color = ShiftColors.DialogBody),
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PillButton(
                    label = buttonLabel,
                    onClick = onDismiss,
                    style = PillStyle.Dialog,
                    focusRequester = button,
                    onDirection = consuming(),
                    modifier = Modifier.width(140.dp).testTag(OverlayTags.INFO_OK),
                    centered = true,
                )
            }
        }
    }
}

/** A short message near the bottom of the screen, announced politely to accessibility services. */
@Composable
fun ToastPill(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Text(
            text,
            style = ShiftType.CaptionSmall,
            modifier = Modifier
                .padding(bottom = ShiftDimens.ToastBottom)
                .testTag(OverlayTags.TOAST)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .background(ShiftColors.Raised, ShiftShapes.Pill)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** D-pad handler for overlay buttons: the listed directions move focus, every other direction is swallowed. */
private fun consuming(vararg moves: Pair<Direction, FocusRequester>): (Direction) -> Boolean = { direction ->
    moves.firstOrNull { it.first == direction }?.second?.requestFocus()
    true
}
