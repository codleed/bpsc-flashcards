package com.bpsc.flashcards.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "Citrus Grove" tokens for the app chrome: a pale lime-wash ground, crisp
 * white cards, near-black green ink, a forest-green action colour, autumn
 * orange and lime accents. One solid deep-green hero card carries the
 * resume-practice action — no gradients anywhere.
 *
 * Both schemes are authored here; the dark one keeps the same hues on a
 * green-black ground.
 */

@Immutable
data class CashmereColors(
    /** Page ground behind the cards. */
    val ground: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val border: Color,
    /** Muted surface: progress tracks and secondary fills. */
    val surface: Color,
    val surfaceAccent: Color,
    /** Main action fill (forest green in light, lime in dark). */
    val primary: Color,
    val onPrimary: Color,
    val success: Color,
    /** The one loud surface: a solid deep-green card. */
    val hero: Color,
    val onHero: Color,
    /** Progress fill and primary action inside the hero. */
    val heroAccent: Color,
    val onHeroAccent: Color,
    val popLime: Color,
    val onPopLime: Color,
    val popForest: Color,
    val onPopForest: Color,
    val popOrange: Color,
    val onPopOrange: Color,
    val popGold: Color,
    val onPopGold: Color,
    val popOlive: Color,
    val onPopOlive: Color,
) {
    /** Pop chips keep their pairing in both themes. */
    fun pop(index: Int): Pair<Color, Color> = when (index % 5) {
        0 -> popLime to onPopLime
        1 -> popForest to onPopForest
        2 -> popOrange to onPopOrange
        3 -> popGold to onPopGold
        else -> popOlive to onPopOlive
    }

    /** Secondary text on the hero card. */
    val onHeroMuted: Color get() = onHero.copy(alpha = 0.80f)
    val onHeroTrack: Color get() = onHero.copy(alpha = 0.24f)
    val onHeroLine: Color get() = onHero.copy(alpha = 0.45f)
}

val LightCashmere = CashmereColors(
    ground = Color(0xFFF3F5E7),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF14201A),
    muted = Color(0xFF5E6B5A),
    border = Color(0xFFE0E6D1),
    surface = Color(0xFFE9EDDB),
    surfaceAccent = Color(0xFFDDE4C7),
    primary = Color(0xFF1F5C3A),
    onPrimary = Color(0xFFFFFFFF),
    success = Color(0xFF2F6B1E),
    hero = Color(0xFF173D29),
    onHero = Color(0xFFFFFFFF),
    heroAccent = Color(0xFFBEF264),
    onHeroAccent = Color(0xFF1A2E05),
    popLime = Color(0xFFBEF264),
    onPopLime = Color(0xFF1A2E05),
    popForest = Color(0xFF1F5C3A),
    onPopForest = Color(0xFFFFFFFF),
    popOrange = Color(0xFFC2410C),
    onPopOrange = Color(0xFFFFFFFF),
    popGold = Color(0xFFF0B429),
    onPopGold = Color(0xFF2A1A00),
    popOlive = Color(0xFF556B2F),
    onPopOlive = Color(0xFFFFFFFF),
)

val DarkCashmere = CashmereColors(
    ground = Color(0xFF0E1512),
    card = Color(0xFF16211C),
    ink = Color(0xFFEDF2E4),
    muted = Color(0xFF9AA694),
    border = Color(0xFF2A3A30),
    surface = Color(0xFF1B2A22),
    surfaceAccent = Color(0xFF223329),
    primary = Color(0xFFBEF264),
    onPrimary = Color(0xFF1A2E05),
    success = Color(0xFF8BD450),
    hero = Color(0xFF1F5C3A),
    onHero = Color(0xFFFFFFFF),
    heroAccent = Color(0xFFBEF264),
    onHeroAccent = Color(0xFF1A2E05),
    popLime = Color(0xFFBEF264),
    onPopLime = Color(0xFF1A2E05),
    popForest = Color(0xFF1F5C3A),
    onPopForest = Color(0xFFFFFFFF),
    popOrange = Color(0xFFC2410C),
    onPopOrange = Color(0xFFFFFFFF),
    popGold = Color(0xFFF0B429),
    onPopGold = Color(0xFF2A1A00),
    popOlive = Color(0xFF556B2F),
    onPopOlive = Color(0xFFFFFFFF),
)

@Composable
fun rememberCashmereColors(dark: Boolean): CashmereColors = if (dark) DarkCashmere else LightCashmere

val LocalCashmereColors = staticCompositionLocalOf { LightCashmere }

/**
 * App type scale on the bundled Instrument grotesk. Display and titles are
 * semi-bold with tight tracking for a bolder, more energetic read; Urdu falls
 * back to Nastaliq through [urduAware].
 */
object CashmereType {
    val display = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 46.sp,
        lineHeight = 50.sp,
        letterSpacing = (-1.8).sp,
        fontFeatureSettings = "tnum",
    )
    val screenTitle = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.9).sp,
    )
    val cardTitle = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.2).sp,
    )
    val rowTitle = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.1).sp,
    )
    val body = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    val small = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 17.sp,
    )
    val count = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    )
    val section = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    )
    val chip = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.2.sp,
    )
    val button = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 18.sp,
    )
}

/** Deep crimson from the destructive hue, darkened until it reads as text. */
val CashmereError = Color(0xFFC0261B)

private val ArabicRange: CharRange = '\u0600'..'\u06FF'

/** Nastaliq for Urdu strings; the Latin faces carry no Arabic glyphs. */
fun urduAware(text: String, base: TextStyle): TextStyle =
    if (text.any { it in ArabicRange }) {
        base.copy(
            fontFamily = NooriNastaliq,
            fontSize = 16.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Normal,
        )
    } else {
        base
    }

/** White card on the lavender ground: hairline border, bold radius. */
@Composable
fun CashmereCard(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    padding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalCashmereColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(radius))
            .padding(padding),
        content = content,
    )
}

/** Labelled group of controls; the shared beat of settings and interview setup. */
@Composable
fun CashmereSection(
    label: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalCashmereColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = urduAware(label, CashmereType.section),
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            if (trailing != null) trailing()
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

/** The strongest action: near-black pill in light, cream pill in dark. */
@Composable
internal fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalCashmereColors.current
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (enabled) colors.primary else colors.surface)
            .border(1.dp, if (enabled) colors.primary else colors.border, RoundedCornerShape(26.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = urduAware(label, CashmereType.button),
            color = if (enabled) colors.onPrimary else colors.muted,
        )
    }
}

/** The quieter action: same pill, hairline only. */
@Composable
internal fun ActionChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCashmereColors.current
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = urduAware(label, CashmereType.button), color = colors.ink)
    }
}

/** Two-option control on the surface pill; replaces the glass toggle off-home. */
@Composable
fun CashmereSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCashmereColors.current
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(colors.surface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) colors.primary else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = urduAware(label, CashmereType.button),
                    color = if (selected) colors.onPrimary else colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Cashmere text field: white pill, hairline border that turns ink on focus and
 * brick on error, 56dp minimum, optional trailing control.
 */
@Composable
internal fun CashmereField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = LocalCashmereColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor = when {
        isError -> CashmereError
        focused -> colors.ink
        else -> colors.border
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .border(width = if (focused || isError) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = if (trailingIcon != null) 4.dp else 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty() && !placeholder.isNullOrEmpty()) {
                Text(
                    text = placeholder,
                    style = CashmereType.body,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = CashmereType.body.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.primary),
                visualTransformation = visualTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                keyboardActions = keyboardActions,
                interactionSource = interactionSource,
                modifier = Modifier
                    .fillMaxWidth()
                    .let { m -> if (focusRequester != null) m.focusRequester(focusRequester) else m },
            )
        }
        if (trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            trailingIcon()
        }
    }
}