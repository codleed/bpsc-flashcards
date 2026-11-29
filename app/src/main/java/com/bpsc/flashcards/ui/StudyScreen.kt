package com.bpsc.flashcards.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bpsc.flashcards.R
import com.bpsc.flashcards.data.Analytics
import com.bpsc.flashcards.data.AppLang
import com.bpsc.flashcards.data.Card
import com.bpsc.flashcards.data.CardStatus
import com.bpsc.flashcards.data.Deck
import com.bpsc.flashcards.ui.theme.InkType
import com.bpsc.flashcards.ui.theme.warmAccent
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.random.Random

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

    // Advance to the next card only after the flip-back animation settles.
    LaunchedEffect(flipped) {
        if (!flipped) {
            val status = pending
            if (status != null) {
                pending = null
                queue.getOrNull(index)?.let { onMark(it.id, status) }
                index++
            }
        }
    }

    val sessionDone = index >= queue.size

    // One event per finished round — the completion half of the study funnel.
    // The effect re-fires when a revisit round starts (sessionDone flips back),
    // so each round is counted exactly once. Browsing from a search hit is not
    // a round: the counter never reaches the end on its own.
    LaunchedEffect(sessionDone) {
        if (sessionDone && !browse) {
            Analytics.studyRoundComplete(deck.id, round, queue.size)
        }
    }

    val knownInDeck = deck.cards.count { states[it.id] == CardStatus.KNOWN }
    val againInDeck = deck.cards.count { states[it.id] == CardStatus.AGAIN }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        // Liquid-glass flashcard (Backdrop "Glass Bottom Sheet"): record the
        // page - background drawn first, then content - into a backdrop the
        // card samples. The stable lambda keeps coordinates across recomposes.
        val backgroundColor = rememberUpdatedState(MaterialTheme.colorScheme.background)
        val backdropDraw: ContentDrawScope.() -> Unit = remember {
            {
                drawRect(backgroundColor.value)
                drawContent()
            }
        }
        val backdrop = rememberLayerBackdrop(onDraw = backdropDraw)
        Box(Modifier.fillMaxSize().padding(insets)) {
            // Recorded page layer; the glass card is NOT part of it (no glass-on-glass loop).
            // Full-opacity background image gives the liquid glass real colour +
            // detail to refract, and is recorded into `backdrop`.
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                Image(
                    painter = painterResource(R.drawable.flashcard_background),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(1f),
                )
            }
            // Dark-mode only: dim the bright full-opacity photo so it isn't
            // glaring on a dark screen. A pure scrim layer; not recorded into
            // `backdrop`, so glass still samples the photo, just shaded.
            if (backgroundColor.value.luminance() < 0.5f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
            }
            Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onExit) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = strings.backToDecks,
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    deck.title,
                    style = InkType.counter,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!sessionDone) {
                    Text(
                        strings.counter(index + 1, queue.size),
                        style = InkType.counter,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else if (browse) {
                    Text(
                        strings.cardBrowse,
                        style = InkType.eyebrow,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(
                            if (queue.isEmpty()) 0f
                            else (index / queue.size.toFloat()).coerceIn(0f, 1f),
                        )
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            Spacer(Modifier.height(4.dp))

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
                )
            } else {
                Box(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp, bottom = 4.dp),
                ) {
                    FlipCard(
                        card = queue[index],
                        lang = lang,
                        deckTag = deck.tag(lang),
                        flipped = flipped,
                        reduceMotion = reduceMotion,
                        strings = strings,
                        backdrop = backdrop,
                        onFlip = { flipped = !flipped },
                    )
                }
                NavRow(
                    index = index,
                    total = queue.size,
                    strings = strings,
                    onPrev = {
                        if (index > 0) {
                            index--
                            flipped = false
                        }
                    },
                    onNext = {
                        if (index < queue.size - 1) {
                            index++
                            flipped = false
                        }
                    },
                )
                ActionBar(
                    flipped = flipped,
                    strings = strings,
                    onAgain = {
                        pending = CardStatus.AGAIN
                        flipped = false
                    },
                    onGotIt = {
                        pending = CardStatus.KNOWN
                        flipped = false
                    },
                )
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

@Composable
private fun FlipCard(
    card: Card,
    lang: AppLang,
    deckTag: String,
    flipped: Boolean,
    reduceMotion: Boolean,
    strings: AppStrings,
    backdrop: Backdrop,
    onFlip: () -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "flip",
    )
    val density = LocalDensity.current.density
    // A card that only exists in English must be styled as English even when
    // the app is in Urdu mode; otherwise the Nastaliq face has to fake Latin
    // glyphs and the answer is right-aligned for no reason.
    val urdu = lang == AppLang.UR && card.hasUrdu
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
                onClick = onFlip,
            ),
    ) {
        if (rotation <= 90f) {
            CardFace(backdrop) {
                Column(
                    Modifier.fillMaxSize().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        strings.question,
                        style = InkType.eyebrow,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        card.q(lang),
                        style = if (urdu) InkType.questionUrdu else InkType.question,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    if (lang == AppLang.UR && !card.hasUrdu) {
                        Spacer(Modifier.height(12.dp))
                        EnglishOnlyBadge()
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(
                        strings.tapToReveal,
                        style = InkType.eyebrow,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                CardFace(backdrop) {
                    Column(
                        Modifier.fillMaxSize().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            strings.answer(deckTag),
                            style = InkType.eyebrow,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            card.a(lang),
                            style = if (urdu) InkType.answerUrdu else InkType.answer,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = if (urdu) TextAlign.Right else TextAlign.Start,
                        )
                        if (lang == AppLang.UR && !card.hasUrdu) {
                            Spacer(Modifier.height(12.dp))
                            EnglishOnlyBadge()
                        }
                    }
                }
            }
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
    Text(
        "This card is only available in English",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/**
 * Liquid-glass flashcard (Backdrop "Glass Bottom Sheet").
 *
 * Samples the page [backdrop], colour-lifts it, then bends it through the
 * card's rounded edge; only a light wash of the card surface on top. The
 * flat fill, border and drop shadow are replaced by the glass itself.
 */
@Composable
private fun CardFace(backdrop: Backdrop, content: @Composable () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val surfaceColor = MaterialTheme.colorScheme.surface
    Box(
        Modifier
            .fillMaxSize()
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    // Frosted-glass blur on what's behind the card. Blur only
                    // touches the sampled backdrop; the card's own text is drawn
                    // on top afterwards and stays crisp.
                    blur(16.dp.toPx())
                    lens(
                        refractionHeight = 24.dp.toPx(),
                        refractionAmount = 48.dp.toPx(),
                        depthEffect = true,
                    )
                },
                // no onDrawSurface: clear glass, no tint
            ),
    ) {
        content()
    }
}

@Composable
private fun ActionBar(
    flipped: Boolean,
    strings: AppStrings,
    onAgain: () -> Unit,
    onGotIt: () -> Unit,
) {
    if (flipped) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onAgain,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = warmAccent()),
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                Text(strings.again, style = InkType.eyebrow)
            }
            Button(
                onClick = onGotIt,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                Text(strings.gotIt, style = InkType.eyebrow)
            }
        }
    } else {
        Box(
            Modifier.fillMaxWidth().height(84.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                strings.tapHint,
                style = InkType.eyebrow,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

// Dark navigation ink for prev/next + counter.
private val NavInk = Color(0xFF111111)
private val NavInkDisabled = Color(0xFF111111).copy(alpha = 0.38f)

@Composable
private fun NavRow(
    index: Int,
    total: Int,
    strings: AppStrings,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavButton(
            label = strings.prev,
            icon = R.drawable.ic_chevron_left,
            enabled = index > 0,
            onClick = onPrev,
        )
        Text(
            strings.counter(index + 1, total),
            style = InkType.counter,
            // Dark navigation text for legibility on the photo background.
            color = NavInk,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        NavButton(
            label = strings.next,
            icon = R.drawable.ic_chevron_right,
            enabled = index < total - 1,
            onClick = onNext,
        )
    }
}

@Composable
private fun NavButton(label: String, icon: Int, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // Dark navigation ink; disabled items stay slightly lighter.
    val color = if (enabled) NavInk else NavInkDisabled
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = InkType.eyebrow, color = color)
    }
}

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
) {
    if (browse) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                strings.endOfDeckTitle,
                style = InkType.eyebrow,
                color = MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                strings.endOfDeckBody,
                style = InkType.body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            PrimaryButton(strings.startPractice, onStartPractice)
            Spacer(Modifier.height(12.dp))
            SecondaryButton(strings.backToDecksAction, onExit)
        }
        return
    }
    val complete = again == 0
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (complete) strings.sessionComplete else strings.roundComplete,
            style = InkType.eyebrow,
            color = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (complete) strings.allKnown(deck.cards.size)
            else strings.revisitTitle(again),
            style = InkType.appTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (complete) strings.deckMastered(deck.title(lang))
            else strings.reviewAgainBody(deck.title(lang)),
            style = InkType.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        if (complete) {
            PrimaryButton(strings.backToDecksAction, onExit)
            Spacer(Modifier.height(12.dp))
            SecondaryButton(strings.resetAndPractice, onResetAndPractice)
        } else {
            PrimaryButton(strings.revisitAgain(again), onRevisit)
            Spacer(Modifier.height(12.dp))
            SecondaryButton(strings.backToDecksAction, onExit)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            strings.knownInDeck(known, deck.cards.size),
            style = InkType.eyebrow,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Text(label, style = InkType.eyebrow)
    }
}

@Composable
private fun SecondaryButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Text(label, style = InkType.eyebrow)
    }
}








