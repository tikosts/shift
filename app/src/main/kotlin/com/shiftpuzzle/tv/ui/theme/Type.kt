package com.shiftpuzzle.tv.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Type roles from the design spec §2 (sizes in sp on the 960 × 540 dp canvas).
 * Space Grotesk 700 for logo, headings and numbers (numbers use tabular figures); Inter for the rest.
 * Colour is applied by the caller; the default is [ShiftColors.OnBackground].
 */
object ShiftType {
    /** Smallest text size allowed anywhere (17 px at 1080p). */
    val MinSize: TextUnit = 8.5.sp

    /** Tile number size as a fraction of the tile's edge. */
    const val TILE_NUMBER_RATIO = 0.44f

    private const val TABULAR = "tnum"

    private fun grotesk(size: TextUnit, weight: FontWeight = FontWeight.Bold, tabular: Boolean = false) =
        TextStyle(
            fontFamily = ShiftFonts.SpaceGrotesk,
            fontWeight = weight,
            fontSize = size,
            fontFeatureSettings = if (tabular) TABULAR else null,
            color = ShiftColors.OnBackground,
        )

    private fun inter(size: TextUnit, weight: FontWeight, family: FontFamily = ShiftFonts.Inter) =
        TextStyle(fontFamily = family, fontWeight = weight, fontSize = size, color = ShiftColors.OnBackground)

    // Space Grotesk
    val Logo = grotesk(32.sp).copy(letterSpacing = 0.06.em)
    val LogoSmall = grotesk(22.sp).copy(letterSpacing = 0.06.em)

    /** Daily hero "Daily #N". */
    val DisplaySmall = grotesk(40.sp, tabular = true)

    /** Daily screen "#N". */
    val DisplayMedium = grotesk(54.sp, tabular = true)

    /** Chapter card "Level N". */
    val DisplayLarge = grotesk(66.sp, tabular = true)

    /** Welcome headline (two lines). */
    val Headline = grotesk(48.sp)

    /** Results title, campaign complete title. */
    val HeadingLarge = grotesk(44.sp)

    /** Screen heading (Levels, Settings, Progress). */
    val Heading = grotesk(30.sp)

    /** Gameplay "Level N", dialog-scale headings. */
    val HeadingSmall = grotesk(21.sp)

    /** Dialog title. */
    val DialogTitle = grotesk(19.sp)

    /** Value inside a gameplay Moves/Time pill. */
    val PillValue = grotesk(13.5.sp, tabular = true)

    val StatValue = grotesk(32.sp, tabular = true)

    /** Level node numbers, smaller stat values. */
    val StatValueSmall = grotesk(24.sp, tabular = true)

    // Inter
    val CardTitle = inter(16.sp, FontWeight.SemiBold)
    val CardTitleSmall = inter(15.sp, FontWeight.SemiBold)
    val Button = inter(14.sp, FontWeight.SemiBold)
    val ButtonSmall = inter(13.sp, FontWeight.Medium)
    val BodyLarge = inter(15.sp, FontWeight.Normal)
    val Body = inter(13.sp, FontWeight.Normal)
    val BodySmall = inter(11.sp, FontWeight.Normal)
    val Caption = inter(11.sp, FontWeight.SemiBold)
    val CaptionSmall = inter(10.sp, FontWeight.SemiBold)
    val Hint = inter(MinSize, FontWeight.SemiBold)

    /**
     * Gameplay tile digits (81 dp tiles): 23 sp, as in the prototype's gameplay board and the product spec §7
     * (≈ 46 px at 1080p). The design spec's 0.44 × tile applies to the small preview boards only.
     */
    val TileNumberGameplay = grotesk(23.sp, tabular = true).copy(color = ShiftColors.OnColor)

    /** Digits on small preview boards (hero, welcome, results): 0.44 × tile edge, tabular, on-colour. */
    fun tileNumber(tileSize: Dp): TextStyle =
        grotesk((tileSize.value * TILE_NUMBER_RATIO).sp, tabular = true).copy(color = ShiftColors.OnColor)

    /** Every fixed role, for previews and tests. */
    val all: Map<String, TextStyle>
        get() = mapOf(
            "Logo" to Logo, "LogoSmall" to LogoSmall,
            "DisplayLarge" to DisplayLarge, "DisplayMedium" to DisplayMedium, "DisplaySmall" to DisplaySmall,
            "Headline" to Headline, "HeadingLarge" to HeadingLarge, "Heading" to Heading,
            "HeadingSmall" to HeadingSmall, "DialogTitle" to DialogTitle,
            "PillValue" to PillValue, "StatValue" to StatValue, "StatValueSmall" to StatValueSmall,
            "CardTitle" to CardTitle, "CardTitleSmall" to CardTitleSmall,
            "Button" to Button, "ButtonSmall" to ButtonSmall,
            "BodyLarge" to BodyLarge, "Body" to Body, "BodySmall" to BodySmall,
            "Caption" to Caption, "CaptionSmall" to CaptionSmall, "Hint" to Hint,
            "TileNumberGameplay" to TileNumberGameplay,
        )
}
