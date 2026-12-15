package com.shiftpuzzle.tv.ui.bonus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.BonusConfig
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.ui.audio.LocalSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SoundCue
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.ShiftIcon
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.ScreenTheme
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.ThemedScreen
import kotlinx.coroutines.delay

object BonusTags {
    const val CHAPTER = "bonus-chapter-card"
    const val FAIL = "bonus-fail-screen"
    const val FAIL_TITLE = "bonus-fail-title"
    const val TRY_AGAIN = "bonus-try-again"
    const val FAIL_LEVELS = "bonus-fail-levels"
}

/** How long the bonus card stays: 1.2 s, 600 ms with reduced motion, 500 ms with animations off (the v1.2 spec §3.3). */
fun bonusCardMillis(mode: MotionMode): Long = when (mode) {
    MotionMode.Full -> 1200L
    MotionMode.Reduced -> 600L
    MotionMode.Off -> 500L
}

/**
 * The full-gold card before a bonus: "Gold bonus · after <Tier>", "Bonus N" and the time limit with the
 * top-rating threshold. No difficulty pips. Moves on by itself; any key skips it, Back returns to the path.
 */
@Composable
fun BonusChapterCard(number: Int, onDone: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val spec = BonusConfig.of(number)
    val millis = bonusCardMillis(LocalMotionSpec.current.mode)
    val done = rememberUpdatedState(onDone)
    val focus = remember { FocusRequester() }
    var pressed by remember { mutableStateOf(false) }
    val sound = LocalSoundPlayer.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(number) { sound.play(SoundCue.Chapter) }
    LaunchedEffect(number) {
        delay(millis)
        done.value()
    }
    BackHandler(onBack = onBack)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ShiftColors.Gold)
            .focusRequester(focus)
            .onKeyEvent {
                // Only a press that began on the card skips it: the key-up of the OK that opened it must not.
                when {
                    it.key == Key.Back -> false
                    it.type == KeyEventType.KeyDown -> {
                        pressed = true
                        true
                    }
                    it.type == KeyEventType.KeyUp && pressed -> {
                        done.value()
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            .testTag(BonusTags.CHAPTER),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Gold bonus · after ${spec.after.label}", style = ShiftType.CardTitleSmall.copy(color = ShiftColors.OnColor))
            Text(
                "Bonus $number",
                style = ShiftType.DisplayLarge.copy(color = ShiftColors.OnColor, textAlign = TextAlign.Center),
                modifier = Modifier.semantics { heading() },
            )
            Text(bonusIntroLine(spec), style = ShiftType.BodyLarge.copy(color = ShiftColors.OnColor))
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .width(120.dp)
                    .height(5.dp)
                    .background(ShiftColors.OnColor.copy(alpha = 0.2f), ShiftShapes.Pill),
            ) {
                Box(Modifier.fillMaxWidth().height(5.dp).background(ShiftColors.OnColor, ShiftShapes.Pill))
            }
        }
    }
}

/** "Gold bonus 2 · 11 of 15 tiles home · 24 moves". */
fun bonusFailLine(info: BonusFailInfo): String =
    "Gold bonus ${info.number} · ${info.tilesHome} of 15 tiles home · " +
        if (info.moves == 1) "1 move" else "${info.moves} moves"

const val BONUS_FAIL_REASSURANCE = "No progress lost. Try again as many times as you like."

/**
 * Mission not complete (the v1.2 spec §3.5): the time ran out. Bonus theme with its pattern; a coral "Time's up"
 * pill, "0:00" in coral, the title, how far the player got, and Try again (focused) and Levels. Back returns to
 * the Levels path on the bonus node. Nothing else is lost.
 */
@Composable
fun BonusFailScreen(info: BonusFailInfo, onTryAgain: () -> Unit, onLevels: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onLevels)
    val tryAgain = remember { FocusRequester() }
    val levels = remember { FocusRequester() }
    LaunchedEffect(Unit) { tryAgain.requestFocus() }
    ThemedScreen(ScreenTheme.Bonus, modifier.testTag(BonusTags.FAIL)) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            Text(
                "Time's up",
                style = ShiftType.Caption.copy(color = ShiftColors.OnColor),
                modifier = Modifier
                    .background(ShiftColors.Danger, ShiftShapes.Pill)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
            Text("0:00", style = ShiftType.DisplayLarge.copy(color = ShiftColors.Danger))
            Text(
                "Mission not complete",
                style = ShiftType.HeadingLarge.copy(color = ShiftColors.OnBackground, textAlign = TextAlign.Center),
                modifier = Modifier.testTag(BonusTags.FAIL_TITLE).semantics { heading() },
            )
            Text(bonusFailLine(info), style = ShiftType.BodyLarge.copy(color = ShiftColors.OnBackground))
            Text(BONUS_FAIL_REASSURANCE, style = ShiftType.Body.copy(color = ShiftColors.OnBackgroundMuted))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(top = 14.dp)) {
                PillButton(
                    label = "Try again",
                    icon = ShiftIcon.Restart,
                    onClick = onTryAgain,
                    focusRequester = tryAgain,
                    onDirection = { direction ->
                        if (direction == Direction.Right) levels.requestFocus()
                        true
                    },
                    modifier = Modifier.testTag(BonusTags.TRY_AGAIN),
                )
                PillButton(
                    label = "Levels",
                    icon = ShiftIcon.Home,
                    onClick = onLevels,
                    focusRequester = levels,
                    onDirection = { direction ->
                        if (direction == Direction.Left) tryAgain.requestFocus()
                        true
                    },
                    modifier = Modifier.testTag(BonusTags.FAIL_LEVELS),
                )
            }
        }
    }
}
