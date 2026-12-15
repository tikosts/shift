package com.shiftpuzzle.tv.ui.levels

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.domain.LevelsPath
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.formatElapsed
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.ui.board.drawOutsideRing
import com.shiftpuzzle.tv.ui.components.FocusCard
import com.shiftpuzzle.tv.ui.components.HintRow
import com.shiftpuzzle.tv.ui.components.ToastPill
import com.shiftpuzzle.tv.ui.game.moveCountText
import com.shiftpuzzle.tv.ui.game.starGlyphs
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.LocalScreenColors
import com.shiftpuzzle.tv.ui.theme.TierScreen
import com.shiftpuzzle.tv.ui.theme.tierColor
import kotlinx.coroutines.delay

object LevelsTags {
    const val SCREEN = "levels-screen"
    const val PATH = "levels-path"
    const val DETAIL = "levels-detail"
    const val TOAST = "levels-toast"
    fun node(level: Int) = "level-node-$level"
}

/** The status line of the detail card under the path (the design spec §4.4). */
fun levelStatusText(level: Int, progress: PlayerProgress, threeStarLimit: Int): String {
    val record = progress.record(level)
    return when {
        !progress.isUnlocked(level) -> "Locked · solve Level ${level - 1} to open it"
        record != null ->
            "${starGlyphs(record.bestStars)} · best ${moveCountText(record.bestMoves)} · " +
                "best time ${formatElapsed(record.bestTimeMillis)} · three stars at $threeStarLimit moves"
        else -> "Not solved yet · three stars at $threeStarLimit moves or fewer"
    }
}

/** The label under a node: earned stars, "Next" for the open unsolved level, "Locked" otherwise. */
fun levelNodeLabel(level: Int, progress: PlayerProgress): String {
    val record = progress.record(level)
    return when {
        record != null -> "★".repeat(record.bestStars) + "☆".repeat(3 - record.bestStars)
        progress.isUnlocked(level) -> "Next"
        else -> "Locked"
    }
}

fun lockedToast(level: Int) = "Solve Level ${level - 1} to unlock Level $level"

/**
 * The Levels path: ten levels per page on a dotted line. The whole path is one focus target (like the
 * board), so ◀ ▶ walk one level at a time across pages and ▲ ▼ jump a tier. OK plays an open level or
 * explains why a locked one can't be played.
 */
@Composable
fun LevelsScreen(
    progress: PlayerProgress,
    initialLevel: Int,
    onFocusLevel: (Int) -> Unit,
    onPlay: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** False while a dialog is over the screen; focus returns to the path when it becomes true again. */
    active: Boolean = true,
) {
    BackHandler(enabled = active, onBack = onBack)
    var level by remember { mutableIntStateOf(initialLevel.coerceIn(1, LevelCatalog.LEVEL_COUNT)) }
    var toast by remember { mutableStateOf<String?>(null) }
    val requester = remember { FocusRequester() }
    LaunchedEffect(active) { if (active) requester.requestFocus() }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(TOAST_MS)
            toast = null
        }
    }

    val page = LevelsPath.page(level)
    val spec = LevelCatalog.level(level)!!
    // The screen wears the theme of the focused level's tier and crossfades when focus crosses into another tier.
    TierScreen(level, modifier.testTag(LevelsTags.SCREEN)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(progress, page)
            ChapterBanners(progress, page)
            // The path is a single focus target.
            FocusCard(
                onClick = {
                    if (progress.isUnlocked(level)) onPlay(level) else toast = lockedToast(level)
                },
                cornerRadius = 0.dp,
                showRing = false,
                focusRequester = requester,
                onDirection = { direction ->
                    val next = LevelsPath.move(level, direction)
                    if (next != level) {
                        level = next
                        onFocusLevel(next)
                    }
                    true
                },
                modifier = Modifier.weight(1f).fillMaxWidth().testTag(LevelsTags.PATH),
            ) { pathFocused ->
                Path(progress, page, level, pathFocused)
            }
            Detail(level, spec.tier, progress, LevelCatalog.level(level)!!.let { progress.threeStarLimit(it.initialDistance) })
            HintRow(listOf("◀ ▶" to "Walk the path", "▲ ▼" to "Jump chapter", "OK" to "Play", "BACK" to "Home"))
        }
        toast?.let { ToastPill(it, Modifier.testTag(LevelsTags.TOAST)) }
    }
}

private const val TOAST_MS = 2_200L

private fun PlayerProgress.threeStarLimit(initialDistance: Int) =
    com.shiftpuzzle.tv.domain.StarRules.Default.maxMovesForThreeStars(initialDistance)

@Composable
private fun Header(progress: PlayerProgress, page: Int) {
    val visible = LevelsPath.tiersOnPage(page)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Levels", style = ShiftType.Heading, modifier = Modifier.semantics { heading() })
        Text(
            "${progress.solvedCount} of ${LevelCatalog.LEVEL_COUNT} solved · ★ ${progress.totalStars} / ${LevelCatalog.LEVEL_COUNT * 3}",
            style = ShiftType.Body.copy(color = ShiftColors.OnBackgroundMuted),
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Box(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Tier.entries.forEach { tier ->
                val on = tier in visible
                Text(
                    tier.label,
                    style = ShiftType.Caption.copy(color = if (on) ShiftColors.OnColor else ShiftColors.OnBackgroundMuted),
                    modifier = Modifier
                        .background(if (on) tierColor(tier) else LocalScreenColors.current.raised, ShiftShapes.Pill)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun ChapterBanners(progress: PlayerProgress, page: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        LevelsPath.tiersOnPage(page).forEach { tier ->
            val active = LevelsPath.isActive(progress, tier)
            val size = tier.levels.last - tier.levels.first + 1
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(if (active) tierColor(tier) else LocalScreenColors.current.surface, ShiftShapes.CardSmall)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                val ink = if (active) ShiftColors.OnColor else ShiftColors.OnBackgroundMuted
                Text("Chapter ${tier.ordinal + 1}", style = ShiftType.Caption.copy(color = ink))
                Text(
                    "${tier.label} · ${tier.levels.first}–${tier.levels.last}",
                    style = ShiftType.DialogTitle.copy(color = ink),
                )
                Text(
                    if (active) {
                        "${progress.solvedIn(tier)} of $size solved · ${progress.starsIn(tier)} / ${size * 3} stars"
                    } else {
                        "Locked"
                    },
                    style = ShiftType.CaptionSmall.copy(color = ink),
                )
            }
        }
    }
}

@Composable
private fun Path(progress: PlayerProgress, page: Int, focusedLevel: Int, pathFocused: Boolean) {
    val levels = LevelsPath.pageLevels(page).toList()
    val line = ShiftColors.EmptyHairline
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val y = size.height / 2f
                drawLine(
                    color = line,
                    start = Offset(15.dp.toPx(), y),
                    end = Offset(size.width - 15.dp.toPx(), y),
                    strokeWidth = ShiftDimens.PathLine.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, ShiftDimens.PathLine.toPx() * 2.2f)),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            },
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            levels.forEachIndexed { index, number ->
                Node(
                    level = number,
                    progress = progress,
                    focused = pathFocused && number == focusedLevel,
                    selectedWhenBlurred = number == focusedLevel,
                    zigzagUp = index % 2 == 0,
                )
            }
        }
    }
}

@Composable
private fun Node(level: Int, progress: PlayerProgress, focused: Boolean, selectedWhenBlurred: Boolean, zigzagUp: Boolean) {
    val unlocked = progress.isUnlocked(level)
    val record = progress.record(level)
    val tier = Tier.of(level)
    val screen = LocalScreenColors.current
    val offset = if (zigzagUp) -ShiftDimens.LevelNodeZigzag else ShiftDimens.LevelNodeZigzag
    Column(
        modifier = Modifier
            .offset(y = offset)
            .testTag(LevelsTags.node(level))
            .graphicsLayer {
                val s = if (focused) ShiftDimens.NODE_FOCUS_SCALE else 1f
                scaleX = s
                scaleY = s
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ShiftDimens.LevelNodeLabelGap),
    ) {
        Box(
            modifier = Modifier
                .size(ShiftDimens.LevelNode)
                .drawBehind {
                    if (focused) {
                        drawOutsideRing(
                            cornerRadius = 15.dp,
                            gap = ShiftDimens.NodeRingGap,
                            width = ShiftDimens.NodeRingWidth,
                            color = ShiftColors.Focus,
                            gapColor = screen.background,
                        )
                    }
                }
                .background(if (unlocked) tierColor(tier) else LocalScreenColors.current.surface, ShiftShapes.LevelNode),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$level",
                style = ShiftType.StatValueSmall.copy(color = if (unlocked) ShiftColors.OnColor else ShiftColors.Muted),
            )
        }
        val label = levelNodeLabel(level, progress)
        Text(
            label,
            style = ShiftType.Caption.copy(
                color = when {
                    record != null -> ShiftColors.Star
                    unlocked -> ShiftColors.OnBackground
                    else -> ShiftColors.Muted
                },
            ),
        )
    }
}

@Composable
private fun Detail(level: Int, tier: Tier, progress: PlayerProgress, threeStarLimit: Int) {
    val unlocked = progress.isUnlocked(level)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(LevelsTags.DETAIL)
            .background(LocalScreenColors.current.surface, ShiftShapes.Card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(ShiftDimens.LevelDetailSquare)
                .background(if (unlocked) tierColor(tier) else LocalScreenColors.current.raised, ShiftShapes.IconTile),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$level",
                style = ShiftType.CardTitle.copy(color = if (unlocked) ShiftColors.OnColor else ShiftColors.OnBackgroundMuted),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Level $level · ${tier.label}", style = ShiftType.CardTitleSmall)
            Text(
                levelStatusText(level, progress, threeStarLimit),
                style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
            )
        }
        Text(
            if (unlocked) "OK · Play" else "Locked",
            style = ShiftType.ButtonSmall.copy(color = if (unlocked) ShiftColors.OnColor else ShiftColors.OnBackgroundMuted),
            modifier = Modifier
                .background(if (unlocked) ShiftColors.Focus else LocalScreenColors.current.raised, ShiftShapes.Pill)
                .padding(horizontal = 17.dp, vertical = 8.dp),
        )
    }
}
