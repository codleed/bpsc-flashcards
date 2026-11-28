package com.bpsc.flashcards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shared chrome for the interview screens: floral paper, eyebrow, title. */
@Composable
private fun InterviewPage(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = LocalPaperColors.current
    Box(Modifier.fillMaxSize().background(colors.paper)) {
        Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.floral_background),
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
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            Text("Mock interview", style = PaperType.eyebrow, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            Text(title, style = PaperType.title, color = colors.ink)
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = PaperType.small, color = colors.ink)
            }
            Spacer(Modifier.height(22.dp))
            content()
        }
    }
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
    InterviewPage(
        title = "Set up your panel",
        subtitle = "One account's key, your voice, arbitrary questions from your decks. The panel speaks, you answer; it scores you at the end.",
    ) {
        Text("LANGUAGE", style = PaperType.micro, color = LocalPaperColors.current.ink)
        Spacer(Modifier.height(8.dp))
        val colors = LocalPaperColors.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                LangMode.ENGLISH to "English — the panel speaks English",
                LangMode.URDU to "اردو — پینل اردو میں سوال پوچھے گا",
                LangMode.FOLLOW_ME to "Follow me — English by default, mirrors your Urdu",
            ).forEach { (mode, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.paper.copy(alpha = if (mode == langMode) 0.9f else 0.45f))
                        .clickable { onLangMode(mode) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (mode == langMode) colors.ink else colors.paper.copy(alpha = 0f))
                            .padding(4.dp),
                    ) {
                        Box(Modifier.clip(CircleShape).background(colors.ink).padding(6.dp))
                    }
                    Spacer(Modifier.height(0.dp))
                    Text(label, style = PaperType.small, color = colors.ink, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        Text("LENGTH", style = PaperType.micro, color = colors.ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                DurationMinutes.FIVE to "5 min",
                DurationMinutes.SEVEN to "7 min",
                DurationMinutes.TEN to "10 min",
            ).forEach { (value, label) ->
                ActionChip(
                    label = label,
                    onClick = { onDuration(value) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val count = duration.questionCount - 2
        Text(
            "$count questions, plus the introduction and the closing.",
            style = PaperType.small,
            color = colors.ink,
            modifier = Modifier.padding(top = 6.dp),
        )

        Spacer(Modifier.height(22.dp))
        Text("DECKS", style = PaperType.micro, color = colors.ink)
        Spacer(Modifier.height(4.dp))
        Text(
            if (selectedDeckIds.isEmpty()) "Every deck" else "${selectedDeckIds.size} selected",
            style = PaperType.small,
            color = colors.ink,
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            decks.forEach { deck ->
                val selected = deck.id in selectedDeckIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.paper.copy(alpha = if (selected) 0.85f else 0.4f))
                        .clickable { onToggleDeck(deck.id) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        deck.title,
                        style = PaperType.small,
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (selected) "in" else "+ add",
                        style = PaperType.micro,
                        color = colors.ink,
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        Text("YOUR GEMINI API KEY", style = PaperType.micro, color = colors.ink)
        Spacer(Modifier.height(4.dp))
        Text(
            "Free from aistudio.google.com/apikey — one key per person keeps every interview on your own quota. Stored on this device only.",
            style = PaperType.small,
            color = colors.ink,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKey,
            placeholder = { Text("AIza…") },
            singleLine = true,
            visualTransformation = if (apiKey.isBlank()) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(24.dp))
        PrimaryButton(
            label = if (hasApiKey) "Start the interview" else "Add your API key to start",
            enabled = hasApiKey,
            onClick = onStart,
        )
        Spacer(Modifier.height(10.dp))
        ActionChip(label = "Past interviews", onClick = onHistory, modifier = Modifier.fillMaxWidth())
    }
}

// ---------------------------------------------------------------- live

@Composable
fun InterviewLiveScreen(
    state: InterviewUiState,
    onWrapUp: () -> Unit,
    onEnd: () -> Unit,
) {
    val colors = LocalPaperColors.current
    InterviewPage(
        title = when (state.phase) {
            InterviewUiState.Phase.CONNECTING -> "Connecting your panel…"
            InterviewUiState.Phase.LIVE -> "The panel is with you"
            InterviewUiState.Phase.ENDING -> "Wrapping up…"
            InterviewUiState.Phase.ENDED -> "Interview complete"
            InterviewUiState.Phase.IDLE -> "Preparing…"
        },
        subtitle = state.error,
    ) {
        // Orb: the session's phase at a glance.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(
                        when (state.phase) {
                            InterviewUiState.Phase.LIVE -> colors.ink
                            InterviewUiState.Phase.CONNECTING -> colors.muted
                            else -> colors.muted
                        },
                    )
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    when (state.phase) {
                        InterviewUiState.Phase.CONNECTING -> "connecting"
                        InterviewUiState.Phase.LIVE -> "listening"
                        InterviewUiState.Phase.ENDING -> "wrapping up"
                        InterviewUiState.Phase.ENDED -> "ended"
                        InterviewUiState.Phase.IDLE -> "…"
                    },
                    style = PaperType.micro,
                    color = colors.paper,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        val question = state.currentQuestion
        if (question != null) {
            Text(
                "Question ${state.currentIndex + 1} of ${state.questions.size}",
                style = PaperType.micro,
                color = colors.ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(question.q, style = PaperType.title, color = colors.ink)
            question.qUr?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = PaperType.small, color = colors.ink)
            }
        } else if (state.phase == InterviewUiState.Phase.CONNECTING) {
            Text("The panel is taking their seats…", style = PaperType.small, color = colors.ink)
        }

        if (state.error == null && state.turns.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text("TRANSCRIPT", style = PaperType.micro, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            state.turns.takeLast(6).forEach { turn ->
                val who = if (turn.role == TranscriptTurn.Role.PANEL) "Panel" else "You"
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text(who, style = PaperType.micro, color = colors.ink, modifier = Modifier.widthIn(max = 56.dp))
                    Text(
                        turn.text,
                        style = PaperType.small,
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        if (state.error != null) {
            PrimaryButton(label = "Close", onClick = onEnd)
        } else if (state.wrappingUp || state.phase == InterviewUiState.Phase.ENDING) {
            PrimaryButton(label = "End & see score", onClick = onEnd)
        } else {
            PrimaryButton(label = "Wrap up the interview", onClick = onWrapUp)
            Spacer(Modifier.height(10.dp))
            ActionChip(label = "End early", onClick = onEnd, modifier = Modifier.fillMaxWidth())
        }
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
                PrimaryButton(label = "Try scoring again", onClick = onRetry)
                Spacer(Modifier.height(10.dp))
                ActionChip(label = "Back to interviews", onClick = onHome, modifier = Modifier.fillMaxWidth())
            }

            is ScoringUiState.Ready -> {
                val colors = LocalPaperColors.current
                val scorecard = scoring.interview.scorecard
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.ink)
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${scorecard.overallScore}", style = PaperType.title, color = colors.paper)
                        Text("out of 100", style = PaperType.micro, color = colors.paper)
                    }
                }

                Spacer(Modifier.height(20.dp))
                scorecard.perQuestion.forEachIndexed { i, q ->
                    Column(Modifier.padding(bottom = 14.dp)) {
                        Text("${i + 1}. ${q.question}", style = PaperType.small, color = colors.ink)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${q.score}/5 · ${q.verdict.label()}" + if (q.whatWasMissing.isNotBlank() && q.whatWasMissing != "None") " · missing: ${q.whatWasMissing}" else "",
                            style = PaperType.micro,
                            color = colors.ink,
                        )
                        if (q.modelAnswer.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text("Ideal: ${q.modelAnswer}", style = PaperType.micro, color = colors.ink)
                        }
                    }
                }

                if (scorecard.strengths.isNotEmpty()) {
                    Text("STRENGTHS", style = PaperType.micro, color = colors.ink)
                    scorecard.strengths.forEach { Text("• $it", style = PaperType.small, color = colors.ink) }
                    Spacer(Modifier.height(14.dp))
                }
                if (scorecard.top3Improvements.isNotEmpty()) {
                    Text("IMPROVE", style = PaperType.micro, color = colors.ink)
                    scorecard.top3Improvements.forEach { Text("• $it", style = PaperType.small, color = colors.ink) }
                    Spacer(Modifier.height(14.dp))
                }
                if (scorecard.communicationNotes.isNotBlank()) {
                    Text("COMMUNICATION", style = PaperType.micro, color = colors.ink)
                    Text(scorecard.communicationNotes, style = PaperType.small, color = colors.ink)
                }

                Spacer(Modifier.height(24.dp))
                PrimaryButton(label = "Done", onClick = onDone)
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
    InterviewPage(
        title = "Past interviews",
        subtitle = "Everything you've given, newest first. Scores stay on this device.",
    ) {
        if (interviews.isEmpty()) {
            Text("No interviews yet.", style = PaperType.small, color = LocalPaperColors.current.ink)
            Spacer(Modifier.height(16.dp))
        } else {
            interviews.forEach { interview ->
                val colors = LocalPaperColors.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.paper.copy(alpha = 0.75f))
                        .clickable { onOpen(interview) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${interview.scorecard.overallScore} / 100",
                            style = PaperType.small,
                            color = colors.ink,
                        )
                        Text(
                            "${historyDateFormat.format(Date(interview.savedAt))} · ${interview.duration.minutes} min · ${interview.langMode.label()}",
                            style = PaperType.micro,
                            color = colors.ink,
                        )
                    }
                    Text(
                        interview.band.label(),
                        style = PaperType.micro,
                        color = colors.ink,
                        modifier = Modifier.clickable { onDelete(interview) }.padding(8.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        PrimaryButton(label = "New interview", onClick = onNew)
        Spacer(Modifier.height(10.dp))
        ActionChip(label = "Back", onClick = onBack, modifier = Modifier.fillMaxWidth())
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