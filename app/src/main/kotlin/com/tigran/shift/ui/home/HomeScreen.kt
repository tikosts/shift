package com.tigran.shift.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tigran.shift.ui.bonus.GOLD_FILLED
import com.tigran.shift.domain.BonusConfig
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.tv.material3.Text
import com.tigran.shift.domain.DailyChallenge
import com.tigran.shift.domain.DailyRecord
import com.tigran.shift.domain.LevelCatalog
import com.tigran.shift.domain.PlayerProgress
import com.tigran.shift.domain.formatElapsed
import com.tigran.shift.model.Direction
import com.tigran.shift.model.GameMode
import com.tigran.shift.model.Tier
import com.tigran.shift.ui.board.ShiftBoard
import com.tigran.shift.ui.components.FocusCard
import com.tigran.shift.ui.components.HintRow
import com.tigran.shift.ui.components.ShiftLogo
import com.tigran.shift.ui.components.rememberExitGuard
import com.tigran.shift.ui.components.ToastPill
import com.tigran.shift.ui.game.displayName
import com.tigran.shift.ui.game.moveCountText
import com.tigran.shift.ui.game.starGlyphs
import com.tigran.shift.ui.theme.ShiftColors
import com.tigran.shift.ui.theme.ShiftDimens
import com.tigran.shift.ui.theme.ShiftShapes
import com.tigran.shift.ui.theme.ShiftType
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object HomeTags {
    const val SCREEN = "home-screen"
    const val PRIMARY = "home-primary"
    const val LEVELS = "home-levels"
    const val PROGRESS = "home-progress"
    const val SETTINGS = "home-settings"
    const val DAILY = "home-daily"
    const val GOLD_CHIP = "home-gold-chip"
    const val TOAST = "home-toast"
}

/** The unfinished game (campaign level or Daily) that the primary card offers to continue. */
data class ContinueInfo(val mode: GameMode, val moves: Int, val elapsedMillis: Long)

/** Which hub item has focus; restored when the player comes back to Home. */
enum class HomeFocus { Primary, Levels, Progress, Settings, Daily }

/** What the primary hub card does (the design spec §4.3). */
sealed interface PrimaryAction {
    data class Continue(val info: ContinueInfo) : PrimaryAction
    data class PlayNext(val level: Int, val firstTime: Boolean) : PrimaryAction
    data object ReplayLevels : PrimaryAction
}

fun primaryAction(progress: PlayerProgress, saved: ContinueInfo?): PrimaryAction = when {
    saved != null -> PrimaryAction.Continue(saved)
    progress.campaignComplete -> PrimaryAction.ReplayLevels
    else -> PrimaryAction.PlayNext(progress.nextUnsolved() ?: 1, firstTime = progress.solvedCount == 0)
}

fun primaryTitle(action: PrimaryAction): String = when (action) {
    is PrimaryAction.Continue -> "Continue"
    is PrimaryAction.PlayNext -> if (action.firstTime) "Start game" else "Play next level"
    PrimaryAction.ReplayLevels -> "Replay levels"
}

fun primarySubtitle(action: PrimaryAction, progress: PlayerProgress): String = when (action) {
    is PrimaryAction.Continue ->
        "${action.info.mode.displayName()} · ${moveCountText(action.info.moves)} · ${formatElapsed(action.info.elapsedMillis)}"
    is PrimaryAction.PlayNext ->
        "Level ${action.level} · ${Tier.of(action.level).label}"
    PrimaryAction.ReplayLevels -> "All ${LevelCatalog.LEVEL_COUNT} solved · ${progress.totalStars} stars"
}

/**
 * The home hub: Daily hero on the left, four cards on the right. Back asks twice before leaving the app
 * (a toast first). Focus is explicit: Left/Right switch columns, Up/Down move within the card column.
 */
@Composable
fun HomeScreen(
    progress: PlayerProgress,
    saved: ContinueInfo?,
    today: LocalDate,
    initialFocus: HomeFocus,
    onFocusChange: (HomeFocus) -> Unit,
    onPrimary: (PrimaryAction) -> Unit,
    onLevels: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
    onDaily: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    /** False while a dialog is over the screen; focus returns to the last card when it becomes true again. */
    active: Boolean = true,
) {
    val action = primaryAction(progress, saved)
    val requesters = remember { HomeFocus.entries.associateWith { FocusRequester() } }
    var lastCard by remember { mutableStateOf(if (initialFocus == HomeFocus.Daily) HomeFocus.Primary else initialFocus) }
    fun focus(target: HomeFocus) = requesters.getValue(target).requestFocus()
    var focusedNow by remember { mutableStateOf(initialFocus) }
    LaunchedEffect(active) { if (active) focus(focusedNow) }

    val exitArmed = rememberExitGuard(enabled = active, onExit = onExit)

    val column = listOf(HomeFocus.Primary, HomeFocus.Levels, HomeFocus.Progress, HomeFocus.Settings)
    fun cardDirections(self: HomeFocus): (Direction) -> Boolean = { direction ->
        val index = column.indexOf(self)
        when (direction) {
            Direction.Up -> column.getOrNull(index - 1)?.let(::focus)
            Direction.Down -> column.getOrNull(index + 1)?.let(::focus)
            Direction.Left -> focus(HomeFocus.Daily)
            Direction.Right -> Unit
        }
        true
    }

    Box(
        modifier
            .fillMaxSize()
            // When focus first arrives (e.g. once the window is focused) it enters at the remembered card,
            // not at whatever happens to be composed first.
            .focusProperties { onEnter = { requesters.getValue(focusedNow).requestFocus() } }
            .focusGroup()
            .testTag(HomeTags.SCREEN),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
            verticalArrangement = Arrangement.spacedBy(ShiftDimens.HubGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShiftLogo(textSize = ShiftType.LogoSmall.fontSize)
                Box(Modifier.weight(1f))
                Chip("★ ${progress.totalStars} / ${LevelCatalog.LEVEL_COUNT * 3}")
                GoldChip(progress.goldStarTotal)
                Chip(
                    if (progress.campaignComplete) "Campaign complete"
                    else "${progress.solvedCount} of ${LevelCatalog.LEVEL_COUNT} levels",
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(ShiftDimens.HubGap),
            ) {
                DailyHero(
                    today = today,
                    progress = progress,
                    inProgress = saved?.mode == GameMode.Daily(today),
                    requester = requesters.getValue(HomeFocus.Daily),
                    onFocusChange = { if (it) { focusedNow = HomeFocus.Daily; onFocusChange(HomeFocus.Daily) } },
                    onClick = onDaily,
                    onRight = { focus(lastCard) },
                    modifier = Modifier.weight(1.3f).fillMaxHeight(),
                )
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(ShiftDimens.CardGap),
                ) {
                    HubCard(
                        modifier = Modifier.weight(1f),
                        title = primaryTitle(action),
                        subtitle = primarySubtitle(action, progress),
                        glyph = "▶",
                        iconColor = ShiftColors.Focus,
                        primary = true,
                        tag = HomeTags.PRIMARY,
                        requester = requesters.getValue(HomeFocus.Primary),
                        onFocus = { lastCard = HomeFocus.Primary; focusedNow = HomeFocus.Primary; onFocusChange(HomeFocus.Primary) },
                        onDirection = cardDirections(HomeFocus.Primary),
                        onClick = { onPrimary(action) },
                    )
                    HubCard(
                        modifier = Modifier.weight(1f),
                        title = "Levels",
                        subtitle = "${progress.solvedCount} of ${LevelCatalog.LEVEL_COUNT} solved",
                        glyph = "${LevelCatalog.LEVEL_COUNT}",
                        iconColor = ShiftColors.Row3Mint,
                        tag = HomeTags.LEVELS,
                        requester = requesters.getValue(HomeFocus.Levels),
                        onFocus = { lastCard = HomeFocus.Levels; focusedNow = HomeFocus.Levels; onFocusChange(HomeFocus.Levels) },
                        onDirection = cardDirections(HomeFocus.Levels),
                        onClick = onLevels,
                    )
                    HubCard(
                        modifier = Modifier.weight(1f),
                        title = "Progress",
                        subtitle = "${progress.totalStars} stars · ${progress.threeStarCount} three-star levels",
                        glyph = "★",
                        iconColor = ShiftColors.Row2Sun,
                        tag = HomeTags.PROGRESS,
                        requester = requesters.getValue(HomeFocus.Progress),
                        onFocus = { lastCard = HomeFocus.Progress; focusedNow = HomeFocus.Progress; onFocusChange(HomeFocus.Progress) },
                        onDirection = cardDirections(HomeFocus.Progress),
                        onClick = onProgress,
                    )
                    HubCard(
                        modifier = Modifier.weight(1f),
                        title = "Settings",
                        subtitle = "Sound, motion, reset",
                        glyph = "⚙",
                        iconColor = ShiftColors.Raised,
                        glyphColor = ShiftColors.OnBackground,
                        tag = HomeTags.SETTINGS,
                        requester = requesters.getValue(HomeFocus.Settings),
                        onFocus = { lastCard = HomeFocus.Settings; focusedNow = HomeFocus.Settings; onFocusChange(HomeFocus.Settings) },
                        onDirection = cardDirections(HomeFocus.Settings),
                        onClick = onSettings,
                    )
                }
            }
            HintRow(listOf("◀ ▲ ▼ ▶" to "Move", "OK" to "Select", "BACK" to "Exit"))
        }
        if (exitArmed) ToastPill("Press BACK again to exit SHIFT", Modifier.testTag(HomeTags.TOAST))
    }
}

@Composable
private fun Chip(text: String) {
    Text(
        text,
        style = ShiftType.Caption.copy(color = ShiftColors.OnBackground),
        modifier = Modifier
            .background(ShiftColors.Raised, ShiftShapes.Pill)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** "✦ n / 15": the gold-star total, the glyph in gold (the v1.2 spec §3.7). Read aloud as a sentence. */
@Composable
private fun GoldChip(total: Int) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = ShiftColors.Gold)) { append(GOLD_FILLED) }
            append(" $total / ${BonusConfig.MAX_GOLD_STARS}")
        },
        style = ShiftType.Caption.copy(color = ShiftColors.OnBackground),
        modifier = Modifier
            .testTag(HomeTags.GOLD_CHIP)
            .semantics { contentDescription = "$total of ${BonusConfig.MAX_GOLD_STARS} gold stars" }
            .background(ShiftColors.Raised, ShiftShapes.Pill)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun HubCard(
    title: String,
    subtitle: String,
    glyph: String,
    iconColor: Color,
    tag: String,
    requester: FocusRequester,
    onFocus: () -> Unit,
    onDirection: (Direction) -> Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    glyphColor: Color = ShiftColors.OnColor,
) {
    FocusCard(
        onClick = onClick,
        cornerRadius = 16.dp,
        focusRequester = requester,
        onFocusChange = { if (it) onFocus() },
        onDirection = onDirection,
        modifier = modifier.fillMaxWidth().testTag(tag),
    ) {
        val fill = if (primary) ShiftColors.Campaign else ShiftColors.Surface
        val text = if (primary) ShiftColors.OnColor else ShiftColors.OnBackground
        val sub = if (primary) ShiftColors.OnColor else ShiftColors.OnBackgroundMuted
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(fill, ShiftShapes.CardSmall)
                .padding(horizontal = ShiftDimens.HubCardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(ShiftDimens.IconTile).background(iconColor, ShiftShapes.IconTile),
                contentAlignment = Alignment.Center,
            ) {
                Text(glyph, style = ShiftType.CardTitleSmall.copy(color = glyphColor))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = ShiftType.CardTitle.copy(color = text))
                Text(subtitle, style = ShiftType.BodySmall.copy(color = sub))
            }
            Text("›", style = ShiftType.CardTitle.copy(color = text))
        }
    }
}

@Composable
private fun DailyHero(
    today: LocalDate,
    progress: PlayerProgress,
    inProgress: Boolean,
    requester: FocusRequester,
    onFocusChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onRight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = remember(today) { DailyChallenge.forDate(today) }
    FocusCard(
        onClick = onClick,
        cornerRadius = 22.dp,
        focusRequester = requester,
        onFocusChange = onFocusChange,
        onDirection = { direction ->
            if (direction == Direction.Right) onRight()
            true
        },
        modifier = modifier.testTag(HomeTags.DAILY),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(ShiftColors.Daily, ShiftShapes.Hero)
                .padding(
                    horizontal = ShiftDimens.DailyHeroPaddingHorizontal,
                    vertical = ShiftDimens.DailyHeroPaddingVertical,
                ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Daily Challenge", style = ShiftType.ButtonSmall.copy(color = ShiftColors.OnColor))
                Text(
                    "Daily #${DailyChallenge.number(today)}",
                    style = ShiftType.DisplaySmall.copy(color = ShiftColors.OnColor),
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    dateLine(today),
                    style = ShiftType.Body.copy(color = ShiftColors.OnColor),
                )
                if (spec != null) WeekRow(today, progress)
                Text(
                    dailyCallToAction(spec != null, progress.daily(today), inProgress),
                    style = ShiftType.ButtonSmall.copy(color = ShiftColors.Focus),
                    modifier = Modifier
                        .background(ShiftColors.OnColor, ShiftShapes.Pill)
                        .padding(horizontal = 17.dp, vertical = 8.dp),
                )
            }
            if (spec != null) {
                ShiftBoard(
                    board = spec.board,
                    tint = ShiftColors.OnColor,
                    wellTint = ShiftColors.Daily,
                    tileSize = ShiftDimens.DailyHeroBoardTile,
                    gap = 4.5.dp,
                    numberStyle = ShiftType.tileNumber(ShiftDimens.DailyHeroBoardTile),
                    cornerScale = ShiftShapes.SmallBoardCornerScale,
                    showMovable = false,
                )
            }
        }
    }
}

/** The hero's button text. */
fun dailyCallToAction(available: Boolean, official: DailyRecord?, inProgress: Boolean): String = when {
    !available -> "Not ready"
    official != null -> "Solved · ${starGlyphs(official.stars)} · replay"
    inProgress -> "Continue today's puzzle"
    else -> "Play today's puzzle"
}

/** Seven circles for the current week (Sunday first): solved days are filled, today has a ring. */
@Composable
private fun WeekRow(today: LocalDate, progress: PlayerProgress) {
    val sunday = today.minusDays((today.dayOfWeek.value % 7).toLong())
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        (0..6).forEach { offset ->
            val day = sunday.plusDays(offset.toLong())
            val solved = progress.daily(day) != null
            val isToday = day == today
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    Modifier
                        .size(22.dp)
                        .background(if (solved) ShiftColors.OnColor else Color.Transparent, CircleShape)
                        .border(if (isToday || !solved) 2.dp else 0.dp, ShiftColors.OnColor.copy(alpha = if (isToday) 1f else 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (solved) Text("✓", style = ShiftType.Caption.copy(color = ShiftColors.Daily))
                }
                Text("SMTWTFS"[offset].toString(), style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnColor))
            }
        }
    }
}

private val DateLine = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)

fun dateLine(date: LocalDate): String = "${date.format(DateLine)} · Normal"
