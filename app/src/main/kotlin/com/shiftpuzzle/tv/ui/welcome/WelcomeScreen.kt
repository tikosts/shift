package com.shiftpuzzle.tv.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.PuzzleEngine
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.ui.board.ShiftBoard
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.ShiftIcon
import com.shiftpuzzle.tv.ui.components.ToastPill
import com.shiftpuzzle.tv.ui.components.rememberExitGuard
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import kotlinx.coroutines.delay

object WelcomeTags {
    const val SCREEN = "welcome-screen"
    const val START = "welcome-start"
    const val TOAST = "welcome-toast"
    const val BOARD = "welcome-board"
}

/** The demo board on the right of Welcome (the prototype's), and the cells whose tiles slide into the gap in turn. */
private val DemoBoard = Board.of(listOf(5, 1, 3, 4, 2, 7, 12, 8, 9, 6, 0, 11, 13, 10, 14, 15))
private val DemoPath = listOf(6, 7, 11, 10)
private const val DEMO_STEP_MS = 1_100L

/** The three Welcome steps: (number, title, line, row colour). */
private val Steps = listOf(
    Triple("1", "Pick a tile", "◀ ▲ ▼ ▶ moves the ring, never a tile") to ShiftColors.Row1Coral,
    Triple("2", "Press OK", "A tile next to the gap slides in") to ShiftColors.Row2Sun,
    Triple("3", "Earn stars", "Fewer moves, more stars") to ShiftColors.Row3Mint,
)

/**
 * First-launch Welcome: the product in one glance and one button. The board slides a tile every 1.1 s unless
 * motion is reduced or off (then it stays still). Back arms the exit guard.
 */
@Composable
fun WelcomeScreen(onStart: () -> Unit, onExit: () -> Unit, modifier: Modifier = Modifier) {
    val exitArmed = rememberExitGuard(enabled = true, onExit = onExit)
    val start = remember { FocusRequester() }
    LaunchedEffect(Unit) { start.requestFocus() }

    Box(modifier.fillMaxSize().testTag(WelcomeTags.SCREEN)) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 60.dp, end = ShiftDimens.SafeHorizontal, top = ShiftDimens.SafeVertical, bottom = ShiftDimens.SafeVertical),
            horizontalArrangement = Arrangement.spacedBy(42.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                Text("SHIFT", style = ShiftType.LogoSmall)
                Text(
                    "Think. Move.\nSolve.",
                    style = ShiftType.Headline,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "Fifteen colourful tiles, one empty space. Slide each one home.",
                    style = ShiftType.BodyLarge.copy(color = ShiftColors.SheetBody),
                    modifier = Modifier.width(345.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Steps.forEach { (text, color) -> StepCard(text.first, text.second, text.third, color, Modifier.weight(1f)) }
                }
                PillButton(
                    label = "Start playing",
                    icon = ShiftIcon.Play,
                    onClick = onStart,
                    focusRequester = start,
                    onDirection = { true },
                    modifier = Modifier.width(200.dp).padding(top = 4.dp).testTag(WelcomeTags.START),
                )
                Text(
                    "Free · No ads · No account · Works offline",
                    style = ShiftType.Caption.copy(color = ShiftColors.OnBackgroundMuted),
                )
            }
            DemoBoardView()
        }
        if (exitArmed) ToastPill("Press BACK again to exit SHIFT", Modifier.testTag(WelcomeTags.TOAST))
    }
}

@Composable
private fun StepCard(number: String, title: String, line: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(color, ShiftShapes.CardSmall)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(number, style = ShiftType.DialogTitle.copy(color = ShiftColors.OnColor))
        Text(title, style = ShiftType.ButtonSmall.copy(color = ShiftColors.OnColor))
        Text(line, style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnColor))
    }
}

@Composable
private fun DemoBoardView() {
    val motion = LocalMotionSpec.current
    var board by remember { mutableStateOf(DemoBoard) }
    val animate = motion.mode == MotionMode.Full
    LaunchedEffect(animate) {
        var step = 0
        while (animate) {
            delay(DEMO_STEP_MS)
            val next = PuzzleEngine.slide(board, Cell(DemoPath[step % DemoPath.size]))
            if (next != null) board = next
            step++
        }
    }
    Box(Modifier.graphicsLayer { rotationZ = -3f }.testTag(WelcomeTags.BOARD)) {
        ShiftBoard(
            board = board,
            tint = ShiftColors.Campaign,
            tileSize = ShiftDimens.WelcomeBoardTile,
            gap = ShiftDimens.WelcomeBoardGap,
            numberStyle = ShiftType.tileNumber(ShiftDimens.WelcomeBoardTile),
            showMovable = false,
        )
    }
}
