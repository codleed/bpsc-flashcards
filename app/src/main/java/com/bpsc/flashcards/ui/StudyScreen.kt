package com.bpsc.flashcards.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bpsc.flashcards.R
import com.bpsc.flashcards.data.Analytics
import com.bpsc.flashcards.data.AppLang
import com.bpsc.flashcards.data.Card
import com.bpsc.flashcards.data.CardStatus
import com.bpsc.flashcards.data.Deck
import com.bpsc.flashcards.ui.theme.LocalPaperColors
import com.bpsc.flashcards.ui.theme.NooriNastaliq
import com.bpsc.flashcards.ui.theme.PaperColors
import com.bpsc.flashcards.ui.theme.PaperType
import com.bpsc.flashcards.ui.theme.rememberPaperColors
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Study — one flashcard at a time, on the same warm paper as the deck list.
 *
 * The card is a solid paper tile (not glass over a photo): a question on the
 * front, the answer on the back, a single reveal action, and two ratings once
 * the answer is showing. The header carries the deck and position; the bar
 * under it fills as the round advances. Nothing competes with the card itself.
 */
@Composable
fun StudyScreen(
    deck: Deck,
    states: Map<String, CardStatus>,
    lang: AppLang,
    reduceMotion: Boolean,
    onMark: (String, CardStatus) -> Unit,
    onResetDeck: () -> Unit,
    onExit: () -> Unit,
    startCardId: String? = null,
) {
    val strings = LocalAppStrings.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val colors = rememberPaperColors(dark)

    var session by remember(deck.id) { mutableIntStateOf(0) }
    var round by remember(deck.id, session) { mutableIntStateOf(1) }
    var seed by remember(deck.id, session, round) { mutableStateOf(0L) }
    // Opened from search: browse the deck in order, starting at the matched card.
    val browse = startCardId != null && session == 0
    val queue: List<Card> = remember(deck.id, session, round, seed, startCardId) {
        if (browse) deck.cards
        else buildQueue(deck, states, onlyAgain = round > 1, rnd = Random(if (seed == 0L) System.nanoTime() else seed))
    }
    var index by remember(deck.id, session, round, seed, startCardId) {
        mutableIntStateOf(
            if (browse) deck.cards.indexOfFirst { it.id == startCardId }.coerceAtLeast(0) else 0,
        )
    }
    var flipped by remember(deck.id, session, round, seed) { mutableStateOf(false) }
    var pending by remember(deck.id, session, round, seed) { mutableStateOf<CardStatus?>(null) }
    // True from the moment a rating is tapped until the card has flipped back
    // and the next card is in place. Locks the card, nav and ratings so a
    // second tap cannot cancel the pending mark.
    var settling by remember(deck.id, session, round, seed) { mutableStateOf(false) }
    val rotation = remember(deck.id, session, round, seed) { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // The card content changes only when the card has physically turned past
    // edge-on, so the reverse of the front is never seen on the new card.
    val showBack by remember(rotation) { derivedStateOf { rotation.value > 90f } }

    LaunchedEffect(flipped) {
        val target = if (flipped) 180f else 0f
        if (reduceMotion) rotation.snapTo(target)
        else rotation.animateTo(target, tween(durationMillis = 450, easing = FastOutSlowInEasing))
        if (!flipped) {
            val status = pending
            if (status != null) {
                pending = null
                queue.getOrNull(index)?.let { onMark(it.id, status) }
                index++
            }
            settling = false
        }
    }

    val sessionDone = index >= queue.size

    // One event per finished round — the completion half of the study funnel.
    // Browsing from a search hit is not a round: the counter never reaches the
    // end on its own.
    LaunchedEffect(sessionDone) {
        if (sessionDone && !browse) {
            Analytics.studyRoundComplete(deck.id, round, queue.size)
        }
    }

    val knownInDeck = deck.cards.count { states[it.id] == CardStatus.KNOWN }
    val againInDeck = deck.cards.count { states[it.id] == CardStatus.AGAIN }
    val progressTarget = when {
        sessionDone -> 1f
        queue.isEmpty() -> 0f
        else -> (index + 1).toFloat() / queue.size
    }

    fun goTo(newIndex: Int) {
        if (newIndex == index || settling) return
        scope.launch {
            // A jump, not a flip: snap upright first so the new card is never
            // shown mirrored, then swap it in.
            rotation.snapTo(0f)
            pending = null
            flipped = false
            index = newIndex
        }
    }

    CompositionLocalProvider(LocalPaperColors provides colors) {
        Scaffold(containerColor = colors.paper) { insets ->
            Box(
                Modifier.fillMaxSize().padding(insets),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(Modifier.widthIn(max = 460.dp).fillMaxHeight()) {
                    StudyHeader(
                        title = deck.title(lang),
                        backLabel = strings.backToDecks,
                        counter = if (!sessionDone) strings.counter(index + 1, queue.size) else null,
                        browseLabel = if (sessionDone && browse) strings.cardBrowse else null,
                        onExit = onExit,
                    )
                    StudyProgress(progress = progressTarget, reduceMotion = reduceMotion)
                    Spacer(Modifier.height(16.dp))

                    if (sessionDone) {
                        SessionSummary(
                            deck = deck,
                            lang = lang,
                            known = knownInDeck,
                            again = againInDeck,
                            browse = browse,
                            strings = strings,
                            onRevisit = { round++ },
                            onResetAndPractice = {
                                onResetDeck()
                                session++
                            },
                            onStartPractice = { session++ },
                            onExit = onExit,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                        ) {
                            FlipCard(
                                card = queue[index],
                                lang = lang,
                                rotation = rotation.value,
                                showBack = showBack,
                                enabled = !settling,
                                strings = strings,
                                onFlip = { flipped = !flipped },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        NavRow(
                            index = index,
                            total = queue.size,
                            strings = strings,
                            enabled = !settling,
                            onPrev = { goTo(index - 1) },
                            onNext = { goTo(index + 1) },
                        )
                        Spacer(Modifier.height(8.dp))
                        ActionBar(
                            showRating = showBack,
                            enabled = !settling,
                            strings = strings,
                            onReveal = { flipped = true },
                            onAgain = {
                                pending = CardStatus.AGAIN
                                settling = true
                                flipped = false
                            },
                            onGotIt = {
                                pending = CardStatus.KNOWN
                                settling = true
                                flipped = false
                            },
                        )
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

private fun buildQueue(
    deck: Deck,
    states: Map<String, CardStatus>,
    onlyAgain: Boolean,
    rnd: Random,
): List<Card> {
    val pool = deck.cards.filter { card ->
        val status = states[card.id]
        if (onlyAgain) status == CardStatus.AGAIN else status != CardStatus.KNOWN
    }
    return pool.shuffled(rnd)
}

// ------------------------------------------------------------------ chrome

@Composable
private fun StudyHeader(
    title: String,
    backLabel: String,
    counter: String?,
    browseLabel: String?,
    onExit: () -> Unit,
) {
    val colors = LocalPaperColors.current
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 24.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = backLabel,
                tint = colors.ink,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            style = PaperType.featuredTitle,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (counter != null) {
            Spacer(Modifier.width(12.dp))
            Text(counter, style = PaperType.count, color = colors.muted)
        } else if (browseLabel != null) {
            Spacer(Modifier.width(12.dp))
            Text(browseLabel, style = PaperType.tag, color = colors.muted)
        }
    }
}

@Composable
private fun StudyProgress(progress: Float, reduceMotion: Boolean) {
    val colors = LocalPaperColors.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 320),
        label = "study-progress",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(colors.sand)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(animated, 0f..1f) },
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .background(colors.greenText),
        )
    }
}

// -------------------------------------------------------------------- card

@Composable
private fun FlipCard(
    card: Card,
    lang: AppLang,
    
    rotation: Float,
    showBack: Boolean,
    enabled: Boolean,
    strings: AppStrings,
    onFlip: () -> Unit,
) {
    val density = LocalDensity.current.density
    // A card that only exists in English must be styled as English even when
    // the app is in Urdu mode; otherwise the Nastaliq face has to fake Latin
    // glyphs and the answer is right-aligned for no reason.
    val urdu = lang == AppLang.UR && card.hasUrdu
    val questionStyle = if (urdu) {
        PaperType.question.copy(fontFamily = NooriNastaliq, fontSize = 24.sp, lineHeight = 54.sp)
    } else {
        PaperType.question.copy(fontSize = 24.sp, lineHeight = 34.sp)
    }
    val answerStyle = if (urdu) {
        PaperType.body.copy(fontFamily = NooriNastaliq, fontSize = 21.sp, lineHeight = 46.sp)
    } else {
        PaperType.body.copy(fontSize = 16.sp, lineHeight = 26.sp)
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 16f * density
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClickLabel = if (showBack) "Show question" else strings.tapToReveal,
                onClick = onFlip,
            ),
    ) {
        if (!showBack) {
            CardFace {
                CardBody(
                    eyebrow = strings.question,
                    eyebrowColor = LocalPaperColors.current.greenText,
                    text = card.q(lang),
                    textStyle = questionStyle,
                    textAlign = TextAlign.Center,
                    showEnglishBadge = lang == AppLang.UR && !card.hasUrdu,
                )
            }
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                CardFace {
                    CardBody(
                        eyebrow = strings.answer,
                        eyebrowColor = LocalPaperColors.current.greenText,
                        text = card.a(lang),
                        textStyle = answerStyle,
                        textAlign = if (urdu) TextAlign.Right else TextAlign.Start,
                        showEnglishBadge = lang == AppLang.UR && !card.hasUrdu,
                    )
                }
            }
        }
    }
}

@Composable
private fun CardFace(content: @Composable () -> Unit) {
    val colors = LocalPaperColors.current
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier
            .fillMaxSize()
            .shadow(elevation = 16.dp, shape = shape, clip = false)
            .clip(shape)
            .background(colors.sand)
            .border(1.5.dp, colors.greenText.copy(alpha = 0.16f), shape),
    ) {
        content()
    }
}

@Composable
private fun CardBody(
    eyebrow: String,
    eyebrowColor: Color,
    text: String,
    textStyle: TextStyle,
    textAlign: TextAlign,
    showEnglishBadge: Boolean,
) {
    val colors = LocalPaperColors.current
    val centered = textAlign == TextAlign.Center
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(
            eyebrow,
            style = PaperType.tag,
            color = eyebrowColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text,
            style = textStyle,
            color = colors.ink,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth(),
        )
        if (showEnglishBadge) {
            Spacer(Modifier.height(16.dp))
            EnglishOnlyBadge()
        }
    }
}

/**
 * Marks a card that only exists in English. In Urdu mode the app falls back to
 * the English text, so the user should be told rather than left wondering why
 * one card switched languages mid-session.
 */
@Composable
private fun EnglishOnlyBadge() {
    val colors = LocalPaperColors.current
    Text(
        "This card is only available in English",
        style = PaperType.micro,
        color = colors.greenText,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.greenText.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

// ---------------------------------------------------------------- controls

@Composable
private fun NavRow(
    index: Int,
    total: Int,
    strings: AppStrings,
    enabled: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavButton(
            label = strings.prev,
            icon = R.drawable.ic_chevron_left,
            iconFirst = true,
            enabled = enabled && index > 0,
            onClick = onPrev,
        )
        NavButton(
            label = strings.next,
            icon = R.drawable.ic_chevron_right,
            iconFirst = false,
            enabled = enabled && index < total - 1,
            onClick = onNext,
        )
    }
}

@Composable
private fun NavButton(
    label: String,
    icon: Int,
    iconFirst: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPaperColors.current
    val ink = if (enabled) colors.ink else colors.muted.copy(alpha = 0.45f)
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconFirst) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(label, style = PaperType.nav, color = ink, maxLines = 1)
        if (!iconFirst) {
            Spacer(Modifier.width(4.dp))
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ActionBar(
    showRating: Boolean,
    enabled: Boolean,
    strings: AppStrings,
    onReveal: () -> Unit,
    onAgain: () -> Unit,
    onGotIt: () -> Unit,
) {
    val colors = LocalPaperColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!showRating) {
            PillButton(
                label = strings.tapToReveal,
                onClick = onReveal,
                modifier = Modifier.weight(1f),
                enabled = enabled,
                icon = R.drawable.ic_visibility,
            )
        } else {
            PillOutlineButton(
                label = strings.again,
                onClick = onAgain,
                modifier = Modifier.weight(1f),
                enabled = enabled,
            )
            PillButton(
                label = strings.gotIt,
                onClick = onGotIt,
                modifier = Modifier.weight(1f),
                enabled = enabled,
                container = colors.green,
                content = colors.cream,
            )
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Int? = null,
    container: Color? = null,
    content: Color? = null,
) {
    val colors = LocalPaperColors.current
    val background = container ?: colors.accent
    val foreground = content ?: colors.onAccent
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = background,
            contentColor = foreground,
            disabledContainerColor = background.copy(alpha = 0.45f),
            disabledContentColor = foreground.copy(alpha = 0.6f),
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = PaperType.button)
    }
}

@Composable
private fun PillOutlineButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalPaperColors.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = colors.ink,
            disabledContentColor = colors.muted.copy(alpha = 0.6f),
        ),
        border = BorderStroke(1.5.dp, colors.ink.copy(alpha = if (enabled) 0.22f else 0.10f)),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        Text(label, style = PaperType.button)
    }
}

// ---------------------------------------------------------------- summary

@Composable
private fun SessionSummary(
    deck: Deck,
    lang: AppLang,
    known: Int,
    again: Int,
    browse: Boolean,
    strings: AppStrings,
    onRevisit: () -> Unit,
    onResetAndPractice: () -> Unit,
    onStartPractice: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPaperColors.current
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (browse) {
            Text(
                strings.endOfDeckTitle,
                style = PaperType.title.copy(fontSize = 30.sp, lineHeight = 34.sp),
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                strings.endOfDeckBody,
                style = PaperType.body,
                color = colors.muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            PillButton(strings.startPractice, onStartPractice, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            PillOutlineButton(strings.backToDecksAction, onExit, Modifier.fillMaxWidth())
            return@Column
        }

        val complete = again == 0
        Text(
            if (complete) strings.sessionComplete else strings.roundComplete,
            style = PaperType.tag,
            color = colors.muted,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (complete) strings.allKnown(deck.cards.size) else strings.revisitTitle(again),
            style = PaperType.title.copy(fontSize = 30.sp, lineHeight = 34.sp),
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (complete) strings.deckMastered(deck.title(lang)) else strings.reviewAgainBody(deck.title(lang)),
            style = PaperType.body,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        if (complete) {
            PillButton(strings.backToDecksAction, onExit, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            PillOutlineButton(strings.resetAndPractice, onResetAndPractice, Modifier.fillMaxWidth())
        } else {
            PillButton(strings.revisitAgain(again), onRevisit, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            PillOutlineButton(strings.backToDecksAction, onExit, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(16.dp))
        Text(
            strings.knownInDeck(known, deck.cards.size),
            style = PaperType.micro,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
    }
}
