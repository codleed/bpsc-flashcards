package com.bpsc.flashcards.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bpsc.flashcards.R
import com.bpsc.flashcards.ui.theme.LocalPaperColors
import com.bpsc.flashcards.ui.theme.PaperType

/**
 * The app's entry point. The deck screens exist only behind it: sign in or sign
 * up (Google or email), and everything the account unlocks — cross-device
 * progress sync — is on from the first launch. Sign-out returns here.
 *
 * Deliberately flat: paper page, floral wash, ink pill, bordered chips — the
 * app's design language without the liquid-glass backdrop, so the first frame
 * after launch stays cheap (backdrop sampling at startup cost seconds on
 * low-end devices).
 */
@Composable
fun AuthScreen(
    onGoogleSignIn: () -> Unit,
    onEmailSignIn: (email: String, password: String, signUp: Boolean) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPaperColors.current
    var signUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Box(modifier.fillMaxSize().background(colors.paper)) {
        Image(
            painter = painterResource(R.drawable.interview_background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.7f),
        )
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

            SegmentedSwitch(
                options = listOf("Sign in", "Sign up"),
                selectedIndex = if (signUp) 1 else 0,
                onSelect = {
                    signUp = it == 1
                    password = ""
                },
            )

            Spacer(Modifier.height(26.dp))
            Text("EMAIL", style = PaperType.micro, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))
            Text("PASSWORD", style = PaperType.micro, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (signUp) {
                Spacer(Modifier.height(6.dp))
                Text("At least 6 characters.", style = PaperType.small, color = colors.ink)
            }

            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                label = if (signUp) "Create account" else "Sign in",
                enabled = email.isNotBlank() && password.length >= 6,
                onClick = { onEmailSignIn(email.trim(), password, signUp) },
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
                Text(it, style = PaperType.small, color = MaterialTheme.colorScheme.error)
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

/** Two-option segmented switch in the app's rounded language (no glass, no backdrop). */
@Composable
private fun SegmentedSwitch(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val colors = LocalPaperColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(25.dp))
            .border(1.dp, colors.muted, RoundedCornerShape(25.dp))
            .padding(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(21.dp))
                    .background(if (selected) colors.ink else colors.paper.copy(alpha = 0f))
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = PaperType.small,
                    color = if (selected) colors.paper else colors.ink,
                )
            }
        }
    }
}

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
            .background(colors.ink.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = PaperType.small, color = colors.paper)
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



