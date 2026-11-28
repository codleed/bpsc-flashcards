package com.bpsc.flashcards.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * One document per user: mastered card ids, the "again" set, the settings worth
 * carrying across devices, and the write time. Nothing else is stored.
 */
data class UserProgress(
    val mastered: Set<String> = emptySet(),
    val again: Set<String> = emptySet(),
    val lang: String? = null,
    val theme: String? = null,
    /** Server time this copy was last written; 0 for a never-synced local copy. */
    val updatedAt: Long = 0L,
)

/**
 * Merge rule for conflicts: the union of mastered/again ids wins (no mastered
 * card is ever lost), and for the scalar settings the copy with the later
 * updatedAt wins. Pure — unit-tested.
 */
fun mergeProgress(local: UserProgress, remote: UserProgress?): UserProgress {
    if (remote == null) return local
    val remoteIsNewer = remote.updatedAt > local.updatedAt
    return UserProgress(
        mastered = local.mastered + remote.mastered,
        again = local.again + remote.again,
        lang = if (remoteIsNewer) remote.lang ?: local.lang else local.lang,
        theme = if (remoteIsNewer) remote.theme ?: local.theme else local.theme,
        updatedAt = maxOf(local.updatedAt, remote.updatedAt),
    )
}

/**
 * Syncs [ProgressStore] with users/{uid}. Local state is always the working
 * copy: pushes are debounced (never one per tap) and also happen on app exit;
 * pulls happen on launch and whenever the signed-in uid changes. Failures are
 * swallowed — progress stays local and retries on the next change.
 */
class ProgressSyncer(
    private val context: android.content.Context,
    private val authStore: AuthStore,
    private val progressStore: ProgressStore,
    private val prefs: AppPrefs,
) {
    private val db: FirebaseFirestore? =
        if (firebaseConfigured(context)) FirebaseFirestore.getInstance() else null
    private var pushJob: Job? = null
    private var lastPulledUid: String? = null

    fun start(scope: CoroutineScope) {
        if (db == null) return
        scope.launch {
            authStore.state.collect { state ->
                val uid = when (state) {
                    is AuthState.Guest -> state.uid
                    is AuthState.SignedIn -> state.uid
                    else -> null
                }
                if (uid != null && uid != lastPulledUid) {
                    lastPulledUid = uid
                    runCatching { pull(uid) }
                    schedulePush(scope)
                }
            }
        }
        scope.launch {
            combine(
                progressStore.states,
                prefs.lang,
                prefs.theme,
            ) { _, _, _ -> Unit }.collect {
                schedulePush(scope)
            }
        }
    }

    private fun schedulePush(scope: CoroutineScope) {
        if (db == null) return
        pushJob?.cancel()
        pushJob = scope.launch {
            delay(PUSH_DEBOUNCE_MS)
            runCatching { flush() }
        }
    }

    /** Writes the current local state immediately (debounce cancel, app exit). */
    suspend fun flush() {
        val uid = currentUid() ?: return
        val doc = mapOf(
            "mastered" to progressStore.masteredIds().toList(),
            "again" to progressStore.againIds().toList(),
            "lang" to prefs.lang.value.name.lowercase(),
            "theme" to prefs.theme.value.name.lowercase(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        runCatching {
            db!!.collection("users").document(uid).set(doc).await()
        }
    }

    private suspend fun pull(uid: String) {
        val snap = runCatching {
            db!!.collection("users").document(uid).get().await()
        }.getOrNull() ?: return
        if (!snap.exists()) {
            // First sign-in: upload the local copy without overwriting anything.
            runCatching { flush() }
            return
        }
        val remote = UserProgress(
            mastered = strings(snap.get("mastered")),
            again = strings(snap.get("again")),
            lang = snap.getString("lang"),
            theme = snap.getString("theme"),
            updatedAt = (snap.getTimestamp("updatedAt") as? Timestamp)?.toDate()?.time ?: 0L,
        )
        apply(mergeProgress(localProgress(), remote))
    }

    /** Applies a merged copy to the local working state (and the settings prefs). */
    private fun apply(progress: UserProgress) {
        progressStore.applyProgress(progress.mastered, progress.again)
        progress.lang?.let { if (it != prefs.lang.value.name.lowercase()) prefs.setLang(appLang(it)) }
        progress.theme?.let { if (it != prefs.theme.value.name.lowercase()) prefs.setTheme(themeMode(it)) }
    }

    private fun localProgress(): UserProgress = UserProgress(
        mastered = progressStore.masteredIds(),
        again = progressStore.againIds(),
        lang = prefs.lang.value.name.lowercase(),
        theme = prefs.theme.value.name.lowercase(),
        updatedAt = 0L,
    )

    private fun currentUid(): String? = when (val state = authStore.state.value) {
        is AuthState.Guest -> state.uid
        is AuthState.SignedIn -> state.uid
        else -> null
    }

    private fun strings(value: Any?): Set<String> =
        (value as? List<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()

    private fun appLang(value: String) = if (value == "ur") AppLang.UR else AppLang.EN

    private fun themeMode(value: String) = if (value == "dark") ThemeMode.DARK else ThemeMode.LIGHT

    private companion object {
        const val PUSH_DEBOUNCE_MS = 3_000L
    }
}