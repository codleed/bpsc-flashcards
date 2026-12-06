package com.bpsc.flashcards.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.bpsc.flashcards.R

/**
 * "Voltage" material: a cool lavender ground, deep indigo ink, one electric
 * indigo action colour and one crimson accent. This replaces the old warm
 * paper look everywhere the study screen and the nav bar read their tokens.
 */

val FrauncesDisplay = FontFamily(Font(R.font.fraunces_display, FontWeight.Medium))
val FrauncesTitle = FontFamily(Font(R.font.fraunces_title, FontWeight.Medium))
val FrauncesText = FontFamily(Font(R.font.fraunces_text, FontWeight.Medium))

val Instrument = FontFamily(
    Font(R.font.instrument_regular, FontWeight.Normal),
    Font(R.font.instrument_medium, FontWeight.Medium),
    Font(R.font.instrument_semibold, FontWeight.SemiBold),
)

@Immutable
data class PaperColors(
    val paper: Color,
    val ink: Color,
    val muted: Color,
    /** Solid forest green: the "got it" rating and the selected nav chip. */
    val green: Color,
    /** Autumn orange: the reveal action and other emphasis fills. */
    val accent: Color,
    val sand: Color,
    val cream: Color,
    /** The solid dark tile in the two-up row; stays dark in both themes. */
    val inkCard: Color,
    /** Accent green for labels, progress and eyebrows. */
    val greenText: Color,
    /** Text on the autumn-orange surfaces. */
    val onAccent: Color,
    val navBg: Color,
    val navActive: Color,
    val navActiveInk: Color,
    val navIcon: Color,
) {
    /** Secondary text on the green card. */
    val onGreenMuted: Color get() = cream.copy(alpha = 0.72f)
    val onGreenLine: Color get() = cream.copy(alpha = 0.20f)
    val onGreenBorder: Color get() = cream.copy(alpha = 0.50f)

    /** Secondary text on the autumn-orange card. */
    val onAccentMuted: Color get() = onAccent.copy(alpha = 0.72f)
    val onAccentLine: Color get() = onAccent.copy(alpha = 0.20f)

    /** Secondary text on the ink card. */
    val onInkMuted: Color get() = cream.copy(alpha = 0.70f)
    val onInkLine: Color get() = cream.copy(alpha = 0.20f)
}

val LightPaper = PaperColors(
    paper = Color(0xFFF3F5E7),
    ink = Color(0xFF14201A),
    muted = Color(0xFF5E6B5A),
    green = Color(0xFF1F5C3A),
    accent = Color(0xFFC2410C),
    sand = Color(0xFFFFFFFF),
    cream = Color(0xFFFFFFFF),
    inkCard = Color(0xFF14201A),
    greenText = Color(0xFF1F5C3A),
    onAccent = Color(0xFFFFFFFF),
    navBg = Color(0xFF14201A),
    navActive = Color(0xFFFFFFFF),
    navActiveInk = Color(0xFFFFFFFF),
    navIcon = Color(0xFFA9B39C),
)

val DarkPaper = PaperColors(
    paper = Color(0xFF0E1512),
    ink = Color(0xFFEDF2E4),
    muted = Color(0xFF9AA694),
    green = Color(0xFF2A6E46),
    accent = Color(0xFFC2410C),
    sand = Color(0xFF16211C),
    cream = Color(0xFFFFFFFF),
    inkCard = Color(0xFF1B2A22),
    greenText = Color(0xFFBEF264),
    onAccent = Color(0xFFFFFFFF),
    navBg = Color(0xFF16211C),
    navActive = Color(0xFFEDF2E4),
    navActiveInk = Color(0xFFFFFFFF),
    navIcon = Color(0xFF7F8C78),
)

@Composable
fun rememberPaperColors(dark: Boolean): PaperColors = if (dark) DarkPaper else LightPaper

val LocalPaperColors = staticCompositionLocalOf { LightPaper }

object PaperType {
    val eyebrow = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 16.sp,
    )
    val tag = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    )
    val title = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 38.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.2).sp,
    )
    val heroTitle = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    )
    val heroNumber = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 76.sp,
        lineHeight = 70.sp,
        letterSpacing = (-3.5).sp,
        fontFeatureSettings = "tnum",
    )
    val featuredTitle = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    )
    val cardTitle = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    )
    val bigCount = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    )
    val small = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
    val smallMuted = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
    val count = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    )
    val micro = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    )
    val button = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 18.sp,
    )
    val buttonMedium = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 18.sp,
    )
    val search = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
    val question = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    )
    val body = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    val nav = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.sp,
    )
}
