package com.shiftpuzzle.tv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.shiftpuzzle.tv.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TierThemeTest {
    @Test
    fun `levels map to the five themes at every boundary`() {
        val expected = listOf(
            1 to Tier.Beginner, 5 to Tier.Beginner, 6 to Tier.Easy, 10 to Tier.Easy,
            11 to Tier.Normal, 20 to Tier.Normal, 21 to Tier.Advanced, 35 to Tier.Advanced,
            36 to Tier.Expert, 50 to Tier.Expert,
        )
        expected.forEach { (level, tier) -> assertEquals("level $level", tier, TierTheme.forLevel(level).tier) }
    }

    @Test
    fun `lookup returns the table values`() {
        fun check(tier: Tier, bg: Long, surface: Long, raised: Long, accent: Long, pattern: TierPattern, base: Float) {
            val t = TierTheme.of(tier)
            assertEquals(Color(bg), t.colors.background)
            assertEquals(Color(surface), t.colors.surface)
            assertEquals(Color(raised), t.colors.raised)
            assertEquals(Color(accent), t.colors.accent)
            assertEquals(pattern, t.pattern)
            assertEquals(base, t.baseOpacity, 0f)
        }
        check(Tier.Beginner, 0xFF0F1A17, 0xFF18261F, 0xFF22342B, 0xFF43D6A1, TierPattern.SoftCircles, 0.07f)
        check(Tier.Easy, 0xFF0F1620, 0xFF17212E, 0xFF21303F, 0xFF5CB8FF, TierPattern.DotGrid, 0.08f)
        check(Tier.Normal, 0xFF15122A, 0xFF1F1B38, 0xFF2B2649, 0xFFA98CFF, TierPattern.DotsAndDiagonals, 0.09f)
        check(Tier.Advanced, 0xFF1C1710, 0xFF29221A, 0xFF372E22, 0xFFFFC94A, TierPattern.LineGrid, 0.10f)
        check(Tier.Expert, 0xFF1E1013, 0xFF2B181C, 0xFF3A2227, 0xFFFF7A6B, TierPattern.CrossingLines, 0.11f)
    }

    @Test
    fun `opacity is the base at a tiers first level and base plus 2_5 percent at its last`() {
        Tier.entries.forEach { tier ->
            val theme = TierTheme.of(tier)
            assertEquals("${tier.label} first", theme.baseOpacity, theme.opacityAt(tier.levels.first), 1e-6f)
            assertEquals("${tier.label} last", theme.baseOpacity + 0.025f, theme.opacityAt(tier.levels.last), 1e-6f)
        }
    }

    @Test
    fun `opacity rises evenly through a tier`() {
        val normal = TierTheme.of(Tier.Normal)
        assertEquals(0.09f, normal.opacityAt(11), 1e-6f)
        assertEquals(0.115f, normal.opacityAt(20), 1e-6f)
        assertEquals(0.09f + 0.025f * (5f / 9f), normal.opacityAt(16), 1e-6f)
        var last = -1f
        Tier.Expert.levels.forEach { level ->
            val o = TierTheme.of(Tier.Expert).opacityAt(level)
            assertTrue(o >= last)
            last = o
        }
    }

    @Test
    fun `a level outside its tier is held at the ends of the ramp`() {
        val easy = TierTheme.of(Tier.Easy)
        assertEquals(easy.baseOpacity, easy.opacityAt(1), 1e-6f)
        assertEquals(easy.baseOpacity + 0.025f, easy.opacityAt(40), 1e-6f)
    }

    @Test
    fun `neutral colours are the v1 tokens`() {
        assertEquals(ShiftColors.Background, ScreenColors.Neutral.background)
        assertEquals(ShiftColors.Surface, ScreenColors.Neutral.surface)
        assertEquals(ShiftColors.Raised, ScreenColors.Neutral.raised)
    }

    @Test
    fun `text and the focus ring meet WCAG AA on every themed colour`() {
        Tier.entries.forEach { tier ->
            val c = TierTheme.of(tier).colors
            val label = tier.label
            listOf("background" to c.background, "surface" to c.surface, "raised" to c.raised).forEach { (name, bg) ->
                assertAtLeast("$label primary on $name", ShiftColors.OnBackground, bg, 4.5)
                assertAtLeast("$label muted on $name", ShiftColors.OnBackgroundMuted, bg, 4.5)
            }
            assertAtLeast("$label focus ring on background", ShiftColors.Focus, c.background, 3.0)
            assertAtLeast("$label dark text on accent", ShiftColors.OnColor, c.accent, 4.5)
        }
    }

    @Test
    fun `text stays readable under the strongest pattern`() {
        Tier.entries.forEach { tier ->
            val theme = TierTheme.of(tier)
            val under = blend(theme.colors.background, theme.colors.accent, theme.opacityAt(tier.levels.last))
            assertAtLeast("${tier.label} primary under pattern", ShiftColors.OnBackground, under, 4.5)
            assertAtLeast("${tier.label} muted under pattern", ShiftColors.OnBackgroundMuted, under, 4.5)
            assertAtLeast("${tier.label} ring under pattern", ShiftColors.Focus, under, 3.0)
        }
    }

    private fun blend(bg: Color, fg: Color, alpha: Float) = Color(
        red = bg.red + (fg.red - bg.red) * alpha,
        green = bg.green + (fg.green - bg.green) * alpha,
        blue = bg.blue + (fg.blue - bg.blue) * alpha,
    )

    private fun assertAtLeast(label: String, fg: Color, bg: Color, min: Double) {
        val (hi, lo) = listOf(fg.luminance(), bg.luminance()).sortedDescending()
        val ratio = (hi + 0.05) / (lo + 0.05)
        assertTrue("$label contrast %.2f < $min".format(ratio), ratio >= min)
    }
}
