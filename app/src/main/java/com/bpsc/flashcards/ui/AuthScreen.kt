package com.bpsc.flashcards.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bpsc.flashcards.R
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.bpsc.flashcards.ui.theme.LightPaper
import com.bpsc.flashcards.ui.theme.LocalPaperColors
import com.bpsc.flashcards.ui.theme.PaperType

/** Readable deep brick red on warm paper; used for validation + server errors. */
private val PaperError = Color(0xFF9E2B25)

/** Auth fields share the app's sand-pill shape (see the home search field). */
private val PaperFieldShape = RoundedCornerShape(24.dp)

private val PasswordMinLength = 6

/**
 * The app's entry point. The deck screens exist only behind it: sign in or sign
 * up (Google or email), and everything the account unlocks — cross-device
 * progress sync — is on from the first launch. Sign-out returns here.
 *
 * Mostly flat: paper page, floral wash, ink pill, bordered chips — the app's
 * design language. One exception, per the shared Settings control, is the
 * sign-in/sign-up [GlassToggle]; it samples only the page recorded in its own
 * small `rememberLayerBackdrop`, never the whole screen.
 *
 * The page is always light paper, in both app themes, and says so explicitly:
 * `LocalPaperColors` is *not* supplied by the theme for this screen. Text
 * fields are styled with the paper tokens too — never the inherited Material
 * `onSurface`, which is cream in dark theme and invisible on paper.
 */
@Composable
fun AuthScreen(
    onGoogleSignIn: () -> Unit,
    onEmailSignIn: (email: String, password: String, signUp: Boolean) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    /** Called as the user edits, so stale server errors can be cleared. */
    onEdit: () -> Unit = {},
) {
    CompositionLocalProvider(LocalPaperColors provides LightPaper) {
        AuthContent(
            onGoogleSignIn = onGoogleSignIn,
            onEmailSignIn = onEmailSignIn,
            error = error,
            modifier = modifier,
            onEdit = onEdit,
        )
    }
}

@Composable
private fun AuthContent(
    onGoogleSignIn: () -> Unit,
    onEmailSignIn: (email: String, password: String, signUp: Boolean) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit = {},
) {
    val colors = LocalPaperColors.current
    var signUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var submitAttempted by remember { mutableStateOf(false) }

    val keyboard = LocalSoftwareKeyboardController.current
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }

    val emailError: String? = when {
        !submitAttempted -> null
        email.isBlank() -> "Enter your email address."
        !isValidEmail(email) -> "That email address doesn't look right."
        else -> null
    }
    val passwordError: String? =
        if (submitAttempted && password.length < PasswordMinLength) "At least 6 characters." else null

    val canSubmit = email.isNotBlank() && password.length >= PasswordMinLength

    fun submit() {
        submitAttempted = true
        // Re-check here so the keyboard "Done" key can't bypass a disabled button.
        if (!isValidEmail(email) || email.isBlank() || password.length < PasswordMinLength) return
        keyboard?.hide()
        onEmailSignIn(email.trim(), password, signUp)
    }

    // Liquid-glass toggle (same as Settings): samples only the page behind it,
    // recorded in its own backdrop layer, never itself.
    val pageColor = colors.paper
    val authBackdropDraw: ContentDrawScope.() -> Unit = remember {
        { drawRect(pageColor); drawContent() }
    }
    val authBackdrop = rememberLayerBackdrop(onDraw = authBackdropDraw)

    Box(modifier.fillMaxSize().background(colors.paper)) {
        Box(Modifier.fillMaxSize().layerBackdrop(authBackdrop)) {
            Image(
                painter = painterResource(R.drawable.interview_background),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.7f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 460.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Text("BPSC Flashcards", style = PaperType.eyebrow, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(
                if (signUp) "Create your account" else "Sign in",
                style = PaperType.title,
                color = colors.ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "One account, every device — your mastered cards and settings follow you.",
                style = PaperType.small,
                color = colors.ink,
            )
            Spacer(Modifier.height(26.dp))

            GlassToggle(
                options = listOf("Sign in", "Sign up"),
                checked = signUp,
                colors = colors,
                backdrop = authBackdrop,
                onCheckedChange = { on ->
                    if (on != signUp) {
                        signUp = on
                        password = ""
                        showPassword = false
                        submitAttempted = false
                        onEdit()
                    }
                },
            )

            Spacer(Modifier.height(26.dp))
            Text("EMAIL", style = PaperType.micro, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            PaperField(
                value = email,
                onValueChange = {
                    email = it
                    onEdit()
                },
                placeholder = "name@example.com",
                isError = emailError != null,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                focusRequester = emailFocus,
            )
            FieldMessage(text = emailError, style = PaperType.small)

            Spacer(Modifier.height(16.dp))
            Text("PASSWORD", style = PaperType.micro, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            PaperField(
                value = password,
                onValueChange = {
                    password = it
                    onEdit()
                },
                placeholder = if (signUp) "At least 6 characters" else "Enter your password",
                isError = passwordError != null,
                visualTransformation =
                    if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(onDone = { submit() }),
                focusRequester = passwordFocus,
                trailingIcon = {
                    IconButton(
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (showPassword) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                            ),
                            contentDescription = if (showPassword) "Hide password" else "Show password",
                            tint = colors.muted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
            when {
                passwordError != null -> FieldMessage(text = passwordError, style = PaperType.small)
                signUp -> FieldMessage(text = "At least 6 characters.", style = PaperType.small, muted = true)
            }

            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                label = if (signUp) "Create account" else "Sign in",
                enabled = canSubmit,
                onClick = { submit() },
            )

            Spacer(Modifier.height(24.dp))
            Text(
                "or",
                style = PaperType.micro,
                color = colors.ink,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            ActionChip(
                label = "Continue with Google",
                onClick = onGoogleSignIn,
                modifier = Modifier.fillMaxWidth(),
            )

            error?.let {
                Spacer(Modifier.height(18.dp))
                Text(it, style = PaperType.small, color = PaperError)
            }

            Spacer(Modifier.height(28.dp))
            Text(
                "Everything is private to your account. Signing in is what lets a new phone " +
                    "pick up where this one left off.",
                style = PaperType.small,
                color = colors.ink,
            )
        }
    }
}

/** One-line helper/error slot under a field; `muted` for neutral hints. */
@Composable
private fun FieldMessage(
    text: String?,
    style: androidx.compose.ui.text.TextStyle,
    muted: Boolean = false,
) {
    if (text == null) return
    val colors = LocalPaperColors.current
    Text(
        text = text,
        style = style,
        color = if (muted) colors.muted else PaperError,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
    )
}

/**
 * Paper text field: sand pill, ink text, muted placeholder, green caret,
 * hairline border that turns ink on focus and red on error. 56dp tall at
 * normal text, grows with larger system text; trailing slot for controls.
 */
@Composable
private fun PaperField(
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
    val colors = LocalPaperColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor = when {
        isError -> PaperError
        focused -> colors.ink
        else -> colors.muted.copy(alpha = 0.55f)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PaperFieldShape)
            .background(colors.sand)
            .border(
                width = if (focused || isError) 1.5.dp else 1.dp,
                color = borderColor,
                shape = PaperFieldShape,
            )
            .padding(
                start = 16.dp,
                end = if (trailingIcon != null) 4.dp else 16.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty() && !placeholder.isNullOrEmpty()) {
                Text(
                    text = placeholder,
                    style = PaperType.search,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = PaperType.search.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.greenText),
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

/** Loose email check to catch obvious typos before hitting Firebase. */
private fun isValidEmail(email: String): Boolean =
    android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

/** Ink pill: the app's strongest action surface, full width. */
@Composable
internal fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalPaperColors.current
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(if (enabled) colors.ink else colors.sand)
            .border(
                width = 1.dp,
                color = if (enabled) colors.ink else colors.muted.copy(alpha = 0.4f),
                shape = RoundedCornerShape(28.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = PaperType.small, color = if (enabled) colors.paper else colors.muted)
    }
}

/** Paper-styled action chip; same rounded language as the glass toggles. */
@Composable
internal fun ActionChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPaperColors.current
    Box(
        modifier
            .clip(RoundedCornerShape(21.dp))
            .border(1.dp, colors.muted, RoundedCornerShape(21.dp))
            .background(colors.paper.copy(alpha = 0.6f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = PaperType.small, color = colors.ink)
    }
}
