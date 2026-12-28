package com.fem.endfield_codex

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Bundled type system for English and Persian.
 *
 * English: Chakra Petch (display/headings) + Barlow (body/UI).
 * Persian: Mikhak (display/headings) + Vazirmatn (body/UI).
 *
 * All four families are bundled offline under the SIL Open Font License 1.1
 * (see docs/licenses/ and docs/FONTS.md). Both Persian families include Latin
 * glyphs, so mixed Persian/English labels stay inside one coherent family.
 */
private val ChakraPetch = FontFamily(
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
    Font(R.font.chakra_petch_bold, FontWeight.Bold)
)

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)

private val Mikhak = FontFamily(
    Font(R.font.mikhak_semibold, FontWeight.SemiBold),
    Font(R.font.mikhak_bold, FontWeight.Bold),
    Font(R.font.mikhak_black, FontWeight.Black)
)

private val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

/**
 * Material 3 typography wired to the bundled families.
 *
 * Persian glyphs (especially Mikhak, whose ascent + descent is ~1.66em) need
 * more vertical room than the Latin defaults, so Persian line heights are
 * derived from each style's font size. English keeps the Material line heights.
 */
fun endfieldTypography(fa: Boolean): Typography {
    val base = Typography()
    val display = if (fa) Mikhak else ChakraPetch
    val body = if (fa) Vazirmatn else Barlow

    fun displayStyle(s: TextStyle, faLine: Float): TextStyle {
        val copy = s.copy(fontFamily = display)
        return if (fa) copy.copy(lineHeight = (s.fontSize.value * faLine).sp) else copy
    }

    fun bodyStyle(s: TextStyle, faLine: Float): TextStyle {
        val copy = s.copy(fontFamily = body)
        return if (fa) copy.copy(lineHeight = (s.fontSize.value * faLine).sp) else copy
    }

    return Typography(
        displayLarge = displayStyle(base.displayLarge, 1.45f),
        displayMedium = displayStyle(base.displayMedium, 1.45f),
        displaySmall = displayStyle(base.displaySmall, 1.45f),
        headlineLarge = displayStyle(base.headlineLarge, 1.5f),
        headlineMedium = displayStyle(base.headlineMedium, 1.5f),
        headlineSmall = displayStyle(base.headlineSmall, 1.5f),
        titleLarge = displayStyle(base.titleLarge, 1.5f),
        titleMedium = displayStyle(base.titleMedium, 1.5f),
        titleSmall = displayStyle(base.titleSmall, 1.5f),
        bodyLarge = bodyStyle(base.bodyLarge, 1.65f),
        bodyMedium = bodyStyle(base.bodyMedium, 1.65f),
        bodySmall = bodyStyle(base.bodySmall, 1.65f),
        labelLarge = bodyStyle(base.labelLarge, 1.55f),
        labelMedium = bodyStyle(base.labelMedium, 1.55f),
        labelSmall = bodyStyle(base.labelSmall, 1.55f)
    )
}
