package com.shiftpuzzle.tv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shiftpuzzle.tv.model.MotionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTokensTest {

    // ---- Type ----

    @Test
    fun `no text role is smaller than the 8_5 sp minimum`() {
        ShiftType.all.forEach { (name, style) ->
            assertTrue("$name is ${style.fontSize}", style.fontSize.value >= ShiftType.MinSize.value)
        }
    }

    @Test
    fun `tile number is 0_44 of the tile edge and tabular`() {
        val style = ShiftType.tileNumber(81.dp)
        assertEquals(35.64f, style.fontSize.value, 0.001f)
        assertEquals("tnum", style.fontFeatureSettings)
        assertEquals(ShiftColors.OnColor, style.color)
    }

    @Test
    fun `numeric roles use tabular figures`() {
        listOf(ShiftType.StatValue, ShiftType.StatValueSmall, ShiftType.DisplaySmall, ShiftType.DisplayLarge)
            .forEach { assertEquals("tnum", it.fontFeatureSettings) }
    }

    @Test
    fun `sizes match the handoff`() {
        assertEquals(32.sp, ShiftType.Logo.fontSize)
        assertEquals(66.sp, ShiftType.DisplayLarge.fontSize)
        assertEquals(44.sp, ShiftType.HeadingLarge.fontSize)
        assertEquals(21.sp, ShiftType.HeadingSmall.fontSize)
        assertEquals(16.sp, ShiftType.CardTitle.fontSize)
    }

    // ---- Shape ----

    @Test
    fun `tile and cursor radii scale with tile size`() {
        assertEquals(14f, ShiftShapes.tileRadius(81.dp).value, 0.001f)
        assertEquals(15f, ShiftShapes.cursorRadius(81.dp).value, 0.001f)
        assertEquals(7f, ShiftShapes.tileRadius(40.5.dp).value, 0.001f)
    }

    // ---- Motion ----

    @Test
    fun `full motion matches the handoff table`() {
        val m = MotionSpec.of(MotionMode.Full)
        assertEquals(160, m.tileSlideMs)
        assertEquals(120, m.focusMs)
        assertEquals(3.dp, m.tileLift)
        assertEquals(240, m.invalidMs)
        assertEquals(5f, m.invalidWobbleDegrees)
        assertTrue(m.solvedHop)
        assertTrue(m.buffersInput)
    }

    @Test
    fun `reduced motion keeps rings and fades but drops lifts wobbles hops and breathing`() {
        val m = MotionSpec.of(MotionMode.Reduced)
        assertEquals(90, m.tileSlideMs)
        assertEquals(120, m.focusMs)
        assertEquals(0.dp, m.tileLift)
        assertEquals(0.dp, m.focusLift)
        assertEquals(0f, m.invalidWobbleDegrees)
        assertTrue(m.invalidRing)
        assertFalse(m.solvedHop)
        assertFalse(m.starPopScale)
        assertEquals(0, m.nextNodeBreatheMs)
        assertEquals(500, m.solvedToResultsMs)
        assertTrue(m.buffersInput)
    }

    @Test
    fun `animations off makes everything instant and needs no input buffer`() {
        val m = MotionSpec.of(MotionMode.Off)
        assertEquals(0, m.tileSlideMs)
        assertEquals(0, m.focusMs)
        assertEquals(0, m.screenMs)
        assertEquals(0, m.overlayMs)
        assertEquals(0, m.starPopMs)
        assertEquals(1f, m.buttonPressScale)
        assertFalse(m.invalidRing)
        assertFalse(m.buffersInput)
        assertEquals(250, m.solvedToResultsMs)
        assertEquals(400, m.chapterCardMs)
    }

    @Test
    fun `each mode maps to its own spec`() {
        MotionMode.entries.forEach { assertEquals(it, MotionSpec.of(it).mode) }
    }

    // ---- Contrast (the product spec §7: every text/background pair meets WCAG AA) ----

    @Test
    fun `text colour pairs meet WCAG AA`() {
        val darkSurfaces = listOf(ShiftColors.Background, ShiftColors.Surface, ShiftColors.Raised)
        val colourFills = listOf(
            ShiftColors.Row1Coral, ShiftColors.Row2Sun, ShiftColors.Row3Mint, ShiftColors.Row4Sky,
            ShiftColors.Daily, ShiftColors.Campaign, ShiftColors.TierNormal,
            ShiftColors.DialogSurface, ShiftColors.DialogButton, ShiftColors.Focus,
        )
        darkSurfaces.forEach { bg ->
            assertAA("onBackground on $bg", ShiftColors.OnBackground, bg)
            assertAA("onBackgroundMuted on $bg", ShiftColors.OnBackgroundMuted, bg)
        }
        colourFills.forEach { assertAA("onColor on $it", ShiftColors.OnColor, it) }
        assertAA("dangerTitle on surface", ShiftColors.DangerTitle, ShiftColors.Surface)
    }

    private fun assertAA(label: String, fg: Color, bg: Color) {
        val ratio = contrast(fg, bg)
        assertTrue("$label contrast %.2f < 4.5".format(ratio), ratio >= 4.5)
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
