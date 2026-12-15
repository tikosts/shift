package com.shiftpuzzle.tv.ui.chapter

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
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
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.ui.audio.LocalSoundPlayer
import com.shiftpuzzle.tv.ui.audio.SoundCue
import com.shiftpuzzle.tv.domain.StarRules
import com.shiftpuzzle.tv.model.MotionMode
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.ui.components.DifficultyPips
import com.shiftpuzzle.tv.ui.components.PipStyle
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import com.shiftpuzzle.tv.ui.theme.tierColor
import kotlinx.coroutines.delay

object ChapterTags {
    const val SCREEN = "chapter-card"
}

/** How long the card stays: 900 ms, 600 ms with reduced motion, 400 ms with animations off (the design spec). */
fun chapterCardMillis(mode: MotionMode): Long = when (mode) {
    MotionMode.Full -> 900L
    MotionMode.Reduced -> 600L
    MotionMode.Off -> 400L
}

/** "New chapter · Easy" on the first level of a tier, otherwise just the tier name. */
fun chapterKicker(level: Int): String {
    val tier = Tier.of(level)
    return if (level == tier.levels.first) "New chapter · ${tier.label}" else tier.label
}

/** The three-star target line, from the level's own starting distance. */
fun chapterTargetLine(level: Int): String {
    val d = LevelCatalog.level(level)?.initialDistance ?: return ""
    return "★★★ at ${StarRules.Default.maxMovesForThreeStars(d)} moves or fewer"
}

/**
 * The short full-colour card before each level. Moves on by itself after [chapterCardMillis]; any key
 * skips it, and Back returns to the Levels path. A progress line shows how long is left.
 */
@Composable
fun ChapterCard(level: Int, onDone: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val motion = LocalMotionSpec.current
    val millis = chapterCardMillis(motion.mode)
    val done = rememberUpdatedState(onDone)
    val focus = remember { FocusRequester() }
    var pressed by remember { mutableStateOf(false) }
    val sound = LocalSoundPlayer.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(level) { sound.play(SoundCue.Chapter) }
    LaunchedEffect(level) {
        delay(millis)
        done.value()
    }
    BackHandler(onBack = onBack)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tierColor(Tier.of(level)))
            .focusRequester(focus)
            .onKeyEvent {
                // Only a press that began on the card skips it: the key-up of the OK that opened it must not.
                when {
                    it.key == Key.Back -> false // left to BackHandler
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
            .testTag(ChapterTags.SCREEN),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val tier = Tier.of(level)
            DifficultyPips(tier, PipStyle.Chapter, popNewest = level == tier.levels.first)
            Text(chapterKicker(level), style = ShiftType.CardTitleSmall.copy(color = ShiftColors.OnColor))
            Text(
                "Level $level",
                style = ShiftType.DisplayLarge.copy(color = ShiftColors.OnColor, textAlign = TextAlign.Center),
                modifier = Modifier.semantics { heading() },
            )
            Text(chapterTargetLine(level), style = ShiftType.BodyLarge.copy(color = ShiftColors.OnColor))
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
