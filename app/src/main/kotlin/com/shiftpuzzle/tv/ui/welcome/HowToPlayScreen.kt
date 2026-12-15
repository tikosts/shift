package com.shiftpuzzle.tv.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.ui.board.drawOutsideRing
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.ShiftIcon
import com.shiftpuzzle.tv.ui.components.StarRow
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType

object HowToTags {
    const val SCREEN = "howto-screen"
    const val START = "howto-start"
}

/** The three how-to steps: (title, text, colour). Copy from the design spec §4.2. */
private val HowToSteps = listOf(
    Triple(
        "1 · Pick a tile",
        "Use ◀ ▲ ▼ ▶ to move the white ring. Moving the ring never moves a tile.",
        ShiftColors.Row1Coral,
    ),
    Triple(
        "2 · Press OK",
        "A tile next to the empty space slides into it. Movable tiles show a small arrow.",
        ShiftColors.Row2Sun,
    ),
    Triple(
        "3 · Earn stars",
        "Every finish earns a star. Solve in fewer moves for up to three. Time is only for your records.",
        ShiftColors.Row3Mint,
    ),
)

/** How to play: three large step cards with illustrations. Back returns to wherever it was opened from. */
@Composable
fun HowToPlayScreen(onStart: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    val start = remember { FocusRequester() }
    LaunchedEffect(Unit) { start.requestFocus() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(HowToTags.SCREEN)
            .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Text("How to play", style = ShiftType.Heading, modifier = Modifier.semantics { heading() })
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max), // equal-height cards, like the prototype
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            HowToSteps.forEachIndexed { index, (title, text, color) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(color, ShiftShapes.CardLarge)
                        .padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Well {
                        when (index) {
                            0 -> PickIllustration()
                            1 -> OkIllustration()
                            else -> StarRow(filled = 3)
                        }
                    }
                    Text(title, style = ShiftType.HeadingSmall.copy(color = ShiftColors.OnColor))
                    Text(text, style = ShiftType.Body.copy(color = ShiftColors.OnColor))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PillButton(
                label = "Start playing",
                icon = ShiftIcon.Play,
                onClick = onStart,
                focusRequester = start,
                onDirection = { true },
                modifier = Modifier.width(200.dp).testTag(HowToTags.START),
            )
            Text(
                "BACK pauses during a game · Undo and Restart are always there",
                style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
            )
        }
    }
}

/** The dark well each illustration sits in. Purely decorative: the card text says everything. */
@Composable
private fun Well(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(ShiftDimens.HowToWellHeight)
            .background(ShiftColors.Background, ShiftShapes.CardSmall)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun IllustrationTile(value: Int, ringed: Boolean = false) {
    val size = ShiftDimens.HowToTile
    Box(
        modifier = Modifier
            .size(size)
            .drawBehind {
                if (ringed) {
                    drawOutsideRing(
                        cornerRadius = ShiftShapes.tileRadius(size),
                        gap = 2.5.dp,
                        width = 2.dp,
                        color = ShiftColors.Focus,
                        gapColor = ShiftColors.Background,
                    )
                }
            }
            .background(ShiftColors.tileColor(value), ShiftShapes.tile(size)),
        contentAlignment = Alignment.Center,
    ) {
        Text("$value", style = ShiftType.tileNumber(size).copy(color = ShiftColors.OnColor))
    }
}

/** Three tiles with the ring on the middle one. */
@Composable
private fun PickIllustration() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IllustrationTile(5)
        IllustrationTile(6, ringed = true)
        IllustrationTile(7)
    }
}

/** 1 2 _ 3 with the ring on the tile beside the gap, and an arrow pointing into it. */
@Composable
private fun OkIllustration() {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        IllustrationTile(1)
        IllustrationTile(2)
        Box(
            Modifier.size(ShiftDimens.HowToTile).background(ShiftColors.EmptyWell, ShiftShapes.tile(ShiftDimens.HowToTile)),
            contentAlignment = Alignment.Center,
        ) {
            Text("◀", style = ShiftType.CaptionSmall.copy(color = ShiftColors.Focus))
        }
        IllustrationTile(3, ringed = true)
    }
}
