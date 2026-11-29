package com.bpsc.flashcards

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.bpsc.flashcards.data.AppPrefs
import com.bpsc.flashcards.data.CardsStatus
import com.bpsc.flashcards.data.QuestionsStore
import com.bpsc.flashcards.data.ThemeMode
import com.bpsc.flashcards.ui.DecksScreen
import com.bpsc.flashcards.ui.InterviewTab
import com.bpsc.flashcards.ui.theme.BpscFlashTheme
import com.bpsc.flashcards.ui.theme.LocalPaperColors
import com.bpsc.flashcards.ui.theme.rememberPaperColors

/**
 * DEBUG-ONLY harness for the mock-interview tab: the real DecksScreen with the
 * real interview tab inside, without the auth gate or any network. Lets the tab
 * be opened, tapped through and screenshot-checked on a fresh install.
 *
 * Not part of release builds: lives in src/debug and is listed only in
 * debug's manifest.
 */
class InterviewPreviewActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val questionsStore = QuestionsStore(applicationContext)
        val prefs = AppPrefs(applicationContext, false)

        setContent {
            val theme by prefs.theme.collectAsState()
            val dark = theme == ThemeMode.DARK
            BpscFlashTheme(darkTheme = dark) {
                val colors = rememberPaperColors(dark = dark)
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalPaperColors provides colors,
                    ) {
                        val decks by questionsStore.decks.collectAsState()
                        DecksScreen(
                            decks = decks,
                            states = emptyMap(),
                            cardsStatus = CardsStatus.Idle,
                            lang = com.bpsc.flashcards.data.AppLang.EN,
                            theme = theme,
                            showUpdate = false,
                            onToggleLang = {},
                            onToggleTheme = {},
                            onRefresh = {},
                            onOpenDeck = {},
                            onOpenCard = { _, _ -> },
                            interviewTab = {
                                val context = androidx.compose.ui.platform.LocalContext.current
                                val interviewPrefs = remember { com.bpsc.flashcards.interview.InterviewPrefs(context) }
                                val interviewHistory = remember { com.bpsc.flashcards.interview.InterviewHistoryStore(context) }
                                InterviewTab(
                                    decks = decks,
                                    pool = questionsStore.interviewPool(),
                                    repeated = questionsStore.interviewRepeated(),
                                    prefs = interviewPrefs,
                                    history = interviewHistory,
                                )
                            },
                            accountLabel = "Preview",
                        )
                    }
                }
            }
        }
    }
}