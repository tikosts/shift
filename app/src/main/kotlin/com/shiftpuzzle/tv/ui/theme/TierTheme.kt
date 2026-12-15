package com.shiftpuzzle.tv.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.shiftpuzzle.tv.model.Tier

/**
 * The colours a screen paints cards, buttons and the board well with. Neutral screens use [Neutral] (the ink
 * theme of v1); a themed screen provides its tier's colours through [LocalScreenColors]. Components read the
 * local instead of the fixed tokens, so the same button or board looks right on either kind of screen.
 */
@Immutable
data class ScreenColors(
    val background: Color,
    val surface: Color,
    val raised: Color,
    val accent: Color,
) {
    companion object {
        val Neutral = ScreenColors(ShiftColors.Background, ShiftColors.Surface, ShiftColors.Raised, ShiftColors.Campaign)
    }
}

val LocalScreenColors = compositionLocalOf { ScreenColors.Neutral }

/** The decoration drawn behind a themed screen; denser with each tier (the v1.1 spec §3). */
enum class TierPattern { SoftCircles, DotGrid, DotsAndDiagonals, LineGrid, CrossingLines, GoldBonus }

/**
 * What a themed screen shows right now: its colours, decoration and the decoration's opacity. [id] says which
 * theme it is (a tier, or the gold bonus), so a screen crossfades only when the theme really changes.
 */
@Immutable
data class ScreenTheme(val id: Any, val colors: ScreenColors, val pattern: TierPattern, val opacity: Float) {
    companion object {
        /** The gold bonus look (the v1.2 spec §2): warm brown ink, a gold accent and a 12 % gold pattern. */
        val Bonus = ScreenTheme(
            id = "gold-bonus",
            colors = ScreenColors(Color(0xFF1A1508), Color(0xFF272010), Color(0xFF352B16), ShiftColors.Gold),
            pattern = TierPattern.GoldBonus,
            opacity = 0.12f,
        )
    }
}

/**
 * One look per difficulty tier (the v1.1 spec §2): tinted background, surface and raised colours, the tier
 * accent, a faint decoration pattern and its base opacity.
 */
@Immutable
data class TierTheme(
    val tier: Tier,
    val colors: ScreenColors,
    val pattern: TierPattern,
    /** Pattern opacity at the tier's first level (0..1). */
    val baseOpacity: Float,
) {
    /**
     * Pattern opacity at [level]: the base plus [OPACITY_RAMP] spread over the tier, so the first level shows the
     * base and the last shows base + 2.5 %. A one-level tier uses the base.
     */
    fun opacityAt(level: Int): Float {
        val levels = tier.levels
        val span = levels.last - levels.first
        val position = if (span == 0) 0f else ((level - levels.first).toFloat() / span).coerceIn(0f, 1f)
        return baseOpacity + OPACITY_RAMP * position
    }

    /** This tier as a screen theme at [level], with the ramped pattern opacity. */
    fun screenTheme(level: Int): ScreenTheme = ScreenTheme(tier, colors, pattern, opacityAt(level))

    companion object {
        const val OPACITY_RAMP = 0.025f

        private val themes: Map<Tier, TierTheme> = mapOf(
            Tier.Beginner to TierTheme(
                Tier.Beginner,
                ScreenColors(Color(0xFF0F1A17), Color(0xFF18261F), Color(0xFF22342B), ShiftColors.TierBeginner),
                TierPattern.SoftCircles,
                0.07f,
            ),
            Tier.Easy to TierTheme(
                Tier.Easy,
                ScreenColors(Color(0xFF0F1620), Color(0xFF17212E), Color(0xFF21303F), ShiftColors.TierEasy),
                TierPattern.DotGrid,
                0.08f,
            ),
            Tier.Normal to TierTheme(
                Tier.Normal,
                ScreenColors(Color(0xFF15122A), Color(0xFF1F1B38), Color(0xFF2B2649), ShiftColors.TierNormal),
                TierPattern.DotsAndDiagonals,
                0.09f,
            ),
            Tier.Advanced to TierTheme(
                Tier.Advanced,
                ScreenColors(Color(0xFF1C1710), Color(0xFF29221A), Color(0xFF372E22), ShiftColors.TierAdvanced),
                TierPattern.LineGrid,
                0.10f,
            ),
            Tier.Expert to TierTheme(
                Tier.Expert,
                ScreenColors(Color(0xFF1E1013), Color(0xFF2B181C), Color(0xFF3A2227), ShiftColors.TierExpert),
                TierPattern.CrossingLines,
                0.11f,
            ),
        )

        fun of(tier: Tier): TierTheme = themes.getValue(tier)
        fun forLevel(level: Int): TierTheme = of(Tier.of(level))
    }
}
