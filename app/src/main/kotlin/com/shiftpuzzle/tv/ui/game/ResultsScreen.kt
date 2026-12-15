package com.shiftpuzzle.tv.ui.game

import com.shiftpuzzle.tv.ui.audio.LocalSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SoundCue

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.DailyResult
import com.shiftpuzzle.tv.domain.LevelResult
import com.shiftpuzzle.tv.domain.formatElapsed
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.ui.board.ShiftBoard
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.PillStyle
import com.shiftpuzzle.tv.ui.components.ShiftIcon
import com.shiftpuzzle.tv.ui.components.StarRow
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.tierColor
import com.shiftpuzzle.tv.ui.components.PipStyle
import com.shiftpuzzle.tv.ui.components.DifficultyPips
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.ui.bonus.bonusResultTitle
import com.shiftpuzzle.tv.ui.bonus.bonusBadges
import com.shiftpuzzle.tv.ui.bonus.GOLD_FILLED
import com.shiftpuzzle.tv.ui.bonus.bonusAdvice
import com.shiftpuzzle.tv.domain.BonusResult
import com.shiftpuzzle.tv.domain.BonusConfig

object ResultsTags {
    const val SCREEN = "results-screen"
    const val TITLE = "results-title"
    const val NEXT = "results-next"
    const val BONUS = "results-bonus"
    const val REPLAY = "results-replay"
    const val LEVELS = "results-levels"
    const val HOME = "results-home"
    const val BADGES = "results-badges"
    const val ADVICE = "results-advice"
}

/** The "★ → ★★★" style star glyphs used in badges and the best-record line. */
fun starGlyphs(count: Int): String = "★".repeat(count)

/** The record badges at the top of the Results screen (the design spec §4.8). Never negative in tone. */
fun resultBadges(result: LevelResult): List<String> = buildList {
    val previous = result.previous
    if (result.firstClear) add("First clear")
    result.unlockedBonus?.let { add("$GOLD_FILLED Gold bonus $it unlocked") }
    if (previous != null && result.improvedStars) {
        add("Improved ${starGlyphs(previous.bestStars)} → ${starGlyphs(result.stars)}")
    }
    if (result.newBestMoves) add("New best · ${moveCountText(result.moves)}")
    if (result.newBestTime) add("New best time · ${formatElapsed(result.timeMillis)}")
    if (!result.firstClear && !result.anyNewRecord) {
        add(
            "No new record · best stays ${moveCountText(result.current.bestMoves)}, " +
                formatElapsed(result.current.bestTimeMillis),
        )
    }
}

/** The advice line under the cards: how to reach the next rating. */
fun resultAdvice(result: LevelResult): String = adviceFor(result.stars, result.threeStarLimit, result.twoStarLimit)

fun adviceFor(stars: Int, threeStarLimit: Int, twoStarLimit: Int): String = when (stars) {
    3 -> "Excellent efficiency."
    1 -> "Three stars needs ${moveCountText(threeStarLimit)} or fewer; " +
        "two stars needs $twoStarLimit. Replay to try again."
    else -> "Three stars needs ${moveCountText(threeStarLimit)} or fewer. Replay to try again."
}

fun resultTitle(result: LevelResult): String =
    if (result.isFinalLevel) "Final level solved" else "Level ${result.level} solved"

/** Badges for a Daily result: the official one, or a practice replay that leaves the official result alone. */
fun dailyBadges(result: DailyResult): List<String> =
    if (result.practice) {
        listOf(
            "Practice · official result stays ${starGlyphs(result.official.stars)} " +
                "${moveCountText(result.official.moves)}, ${formatElapsed(result.official.timeMillis)}",
        )
    } else {
        listOf("Official result", "Saved for today")
    }

fun dailyTitle(result: DailyResult): String = "Daily #${result.number} solved"

/** Everything the shared results layout shows. */
data class ResultsView(
    val screen: Color,
    val badges: List<String>,
    val title: String,
    val stars: Int,
    val moves: String,
    val movesNote: String,
    val time: String,
    val timeNote: String,
    val limit: String,
    val limitNote: String,
    val advice: String,
    /** The level's tier, for the difficulty line under the title; null for a Daily. */
    val tier: Tier? = null,
    /** Three cards (label, value, note); null shows the standard Moves, Time and "3 stars at" cards. */
    val cards: List<Triple<String, String, String>>? = null,
    /** Fill of an earned star: sun by default, ink on gold. */
    val earnedStar: Color = ShiftColors.Star,
)

/**
 * The Results screen for a campaign level: full tier colour, record badges, stars, three cards, advice and
 * actions, with the solved board on the right. Back goes to the Levels path.
 */
@Composable
fun ResultsScreen(
    result: LevelResult,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onLevels: () -> Unit,
    modifier: Modifier = Modifier,
    onCampaignComplete: () -> Unit = {},
    /** Starts the gold bonus this clear unlocked. */
    onPlayBonus: (Int) -> Unit = {},
) {
    BackHandler(onBack = onLevels)
    val sound = LocalSoundPlayer.current
    LaunchedEffect(Unit) { if (result.stars == 3) sound.play(SoundCue.ThreeStars) }
    val previous = result.previous
    val view = ResultsView(
        screen = tierColor(result.tier),
        badges = resultBadges(result),
        title = resultTitle(result),
        stars = result.stars,
        moves = result.moves.toString(),
        movesNote = if (result.newBestMoves && previous != null) "was ${previous.bestMoves}" else "best ${result.current.bestMoves}",
        time = formatElapsed(result.timeMillis),
        timeNote = if (result.newBestTime && previous != null) "was ${formatElapsed(previous.bestTimeMillis)}" else "not scored",
        limit = "≤ ${result.threeStarLimit}",
        limitNote = "minimum ${result.initialDistance}",
        advice = resultAdvice(result),
        tier = result.tier,
    )
    val bonus = remember { FocusRequester() }
    val next = remember { FocusRequester() }
    val replay = remember { FocusRequester() }
    val levels = remember { FocusRequester() }
    // The forward button is Next level, or on the first clear of level 50 the way to the Campaign complete screen.
    val finishesCampaign = result.isFinalLevel && result.campaignCompleted
    val hasNext = !result.isFinalLevel || finishesCampaign
    // The unlock moment (the v1.2 spec §3.2): "Play gold bonus" comes first and holds the focus.
    val unlockedBonus = result.unlockedBonus
    LaunchedEffect(Unit) { (if (unlockedBonus != null) bonus else if (hasNext) next else replay).requestFocus() }
    // Buttons left to right; Left/Right move along this row and stop at its ends.
    val order = buildList {
        if (unlockedBonus != null) add(bonus)
        if (hasNext) add(next)
        add(replay)
        add(levels)
    }
    fun step(from: FocusRequester, direction: Direction): Boolean {
        val target = when (direction) {
            Direction.Left -> order.getOrNull(order.indexOf(from) - 1)
            Direction.Right -> order.getOrNull(order.indexOf(from) + 1)
            else -> null
        }
        target?.requestFocus()
        return true
    }
    ResultsFrame(view, modifier) { style ->
        if (unlockedBonus != null) {
            PillButton(
                label = "Play gold bonus",
                icon = ShiftIcon.Play,
                onClick = { onPlayBonus(unlockedBonus) },
                style = style,
                focusRequester = bonus,
                onDirection = { step(bonus, it) },
                modifier = Modifier.testTag(ResultsTags.BONUS),
            )
        }
        if (hasNext) {
            PillButton(
                label = if (finishesCampaign) "Continue" else "Next level",
                icon = ShiftIcon.Play,
                onClick = if (finishesCampaign) onCampaignComplete else onNextLevel,
                style = style,
                focusRequester = next,
                onDirection = { step(next, it) },
                modifier = Modifier.testTag(ResultsTags.NEXT),
            )
        }
        PillButton(
            label = "Replay",
            icon = ShiftIcon.Restart,
            onClick = onReplay,
            style = style,
            focusRequester = replay,
            onDirection = { step(replay, it) },
            modifier = Modifier.testTag(ResultsTags.REPLAY),
        )
        PillButton(
            label = "Levels",
            icon = ShiftIcon.Home,
            onClick = onLevels,
            style = style,
            focusRequester = levels,
            onDirection = { step(levels, it) },
            modifier = Modifier.testTag(ResultsTags.LEVELS),
        )
    }
}

/** The Results screen for a Daily: tangerine, Home and Replay (practice). Back goes to the Daily screen. */
@Composable
fun DailyResultsScreen(
    result: DailyResult,
    onHome: () -> Unit,
    onReplay: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val view = ResultsView(
        screen = ShiftColors.Daily,
        badges = dailyBadges(result),
        title = dailyTitle(result),
        stars = result.stars,
        moves = result.moves.toString(),
        movesNote = if (result.practice) "official ${result.official.moves}" else "official result",
        time = formatElapsed(result.timeMillis),
        timeNote = "not scored",
        limit = "≤ ${result.threeStarLimit}",
        limitNote = "minimum ${result.initialDistance}",
        advice = adviceFor(result.stars, result.threeStarLimit, result.twoStarLimit),
    )
    val home = remember { FocusRequester() }
    val replay = remember { FocusRequester() }
    LaunchedEffect(Unit) { home.requestFocus() }
    ResultsFrame(view, modifier) { style ->
        PillButton(
            label = "Home",
            icon = ShiftIcon.Home,
            onClick = onHome,
            style = style,
            focusRequester = home,
            onDirection = { direction ->
                if (direction == Direction.Right) replay.requestFocus()
                true
            },
            modifier = Modifier.testTag(ResultsTags.HOME),
        )
        PillButton(
            label = "Replay",
            icon = ShiftIcon.Restart,
            hint = "Practice",
            onClick = onReplay,
            style = style,
            focusRequester = replay,
            onDirection = { direction ->
                if (direction == Direction.Left) home.requestFocus()
                true
            },
            modifier = Modifier.testTag(ResultsTags.REPLAY),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultsFrame(
    view: ResultsView,
    modifier: Modifier = Modifier,
    buttons: @Composable RowScope.(PillStyle) -> Unit,
) {
    val screen = view.screen
    val style = remember(screen) { PillStyle.onColor(screen) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screen)
            .testTag(ResultsTags.SCREEN),
    ) {
        Confetti()
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 60.dp, end = ShiftDimens.SafeHorizontal, top = 34.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                FlowRow(
                    modifier = Modifier.testTag(ResultsTags.BADGES),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    view.badges.forEach { badge ->
                        Text(
                            badge,
                            style = ShiftType.Caption.copy(color = ShiftColors.OnBackground),
                            modifier = Modifier
                                .background(ShiftColors.OnColor, ShiftShapes.Pill)
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
                Text(
                    view.title,
                    style = ShiftType.HeadingLarge.copy(color = ShiftColors.OnColor),
                    modifier = Modifier.testTag(ResultsTags.TITLE).semantics { heading() },
                )
                view.tier?.let { DifficultyPips(it, PipStyle.Results) }
                StarRow(filled = view.stars, animate = true, earnedColor = view.earnedStar, modifier = Modifier.padding(vertical = 2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val cards = view.cards ?: listOf(
                        Triple("Moves", view.moves, view.movesNote),
                        Triple("Time", view.time, view.timeNote),
                        Triple("3 stars at", view.limit, view.limitNote),
                    )
                    cards.forEach { (label, value, note) -> ResultCard(label, value, note) }
                }
                Text(
                    view.advice,
                    style = ShiftType.BodySmall.copy(color = ShiftColors.OnColor),
                    modifier = Modifier.testTag(ResultsTags.ADVICE),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(top = 2.dp)) {
                    buttons(style)
                }
            }
            Box(Modifier.graphicsLayer { rotationZ = 3f }) {
                ShiftBoard(
                    board = Board.Solved,
                    tint = ShiftColors.OnColor,
                    wellTint = screen,
                    tileSize = ShiftDimens.ResultsBoardTile,
                    gap = 7.dp,
                    numberStyle = ShiftType.tileNumber(ShiftDimens.ResultsBoardTile),
                    cornerScale = ShiftShapes.SmallBoardCornerScale,
                    showMovable = false,
                    solved = true,
                )
            }
        }
    }
}

@Composable
private fun ResultCard(label: String, value: String, note: String) {
    Column(
        modifier = Modifier
            .width(ShiftDimens.ResultsCardWidth)
            .background(ShiftColors.OnBackground, ShiftShapes.CardSmall)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = ShiftType.Caption.copy(color = ShiftColors.CardMuted))
        Text(value, style = ShiftType.StatValueSmall.copy(color = ShiftColors.OnColor))
        Text(note, style = ShiftType.CaptionSmall.copy(color = ShiftColors.CardMuted))
    }
}

private data class Bit(val x: Float, val y: Float, val size: Dp, val color: Color, val rotation: Float)

/** Ten small tilted squares scattered over the screen, purely decorative. */
@Composable
private fun Confetti() {
    val bits = remember {
        listOf(
            Bit(0.62f, 0.08f, 17.dp, ShiftColors.Row1Coral, 12f),
            Bit(0.80f, 0.14f, 12.dp, ShiftColors.Row2Sun, -20f),
            Bit(0.92f, 0.62f, 15.dp, ShiftColors.Row3Mint, 30f),
            Bit(0.70f, 0.86f, 11.dp, ShiftColors.Row4Sky, 8f),
            Bit(0.55f, 0.70f, 9.dp, ShiftColors.Daily, -14f),
            Bit(0.96f, 0.30f, 9.dp, ShiftColors.OnBackground, 45f),
            Bit(0.48f, 0.06f, 11.dp, ShiftColors.Row4Sky, 22f),
            Bit(0.86f, 0.90f, 14.dp, ShiftColors.Row1Coral, -30f),
            Bit(0.03f, 0.92f, 11.dp, ShiftColors.Row2Sun, 18f),
            Bit(0.44f, 0.92f, 8.dp, ShiftColors.OnBackground, -8f),
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        bits.forEach { bit ->
            Box(
                Modifier
                    .offset(x = maxWidth * bit.x, y = maxHeight * bit.y)
                    .size(bit.size)
                    .graphicsLayer { rotationZ = bit.rotation }
                    .background(bit.color, ShiftShapes.Confetti),
            )
        }
    }
}

/**
 * The Bonus solved screen (the v1.2 spec §3.6): full gold, confetti, ink badges and stars, Time / Moves / Gold
 * stars cards. Next chapter starts the first level of the next tier and is hidden after bonus 5. Back returns to
 * the Levels path on the bonus node.
 */
@Composable
fun BonusResultsScreen(
    result: BonusResult,
    onNextChapter: () -> Unit,
    onReplay: () -> Unit,
    onLevels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onLevels)
    val sound = LocalSoundPlayer.current
    LaunchedEffect(Unit) { if (result.goldStars == 3) sound.play(SoundCue.ThreeStars) }
    val view = ResultsView(
        screen = ShiftColors.Gold,
        badges = bonusBadges(result),
        title = bonusResultTitle(result.number),
        stars = result.goldStars,
        moves = result.moves.toString(),
        movesNote = "not scored",
        time = formatElapsed(result.timeMillis),
        timeNote = "limit ${result.limitMillis / 1000} s",
        limit = "",
        limitNote = "",
        advice = bonusAdvice(result),
        cards = listOf(
            Triple("Time", formatElapsed(result.timeMillis), "limit ${result.limitMillis / 1000} s"),
            Triple("Moves", result.moves.toString(), "not scored"),
            Triple("Gold stars", result.goldStarTotal.toString(), "of ${BonusConfig.MAX_GOLD_STARS} total"),
        ),
        earnedStar = ShiftColors.OnColor,
    )
    val next = remember { FocusRequester() }
    val replay = remember { FocusRequester() }
    val levels = remember { FocusRequester() }
    val hasNext = result.hasNextChapter
    LaunchedEffect(Unit) { (if (hasNext) next else replay).requestFocus() }
    ResultsFrame(view, modifier) { style ->
        if (hasNext) {
            PillButton(
                label = "Next chapter",
                icon = ShiftIcon.Play,
                onClick = onNextChapter,
                style = style,
                focusRequester = next,
                onDirection = { direction ->
                    if (direction == Direction.Right) replay.requestFocus()
                    true
                },
                modifier = Modifier.testTag(ResultsTags.NEXT),
            )
        }
        PillButton(
            label = "Replay",
            icon = ShiftIcon.Restart,
            onClick = onReplay,
            style = style,
            focusRequester = replay,
            onDirection = { direction ->
                when (direction) {
                    Direction.Left -> if (hasNext) next.requestFocus()
                    Direction.Right -> levels.requestFocus()
                    else -> Unit
                }
                true
            },
            modifier = Modifier.testTag(ResultsTags.REPLAY),
        )
        PillButton(
            label = "Levels",
            icon = ShiftIcon.Home,
            onClick = onLevels,
            style = style,
            focusRequester = levels,
            onDirection = { direction ->
                if (direction == Direction.Left) replay.requestFocus()
                true
            },
            modifier = Modifier.testTag(ResultsTags.LEVELS),
        )
    }
}
