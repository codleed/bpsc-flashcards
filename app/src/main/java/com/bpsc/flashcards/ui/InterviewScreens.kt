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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.bpsc.flashcards.R
import com.bpsc.flashcards.data.Deck
import com.bpsc.flashcards.interview.DurationMinutes
import com.bpsc.flashcards.interview.InterviewUiState
import com.bpsc.flashcards.interview.LangMode
import com.bpsc.flashcards.interview.TranscriptTurn
import com.bpsc.flashcards.interview.ScorecardQuestionResult
import com.bpsc.flashcards.interview.StoredInterview
import com.bpsc.flashcards.ui.theme.LocalPaperColors
import com.bpsc.flashcards.ui.theme.PaperType
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The mock-interview surfaces, drawn in the home design's own material: warm
 * paper, floral plates, Fraunces headlines, ink pills. Nothing here invents a
 * new component — [PrimaryButton], [ActionChip], [PaperType] and
 * [LocalPaperColors] are the app's, reused so the tab belongs to the same app
 * as the deck list.
 */

/** Bottom clearance so the last control sits above the glass navigation bar. */
private val BottomBarClearance = 124.dp

// ---------------------------------------------------------------- chrome

/** Shared chrome for the interview screens: floral paper, eyebrow, title. */
@Composable
private fun InterviewPage(
    title: String,
    subtitle: String? = null,
    titleStyle: androidx.compose.ui.text.TextStyle = PaperType.title,
    content: @Composable () -> Unit,
) {
    val colors = LocalPaperColors.current
    Box(Modifier.fillMaxSize().background(colors.paper)) {
        Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.Image(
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
                // The safe-drawing insets are already consumed by the tab that
                // hosts us, so this has to clear the bottom bar by hand — the
                // same 124dp the deck list and preferences use.
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = BottomBarClearance),
        ) {
            Text("Mock interview", style = PaperType.eyebrow, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(title, style = titleStyle, color = colors.ink)
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = PaperType.small, color = colors.ink)
            }
            Spacer(Modifier.height(22.dp))
            content()
        }
    }
}

/** A labelled block of controls on a paper card — the screen's only beat. */
@Composable
private fun SectionCard(
    label: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPaperColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.paper.copy(alpha = 0.55f))
            .border(1.dp, colors.muted.copy(alpha = 0.30f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = PaperType.micro, color = colors.ink, modifier = Modifier.weight(1f))
            if (trailing != null) trailing()
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

/** Small text action used inside a section header, not a full-width chip. */
@Composable
private fun TinyAction(label: String, onClick: () -> Unit) {
    val colors = LocalPaperColors.current
    Text(
        label,
        style = PaperType.micro,
        color = colors.ink,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** The radio: ring in ink, deep-green dot when chosen. */
@Composable
private fun RadioDot(selected: Boolean) {
    val colors = LocalPaperColors.current
    Box(
        Modifier
            .size(19.dp)
            .clip(CircleShape)
            .border(1.5.dp, if (selected) colors.ink else colors.muted, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.green),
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
    val colors = LocalPaperColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.ink.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioDot(selected)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = PaperType.small, color = colors.ink)
            if (supporting != null) {
                Text(supporting, style = PaperType.micro, color = colors.muted)
            }
        }
        if (selected) {
            Text("chosen", style = PaperType.micro, color = colors.greenText)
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
    val colors = LocalPaperColors.current
    InterviewPage(
        title = "Set up your panel",
        subtitle = "One account's key, your voice, arbitrary questions from your decks. The panel speaks, you answer; it scores you at the end.",
    ) {
        // --- language -------------------------------------------------------
        SectionCard("LANGUAGE") {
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
        SectionCard("LENGTH") {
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
                            .clip(RoundedCornerShape(21.dp))
                            .background(
                                if (selected) colors.ink else colors.paper.copy(alpha = 0.6f),
                            )
                            .border(1.dp, colors.muted, RoundedCornerShape(21.dp))
                            .clickable { onDuration(value) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = PaperType.small,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) colors.paper else colors.ink,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val count = duration.questionCount - 2
            Text(
                "$count questions, plus the introduction and the closing.",
                style = PaperType.small,
                color = colors.muted,
            )
        }

        Spacer(Modifier.height(14.dp))

        // --- decks ----------------------------------------------------------
        SectionCard(
            label = "DECKS",
            trailing = {
                if (selectedDeckIds.isNotEmpty()) {
                    TinyAction("Clear", onClick = { onToggleDeck(CLEAR_DECKS_SENTINEL) })
                }
            },
        ) {
            Text(
                if (selectedDeckIds.isEmpty()) {
                    "Every deck — the panel draws from the whole bank"
                } else {
                    "${selectedDeckIds.size} selected"
                },
                style = PaperType.small,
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
                            .background(
                                if (selected) colors.ink.copy(alpha = 0.06f) else Color.Transparent,
                            )
                            .clickable { onToggleDeck(deck.id) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioDot(selected)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            deck.title,
                            style = PaperType.small,
                            color = colors.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            deck.tag.uppercase(),
                            style = PaperType.micro,
                            color = colors.muted,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // --- key ------------------------------------------------------------
        SectionCard(
            label = "YOUR GEMINI API KEY",
            trailing = {
                Text(
                    if (hasApiKey) "saved" else "needed",
                    style = PaperType.micro,
                    color = if (hasApiKey) colors.greenText else colors.muted,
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
                                    color = colors.greenText,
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
                style = PaperType.small,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = apiKey,
                onValueChange = onApiKey,
                placeholder = { Text("AIza…") },
                singleLine = true,
                visualTransformation = if (apiKey.isBlank()) {
                    androidx.compose.ui.text.input.VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(24.dp))

        PrimaryButton(
            label = if (hasApiKey) "Start the interview" else "Add your API key to start",
            enabled = hasApiKey,
            onClick = onStart,
        )
        if (!hasApiKey) {
            Spacer(Modifier.height(8.dp))
            Text(
                "The panel speaks through the Gemini Live API with your own key, so the app never bills you and never holds your key.",
                style = PaperType.small,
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
    val colors = LocalPaperColors.current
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
        titleStyle = PaperType.featuredTitle,
    ) {
        // Status row: what the session is doing, and for how long.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(21.dp))
                    .background(colors.paper.copy(alpha = 0.9f))
                    .border(1.dp, colors.muted.copy(alpha = 0.4f), RoundedCornerShape(21.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(
                    when (state.phase) {
                        InterviewUiState.Phase.LIVE -> colors.green
                        InterviewUiState.Phase.CONNECTING -> colors.muted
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
                    style = PaperType.micro,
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
            SectionCard("THE PANEL") {
                Text(
                    "The panel is taking their seats…",
                    style = PaperType.small,
                    color = colors.ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "A wrong or empty key, or no connection, is reported here rather than left spinning.",
                    style = PaperType.micro,
                    color = colors.muted,
                )
            }
        }

        if (state.error == null && state.turns.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text("TRANSCRIPT", style = PaperType.micro, color = colors.ink)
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
            PrimaryButton(label = "End & see score", onClick = onEnd)
        } else if (state.phase == InterviewUiState.Phase.CONNECTING || state.phase == InterviewUiState.Phase.IDLE) {
            // Nothing to wrap up yet; the honest action is to back out.
            PrimaryButton(label = "Cancel", onClick = onDiscard)
        } else {
            PrimaryButton(label = "Wrap up the interview", onClick = onWrapUp)
            Spacer(Modifier.height(10.dp))
            ActionChip(label = "End early", onClick = onEnd, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** mm:ss since the screen mounted: the interview is a timed thing. */
@Composable
private fun ElapsedClock(running: Boolean, colors: com.bpsc.flashcards.ui.theme.PaperColors) {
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
        style = PaperType.micro,
        color = colors.muted,
    )
}

/** The question the panel is on, with its Urdu wording under it. */
@Composable
private fun QuestionCard(question: String, questionUr: String?, index: Int, total: Int) {
    val colors = LocalPaperColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.paper.copy(alpha = 0.9f))
            .border(1.dp, colors.muted.copy(alpha = 0.30f), RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Text(
            "Question $index of $total",
            style = PaperType.micro,
            color = colors.muted,
        )
        Spacer(Modifier.height(8.dp))
        Text(question, style = PaperType.question, color = colors.ink)
        if (questionUr != null) {
            Spacer(Modifier.height(8.dp))
            Text(questionUr, style = PaperType.small, color = colors.muted)
        }
    }
}

/** A quiet 3dp rule: how far through the panel's list we are. */
@Composable
private fun ProgressTrack(done: Int, total: Int) {
    val colors = LocalPaperColors.current
    if (total <= 0) return
    val fraction = (done.toFloat() / total).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(colors.muted.copy(alpha = 0.25f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(3.dp)
                .clip(CircleShape)
                .background(colors.ink),
        )
    }
}

/** One line of the transcript: who said it, and what. */
@Composable
private fun TranscriptTurnRow(turn: TranscriptTurn) {
    val colors = LocalPaperColors.current
    val panel = turn.role == TranscriptTurn.Role.PANEL
    Row(Modifier.fillMaxWidth()) {
        Text(
            if (panel) "Panel" else "You",
            style = PaperType.micro,
            color = if (panel) colors.greenText else colors.muted,
            modifier = Modifier.width(52.dp),
        )
        Text(
            turn.text,
            style = PaperType.small,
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
    val colors = LocalPaperColors.current
    InterviewPage(
        title = when (scoring) {
            ScoringUiState.Scoring -> "Scoring your interview…"
            is ScoringUiState.Ready -> "Your scorecard"
            is ScoringUiState.Failed -> "Couldn't score it"
        },
        subtitle = when (scoring) {
            ScoringUiState.Scoring -> "The panel is comparing your answers with the reference answers, question by question."
            is ScoringUiState.Ready -> "${scoring.interview.duration.minutes} min · ${scoring.interview.langMode.label()}"
            is ScoringUiState.Failed -> scoring.message
        },
    ) {
        when (scoring) {
            ScoringUiState.Scoring -> Box(
                Modifier.fillMaxWidth().padding(vertical = 60.dp),
                contentAlignment = Alignment.Center,
            ) { Text("…", style = PaperType.title, color = LocalPaperColors.current.ink) }

            is ScoringUiState.Failed -> Column {
                Text(
                    "The scorecard needs one text call on your own key. Try again in a moment.",
                    style = PaperType.small,
                    color = colors.muted,
                )
                Spacer(Modifier.height(18.dp))
                PrimaryButton(label = "Try scoring again", onClick = onRetry)
                Spacer(Modifier.height(10.dp))
                ActionChip(label = "Back to interviews", onClick = onHome, modifier = Modifier.fillMaxWidth())
            }

            is ScoringUiState.Ready -> {
                val scorecard = scoring.interview.scorecard
                OverallScoreTile(score = scorecard.overallScore, band = scoring.interview.band)

                Spacer(Modifier.height(20.dp))
                Text("QUESTION BY QUESTION", style = PaperType.micro, color = colors.ink)
                Spacer(Modifier.height(8.dp))
                scorecard.perQuestion.forEachIndexed { i, q ->
                    QuestionResultCard(index = i + 1, q = q)
                    Spacer(Modifier.height(10.dp))
                }

                if (scorecard.strengths.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    NotesCard(label = "STRENGTHS", points = scorecard.strengths, bullet = "•", accent = colors.greenText)
                }
                if (scorecard.top3Improvements.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    NotesCard(label = "IMPROVE", points = scorecard.top3Improvements, bullet = "•")
                }
                if (scorecard.communicationNotes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    NotesCard(label = "COMMUNICATION", paragraph = scorecard.communicationNotes)
                }

                Spacer(Modifier.height(24.dp))
                PrimaryButton(label = "Done", onClick = onDone)
            }
        }
    }
}

/** The number the whole interview comes down to. */
@Composable
private fun OverallScoreTile(score: Int, band: ScorecardQuestionResult.Verdict) {
    val colors = LocalPaperColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.inkCard)
            .padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$score", style = PaperType.heroNumber, color = colors.cream)
        Text(
            "out of 100 · ${band.label()}",
            style = PaperType.micro,
            color = colors.onInkMuted,
        )
    }
}

/** Correct / partial / missing, as a chip with the app's own three colours. */
@Composable
private fun VerdictChip(verdict: ScorecardQuestionResult.Verdict) {
    val colors = LocalPaperColors.current
    val (bg, ink) = when (verdict) {
        ScorecardQuestionResult.Verdict.CORRECT -> colors.green to colors.cream
        ScorecardQuestionResult.Verdict.PARTIAL -> colors.yellow to colors.onYellow
        ScorecardQuestionResult.Verdict.MISSING -> colors.muted.copy(alpha = 0.25f) to colors.ink
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(verdict.label(), style = PaperType.micro, color = ink)
    }
}

@Composable
private fun QuestionResultCard(index: Int, q: ScorecardQuestionResult) {
    val colors = LocalPaperColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.paper.copy(alpha = 0.55f))
            .border(1.dp, colors.muted.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${q.score}/5",
                style = PaperType.count,
                color = colors.ink,
                modifier = Modifier.padding(end = 8.dp),
            )
            VerdictChip(q.verdict)
        }
        Spacer(Modifier.height(8.dp))
        Text("$index. ${q.question}", style = PaperType.small, color = colors.ink)
        if (q.whatWasMissing.isNotBlank() && q.whatWasMissing != "None") {
            Spacer(Modifier.height(4.dp))
            Text("Missing: ${q.whatWasMissing}", style = PaperType.micro, color = colors.muted)
        }
        if (q.modelAnswer.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("Ideal: ${q.modelAnswer}", style = PaperType.micro, color = colors.muted)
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
    val colors = LocalPaperColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.paper.copy(alpha = 0.55f))
            .border(1.dp, colors.muted.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, style = PaperType.micro, color = accent ?: colors.ink)
        Spacer(Modifier.height(8.dp))
        if (paragraph != null) {
            Text(paragraph, style = PaperType.small, color = colors.ink)
        } else {
            points.forEach {
                Row(Modifier.padding(vertical = 2.dp)) {
                    Text(bullet, style = PaperType.small, color = colors.muted)
                    Spacer(Modifier.width(8.dp))
                    Text(it, style = PaperType.small, color = colors.ink, modifier = Modifier.weight(1f))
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
    val colors = LocalPaperColors.current
    var pendingDelete by remember { mutableStateOf<StoredInterview?>(null) }

    InterviewPage(
        title = "Past interviews",
        subtitle = "Everything you've given, newest first. Scores stay on this device.",
    ) {
        if (interviews.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.paper.copy(alpha = 0.55f))
                    .border(1.dp, colors.muted.copy(alpha = 0.30f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No interviews yet.", style = PaperType.small, color = colors.ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Finish one and its scorecard lands here, offline.",
                    style = PaperType.micro,
                    color = colors.muted,
                )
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
    val colors = LocalPaperColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.paper.copy(alpha = 0.75f))
            .border(1.dp, colors.muted.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "${interview.scorecard.overallScore} / 100",
                style = PaperType.count,
                color = colors.ink,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${historyDateFormat.format(Date(interview.savedAt))} · ${interview.duration.minutes} min · ${interview.langMode.label()}",
                style = PaperType.micro,
                color = colors.muted,
            )
        }
        VerdictChip(interview.band)
        Spacer(Modifier.width(4.dp))
        Text(
            "Delete",
            style = PaperType.micro,
            color = colors.muted,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onDelete)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ConfirmDeleteDialog(
    interview: StoredInterview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPaperColors.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 360.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.paper)
                .border(1.dp, colors.muted.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .padding(20.dp),
        ) {
            Text("Delete this interview?", style = PaperType.cardTitle, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(
                "The scorecard and its questions leave this device. Your deck progress is untouched.",
                style = PaperType.small,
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




