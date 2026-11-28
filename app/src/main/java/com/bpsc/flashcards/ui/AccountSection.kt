package com.bpsc.flashcards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.bpsc.flashcards.data.AuthState
import com.bpsc.flashcards.ui.theme.LocalPaperColors
import com.bpsc.flashcards.ui.theme.PaperType

/**
 * The ACCOUNT block at the top of the settings list. App chrome stays English in
 * every language (same rule as the rest of the app), so no Urdu strings here.
 */
@Composable
fun AccountSection(
    authState: AuthState,
    authError: String?,
    onGoogleSignIn: () -> Unit,
    onEmailSignIn: (email: String, password: String, signUp: Boolean) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEmailDialog by remember { mutableStateOf(false) }

    Column(modifier.fillMaxWidth()) {
        Text("ACCOUNT", style = PaperType.micro, color = LocalPaperColors.current.ink)
        Spacer(Modifier.height(8.dp))
        when (authState) {
            is AuthState.SignedIn -> {
                Text(
                    "Signed in" + (authState.email?.let { " as $it" } ?: authState.google.let { if (it) " with Google" else "" }),
                    style = PaperType.title,
                    color = LocalPaperColors.current.ink,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Your mastered cards and streak sync to this account across devices.",
                    style = PaperType.small,
                    color = LocalPaperColors.current.ink,
                )
                Spacer(Modifier.height(12.dp))
                ActionChip("Sign out", onClick = onSignOut)
            }

            is AuthState.Guest -> {
                Text("Guest mode", style = PaperType.title, color = LocalPaperColors.current.ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Everything works without an account. Sign in to sync progress across " +
                        "devices and keep it safe — your current progress carries over.",
                    style = PaperType.small,
                    color = LocalPaperColors.current.ink,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionChip("Continue with Google", onClick = onGoogleSignIn)
                    ActionChip("Use email", onClick = { showEmailDialog = true })
                }
            }

            is AuthState.SignedOut, AuthState.Unknown -> {
                Text(
                    if (authState is AuthState.Unknown) "Checking your session…" else "Sign in to sync progress across devices.",
                    style = PaperType.title,
                    color = LocalPaperColors.current.ink,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionChip("Continue with Google", onClick = onGoogleSignIn)
                    ActionChip("Use email", onClick = { showEmailDialog = true })
                }
            }
        }
        authError?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = PaperType.small, color = MaterialTheme.colorScheme.error)
        }
    }

    if (showEmailDialog) {
        EmailSignInDialog(
            error = authError,
            onSubmit = { email, password, signUp ->
                showEmailDialog = false
                onEmailSignIn(email, password, signUp)
            },
            onDismiss = { showEmailDialog = false },
        )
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
    ) {
        Text(label, style = PaperType.small, color = colors.ink)
    }
}

@Composable
private fun EmailSignInDialog(
    error: String?,
    onSubmit: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signUp by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (signUp) "Create your account" else "Sign in") },
        text = {
            Column {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { signUp = !signUp }) {
                    Text(if (signUp) "I already have an account" else "New here? Create an account")
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = PaperType.small, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(email.trim(), password, signUp) },
                enabled = email.isNotBlank() && password.length >= 6,
            ) {
                Text(if (signUp) "Create account" else "Sign in")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}