package com.shiftpuzzle.tv.ui.daily

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.DailyChallenge
import com.shiftpuzzle.tv.domain.DailyRecord
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.StarRules
import com.shiftpuzzle.tv.domain.formatElapsed
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.ui.board.ShiftBoard
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.PillStyle
import com.shiftpuzzle.tv.ui.components.ShiftIcon
import com.shiftpuzzle.tv.ui.game.moveCountText
import com.shiftpuzzle.tv.ui.game.starGlyphs
import com.shiftpuzzle.tv.ui.home.ContinueInfo
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object DailyTags {
    const val SCREEN = "daily-screen"
    const val STATUS = "daily-status"
    const val PLAY = "daily-play"
    const val BACK = "daily-back"
    const val REPLAY = "daily-replay"
}

/** The status line under the board (the design spec §4.5). */
fun dailyStatusText(official: DailyRecord?, inProgress: ContinueInfo?): String = when {
    inProgress != null ->
        "In progress · ${moveCountText(inProgress.moves)} · ${formatElapsed(inProgress.elapsedMillis)}"
    official != null ->
        "Solved today · ${starGlyphs(official.stars)} · ${moveCountText(official.moves)} · " +
            "${formatElapsed(official.timeMillis)} · official result"
    else -> "Not played yet · new puzzle every day at 00:00 UTC"
}

private val LabelDate = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val MonthName = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)

/**
 * The Daily screen: today's puzzle on a tangerine panel, and a small summary on the right. If the TV's
 * date is implausible (before the first Daily) it explains that instead and offers the way back.
 * Back returns Home. The month calendar and streak are designed but not approved, so they aren't here.
 */
@Composable
fun DailyScreen(
    today: LocalDate,
    progress: PlayerProgress,
    inProgress: ContinueInfo?,
    onPlay: () -> Unit,
    onReplay: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val spec = remember(today) { DailyChallenge.forDate(today) }
    val official = progress.daily(today)
    val style = remember { PillStyle.onColor(ShiftColors.Daily) }
    val primary = remember { FocusRequester() }
    val secondary = remember { FocusRequester() }
    LaunchedEffect(Unit) { primary.requestFocus() }

    Row(modifier.fillMaxSize().testTag(DailyTags.SCREEN)) {
        Column(
            modifier = Modifier
                .weight(1.15f)
                .fillMaxHeight()
                .background(ShiftColors.Daily)
                .padding(start = ShiftDimens.SafeHorizontal, end = 28.dp, top = 40.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (spec == null) {
                Text("Daily Challenge", style = ShiftType.ButtonSmall.copy(color = ShiftColors.OnColor))
                Text("Not ready", style = ShiftType.DisplaySmall.copy(color = ShiftColors.OnColor), modifier = Modifier.semantics { heading() })
                Text(
                    "The date on this TV looks wrong, so SHIFT can't tell which puzzle is today's. " +
                        "Check Date & time in your TV settings. Campaign levels still work.",
                    style = ShiftType.BodyLarge.copy(color = ShiftColors.OnColor),
                    modifier = Modifier.widthIn(max = 340.dp),
                )
                Box(Modifier.weight(1f))
                PillButton(
                    label = "Back to home",
                    icon = ShiftIcon.Home,
                    onClick = onBack,
                    style = style,
                    focusRequester = primary,
                    onDirection = { true },
                    modifier = Modifier.widthIn(min = 220.dp).testTag(DailyTags.BACK),
                )
            } else {
                Text(
                    "Daily Challenge · ${today.format(LabelDate)}",
                    style = ShiftType.ButtonSmall.copy(color = ShiftColors.OnColor),
                )
                Text(
                    "#${spec.number}",
                    style = ShiftType.DisplayMedium.copy(color = ShiftColors.OnColor),
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "The same board for every SHIFT player today, even offline.",
                    style = ShiftType.BodyLarge.copy(color = ShiftColors.OnColor),
                    modifier = Modifier.widthIn(max = 330.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    ShiftBoard(
                        board = spec.board,
                        tint = ShiftColors.OnColor,
                        wellTint = ShiftColors.Daily,
                        tileSize = ShiftDimens.DailyScreenBoardTile,
                        gap = 4.5.dp,
                        numberStyle = ShiftType.tileNumber(ShiftDimens.DailyScreenBoardTile),
                        cornerScale = ShiftShapes.SmallBoardCornerScale,
                        showMovable = false,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Chip("Normal")
                        Chip("★★★ in ${StarRules.Default.maxMovesForThreeStars(spec.initialDistance)} moves")
                        Chip("★★ in ${StarRules.Default.maxMovesForTwoStars(spec.initialDistance)} moves")
                    }
                }
                Text(
                    dailyStatusText(official, inProgress),
                    style = ShiftType.Caption.copy(color = ShiftColors.OnColor),
                    modifier = Modifier.testTag(DailyTags.STATUS),
                )
                Box(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val solvedAndIdle = official != null && inProgress == null
                    PillButton(
                        label = when {
                            inProgress != null -> "Continue today's puzzle"
                            solvedAndIdle -> "Back to home"
                            else -> "Play today's puzzle"
                        },
                        icon = if (solvedAndIdle) ShiftIcon.Home else ShiftIcon.Play,
                        onClick = if (solvedAndIdle) onBack else onPlay,
                        style = style,
                        focusRequester = primary,
                        onDirection = { direction ->
                            if (direction == Direction.Right) secondary.requestFocus()
                            true
                        },
                        modifier = Modifier.testTag(DailyTags.PLAY),
                    )
                    PillButton(
                        label = if (solvedAndIdle) "Replay" else "Back",
                        icon = if (solvedAndIdle) ShiftIcon.Restart else ShiftIcon.Home,
                        hint = if (solvedAndIdle) "Practice only" else null,
                        onClick = if (solvedAndIdle) onReplay else onBack,
                        style = style,
                        focusRequester = secondary,
                        onDirection = { direction ->
                            if (direction == Direction.Left) primary.requestFocus()
                            true
                        },
                        modifier = Modifier.testTag(if (solvedAndIdle) DailyTags.REPLAY else DailyTags.BACK),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 28.dp, end = ShiftDimens.SafeHorizontal, top = 40.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (spec == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Daily results appear here once the date is fixed",
                        style = ShiftType.Body.copy(color = ShiftColors.OnBackgroundMuted),
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(today.format(MonthName), style = ShiftType.HeadingSmall)
                    Text(
                        "${progress.dailiesSolvedInMonth(today)} dailies solved",
                        style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                Box(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryCard(
                        "Today",
                        official?.let { "${starGlyphs(it.stars)} ${it.moves}" } ?: "Open",
                        Modifier.weight(1f),
                    )
                    SummaryCard("Dailies solved", "${progress.totals.dailySolves}", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    Text(
        text,
        style = ShiftType.Caption.copy(color = ShiftColors.Focus),
        modifier = Modifier
            .background(ShiftColors.OnColor, ShiftShapes.Pill)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(ShiftColors.Surface, ShiftShapes.CardSmall)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnBackgroundMuted))
        Text(value, style = ShiftType.StatValueSmall)
    }
}
