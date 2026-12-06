package com.bpsc.flashcards.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.bpsc.flashcards.data.Deck
import com.bpsc.flashcards.interview.DurationMinutes
import com.bpsc.flashcards.interview.InterviewUiState
import com.bpsc.flashcards.interview.LangMode
import com.bpsc.flashcards.interview.TranscriptTurn
import com.bpsc.flashcards.interview.ScorecardQuestionResult
import com.bpsc.flashcards.interview.StoredInterview
import com.bpsc.flashcards.ui.theme.ActionChip
import com.bpsc.flashcards.ui.theme.CashmereCard
import com.bpsc.flashcards.ui.theme.CashmereError
import com.bpsc.flashcards.ui.theme.CashmereField
import com.bpsc.flashcards.ui.theme.CashmereSection
import com.bpsc.flashcards.ui.theme.CashmereType
import com.bpsc.flashcards.ui.theme.LocalCashmereColors
import com.bpsc.flashcards.ui.theme.PrimaryButton
import com.bpsc.flashcards.ui.theme.urduAware
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The mock-interview surfaces, drawn in the app's Cashmere material: cream
 * ground, white hairline cards, Instrument text, near-black pills.
 * [PrimaryButton], [ActionChip], [CashmereSection] and [CashmereType] are the
 * shared pieces, so the tab belongs to the same app as the deck list.
 */

/** Bottom clearance so the last control sits above the glass navigation bar. */
private val BottomBarClearance = 124.dp

// ---------------------------------------------------------------- chrome

/** Shared chrome for the interview screens: eyebrow-free title, then content. */
@Composable
private fun InterviewPage(
    title: String,
    subtitle: String? = null,
    titleStyle: androidx.compose.ui.text.TextStyle = CashmereType.screenTitle,
    content: @Composable () -> Unit,
) {
    val colors = LocalCashmereColors.current
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 460.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                // The safe-drawing insets are already consumed by the tab that
                // hosts us, so this has to clear the bottom bar by hand — the
                // same 124dp the deck list and preferences use.
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = BottomBarClearance),
        ) {
            Text(title, style = titleStyle, color = colors.ink)
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = CashmereType.small, color = colors.muted)
            }
            Spacer(Modifier.height(22.dp))
            content()
        }
    }
}

/** Small text action used inside a section header, not a full-width chip. */
@Composable
private fun TinyAction(label: String, onClick: () -> Unit) {
    val colors = LocalCashmereColors.current
    Text(
        label,
        style = CashmereType.small,
        color = colors.muted,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

/** The radio: ring in ink, near-black dot when chosen. */
@Composable
private fun RadioDot(selected: Boolean) {
    val colors = LocalCashmereColors.current
    Box(
        Modifier
            .size(20.dp)
            .clip(CircleShape)
            .border(1.5.dp, if (selected) colors.ink else colors.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            )
        }
    }
}

/** One tappable choice: radio, heading, and an optional supporting line. */
@Composable
private fun ChoiceRow(
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    supporting: String? = null,
) {
    val colors = LocalCashmereColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioDot(selected)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = urduAware(title, CashmereType.body), color = colors.ink)
            if (supporting != null) {
                Text(supporting, style = urduAware(supporting, CashmereType.small), color = colors.muted)
            }
        }
        if (selected) {
            Text("chosen", style = CashmereType.small, color = colors.muted)
        }
    }
}

/** Half-height rule the sections sit on. */
@Composable
private fun StatusDot(color: Color) {
    Box(
        Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color),
    )
}

// ---------------------------------------------------------------- setup

@Composable
fun InterviewSetupScreen(
    decks: List<Deck>,
    langMode: LangMode,
    duration: DurationMinutes,
    selectedDeckIds: Set<Int>,
    apiKey: String,
    hasApiKey: Boolean,
    onLangMode: (LangMode) -> Unit,
    onDuration: (DurationMinutes) -> Unit,
    onToggleDeck: (Int) -> Unit,
    onApiKey: (String) -> Unit,
    onStart: () -> Unit,
    onHistory: () -> Unit,
) {
    val colors = LocalCashmereColors.current
    InterviewPage(
        title = "Set up your panel",
        subtitle = "Your key, your voice, your decks.",
    ) {
        // --- language -------------------------------------------------------
        CashmereSection("Language") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(
                    LangMode.ENGLISH to ("English" to "The panel speaks English"),
                    LangMode.URDU to ("اردو" to "پینل اردو میں سوال پوچھے گا"),
                    LangMode.FOLLOW_ME to ("Follow me" to "English by default, mirrors your Urdu"),
                ).forEach { (mode, pair) ->
                    ChoiceRow(
                        selected = mode == langMode,
                        title = pair.first,
                        supporting = pair.second,
                        onClick = { onLangMode(mode) },
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // --- length ---------------------------------------------------------
        CashmereSection("Length") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    DurationMinutes.FIVE to "5 min",
                    DurationMinutes.SEVEN to "7 min",
                    DurationMinutes.TEN to "10 min",
                ).forEach { (value, label) ->
                    val selected = value == duration
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (selected) colors.primary else colors.surface)
                            .clickable { onDuration(value) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = CashmereType.body,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) colors.onPrimary else colors.ink,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val count = duration.questionCount - 2
            Text(
                "$count questions, plus the introduction and the closing.",
                style = CashmereType.small,
                color = colors.muted,
            )
        }

        Spacer(Modifier.height(14.dp))

        // --- decks ----------------------------------------------------------
        CashmereSection(
            label = "Decks",
            trailing = {
                if (selectedDeckIds.isNotEmpty()) {
                    TinyAction("Clear", onClick = { onToggleDeck(CLEAR_DECKS_SENTINEL) })
                }
            },
        ) {
            Text(
                if (selectedDeckIds.isEmpty()) {
                    "Draws from the whole question bank"
                } else {
                    "${selectedDeckIds.size} selected"
                },
                style = CashmereType.small,
                color = colors.ink,
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                decks.forEach { deck ->
                    val selected = deck.id in selectedDeckIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.surface else Color.Transparent)
                            .clickable { onToggleDeck(deck.id) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioDot(selected)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            deck.title,
                            style = CashmereType.body,
                            color = colors.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            deck.tag.uppercase(),
                            style = CashmereType.small,
                            color = colors.muted,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // --- key ------------------------------------------------------------
        CashmereSection(
            label = "Gemini API key",
            trailing = {
                Text(
                    if (hasApiKey) "saved" else "needed",
                    style = CashmereType.small,
                    color = if (hasApiKey) colors.success else colors.muted,
                )
            },
        ) {
            val context = LocalContext.current
            Text(
                buildAnnotatedString {
                    pushStyle(SpanStyle(color = colors.muted))
                    append("Free from ")
                    pop()
                    // A link, not a hint: tapping it hands the key page to the
                    // browser, because the key has to be fetched and pasted back
                    // either way (Google's OAuth-free "create API key" page).
                    withLink(
                        LinkAnnotation.Url(
                            url = API_KEY_PAGE,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = colors.ink,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                            linkInteractionListener = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(API_KEY_PAGE)),
                                    )
                                }
                            },
                        ),
                    ) { append("aistudio.google.com/apikey") }
                    pushStyle(SpanStyle(color = colors.muted))
                    append(
                        " — one key per person keeps every interview on your own quota. " +
                            "Stored on this device only.",
                    )
                    pop()
                },
                style = CashmereType.small,
            )
            Spacer(Modifier.height(10.dp))
            CashmereField(
                value = apiKey,
                onValueChange = onApiKey,
                placeholder = "AIza…",
                visualTransformation = if (apiKey.isBlank()) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            )
        }

        Spacer(Modifier.height(24.dp))

        PrimaryButton(
            label = if (hasApiKey) "Start interview" else "Add key",
            enabled = hasApiKey,
            onClick = onStart,
        )
        if (!hasApiKey) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Your own key. Nothing is stored.",
                style = CashmereType.small,
                color = colors.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(10.dp))
        ActionChip(label = "Past interviews", onClick = onHistory, modifier = Modifier.fillMaxWidth())
    }
}

/** Sentinel id the setup screen hands back when "Clear" is tapped. */
internal const val CLEAR_DECKS_SENTINEL = Int.MIN_VALUE

/** Where a candidate gets their own Gemini Live key; linked from the setup screen. */
private const val API_KEY_PAGE = "https://aistudio.google.com/apikey"

// ---------------------------------------------------------------- live

@Composable
fun InterviewLiveScreen(
    state: InterviewUiState,
    onWrapUp: () -> Unit,
    onEnd: () -> Unit,
    onDiscard: () -> Unit = onEnd,
) {
    val colors = LocalCashmereColors.current
    // A session the server rejected never really started, so it must not say
        // "complete" — the headline names the problem and the message says why.
        InterviewPage(
        title = if (state.error != null) {
            "Couldn't start the interview"
        } else when (state.phase) {
            InterviewUiState.Phase.CONNECTING -> "Connecting your panel…"
            InterviewUiState.Phase.LIVE -> "The panel is with you"
            InterviewUiState.Phase.ENDING -> "Wrapping up…"
            InterviewUiState.Phase.ENDED -> "Interview complete"
            InterviewUiState.Phase.IDLE -> "Preparing…"
        },
        subtitle = state.error,
        // The question is the subject of this screen; the headline steps back
        // so the card below leads.
        titleStyle = CashmereType.cardTitle,
    ) {
        // Status row: what the session is doing, and for how long.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surface)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(
                    when (state.phase) {
                        InterviewUiState.Phase.LIVE -> colors.success
                        else -> colors.muted
                    },
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when (state.phase) {
                        InterviewUiState.Phase.CONNECTING -> "connecting"
                        InterviewUiState.Phase.LIVE -> "listening"
                        InterviewUiState.Phase.ENDING -> "wrapping up"
                        InterviewUiState.Phase.ENDED -> "ended"
                        InterviewUiState.Phase.IDLE -> "…"
                    },
                    style = CashmereType.small,
                    color = colors.ink,
                )
            }
            Spacer(Modifier.weight(1f))
            if (state.phase != InterviewUiState.Phase.IDLE) {
                ElapsedClock(
                    running = state.phase == InterviewUiState.Phase.LIVE,
                    colors = colors,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        val question = state.currentQuestion
        if (question != null) {
            QuestionCard(question = question.q, questionUr = question.qUr, index = state.currentIndex + 1, total = state.questions.size)
            Spacer(Modifier.height(10.dp))
            ProgressTrack(done = state.currentIndex + 1, total = state.questions.size)
        } else if (state.phase == InterviewUiState.Phase.CONNECTING) {
            CashmereSection("The panel") {
                Text(
                    "The panel is taking their seats…",
                    style = CashmereType.small,
                    color = colors.ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Check the key and your connection.",
                    style = CashmereType.small,
                    color = colors.muted,
                )
            }
        }

        if (state.error == null && state.turns.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text("Transcript", style = CashmereType.section, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Column {
                state.turns.takeLast(6).forEach { turn ->
                    TranscriptTurnRow(turn)
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        if (state.error != null) {
            // A failed session never reaches the scorer: nothing was said.
            PrimaryButton(label = "Close", onClick = onDiscard)
        } else if (state.wrappingUp || state.phase == InterviewUiState.Phase.ENDING ||
            state.phase == InterviewUiState.Phase.ENDED
        ) {
            PrimaryButton(label = "See score", onClick = onEnd)
        } else if (state.phase == InterviewUiState.Phase.CONNECTING || state.phase == InterviewUiState.Phase.IDLE) {
            // Nothing to wrap up yet; the honest action is to back out.
            PrimaryButton(label = "Cancel", onClick = onDiscard)
        } else {
            PrimaryButton(label = "Wrap up", onClick = onWrapUp)
            Spacer(Modifier.height(10.dp))
            ActionChip(label = "End early", onClick = onEnd, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** mm:ss since the screen mounted: the interview is a timed thing. */
@Composable
private fun ElapsedClock(running: Boolean, colors: com.bpsc.flashcards.ui.theme.CashmereColors) {
    val startedAt = remember { System.currentTimeMillis() }
    val elapsed by produceState(0L, running) {
        while (true) {
            value = System.currentTimeMillis() - startedAt
            delay(1_000)
        }
    }
    val total = elapsed / 1000
    Text(
        "%d:%02d".format(total / 60, total % 60),
        style = CashmereType.small,
        color = colors.muted,
    )
}

/** The question the panel is on, with its Urdu wording under it. */
@Composable
private fun QuestionCard(question: String, questionUr: String?, index: Int, total: Int) {
    val colors = LocalCashmereColors.current
    CashmereCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        Text(
            "Question $index of $total",
            style = CashmereType.small,
            color = colors.muted,
        )
        Spacer(Modifier.height(8.dp))
        Text(question, style = CashmereType.cardTitle, color = colors.ink)
        if (questionUr != null) {
            Spacer(Modifier.height(8.dp))
            Text(questionUr, style = urduAware(questionUr, CashmereType.body), color = colors.muted)
        }
    }
}

/** A quiet 6dp rule: how far through the panel's list we are. */
@Composable
private fun ProgressTrack(done: Int, total: Int) {
    val colors = LocalCashmereColors.current
    if (total <= 0) return
    val fraction = (done.toFloat() / total).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(colors.surface),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(6.dp)
                .clip(CircleShape)
                .background(colors.primary),
        )
    }
}

/** One line of the transcript: who said it, and what. */
@Composable
private fun TranscriptTurnRow(turn: TranscriptTurn) {
    val colors = LocalCashmereColors.current
    val panel = turn.role == TranscriptTurn.Role.PANEL
    Row(Modifier.fillMaxWidth()) {
        Text(
            if (panel) "Panel" else "You",
            style = CashmereType.small,
            color = if (panel) colors.ink else colors.muted,
            modifier = Modifier.width(52.dp),
        )
        Text(
            turn.text,
            style = CashmereType.small,
            color = colors.ink,
            modifier = Modifier.weight(1f),
        )
    }
}

// ---------------------------------------------------------------- score

sealed interface ScoringUiState {
    data object Scoring : ScoringUiState
    data class Ready(val interview: StoredInterview) : ScoringUiState
    data class Failed(val message: String) : ScoringUiState
}

@Composable
fun InterviewScoreScreen(
    scoring: ScoringUiState,
    onRetry: () -> Unit,
    onDone: () -> Unit,
    onHome: () -> Unit,
) {
    val colors = LocalCashmereColors.current
    InterviewPage(
        title = when (scoring) {
            ScoringUiState.Scoring -> "Scoring your interview…"
            is ScoringUiState.Ready -> "Your scorecard"
            is ScoringUiState.Failed -> "Couldn't score it"
        },
        subtitle = when (scoring) {
            ScoringUiState.Scoring -> "Comparing answers, question by question."
            is ScoringUiState.Ready -> "${scoring.interview.duration.minutes} min · ${scoring.interview.langMode.label()}"
            is ScoringUiState.Failed -> scoring.message
        },
    ) {
        when (scoring) {
            ScoringUiState.Scoring -> Box(
                Modifier.fillMaxWidth().padding(vertical = 60.dp),
                contentAlignment = Alignment.Center,
            ) { Text("…", style = CashmereType.screenTitle, color = colors.muted) }

            is ScoringUiState.Failed -> Column {
                Text(
                    "One call on your key. Try again.",
                    style = CashmereType.small,
                    color = colors.muted,
                )
                Spacer(Modifier.height(18.dp))
                PrimaryButton(label = "Try again", onClick = onRetry)
                Spacer(Modifier.height(10.dp))
                ActionChip(label = "Back", onClick = onHome, modifier = Modifier.fillMaxWidth())
            }

            is ScoringUiState.Ready -> {
                val scorecard = scoring.interview.scorecard
                OverallScoreTile(score = scorecard.overallScore, band = scoring.interview.band)

                Spacer(Modifier.height(20.dp))
                Text("Question by question", style = CashmereType.section, color = colors.ink)
                Spacer(Modifier.height(8.dp))
                scorecard.perQuestion.forEachIndexed { i, q ->
                    QuestionResultCard(index = i + 1, q = q)
                    Spacer(Modifier.height(10.dp))
                }

                if (scorecard.strengths.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    NotesCard(label = "Strengths", points = scorecard.strengths, bullet = "•", accent = colors.success)
                }
                if (scorecard.top3Improvements.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    NotesCard(label = "Improve", points = scorecard.top3Improvements, bullet = "•")
                }
                if (scorecard.communicationNotes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    NotesCard(label = "Communication", paragraph = scorecard.communicationNotes)
                }

                Spacer(Modifier.height(24.dp))
                PrimaryButton(label = "Past interviews", onClick = onDone)
            }
        }
    }
}

/** The number the whole interview comes down to. */
@Composable
private fun OverallScoreTile(score: Int, band: ScorecardQuestionResult.Verdict) {
    val colors = LocalCashmereColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.primary)
            .padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$score", style = CashmereType.display, color = colors.onPrimary)
        Text(
            "out of 100 · ${band.label()}",
            style = CashmereType.small,
            color = colors.onPrimary.copy(alpha = 0.72f),
        )
    }
}

/** Correct / partial / missing, as a chip with the accent pops. */
@Composable
private fun VerdictChip(verdict: ScorecardQuestionResult.Verdict) {
    val colors = LocalCashmereColors.current
    val (bg, ink) = when (verdict) {
        ScorecardQuestionResult.Verdict.CORRECT -> colors.popGreen to colors.onPopGreen
        ScorecardQuestionResult.Verdict.PARTIAL -> colors.popYellow to colors.onPopYellow
        ScorecardQuestionResult.Verdict.MISSING -> colors.surface to colors.muted
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(verdict.label(), style = CashmereType.small, color = ink)
    }
}

@Composable
private fun QuestionResultCard(index: Int, q: ScorecardQuestionResult) {
    val colors = LocalCashmereColors.current
    CashmereCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${q.score}/5",
                style = CashmereType.count,
                color = colors.ink,
                modifier = Modifier.padding(end = 8.dp),
            )
            VerdictChip(q.verdict)
        }
        Spacer(Modifier.height(8.dp))
        Text("$index. ${q.question}", style = CashmereType.body, color = colors.ink)
        if (q.whatWasMissing.isNotBlank() && q.whatWasMissing != "None") {
            Spacer(Modifier.height(4.dp))
            Text("Missing: ${q.whatWasMissing}", style = CashmereType.small, color = colors.muted)
        }
        if (q.modelAnswer.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("Ideal: ${q.modelAnswer}", style = CashmereType.small, color = colors.muted)
        }
    }
}

/** Strengths / improvements / communication, one card shape. */
@Composable
private fun NotesCard(
    label: String,
    points: List<String> = emptyList(),
    paragraph: String? = null,
    bullet: String = "•",
    accent: Color? = null,
) {
    val colors = LocalCashmereColors.current
    CashmereCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, style = CashmereType.section, color = accent ?: colors.ink)
        Spacer(Modifier.height(8.dp))
        if (paragraph != null) {
            Text(paragraph, style = CashmereType.body, color = colors.ink)
        } else {
            points.forEach {
                Row(Modifier.padding(vertical = 2.dp)) {
                    Text(bullet, style = CashmereType.body, color = colors.muted)
                    Spacer(Modifier.width(8.dp))
                    Text(it, style = CashmereType.body, color = colors.ink, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- history

private val historyDateFormat = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.US)

@Composable
fun InterviewHistoryScreen(
    interviews: List<StoredInterview>,
    onOpen: (StoredInterview) -> Unit,
    onDelete: (StoredInterview) -> Unit,
    onNew: () -> Unit,
    onBack: () -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<StoredInterview?>(null) }

    InterviewPage(
        title = "Past interviews",
        subtitle = "Everything you've given, newest first. Scores stay on this device.",
    ) {
        if (interviews.isEmpty()) {
            CashmereCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 22.dp)) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No interviews yet.", style = CashmereType.body, color = LocalCashmereColors.current.ink)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Finish one and its scorecard lands here, offline.",
                        style = CashmereType.small,
                        color = LocalCashmereColors.current.muted,
                    )
                }
            }
        } else {
            interviews.forEach { interview ->
                HistoryRow(
                    interview = interview,
                    onOpen = { onOpen(interview) },
                    onDelete = { pendingDelete = interview },
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(18.dp))
        PrimaryButton(label = "New interview", onClick = onNew)
        Spacer(Modifier.height(10.dp))
        ActionChip(label = "Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }

    // Deleting a result is a decision, so it is asked, not assumed: the old
    // row deleted on a tap of the band label by accident.
    pendingDelete?.let { target ->
        ConfirmDeleteDialog(
            interview = target,
            onConfirm = {
                onDelete(target)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

/** One past attempt: the score first, then when and how long. */
@Composable
private fun HistoryRow(
    interview: StoredInterview,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalCashmereColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "${interview.scorecard.overallScore} / 100",
                style = CashmereType.count,
                color = colors.ink,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${historyDateFormat.format(Date(interview.savedAt))} · ${interview.duration.minutes} min · ${interview.langMode.label()}",
                style = CashmereType.small,
                color = colors.muted,
            )
        }
        VerdictChip(interview.band)
        Spacer(Modifier.width(4.dp))
        Text(
            "Delete",
            style = CashmereType.small,
            color = colors.muted,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onDelete)
                .padding(horizontal = 8.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ConfirmDeleteDialog(
    interview: StoredInterview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalCashmereColors.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 360.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.card)
                .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                .padding(20.dp),
        ) {
            Text("Delete this interview?", style = CashmereType.cardTitle, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(
                "The scorecard and its questions leave this device. Your deck progress is untouched.",
                style = CashmereType.body,
                color = colors.muted,
            )
            Spacer(Modifier.height(18.dp))
            PrimaryButton(label = "Delete", onClick = onConfirm)
            Spacer(Modifier.height(8.dp))
            ActionChip(label = "Keep it", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

internal fun LangMode.label(): String = when (this) {
    LangMode.ENGLISH -> "English"
    LangMode.URDU -> "Urdu"
    LangMode.FOLLOW_ME -> "Follow me"
}

internal fun ScorecardQuestionResult.Verdict.label(): String = when (this) {
    ScorecardQuestionResult.Verdict.CORRECT -> "correct"
    ScorecardQuestionResult.Verdict.PARTIAL -> "partial"
    ScorecardQuestionResult.Verdict.MISSING -> "missing"
}