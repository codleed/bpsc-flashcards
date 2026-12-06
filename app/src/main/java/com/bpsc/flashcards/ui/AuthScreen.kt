package com.bpsc.flashcards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bpsc.flashcards.R
import com.bpsc.flashcards.ui.theme.ActionChip
import com.bpsc.flashcards.ui.theme.CashmereCard
import com.bpsc.flashcards.ui.theme.CashmereError
import com.bpsc.flashcards.ui.theme.CashmereField
import com.bpsc.flashcards.ui.theme.CashmereSegmented
import com.bpsc.flashcards.ui.theme.CashmereType
import com.bpsc.flashcards.ui.theme.LightCashmere
import com.bpsc.flashcards.ui.theme.LocalCashmereColors
import com.bpsc.flashcards.ui.theme.PrimaryButton

private val PasswordMinLength = 6

/**
 * The app's entry point. The deck screens exist only behind it: sign in or sign
 * up (Google or email), and everything the account unlocks — cross-device
 * progress sync — is on from the first launch. Sign-out returns here.
 *
 * Cashmere like the rest of the app: cream page, white field card, near-black
 * pill action. The page is always light, in both app themes, and says so
 * explicitly: the entry surface stays one stable colour whichever theme the
 * user picks inside.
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
    CompositionLocalProvider(LocalCashmereColors provides LightCashmere) {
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
    val colors = LocalCashmereColors.current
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

    Box(
        modifier
            .fillMaxSize()
            .background(colors.ground),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 460.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
        ) {
            Text(
                if (signUp) "Create your account" else "Sign in",
                style = CashmereType.screenTitle,
                color = colors.ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Your cards, on every device.",
                style = CashmereType.small,
                color = colors.muted,
            )
            Spacer(Modifier.height(24.dp))

            CashmereSegmented(
                options = listOf("Sign in", "Sign up"),
                selectedIndex = if (signUp) 1 else 0,
                onSelect = { index ->
                    val on = index == 1
                    if (on != signUp) {
                        signUp = on
                        password = ""
                        showPassword = false
                        submitAttempted = false
                        onEdit()
                    }
                },
            )

            Spacer(Modifier.height(18.dp))
            CashmereCard(padding = PaddingValues(16.dp)) {
                Text("Email", style = CashmereType.small, color = colors.ink)
                Spacer(Modifier.height(8.dp))
                CashmereField(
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
                if (emailError != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(emailError, style = CashmereType.small, color = CashmereError)
                }

                Spacer(Modifier.height(16.dp))
                Text("Password", style = CashmereType.small, color = colors.ink)
                Spacer(Modifier.height(8.dp))
                CashmereField(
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
                            modifier = Modifier.size(48.dp),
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
                    passwordError != null -> {
                        Spacer(Modifier.height(6.dp))
                        Text(passwordError, style = CashmereType.small, color = CashmereError)
                    }

                    signUp -> {
                        Spacer(Modifier.height(6.dp))
                        Text("At least 6 characters.", style = CashmereType.small, color = colors.muted)
                    }
                }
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
                style = CashmereType.small,
                color = colors.muted,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            ActionChip(
                label = "Use Google",
                onClick = onGoogleSignIn,
                modifier = Modifier.fillMaxWidth(),
            )

            error?.let {
                Spacer(Modifier.height(18.dp))
                Text(it, style = CashmereType.small, color = CashmereError)
            }

            Spacer(Modifier.height(28.dp))
            Text(
                "Private to your account. Works on any phone.",
                style = CashmereType.small,
                color = colors.muted,
            )
        }
    }
}

/** Loose email check to catch obvious typos before hitting Firebase. */
private fun isValidEmail(email: String): Boolean =
    android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()