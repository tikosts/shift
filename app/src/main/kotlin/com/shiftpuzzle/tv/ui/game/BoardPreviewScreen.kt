package com.shiftpuzzle.tv.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.BoardNavigation
import com.shiftpuzzle.tv.ui.board.GameBoard
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.tierColor

/**
 * Temporary M3 screen for trying the board with a remote: Level 1, board only.
 * Replaced by the full gameplay screen (top bar, star pace, actions, status line) in M4.
 */
@Composable
fun BoardPreviewScreen(level: Int = 1, modifier: Modifier = Modifier) {
    val vm: GameViewModel = viewModel(key = "level-$level") { GameViewModel(level) }
    vm.motion = LocalMotionSpec.current
    val state by vm.board.state.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ShiftColors.Background)
            .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Level $level", style = ShiftType.HeadingSmall)
            Text(
                vm.spec.tier.label,
                style = ShiftType.Caption.copy(color = ShiftColors.OnColor),
                modifier = Modifier
                    .background(tierColor(vm.spec.tier), ShiftShapes.Pill)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            )
            Text(
                "Moves ${state.session.moveCount}",
                style = ShiftType.ButtonSmall,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
            GameBoard(
                state = state,
                tint = tierColor(vm.spec.tier),
                onNavigate = { vm.board.navigate(it) !is BoardNavigation.ExitRight },
                onOk = vm.board::ok,
                focusRequester = focusRequester,
            )
        }
        Text(
            if (state.solved) "Solved" else "◀ ▲ ▼ ▶ Select   ·   OK Slide",
            style = ShiftType.BodySmall.copy(
                color = if (state.solved) ShiftColors.Success else ShiftColors.OnBackgroundMuted,
            ),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}
