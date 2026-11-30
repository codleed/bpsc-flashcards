package com.bpsc.flashcards.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Authentication state for the app. Guests are first-class: every launch signs
 * in anonymously when nothing else is signed in, so progress has a stable
 * users/{uid} document to sync to and can later be linked to a real account
 * (Google or email/password) without data loss. No phone auth — see the manual
 * setup checklist.
 */
sealed interface AuthState {
    /** Still restoring the persisted session. */
    data object Unknown : AuthState
    data object SignedOut : AuthState
    /** Anonymous session: fully usable, syncs under its own uid. */
    data class Guest(val uid: String) : AuthState
    data class SignedIn(val uid: String, val email: String?, val google: Boolean) : AuthState
}

/** What a sign-in attempt did, so the caller can react (e.g. re-merge progress). */
sealed interface SignInOutcome {
    /** Credential was linked onto the anonymous session — same uid, nothing lost. */
    data class Linked(val uid: String) : SignInOutcome
    /** The account already existed elsewhere; we signed into it (progress merges on pull). */
    data class SignedInExisting(val uid: String) : SignInOutcome
    data object Cancelled : SignInOutcome
    data class Failed(val reason: String) : SignInOutcome
}

class AuthStore(context: Context) {

    private val appContext = context.applicationContext
    private val auth: FirebaseAuth? =
        if (firebaseConfigured(appContext)) FirebaseAuth.getInstance() else null

    private val _state = MutableStateFlow<AuthState>(AuthState.Unknown)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _state.value = firebaseAuth.currentUser.toAuthState()
    }

    init {
        auth?.addAuthStateListener(listener)
        // Restore any persisted session synchronously; Unknown flips immediately.
        _state.value = auth?.currentUser.toAuthState()
    }

    fun clearError() {
        _error.value = null
    }

    val configured: Boolean get() = auth != null

    /** Anonymous sign-in if nothing is signed in yet. Safe to call on every launch. */
    suspend fun ensureSignedIn() {
        val a = auth ?: return
        if (a.currentUser != null) return
        runCatching { a.signInAnonymously().await() }
            .onFailure { _state.value = AuthState.SignedOut }
    }

    /** Google sign-in via Credential Manager. Links onto the guest session when possible. */
    suspend fun signInWithGoogle(context: Context): SignInOutcome {
        val a = auth ?: return notConfigured()
        // The Google leg has its own failure vocabulary (no credential, sheet
        // dismissed, unconfigured build). Routing it through userMessage() leaves
        // the raw exception text on screen, so map it with the Google-specific
        // mapper instead; Firebase-side credential failures keep userMessage().
        val token = runCatching { GoogleSignInHelper.fetchIdToken(context) }.getOrElse {
            val message = credentialErrorMessage(it)
            _error.value = message
            return SignInOutcome.Failed(message)
        }
        return signInWithCredential(a, GoogleAuthProvider.getCredential(token, null))
    }

    suspend fun signUpWithEmail(email: String, password: String): SignInOutcome {
        val a = auth ?: return notConfigured()
        val current = a.currentUser
        if (current != null && current.isAnonymous) {
            // Link the guest session to the new email account: same uid.
            return runCatching {
                current.linkWithCredential(EmailAuthProvider.getCredential(email, password)).await()
            }.fold(
                onSuccess = { SignInOutcome.Linked(it.user!!.uid) },
                onFailure = { collisionOrFailure(it, email, password) },
            )
        }
        return runCatching { a.createUserWithEmailAndPassword(email, password).await() }
            .fold(
                onSuccess = { SignInOutcome.Linked(it.user!!.uid) },
                onFailure = { SignInOutcome.Failed(userMessage(it)).also { o -> _error.value = (o as SignInOutcome.Failed).reason } },
            )
    }

    suspend fun signInWithEmail(email: String, password: String): SignInOutcome {
        val a = auth ?: return notConfigured()
        val current = a.currentUser
        if (current != null && current.isAnonymous) {
            return runCatching {
                current.linkWithCredential(EmailAuthProvider.getCredential(email, password)).await()
            }.fold(
                onSuccess = { SignInOutcome.Linked(it.user!!.uid) },
                onFailure = { collisionOrFailure(it, email, password) },
            )
        }
        return runCatching { a.signInWithEmailAndPassword(email, password).await() }
            .fold(
                onSuccess = { SignInOutcome.SignedInExisting(it.user!!.uid) },
                onFailure = { SignInOutcome.Failed(userMessage(it)).also { o -> _error.value = (o as SignInOutcome.Failed).reason } },
            )
    }

    /**
     * Link attempt failed: the usual cause is the account existing on another
     * device (FirebaseAuthUserCollisionException). In that case sign IN to the
     * existing account — progress merge then reconciles local and cloud.
     */
    private suspend fun collisionOrFailure(
        error: Throwable,
        email: String,
        password: String,
    ): SignInOutcome {
        if (error is FirebaseAuthUserCollisionException) {
            return runCatching { auth!!.signInWithEmailAndPassword(email, password).await() }
                .fold(
                    onSuccess = { SignInOutcome.SignedInExisting(it.user!!.uid) },
                    onFailure = { SignInOutcome.Failed(userMessage(it)) },
                )
        }
        val message = userMessage(error)
        _error.value = message
        return SignInOutcome.Failed(message)
    }

    private suspend fun signInWithCredential(a: FirebaseAuth, credential: com.google.firebase.auth.AuthCredential): SignInOutcome {
        val current = a.currentUser
        if (current != null && current.isAnonymous) {
            return runCatching { current.linkWithCredential(credential).await() }
                .fold(
                    onSuccess = { SignInOutcome.Linked(it.user!!.uid) },
                    onFailure = { e ->
                        if (e is FirebaseAuthUserCollisionException) {
                            runCatching { a.signInWithCredential(credential).await() }
                                .fold(
                                    onSuccess = { SignInOutcome.SignedInExisting(it.user!!.uid) },
                                    onFailure = { SignInOutcome.Failed(userMessage(it)) },
                                )
                        } else {
                            val message = userMessage(e)
                            _error.value = message
                            SignInOutcome.Failed(message)
                        }
                    },
                )
        }
        return runCatching { a.signInWithCredential(credential).await() }
            .fold(
                onSuccess = { SignInOutcome.SignedInExisting(it.user!!.uid) },
                onFailure = { SignInOutcome.Failed(userMessage(it)).also { o -> _error.value = (o as SignInOutcome.Failed).reason } },
            )
    }

    /**
     * Without google-services.json Firebase never initializes; say so instead of
     * silently doing nothing when the user taps sign-in.
     */
    private fun notConfigured(): SignInOutcome.Failed {
        val message = "Sign-in needs the Firebase app config (google-services.json) — not present in this build."
        _error.value = message
        return SignInOutcome.Failed(message)
    }

    /** Sign out, then quietly start a fresh anonymous session so the app stays usable. */
    fun signOut() {
        auth?.signOut()
        _error.value = null
    }

    fun signOutAndForget() {
        auth?.signOut()
        _state.value = AuthState.SignedOut
        _error.value = null
    }

    private fun FirebaseUser?.toAuthState(): AuthState = when {
        this == null -> AuthState.SignedOut
        isAnonymous -> AuthState.Guest(uid)
        else -> AuthState.SignedIn(
            uid = uid,
            email = providerData.firstOrNull { it.email != null }?.email,
            google = providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID },
        )
    }
}

/** Firebase errors into sentences a person can act on. Pure — unit-tested. */
fun userMessage(error: Throwable): String = when {
    error is FirebaseAuthUserCollisionException ->
        "That account already exists — sign in instead."
    error.message == null -> "Sign-in failed"
    error.message!!.contains("password is invalid", true) -> "Wrong email or password."
    error.message!!.contains("no user record", true) -> "No account for that email yet — sign up instead."
    error.message!!.contains("badly formatted", true) -> "That email address looks wrong."
    error.message!!.contains("network", true) -> "No connection — try again when you're online."
    else -> error.message!!
}

/** True when google-services.json was installed and Firebase initialized. */
internal fun firebaseConfigured(context: Context): Boolean =
    runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)