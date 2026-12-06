package com.bpsc.flashcards.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bpsc.flashcards.R

/** Jameel Noori Nastaleeq — the proper Nastaliq face for Urdu (subset build, bundled). */
val NooriNastaliq = FontFamily(Font(R.font.jameel_noori))

// Citrus Grove: forest-green action, pale lime-wash ground, autumn orange accent.
val Ballpen = Color(0xFF1F5C3A)
val BallpenDark = Color(0xFFBEF264)
val Umber = Color(0xFFC2410C)
val UmberDark = Color(0xFFF0B429)

val BpscLightColors = lightColorScheme(
    primary = Ballpen,
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F5E7),
    onBackground = Color(0xFF14201A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14201A),
    surfaceVariant = Color(0xFFE9EDDB),
    onSurfaceVariant = Color(0xFF5E6B5A),
    outline = Color(0xFF7F8C78),
    outlineVariant = Color(0xFFE0E6D1),
)

val BpscDarkColors = darkColorScheme(
    primary = BallpenDark,
    onPrimary = Color(0xFF1A2E05),
    background = Color(0xFF0E1512),
    onBackground = Color(0xFFEDF2E4),
    surface = Color(0xFF16211C),
    onSurface = Color(0xFFEDF2E4),
    surfaceVariant = Color(0xFF1B2A22),
    onSurfaceVariant = Color(0xFF9AA694),
    outline = Color(0xFF7F8C78),
    outlineVariant = Color(0xFF2A3A30),
)

object InkType {
    val eyebrow = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 2.4.sp,
        fontWeight = FontWeight.Medium,
    )
    val counter = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.8.sp,
        fontWeight = FontWeight.Medium,
    )
    val appTitle = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 30.sp,
        lineHeight = 37.sp,
    )
    val deckTitle = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 21.sp,
        lineHeight = 27.sp,
    )
    val question = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 23.sp,
        lineHeight = 33.sp,
    )
    val answer = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 19.sp,
        lineHeight = 28.sp,
    )
    val body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )

    // Card text in Urdu — Jameel Noori Nastaleeq. Nastaliq needs deep leading.
    val questionUrdu = question.copy(fontFamily = NooriNastaliq, fontSize = 23.sp, lineHeight = 48.sp)
    val answerUrdu = answer.copy(fontFamily = NooriNastaliq, fontSize = 20.sp, lineHeight = 42.sp)
}

val BpscShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
)

@Composable
fun warmAccent(): Color = if (isSystemInDarkTheme()) UmberDark else Umber

@Composable
fun BpscFlashTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) BpscDarkColors else BpscLightColors,
        typography = Typography(),
        shapes = BpscShapes,
        content = content,
    )
}