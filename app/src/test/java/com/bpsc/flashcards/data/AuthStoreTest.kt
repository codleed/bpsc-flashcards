package com.bpsc.flashcards.data

import com.google.firebase.auth.FirebaseAuthUserCollisionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure error-mapping tests; the Firebase flows themselves need a device/emulator. */
class AuthStoreTest {

    @Test
    fun `collision errors tell the user to sign in`() {
        assertEquals(
            "That account already exists — sign in instead.",
            userMessage(FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", "collision")),
        )
    }

    @Test
    fun `common auth errors map to plain sentences`() {
        assertEquals("Wrong email or password.", userMessage(Throwable("The password is invalid or the user does not have a password.")))
        assertEquals("No account for that email yet — sign up instead.", userMessage(Throwable("There is no user record corresponding to this identifier.")))
        assertEquals("That email address looks wrong.", userMessage(Throwable("The email address is badly formatted.")))
        assertEquals("No connection — try again when you're online.", userMessage(Throwable("A network error (such as timeout) occurred.")))
        assertEquals("Sign-in failed", userMessage(Throwable()))
        assertTrue(userMessage(Throwable("something odd")).contains("something odd"))
    }

    @Test
    fun `credential manager cancellations are quiet, other failures explained`() {
        // No credential is NOT a cancellation: it names the signing-key /
        // no-account causes so the raw exception text never reaches the screen.
        assertTrue(
            credentialErrorMessage(androidx.credentials.exceptions.NoCredentialException())
                .contains("signing key"),
        )
        assertEquals(
            "Sign-in cancelled",
            credentialErrorMessage(androidx.credentials.exceptions.GetCredentialCancellationException()),
        )
        assertEquals(
            "Google sign-in is not configured (missing google-services.json)",
            credentialErrorMessage(IllegalStateException("Google sign-in is not configured (missing google-services.json)")),
        )
        assertTrue(credentialErrorMessage(IllegalStateException()).isNotBlank())
    }
}