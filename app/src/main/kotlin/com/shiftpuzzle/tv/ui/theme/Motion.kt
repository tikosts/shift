package com.shiftpuzzle.tv.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shiftpuzzle.tv.model.MotionMode

/**
 * Every animation value, for one [MotionMode] (the design spec §2 Motion table).
 * Durations are in milliseconds; 0 means "instant". Composables read the current spec from
 * [LocalMotionSpec] and never hardcode timings.
 */
@Immutable
data class MotionSpec(
    val mode: MotionMode,
    val tileSlideMs: Int,
    val focusMs: Int,
    /** Tile lift under the focus cursor (0 = no lift). */
    val tileLift: Dp,
    /** Button/card lift when focused (0 = no lift). */
    val focusLift: Dp,
    val buttonPressMs: Int,
    val buttonPressScale: Float,
    val screenMs: Int,
    val screenRise: Dp,
    val overlayMs: Int,
    val invalidMs: Int,
    val invalidWobbleDegrees: Float,
    /** False only with animations off: invalid presses are reported by the status line alone. */
    val invalidRing: Boolean,
    val solvedHopStaggerMs: Int,
    /** Time from the solving move to the Results screen. */
    val solvedToResultsMs: Int,
    val starPopMs: Int,
    val starStaggerMs: Int,
    /** True: stars pop with scale; false: they fade (or appear, if [starPopMs] is 0). */
    val starPopScale: Boolean,
    val chapterCardMs: Int,
    /** "Breathe" period of the next level node (0 = static). */
    val nextNodeBreatheMs: Int,
) {
    val solvedHop: Boolean get() = solvedHopStaggerMs > 0

    /** OK/Undo presses are buffered only while a slide is animating. */
    val buffersInput: Boolean get() = tileSlideMs > 0

    companion object {
        /** Ease-out (0.2, 0.7, 0.2, 1) used for slides, focus and screen transitions. */
        val EaseOut: Easing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

        val Full = MotionSpec(
            mode = MotionMode.Full,
            tileSlideMs = 160,
            focusMs = 120,
            tileLift = 3.dp,
            focusLift = 2.dp,
            buttonPressMs = 110,
            buttonPressScale = 0.98f,
            screenMs = 220,
            screenRise = 6.dp,
            overlayMs = 200,
            invalidMs = 240,
            invalidWobbleDegrees = 5f,
            invalidRing = true,
            solvedHopStaggerMs = 40,
            solvedToResultsMs = 1150,
            starPopMs = 300,
            starStaggerMs = 200,
            starPopScale = true,
            chapterCardMs = 900,
            nextNodeBreatheMs = 1800,
        )

        val Reduced = Full.copy(
            mode = MotionMode.Reduced,
            tileSlideMs = 90,
            tileLift = 0.dp,
            focusLift = 0.dp,
            screenMs = 120,
            screenRise = 0.dp,
            invalidWobbleDegrees = 0f,
            solvedHopStaggerMs = 0,
            solvedToResultsMs = 500,
            starPopScale = false,
            chapterCardMs = 600,
            nextNodeBreatheMs = 0,
        )

        val Off = Reduced.copy(
            mode = MotionMode.Off,
            tileSlideMs = 0,
            focusMs = 0,
            buttonPressMs = 0,
            buttonPressScale = 1f,
            screenMs = 0,
            overlayMs = 0,
            invalidMs = 0,
            invalidRing = false,
            solvedToResultsMs = 250,
            starPopMs = 0,
            starStaggerMs = 0,
            chapterCardMs = 400,
        )

        fun of(mode: MotionMode): MotionSpec = when (mode) {
            MotionMode.Full -> Full
            MotionMode.Reduced -> Reduced
            MotionMode.Off -> Off
        }
    }
}
