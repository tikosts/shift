package com.shiftpuzzle.tv.ui.progress

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shiftpuzzle.tv.domain.BonusConfig
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.formatPlayTime
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.ShiftIcon
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.tierColor
import java.time.LocalDate
import java.util.Locale

object ProgressTags {
    const val SCREEN = "progress-screen"
    const val EMPTY = "progress-empty"
    const val BACK = "progress-back"
    const val GOLD_TILE = "progress-gold-tile"
}

/** "of 15 · 2 bonuses": the gold-star tile's caption (the v1.2 spec §3.7). */
fun goldTileCaption(progress: PlayerProgress): String {
    val played = progress.bonusesPlayed
    return "of ${BonusConfig.MAX_GOLD_STARS} · $played ${if (played == 1) "bonus" else "bonuses"}"
}

/** "1,234 moves" with a thousands separator. */
fun movesTotalText(moves: Long): String = String.format(Locale.ENGLISH, "%,d moves", moves)

/** The Progress screen: four stat tiles and a bar per chapter, or an empty state. Back returns Home. */
@Composable
fun ProgressScreen(
    progress: PlayerProgress,
    today: LocalDate,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { requester.requestFocus() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(ProgressTags.SCREEN)
            .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Your progress", style = ShiftType.Heading, modifier = Modifier.semantics { heading() })
        if (progress.totals.solves == 0) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag(ProgressTags.EMPTY),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("No puzzles solved yet", style = ShiftType.CardTitle)
                Text(
                    "Solve your first level and your records will appear here.",
                    style = ShiftType.Body.copy(color = ShiftColors.OnBackgroundMuted),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    "Levels solved", "${progress.solvedCount}", "of ${LevelCatalog.LEVEL_COUNT}",
                    ShiftColors.Row3Mint, Modifier.weight(1f),
                )
                StatTile(
                    "Stars", "${progress.totalStars}",
                    "of ${LevelCatalog.LEVEL_COUNT * 3} · ${progress.threeStarCount} three-star",
                    ShiftColors.Row2Sun, Modifier.weight(1f),
                )
                StatTile(
                    "Dailies solved", "${progress.totals.dailySolves}",
                    "${progress.dailiesSolvedInMonth(today)} this month",
                    ShiftColors.Daily, Modifier.weight(1f),
                )
                StatTile(
                    "Play time", formatPlayTime(progress.totals.timeMillis),
                    movesTotalText(progress.totals.moves),
                    ShiftColors.Row4Sky, Modifier.weight(1f),
                )
                StatTile(
                    "Gold stars", "${progress.goldStarTotal}", goldTileCaption(progress),
                    ShiftColors.Gold, Modifier.weight(1f).testTag(ProgressTags.GOLD_TILE),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(ShiftColors.Surface, ShiftShapes.CardLarge)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Chapters", style = ShiftType.Caption.copy(color = ShiftColors.OnBackgroundMuted))
                Tier.entries.forEach { tier -> ChapterRow(tier, progress) }
            }
        }
        PillButton(
            label = "Back",
            icon = ShiftIcon.Home,
            onClick = onBack,
            focusRequester = requester,
            onDirection = { true },
            modifier = Modifier.width(150.dp).testTag(ProgressTags.BACK),
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, caption: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(color, ShiftShapes.CardLarge)
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = ShiftType.Caption.copy(color = ShiftColors.OnColor))
        Text(value, style = ShiftType.StatValue.copy(color = ShiftColors.OnColor))
        Text(caption, style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnColor))
    }
}

@Composable
private fun ChapterRow(tier: Tier, progress: PlayerProgress) {
    val size = tier.levels.last - tier.levels.first + 1
    val solved = progress.solvedIn(tier)
    val stars = progress.starsIn(tier)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(tier.label, style = ShiftType.CardTitleSmall, modifier = Modifier.width(90.dp))
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .background(ShiftColors.Raised, ShiftShapes.Pill),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(solved.toFloat() / size)
                    .background(tierColor(tier), ShiftShapes.Pill),
            )
        }
        Text(
            "$solved / $size" + if (stars > 0) " · $stars ★" else "",
            style = ShiftType.BodySmall.copy(color = ShiftColors.SheetBody),
            modifier = Modifier.width(110.dp),
        )
    }
}
