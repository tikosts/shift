package com.shiftpuzzle.tv.ui.theme

import androidx.compose.ui.graphics.Color
import com.shiftpuzzle.tv.model.Tier

/**
 * Night newsstand colour tokens (the design spec §2, the product spec §7).
 * Screen code must use these tokens, never literal colours.
 */
object ShiftColors {
    val Background = Color(0xFF12131C)
    val Surface = Color(0xFF1C1E2B)
    val Raised = Color(0xFF2A2D3F)
    val OnBackground = Color(0xFFF7F4EE)
    val Focus = OnBackground
    val OnBackgroundMuted = Color(0xFFA3A6B8)
    val OnColor = Color(0xFF12131C)
    val Muted = Color(0xFF5A5D72)
    val EmptyWell = Color(0xFF0B0C12)
    val EmptyHairline = Color(0xFF2E3144)
    val LogoHairline = Color(0xFF3A4352)

    /** Label of a disabled (still focusable) pill button. */
    val DisabledText = Color(0xFF6E7186)

    /** Title of a destructive SettingCard (Reset progress). */
    val DangerTitle = Color(0xFFFF9A8E)

    val Row1Coral = Color(0xFFFF7A6B)
    val Row2Sun = Color(0xFFFFC94A)
    val Row3Mint = Color(0xFF43D6A1)
    val Row4Sky = Color(0xFF5CB8FF)

    val Danger = Row1Coral
    val Star = Row2Sun
    val Success = Row3Mint
    val Info = Row4Sky

    val Daily = Color(0xFFFF8A3D)
    val Campaign = Color(0xFF7D8BFF)

    /** The gold bonus accent (the v1.2 spec §2): nodes, chips and the bonus results background. */
    val Gold = Color(0xFFF5C04A)

    val TierBeginner = Color(0xFF43D6A1)
    val TierEasy = Color(0xFF5CB8FF)
    val TierNormal = Color(0xFFA98CFF)
    val TierAdvanced = Color(0xFFFFC94A)
    val TierExpert = Color(0xFFFF7A6B)

    val DialogSurface = Color(0xFFF7F4EE)
    val DialogButton = Color(0xFFE4E0D8)

    /** Body text on a light dialog. */
    val DialogBody = Color(0xFF3E4052)

    /** Label of a destructive button inside a light dialog. */
    val DialogDanger = Color(0xFFC2402F)

    /** Secondary text on a cream result card. */
    val CardMuted = Color(0xFF55566A)

    /** Unfocused button on the dark pause sheet, and body text there. */
    val SheetButton = Color(0xFF363A50)
    val SheetBody = Color(0xFFC9CBD8)

    /** Focused disabled pill, and the small label ("None") on a focused pill. */
    val DisabledFocused = Color(0xFFC9C6BF)
    val FocusedSmallText = Color(0xFF4A4C5E)

    private val rows = listOf(Row1Coral, Row2Sun, Row3Mint, Row4Sky)

    /** Colour of a numbered tile = colour of its home row: row = (value - 1) / 4. */
    fun tileColor(value: Int): Color {
        require(value in 1..15) { "Tile value must be 1..15, was $value" }
        return rows[(value - 1) / 4]
    }
}

/** Colour of a campaign tier (chips, board tint, level nodes). */
fun tierColor(tier: Tier): Color = when (tier) {
    Tier.Beginner -> ShiftColors.TierBeginner
    Tier.Easy -> ShiftColors.TierEasy
    Tier.Normal -> ShiftColors.TierNormal
    Tier.Advanced -> ShiftColors.TierAdvanced
    Tier.Expert -> ShiftColors.TierExpert
}
