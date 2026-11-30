package com.bpsc.flashcards

import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.bpsc.flashcards.data.Analytics
import com.bpsc.flashcards.data.AppLang
import com.bpsc.flashcards.data.AppPrefs
import com.bpsc.flashcards.data.AppUpdater
import com.bpsc.flashcards.data.AuthState
import com.bpsc.flashcards.data.AuthStore
import com.bpsc.flashcards.data.CardsStatus
import com.bpsc.flashcards.data.CardStatus
import com.bpsc.flashcards.data.InstallTracker
import com.bpsc.flashcards.data.ProgressStore
import com.bpsc.flashcards.data.ProgressSyncer
import com.bpsc.flashcards.data.QuestionsStore
import com.bpsc.flashcards.data.SyncStatus
import com.bpsc.flashcards.data.ThemeMode
import com.bpsc.flashcards.data.toCardsStatus
import com.bpsc.flashcards.data.UpdateStatus
import com.bpsc.flashcards.ui.AuthScreen
import com.bpsc.flashcards.ui.DecksScreen
import com.bpsc.flashcards.ui.InterviewTab
import com.bpsc.flashcards.ui.StudyScreen
import com.bpsc.flashcards.ui.theme.BpscFlashTheme
import com.bpsc.flashcards.ui.theme.DarkPaper
import com.bpsc.flashcards.ui.theme.LightPaper
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var syncer: ProgressSyncer

    // App going to the background is the other push point (the debounced one
    // covers taps); a failure here just means the next change tries again.
    override fun onStop() {
        super.onStop()
        if (::syncer.isInitialized) lifecycleScope.launch { syncer.flush() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val questionsStore = QuestionsStore(applicationContext)
        val authStore = AuthStore(applicationContext)
        // The bank must load first: its ids drive the one-time legacy-key
        // migration for progress saved before cards got content-derived ids.
        val store = ProgressStore(applicationContext, questionsStore.legacyProgressIds())
        val updater = AppUpdater(applicationContext)
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_MASK
        val prefs = AppPrefs(applicationContext, systemDark)
        syncer = ProgressSyncer(applicationContext, authStore, store, prefs)
        // Anonymous, opt-in install counting; no-op unless the user enabled it.
        lifecycleScope.launch { InstallTracker.onAppStart(applicationContext) }
        // Analytics rides the same consent flag: collection stays off until the
        // user turns the Privacy toggle on, here or in Settings.
        Analytics.start(applicationContext, InstallTracker.isConsented(applicationContext))
        val animationsOff = Settings.Global.getFloat(
            contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
        syncer.start(lifecycleScope)

        setContent {
            val lang by prefs.lang.collectAsState()
            val theme by prefs.theme.collectAsState()
            val authState by authStore.state.collectAsState()
            val authError by authStore.error.collectAsState()
            // App chrome stays English in every language; `lang` only flips card text.
            BpscFlashTheme(darkTheme = theme == ThemeMode.DARK) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    // The app lives behind the auth screen: signed out (or still
                    // restoring the session) shows it, and only a signed-in
                    // session opens the decks.
                    when (authState) {
                        is AuthState.SignedIn, is AuthState.Guest -> AppRoot(
                            store = questionsStore,
                            progressStore = store,
                            authStore = authStore,
                            prefs = prefs,
                            updater = updater,
                            lang = lang,
                            theme = theme,
                            reduceMotion = animationsOff,
                        )

                        is AuthState.Unknown -> Unit

                        is AuthState.SignedOut -> AuthScreen(
                            onGoogleSignIn = {
                                authStore.clearError()
                                lifecycleScope.launch { authStore.signInWithGoogle(this@MainActivity) }
                            },
                            onEmailSignIn = { email, password, signUp ->
                                authStore.clearError()
                                lifecycleScope.launch {
                                    if (signUp) authStore.signUpWithEmail(email, password)
                                    else authStore.signInWithEmail(email, password)
                                }
                            },
                            error = authError,
                            onEdit = { authStore.clearError() },
                        )
                    }
                }
            }
        }
    }
}

data class StudyTarget(val deckId: Int, val cardId: String? = null)

@Composable
fun AppRoot(
    store: QuestionsStore,
    progressStore: ProgressStore,
    authStore: AuthStore,
    prefs: AppPrefs,
    updater: AppUpdater,
    lang: AppLang,
    theme: ThemeMode,
    reduceMotion: Boolean,
) {
    val decks by store.decks.collectAsState()
    val states by progressStore.states.collectAsState()
    val cardsStatus by store.status.map { it.toCardsStatus() }
        .collectAsState(initial = CardsStatus.Idle)
    // Raw sync state, for one analytics event per sync outcome (the mapped
    // CardsStatus is the same facts in the UI's shape).
    val syncStatus by store.status.collectAsState(initial = SyncStatus.Idle)
    val authState by authStore.state.collectAsState()
    val updateStatus by updater.status.collectAsState()
    val updateRelease by updater.release.collectAsState()
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<StudyTarget?>(null) }
    var updateDismissed by remember { mutableStateOf(false) }

    // Preferences become user properties so the console can segment by language
    // and theme without the app ever sending the content itself.
    LaunchedEffect(lang) { Analytics.userProperty("app_language", if (lang == AppLang.UR) "urdu" else "english") }
    LaunchedEffect(theme) {
        Analytics.userProperty("app_theme", if (theme == ThemeMode.DARK) "dark" else "light")
    }

    // Deck list vs. study screen: the two full-screen surfaces of the app.
    LaunchedEffect(target) {
        Analytics.screen(if (target == null) "decks" else "study")
    }

    // One event per sync outcome: fresh cards applied, or the sync failed.
    LaunchedEffect(syncStatus) {
        when (val s = syncStatus) {
            is SyncStatus.Synced -> Analytics.contentSynced(s.changed, s.total)
            is SyncStatus.Stale -> Analytics.log("content_sync_failed")
            else -> Unit
        }
    }

    // The window is edge-to-edge on Android 15 (targetSdk 35), so the system bar
    // icons need to flip with in-app light/dark — the activity theme stays light.
    val view = LocalView.current
    LaunchedEffect(theme) {
        val window = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            val light = theme != ThemeMode.DARK
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
        // targetSdk 35 draws edge-to-edge; match the 3-button nav strip to the
        // home paper instead of leaving the light theme's grey strip under a dark app.
        window.navigationBarColor = (if (theme == ThemeMode.DARK) DarkPaper.paper else LightPaper.paper).toArgb()
        window.isNavigationBarContrastEnforced = false
    }

    // Pull the newest cards (Firestore delta, or the hosted-JSON fallback) and check
    // for a newer app version whenever we land on the deck list. Both are network
    // calls that never block the UI.
    LaunchedEffect(target) {
        if (target == null) {
            scope.launch { store.sync() }
            updater.check()
        }
    }

    val open = target
    if (open == null) {
        DecksScreen(
            decks = decks,
            states = states,
            cardsStatus = cardsStatus,
            lang = lang,
            theme = theme,
            updateRelease = updateRelease,
            updateStatus = updateStatus,
            showUpdate = !updateDismissed && updateRelease != null,
            onToggleLang = { prefs.toggleLang() },
            onToggleTheme = { prefs.toggleTheme() },
            onRefresh = { scope.launch { store.sync() } },
            onOpenDeck = { deckId ->
                Analytics.deckOpen(deckId, fromSearch = false)
                target = StudyTarget(deckId)
            },
            onOpenCard = { deckId, cardId ->
                // Search hits land mid-deck: same event, different entry point.
                Analytics.deckOpen(deckId, fromSearch = true)
                target = StudyTarget(deckId, cardId)
            },
            onDownloadUpdate = { updateRelease?.let { scope.launch { updater.download(it) } } },
            onInstallUpdate = {
                (updateStatus as? UpdateStatus.Downloaded)?.let { updater.install(it.file) }
            },
            onDismissUpdate = { updateDismissed = true },
            interviewTab = {
                val context = LocalContext.current
                val interviewPrefs = remember { com.bpsc.flashcards.interview.InterviewPrefs(context) }
                val interviewHistory = remember { com.bpsc.flashcards.interview.InterviewHistoryStore(context) }
                InterviewTab(
                    decks = decks,
                    pool = store.interviewPool(),
                    repeated = store.interviewRepeated(),
                    prefs = interviewPrefs,
                    history = interviewHistory,
                )
            },
            accountLabel = when (val auth = authState) {
                is AuthState.SignedIn -> auth.email ?: "Signed in with Google"
                is AuthState.Guest -> "Guest"
                else -> null
            },
            onSignOut = { authStore.signOut() },
        )
    } else {
        val deck = remember(open.deckId) { store.deck(open.deckId) }
        BackHandler { target = null }
        StudyScreen(
            deck = deck,
            states = states,
            lang = lang,
            reduceMotion = reduceMotion,
            onMark = { id, status ->
                Analytics.studyMark(deckId = open.deckId, known = status == CardStatus.KNOWN)
                progressStore.mark(id, status)
            },
            onResetDeck = { progressStore.resetDeck(deck) },
            onExit = { target = null },
            startCardId = open.cardId,
        )
    }
}