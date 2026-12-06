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
 * Cashmere tokens (Better Design catalog) for the home screen: warm cream ground,
 * crisp white cards with hairline borders, flat near-black pill buttons and the
 * playful blue/green/orange/yellow/purple accent "pops".
 *
 * The system exports light values only, so the dark scheme below is the same
 * warm-neutral family (hue ~85) with the primary inverted to a cream pill.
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
    /** Main action fill (near-black pill in light, cream pill in dark). */
    val primary: Color,
    val onPrimary: Color,
    val success: Color,
    val popBlue: Color,
    val onPopBlue: Color,
    val popGreen: Color,
    val onPopGreen: Color,
    val popOrange: Color,
    val onPopOrange: Color,
    val popYellow: Color,
    val onPopYellow: Color,
    val popPurple: Color,
    val onPopPurple: Color,
) {
    /** Pop chips keep their light pairing in both themes: light ground, deep text. */
    fun pop(index: Int): Pair<Color, Color> = when (index % 5) {
        0 -> popBlue to onPopBlue
        1 -> popGreen to onPopGreen
        2 -> popOrange to onPopOrange
        3 -> popYellow to onPopYellow
        else -> popPurple to onPopPurple
    }
}

val LightCashmere = CashmereColors(
    ground = Color(0xFFF3F0EB),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF32302D),
    muted = Color(0xFF74716C),
    border = Color(0xFFE2DFD9),
    surface = Color(0xFFEBE7DF),
    surfaceAccent = Color(0xFFE7E2D9),
    primary = Color(0xFF1F1E1C),
    onPrimary = Color(0xFFFBFAF8),
    success = Color(0xFF05893E),
    popBlue = Color(0xFFCDE9FF),
    onPopBlue = Color(0xFF075EA9),
    popGreen = Color(0xFFC9F1D0),
    onPopGreen = Color(0xFF015D2D),
    popOrange = Color(0xFFFFDDCF),
    onPopOrange = Color(0xFFB93004),
    popYellow = Color(0xFFFDEEC1),
    onPopYellow = Color(0xFF845A0F),
    popPurple = Color(0xFFE5DFFF),
    onPopPurple = Color(0xFF624EB7),
)

val DarkCashmere = CashmereColors(
    ground = Color(0xFF201E1A),
    card = Color(0xFF282622),
    ink = Color(0xFFECE8E0),
    muted = Color(0xFF9C968A),
    border = Color(0xFF3B3833),
    surface = Color(0xFF302D29),
    surfaceAccent = Color(0xFF35322D),
    primary = Color(0xFFECE8E0),
    onPrimary = Color(0xFF211F1B),
    success = Color(0xFF2FBF6B),
    popBlue = Color(0xFFCDE9FF),
    onPopBlue = Color(0xFF075EA9),
    popGreen = Color(0xFFC9F1D0),
    onPopGreen = Color(0xFF015D2D),
    popOrange = Color(0xFFFFDDCF),
    onPopOrange = Color(0xFFB93004),
    popYellow = Color(0xFFFDEEC1),
    onPopYellow = Color(0xFF845A0F),
    popPurple = Color(0xFFE5DFFF),
    onPopPurple = Color(0xFF624EB7),
)

@Composable
fun rememberCashmereColors(dark: Boolean): CashmereColors = if (dark) DarkCashmere else LightCashmere

val LocalCashmereColors = staticCompositionLocalOf { LightCashmere }

/**
 * Home type scale on the app's bundled faces: Fraunces carries the display
 * identity, Instrument the interface text.
 */
object CashmereType {
    val display = TextStyle(
        fontFamily = FrauncesTitle,
        fontWeight = FontWeight.Medium,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1).sp,
        fontFeatureSettings = "tnum",
    )
    val screenTitle = TextStyle(
        fontFamily = FrauncesTitle,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    )
    val cardTitle = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
    )
    val rowTitle = TextStyle(
        fontFamily = Instrument,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 19.sp,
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

/** Deep brick from the destructive hue, darkened until it reads as text on cream. */
val CashmereError = Color(0xFFB2300A)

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

/** White card on the cream ground: hairline border, Cashmere radius. */
@Composable
fun CashmereCard(
    modifier: Modifier = Modifier,
    radius: Dp = 20.dp,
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
            .clip(RoundedCornerShape(20.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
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
            .clip(RoundedCornerShape(24.dp))
            .background(if (enabled) colors.primary else colors.surface)
            .border(1.dp, if (enabled) colors.primary else colors.border, RoundedCornerShape(24.dp))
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
            .clip(RoundedCornerShape(24.dp))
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
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(width = if (focused || isError) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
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