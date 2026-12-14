package com.shiftpuzzle.tv.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.shiftpuzzle.tv.R

/** Bundled OFL fonts (licences in assets/licenses). Never downloaded at runtime. */
object ShiftFonts {
    /** Logo, headings, numbers and tile digits. Use with tabular figures ("tnum") for numbers. */
    val SpaceGrotesk = FontFamily(
        Font(R.font.space_grotesk_medium, FontWeight.Medium),
        Font(R.font.space_grotesk_bold, FontWeight.Bold),
    )

    /** All other text. */
    val Inter = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )
}
