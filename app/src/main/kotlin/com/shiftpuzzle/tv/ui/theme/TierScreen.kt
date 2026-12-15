package com.shiftpuzzle.tv.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.shiftpuzzle.tv.model.MotionMode

/** Crossfade between two tier themes: 220 ms, 120 ms with reduced motion, instant with animations off (the v1.1 spec §3). */
fun tierCrossfadeMillis(mode: MotionMode): Int = when (mode) {
    MotionMode.Full -> 220
    MotionMode.Reduced -> 120
    MotionMode.Off -> 0
}

/**
 * A screen in the look of [level]'s tier: tinted background, the decoration pattern behind everything, and the
 * tier's surface and raised colours for the content through [LocalScreenColors]. When [level] moves into another
 * tier (the Levels path), colours and pattern crossfade; only drawing and colours change, so focus is untouched.
 */
@Composable
fun TierScreen(level: Int, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    ThemedScreen(TierTheme.forLevel(level).screenTheme(level), modifier, content)
}

/**
 * A screen in any [theme]: a tier's, or the gold bonus ([ScreenTheme.Bonus]). When the theme changes (the Levels
 * path moving onto or off a bonus node) colours and pattern crossfade; only drawing and colours change.
 */
@Composable
fun ThemedScreen(theme: ScreenTheme, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val millis = tierCrossfadeMillis(LocalMotionSpec.current.mode)
    fun <T> spec() = if (millis > 0) tween<T>(millis) else snap()

    val background by animateColorAsState(theme.colors.background, spec(), label = "tier-bg")
    val surface by animateColorAsState(theme.colors.surface, spec(), label = "tier-surface")
    val raised by animateColorAsState(theme.colors.raised, spec(), label = "tier-raised")
    val accent by animateColorAsState(theme.colors.accent, spec(), label = "tier-accent")
    val opacity by animateFloatAsState(theme.opacity, spec(), label = "tier-opacity")

    // The theme that was showing, kept while the new one fades in.
    var previous by remember { mutableStateOf<ScreenTheme?>(null) }
    var previousOpacity by remember { mutableFloatStateOf(0f) }
    var shown by remember { mutableStateOf(theme) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(theme.id) {
        if (theme.id != shown.id) {
            previous = shown
            previousOpacity = opacity
            shown = theme
            progress.snapTo(0f)
            progress.animateTo(1f, spec())
            previous = null
        }
    }

    // In the frame where the theme has just changed, before the effect above starts the fade, the old pattern is
    // still the one on screen and the new one has not appeared yet.
    val pending = shown.id != theme.id
    val outgoing = previous ?: shown.takeIf { pending }
    val outgoingAlpha = if (previous != null) previousOpacity * (1f - progress.value) else opacity
    val incomingFactor = if (pending) 0f else if (previous != null) progress.value else 1f

    Box(modifier.fillMaxSize().background(background)) {
        outgoing?.let { old -> Box(Modifier.fillMaxSize().tierPattern(old) { outgoingAlpha }) }
        Box(Modifier.fillMaxSize().tierPattern(theme) { opacity * incomingFactor })
        CompositionLocalProvider(
            LocalScreenColors provides ScreenColors(background, surface, raised, accent),
        ) {
            content()
        }
    }
}
