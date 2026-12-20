package com.tigran.shift.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.tigran.shift.domain.AppSettings
import com.tigran.shift.domain.PlayerProgress
import com.tigran.shift.model.Direction
import com.tigran.shift.ui.audio.NO_AUDIO_NOTE
import com.tigran.shift.ui.components.ConfirmDialog
import com.tigran.shift.ui.components.FocusCard
import com.tigran.shift.ui.components.HintRow
import com.tigran.shift.ui.components.InfoDialog
import com.tigran.shift.ui.components.ShiftLogo
import com.tigran.shift.ui.components.ToastPill
import com.tigran.shift.ui.theme.ShiftColors
import com.tigran.shift.ui.theme.ShiftDimens
import com.tigran.shift.ui.theme.ShiftShapes
import com.tigran.shift.ui.theme.ShiftType
import kotlinx.coroutines.delay

object SettingsTags {
    const val SCREEN = "settings-screen"
    const val TOAST = "settings-toast"
    const val NO_AUDIO = "settings-no-audio"
    fun card(item: SettingsItem) = "setting-${item.name}"
    fun value(item: SettingsItem) = "setting-value-${item.name}"
}

/** The six settings cards in reading order (two columns, three rows). */
enum class SettingsItem { SoundEffects, Music, Animations, ReducedMotion, HowToPlay, Reset }

fun settingTitle(item: SettingsItem) = when (item) {
    SettingsItem.SoundEffects -> "Sound effects"
    SettingsItem.Music -> "Background music"
    SettingsItem.Animations -> "Animations"
    SettingsItem.ReducedMotion -> "Reduced motion"
    SettingsItem.HowToPlay -> "How to play"
    SettingsItem.Reset -> "Reset progress"
}

fun settingSubtitle(item: SettingsItem, settings: AppSettings) = when (item) {
    SettingsItem.SoundEffects -> "Slides, taps, completion chime"
    SettingsItem.Music -> "Calm loop"
    SettingsItem.Animations -> "Slides, hops, confetti tiles"
    SettingsItem.ReducedMotion ->
        if (settings.animations) "Shorter moves, no wobble" else "Not needed while animations are off"
    SettingsItem.HowToPlay -> "Three quick steps"
    SettingsItem.Reset -> "Clears levels, stars and records"
}

/** The value pill text; a link shows "›". Always text, so state is never colour alone. */
fun settingValue(item: SettingsItem, settings: AppSettings): String = when (item) {
    SettingsItem.SoundEffects -> onOff(settings.soundEffects)
    SettingsItem.Music -> onOff(settings.music)
    SettingsItem.Animations -> onOff(settings.animations)
    SettingsItem.ReducedMotion -> onOff(settings.reducedMotion)
    SettingsItem.HowToPlay, SettingsItem.Reset -> "›"
}

private fun onOff(value: Boolean) = if (value) "On" else "Off"

/** The "Reset all progress?" body (the design spec §7), with what would be lost. */
fun resetBody(progress: PlayerProgress, hasUnfinishedGame: Boolean): String =
    "This clears ${progress.solvedCount} solved ${if (progress.solvedCount == 1) "level" else "levels"}, " +
        "${progress.totalStars} ${if (progress.totalStars == 1) "star" else "stars"} and all best records" +
        (if (progress.dailies.isNotEmpty()) ", including Daily results" else "") +
        (if (hasUnfinishedGame) ", and discards your unfinished game" else "") +
        ". Your settings are kept. This can't be undone."

private const val TOAST_MS = 2_200L

/**
 * Settings: a 2 × 3 grid of cards. D-pad moves between cards (no wrap), OK toggles or opens. Reset asks
 * first, with Cancel focused. Back returns Home.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    progress: PlayerProgress,
    hasUnfinishedGame: Boolean,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onHowToPlay: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialItem: SettingsItem = SettingsItem.SoundEffects,
    audioAvailable: Boolean = true,
) {
    var confirmReset by remember { mutableStateOf(false) }
    var resetDone by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    val dialogOpen = confirmReset || resetDone
    BackHandler(enabled = !dialogOpen, onBack = onBack)
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(TOAST_MS)
            toast = null
        }
    }
    val requesters = remember { SettingsItem.entries.associateWith { FocusRequester() } }
    var lastFocused by remember { mutableStateOf(initialItem) }
    LaunchedEffect(dialogOpen) { if (!dialogOpen) requesters.getValue(lastFocused).requestFocus() }

    fun neighbour(item: SettingsItem, direction: Direction): SettingsItem? {
        val index = item.ordinal
        val target = when (direction) {
            Direction.Up -> index - 2
            Direction.Down -> index + 2
            Direction.Left -> if (index % 2 == 1) index - 1 else -1
            Direction.Right -> if (index % 2 == 0) index + 1 else -1
        }
        return SettingsItem.entries.getOrNull(target)
    }

    fun activate(item: SettingsItem) {
        when (item) {
            SettingsItem.SoundEffects -> onChange { it.copy(soundEffects = !it.soundEffects) }
            SettingsItem.Music -> onChange { it.copy(music = !it.music) }
            SettingsItem.Animations -> onChange { it.copy(animations = !it.animations) }
            SettingsItem.ReducedMotion ->
                if (settings.animations) onChange { it.copy(reducedMotion = !it.reducedMotion) }
                else toast = "Reduced motion isn't needed while animations are off"
            SettingsItem.HowToPlay -> onHowToPlay()
            SettingsItem.Reset -> confirmReset = true
        }
    }

    Box(modifier.fillMaxSize().testTag(SettingsTags.SCREEN)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ShiftDimens.SafeHorizontal, vertical = ShiftDimens.SafeVertical),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Settings", style = ShiftType.Heading, modifier = Modifier.semantics { heading() })
                Text(
                    "Saved on this TV",
                    style = ShiftType.Body.copy(color = ShiftColors.OnBackgroundMuted),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            if (!audioAvailable) {
                Text(
                    NO_AUDIO_NOTE,
                    style = ShiftType.BodySmall.copy(color = ShiftColors.OnColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(SettingsTags.NO_AUDIO)
                        .background(ShiftColors.Row2Sun, ShiftShapes.CardSmall)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShiftDimens.CardGap)) {
                SettingsItem.entries.chunked(2).forEach { row ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(ShiftDimens.CardGap)) {
                        row.forEach { item ->
                            SettingCard(
                                item = item,
                                settings = settings,
                                requester = requesters.getValue(item),
                                onFocus = { lastFocused = item },
                                onDirection = { direction ->
                                    neighbour(item, direction)?.let { requesters.getValue(it).requestFocus() }
                                    true
                                },
                                onClick = { activate(item) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ShiftColors.Surface, ShiftShapes.CardSmall)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShiftLogo(textSize = ShiftType.LogoSmall.fontSize * 0.7f)
                Text(
                    "No accounts. No ads. Works offline.",
                    style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
                )
                Box(Modifier.weight(1f))
                Text("BACK Home", style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted))
            }
            HintRow(listOf("◀ ▲ ▼ ▶" to "Move", "OK" to "Change", "BACK" to "Home"))
        }
        if (confirmReset) {
            ConfirmDialog(
                title = "Reset all progress?",
                body = resetBody(progress, hasUnfinishedGame),
                cancelLabel = "Cancel",
                confirmLabel = "Reset progress",
                onCancel = { confirmReset = false },
                onConfirm = {
                    confirmReset = false
                    onReset()
                    resetDone = true
                },
            )
        }
        if (resetDone) {
            InfoDialog(
                title = "Progress reset",
                body = "All levels, stars and records were cleared. Your settings were kept.",
                buttonLabel = "OK",
                onDismiss = { resetDone = false },
            )
        }
        toast?.let { ToastPill(it, Modifier.testTag(SettingsTags.TOAST)) }
    }
}

private fun iconColor(item: SettingsItem): Color = when (item) {
    SettingsItem.SoundEffects -> ShiftColors.Row4Sky
    SettingsItem.Music -> ShiftColors.TierNormal
    SettingsItem.Animations -> ShiftColors.Row2Sun
    SettingsItem.ReducedMotion -> ShiftColors.Row3Mint
    SettingsItem.HowToPlay -> ShiftColors.Daily
    SettingsItem.Reset -> ShiftColors.Row1Coral
}

private fun iconGlyph(item: SettingsItem) = when (item) {
    SettingsItem.SoundEffects -> "♪"
    SettingsItem.Music -> "♫"
    SettingsItem.Animations -> "✦"
    SettingsItem.ReducedMotion -> "◐"
    SettingsItem.HowToPlay -> "?"
    SettingsItem.Reset -> "↺"
}

/**
 * The ♪ ♫ ◐ glyphs sit small in their font, so they are drawn larger to look the same size as ✦ ? ↺.
 * Tuned on a real TV.
 */
private fun iconGlyphSize(item: SettingsItem) = when (item) {
    SettingsItem.SoundEffects, SettingsItem.Music, SettingsItem.ReducedMotion -> 26.sp
    else -> 16.sp
}

@Composable
private fun SettingCard(
    item: SettingsItem,
    settings: AppSettings,
    requester: FocusRequester,
    onFocus: () -> Unit,
    onDirection: (Direction) -> Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dim = item == SettingsItem.ReducedMotion && !settings.animations
    val value = settingValue(item, settings)
    val danger = item == SettingsItem.Reset
    FocusCard(
        onClick = onClick,
        cornerRadius = 18.dp,
        focusRequester = requester,
        onFocusChange = { if (it) onFocus() },
        onDirection = onDirection,
        modifier = modifier
            .fillMaxSize()
            .testTag(SettingsTags.card(item))
            .semantics { if (value != "›") stateDescription = value },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(ShiftColors.Surface, ShiftShapes.Card)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Box(
                Modifier
                    .size(ShiftDimens.SettingIconTile)
                    .background(if (dim) ShiftColors.Raised else iconColor(item), ShiftShapes.IconTile),
                contentAlignment = Alignment.Center,
            ) {
                Text(iconGlyph(item), style = ShiftType.CardTitle.copy(color = ShiftColors.OnColor, fontSize = iconGlyphSize(item)))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    settingTitle(item),
                    style = ShiftType.CardTitleSmall.copy(
                        color = when {
                            danger -> ShiftColors.DangerTitle
                            dim -> ShiftColors.DisabledText
                            else -> ShiftColors.OnBackground
                        },
                    ),
                )
                Text(
                    settingSubtitle(item, settings),
                    style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted),
                )
            }
            val on = value == "On"
            Text(
                value,
                style = ShiftType.ButtonSmall.copy(color = if (on) ShiftColors.OnColor else ShiftColors.OnBackgroundMuted),
                modifier = Modifier
                    .testTag(SettingsTags.value(item))
                    .background(if (on) ShiftColors.Row3Mint else ShiftColors.Raised, ShiftShapes.Pill)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            )
        }
    }
}
