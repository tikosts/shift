package com.shiftpuzzle.tv.ui.chapter

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.formatPlayTime
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.PillStyle
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.tierColor

object CampaignTags {
    const val SCREEN = "campaign-complete"
    const val PROGRESS = "campaign-progress"
    const val LEVELS = "campaign-levels"
    const val HOME = "campaign-home"
}

private val Tilts = listOf(-4f, 3f, -2f, 4f, -3f)

/** Shown once, after the first clear of the last unsolved level: five chapter badges, totals, next steps. */
@Composable
fun CampaignCompleteScreen(
    progress: PlayerProgress,
    onProgress: () -> Unit,
    onLevels: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onHome)
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    val stars = progress.totalStars
    Column(
        modifier = modifier.fillMaxSize().testTag(CampaignTags.SCREEN).padding(horizontal = 48.dp, vertical = 27.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(15.dp, Alignment.CenterVertically),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tier.entries.forEachIndexed { i, tier ->
                val size = tier.levels.last - tier.levels.first + 1
                Column(
                    modifier = Modifier
                        .graphicsLayer { rotationZ = Tilts[i] }
                        .size(112.dp)
                        .background(tierColor(tier), ShiftShapes.CardSmall),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("✓", style = ShiftType.Heading.copy(color = ShiftColors.OnColor))
                    Text(tier.label, style = ShiftType.CardTitleSmall.copy(color = ShiftColors.OnColor))
                    Text(
                        "${progress.starsIn(tier)} / ${size * 3} ★",
                        style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnColor),
                    )
                }
            }
        }
        Text("Campaign complete", style = ShiftType.Headline, modifier = Modifier.semantics { heading() })
        Text(
            "All ${LevelCatalog.LEVEL_COUNT} levels solved. Chase the missing stars, or keep your Daily going.",
            style = ShiftType.BodyLarge.copy(color = ShiftColors.SheetBody),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("★ $stars", "of ${LevelCatalog.LEVEL_COUNT * 3} stars")
            Stat("${progress.threeStarCount}", "three-star levels")
            Stat(formatPlayTime(progress.totals.timeMillis), "play time")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            PillButton("See my progress", onProgress, focusRequester = first, onDirection = { it == Direction.Up || it == Direction.Down }, modifier = Modifier.testTag(CampaignTags.PROGRESS))
            PillButton("Replay levels", onLevels, style = PillStyle.Dialog, onDirection = { it == Direction.Up || it == Direction.Down }, modifier = Modifier.testTag(CampaignTags.LEVELS))
            PillButton("Home", onHome, style = PillStyle.Dialog, onDirection = { it == Direction.Up || it == Direction.Down }, modifier = Modifier.testTag(CampaignTags.HOME))
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(
        Modifier.background(ShiftColors.Surface, ShiftShapes.CardSmall).padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = ShiftType.Heading)
        Text(label, style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted))
    }
}
