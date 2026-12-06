package com.bpsc.flashcards.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.bpsc.flashcards.R
import com.bpsc.flashcards.data.Analytics
import com.bpsc.flashcards.data.AppLang
import com.bpsc.flashcards.data.CardsStatus
import com.bpsc.flashcards.data.CardStatus
import com.bpsc.flashcards.data.Deck
import com.bpsc.flashcards.data.InstallTracker
import com.bpsc.flashcards.data.MIXED_DECK_ID
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import kotlinx.coroutines.launch
import com.bpsc.flashcards.data.MOST_REPEATED_DECK_ID
import com.bpsc.flashcards.data.ReleaseInfo
import com.bpsc.flashcards.data.ThemeMode
import com.bpsc.flashcards.data.UpdateStatus
import com.bpsc.flashcards.ui.theme.ActionChip
import com.bpsc.flashcards.ui.theme.CashmereColors
import com.bpsc.flashcards.ui.theme.CashmereSection
import com.bpsc.flashcards.ui.theme.CashmereSegmented
import com.bpsc.flashcards.ui.theme.CashmereType
import com.bpsc.flashcards.ui.theme.LocalCashmereColors
import com.bpsc.flashcards.ui.theme.PrimaryButton
import com.bpsc.flashcards.ui.theme.urduAware
import com.bpsc.flashcards.ui.theme.LocalPaperColors
import com.bpsc.flashcards.ui.theme.PaperColors
import com.bpsc.flashcards.ui.theme.PaperType
import com.bpsc.flashcards.ui.theme.NooriNastaliq
import com.bpsc.flashcards.ui.theme.rememberPaperColors
import com.bpsc.flashcards.ui.theme.rememberCashmereColors
import java.text.NumberFormat
import java.util.Locale

/**
 * Home — rebuilt on the Cashmere design system (Better Design catalog): warm
 * cream ground, crisp white cards with hairline borders, flat near-black pill
 * actions and the playful blue/green/orange/yellow/purple accent pops. The
 * hierarchy is one task first — continue mixed practice — then the deck list.
 * Search, settings and the glass bottom navigation bar keep their own
 * treatments untouched.
 */

private enum class HomeSection { DECKS, SEARCH, INTERVIEW, THEME }

private fun count(n: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(n)

/**
 * WhatsApp contact button (home header, top-right).
 *
 * Opens a WhatsApp chat with the developer with a prefilled, still-editable
 * draft message. Uses an explicit `whatsapp://send` intent first — that puts
 * the text in the composer ready to edit — and falls back to the `wa.me`
 * link (which resolves to the chat via a chooser or error) if no package
 * handles the scheme.
 */
@Composable
private fun WhatsAppButton(colors: CashmereColors, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val message = "Hey developer, I wanted to make this feature in the app ..."
    // East-Africa / Pakistan number, international format without "+" or zero.
    val phone = "923128344837"
    fun open() {
        val schemeUri = Uri.parse("whatsapp://send?phone=$phone&text=${Uri.encode(message)}")
        val schemeIntent = Intent(Intent.ACTION_VIEW, schemeUri).apply {
            setPackage("com.whatsapp")
        }
        val httpIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://wa.me/$phone?text=${Uri.encode(message)}"),
        )
        try {
            context.startActivity(schemeIntent)
            Analytics.contactDeveloper()
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(httpIntent)
            } catch (_: ActivityNotFoundException) {
            }
        }
    }
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(colors.primary)
            .clickable(onClick = { open() }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_iconoir_whatsapp),
            contentDescription = "Message the developer on WhatsApp",
            tint = colors.onPrimary,
            modifier = Modifier.size(22.dp),
        )
    }
}

private fun Deck.known(states: Map<String, CardStatus>): Int =
    cards.count { states[it.id] == CardStatus.KNOWN }

private fun Deck.again(states: Map<String, CardStatus>): Int =
    cards.count { states[it.id] == CardStatus.AGAIN }

@Composable
fun DecksScreen(
    decks: List<Deck>,
    states: Map<String, CardStatus>,
    cardsStatus: CardsStatus,
    lang: AppLang,
    theme: ThemeMode,
    onToggleLang: () -> Unit,
    onToggleTheme: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDeck: (Int) -> Unit,
    onOpenCard: (deckId: Int, cardId: String) -> Unit,
    updateRelease: ReleaseInfo? = null,
    updateStatus: UpdateStatus = UpdateStatus.Idle,
    showUpdate: Boolean = false,
    onDownloadUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    interviewTab: @Composable () -> Unit = {},
    accountLabel: String? = null,
    onSignOut: () -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val colors = rememberPaperColors(dark = theme == ThemeMode.DARK)
    var section by remember { mutableStateOf(HomeSection.DECKS) }
    var query by remember { mutableStateOf("") }

    BackHandler(enabled = section != HomeSection.DECKS) {
        section = HomeSection.DECKS
        query = ""
    }

    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(section) {
        if (section != HomeSection.SEARCH) keyboard?.hide()
    }

    CompositionLocalProvider(
        LocalPaperColors provides colors,
        // Home reads the Cashmere tokens; the nav bar and settings keep the
        // paper theme they were built on.
        LocalCashmereColors provides rememberCashmereColors(dark = theme == ThemeMode.DARK),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.paper),
            contentAlignment = Alignment.TopCenter,
        ) {
            // The deck list (and the search / theme panes) is recorded into a
            // graphics layer so the nav can sample what is actually behind it:
            // colour lift and lens refraction both read from this one
            // layer. We draw the page background first, then the content, so
            // the bar never samples transparent pixels (Backdrop "Glass
            // Bottom Bar"). The lambda stays stable across recompositions
            // (including theme switches) so the layer keeps its coordinates
            // and never blanks.
            val backgroundColor = rememberUpdatedState(colors.paper)
            val backdropDraw: ContentDrawScope.() -> Unit = remember {
                {
                    drawRect(backgroundColor.value)
                    drawContent()
                }
            }
            val backdrop = rememberLayerBackdrop(onDraw = backdropDraw)

            Box(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .widthIn(max = 460.dp)
                    .fillMaxHeight(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .layerBackdrop(backdrop),
                ) {
                    when (section) {
                        HomeSection.DECKS -> HomeBody(
                            decks = decks,
                            states = states,
                            cardsStatus = cardsStatus,
                            lang = lang,
                            strings = strings,
                            showUpdate = showUpdate,
                            updateRelease = updateRelease,
                            updateStatus = updateStatus,
                            onDownloadUpdate = onDownloadUpdate,
                            onInstallUpdate = onInstallUpdate,
                            onDismissUpdate = onDismissUpdate,
                            onRefresh = onRefresh,
                            onOpenDeck = onOpenDeck,
                            onOpenCard = onOpenCard,
                        )

                        HomeSection.SEARCH -> SearchBody(
                            decks = decks,
                            states = states,
                            lang = lang,
                            query = query,
                            onQueryChange = { query = it },
                            onOpenCard = onOpenCard,
                        )

                        HomeSection.INTERVIEW -> interviewTab()

                        HomeSection.THEME -> ThemeBody(
                            lang = lang,
                            theme = theme,
                            colors = colors,
                            onToggleLang = onToggleLang,
                            onToggleTheme = onToggleTheme,
                            accountLabel = accountLabel,
                            onSignOut = onSignOut,
                        )
                    }
                }

                GlassBottomBar(
                    selected = section.ordinal,
                    colors = colors,
                    backdrop = backdrop,
                    onSelect = { index ->
                        when (index) {
                            0 -> {
                                section = HomeSection.DECKS
                                query = ""
                            }
                            1 -> section = HomeSection.SEARCH
                            2 -> section = HomeSection.INTERVIEW
                            else -> section = HomeSection.THEME
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- home

@Composable
private fun HomeBody(
    decks: List<Deck>,
    states: Map<String, CardStatus>,
    cardsStatus: CardsStatus,
    lang: AppLang,
    strings: AppStrings,
    showUpdate: Boolean,
    updateRelease: ReleaseInfo?,
    updateStatus: UpdateStatus,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDeck: (Int) -> Unit,
    onOpenCard: (deckId: Int, cardId: String) -> Unit,
) {
    val colors = LocalCashmereColors.current

    val mixed = decks.firstOrNull { it.id == MIXED_DECK_ID }
    // The ranked "most asked" deck leads the list. The constant names one id,
    // but the live bank tags that deck instead of numbering it 24, so fall
    // back to the tag before giving up.
    val repeated = decks.firstOrNull { it.id == MOST_REPEATED_DECK_ID }
        ?: decks.firstOrNull { it.tag(AppLang.EN).contains("MOST ASKED", ignoreCase = true) }
    val rest = decks.filter {
        it.id != MIXED_DECK_ID && it.id != repeated?.id
    }

    val total = mixed?.cards?.size ?: decks.filter { it.id != MIXED_DECK_ID }.sumOf { it.cards.size }
    val mastered = mixed?.known(states) ?: 0
    val again = mixed?.again(states) ?: 0
    val firstAgain = mixed?.cards?.firstOrNull { states[it.id] == CardStatus.AGAIN }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 124.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        strings.appTitle,
                        style = CashmereType.screenTitle,
                        color = colors.ink,
                    )
                }
                Spacer(Modifier.width(12.dp))
                WhatsAppButton(colors)
            }
        }

        if (showUpdate && updateRelease != null) {
            item {
                Spacer(Modifier.height(18.dp))
                UpdateBanner(
                    release = updateRelease,
                    status = updateStatus,
                    onDownload = onDownloadUpdate,
                    onInstall = onInstallUpdate,
                    onDismiss = onDismissUpdate,
                )
            }
        }

        // One task first: pick the shuffle back up.
        item {
            Spacer(Modifier.height(24.dp))
            ContinueCard(
                mixed = mixed,
                mastered = mastered,
                again = again,
                total = total,
                lang = lang,
                onContinue = { onOpenDeck(MIXED_DECK_ID) },
                onReview = {
                    val card = firstAgain
                    if (card != null) onOpenCard(MIXED_DECK_ID, card.id) else onOpenDeck(MIXED_DECK_ID)
                },
            )
        }

        item {
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_iconoir_book),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Decks",
                    style = CashmereType.section,
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }

        if (repeated != null) {
            item {
                Spacer(Modifier.height(12.dp))
                FeaturedDeckCard(
                    deck = repeated,
                    known = repeated.known(states),
                    lang = lang,
                    onOpen = { onOpenDeck(repeated.id) },
                )
            }
        }

        items(rest, key = { it.id }) { deck ->
            Spacer(Modifier.height(10.dp))
            DeckRowCard(
                deck = deck,
                known = deck.known(states),
                lang = lang,
                onOpen = { onOpenDeck(deck.id) },
            )
        }

        item {
            Spacer(Modifier.height(20.dp))
            SyncLine(status = cardsStatus, total = total, onRetry = onRefresh)
            Spacer(Modifier.height(12.dp))
            Text(strings.footerNote, style = CashmereType.small, color = colors.muted)
        }
    }
}

/**
 * The P0 surface: mixed practice, how far it has come, and the one tap that
 * resumes it. White card, hairline border, near-black pill action.
 */
@Composable
private fun ContinueCard(
    mixed: Deck?,
    mastered: Int,
    again: Int,
    total: Int,
    lang: AppLang,
    onContinue: () -> Unit,
    onReview: () -> Unit,
) {
    val colors = LocalCashmereColors.current
    val title = mixed?.title(lang) ?: "Mixed Practice"

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(colors.hero)
            .padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.onHero.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_iconoir_check_circle),
                    contentDescription = null,
                    tint = colors.onHero,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = CashmereType.cardTitle,
                    color = colors.onHero,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "All ${count(total)} cards, shuffled",
                    style = CashmereType.small,
                    color = colors.onHeroMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(count(mastered), style = CashmereType.display, color = colors.onHero)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.padding(bottom = 8.dp)) {
                Text("of ${count(total)}", style = CashmereType.small, color = colors.onHeroMuted)
                Text("mastered", style = CashmereType.small, color = colors.onHeroMuted)
            }
        }

        Spacer(Modifier.height(14.dp))
        PaperBar(
            progress = if (total > 0) mastered.toFloat() / total else 0f,
            track = colors.onHeroTrack,
            fill = colors.heroAccent,
            height = 8.dp,
        )

        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(colors.heroAccent)
                    .clickable(onClickLabel = "Resume mixed practice", onClick = onContinue)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Continue practice", style = CashmereType.button, color = colors.onHeroAccent)
                Spacer(Modifier.width(8.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_iconoir_arrow_right),
                    contentDescription = null,
                    tint = colors.onHeroAccent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(
                Modifier
                    .width(122.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .border(1.5.dp, colors.onHeroLine, RoundedCornerShape(25.dp))
                    .clickable(onClickLabel = "Review cards marked again", onClick = onReview),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (again > 0) {
                        Icon(
                            painter = painterResource(R.drawable.ic_iconoir_refresh),
                            contentDescription = null,
                            tint = colors.onHero,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        if (again > 0) "Review $again" else "Review",
                        style = CashmereType.button,
                        color = colors.onHero,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedDeckCard(deck: Deck, known: Int, lang: AppLang, onOpen: () -> Unit) {
    val colors = LocalCashmereColors.current
    val (pop, onPop) = colors.pop(3)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(pop)
            .clickable(onClickLabel = "Open deck", onClick = onOpen)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(onPop.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_iconoir_star),
                    contentDescription = null,
                    tint = onPop,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text("Most asked", style = CashmereType.chip, color = onPop)
            }
            Spacer(Modifier.weight(1f))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = onPop,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            deck.title(lang),
            style = CashmereType.cardTitle,
            color = onPop,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${count(known)} / ${count(deck.cards.size)}",
                style = CashmereType.count,
                color = onPop.copy(alpha = 0.75f),
            )
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                PaperBar(
                    progress = if (deck.cards.isNotEmpty()) known.toFloat() / deck.cards.size else 0f,
                    track = onPop.copy(alpha = 0.18f),
                    fill = onPop,
                    height = 5.dp,
                )
            }
        }
    }
}

@Composable
private fun DeckRowCard(deck: Deck, known: Int, lang: AppLang, onOpen: () -> Unit) {
    val colors = LocalCashmereColors.current
    val (pop, onPop) = colors.pop(deck.id)

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
            .clickable(onClickLabel = "Open deck", onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(pop),
            contentAlignment = Alignment.Center,
        ) {
            // The English tag's first letter: chrome stays Latin in every
            // language, and the Instrument face has no Arabic glyphs.
            Text(deck.tag(AppLang.EN).take(1), style = CashmereType.chip, color = onPop)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                deck.title(lang),
                style = CashmereType.rowTitle,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${count(known)} of ${count(deck.cards.size)} known",
                style = CashmereType.small,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun PaperBar(progress: Float, track: Color, fill: Color, height: Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(fill),
        )
    }
}

@Composable
private fun SyncLine(status: CardsStatus, total: Int, onRetry: () -> Unit) {
    val colors = LocalCashmereColors.current
    val (text, detail, live) = when (status) {
        is CardsStatus.Loading -> Triple("Checking for card updates", null, true)
        is CardsStatus.Updated ->
            Triple(
                if (status.changed) "Cards updated" else "Cards up to date",
                "${count(total)} questions",
                true,
            )
        is CardsStatus.Stale -> Triple("Offline copy", "tap to retry", false)
        CardsStatus.Idle -> Triple("Cards up to date", "${count(total)} questions", true)
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (!live) Modifier.clickable(onClick = onRetry) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (live) colors.success else colors.onPopGold),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = CashmereType.small, color = colors.ink)
        if (detail != null) {
            Spacer(Modifier.width(6.dp))
            Text(detail, style = CashmereType.small, color = colors.muted)
        }
    }
}

// ---------------------------------------------------------------- search

@Composable
private fun SearchBody(
    decks: List<Deck>,
    states: Map<String, CardStatus>,
    lang: AppLang,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenCard: (deckId: Int, cardId: String) -> Unit,
) {
    val colors = LocalCashmereColors.current
    val hits = remember(decks, query, lang) { searchCards(decks, query, lang) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 124.dp),
    ) {
        item {
            Text("Find a question", style = CashmereType.screenTitle, color = colors.ink)
        }

        item {
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            "Search questions and answers…",
                            style = CashmereType.body,
                            color = colors.muted,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = CashmereType.body.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.primary),
                        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus),
                    )
                }
                if (query.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onQueryChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Clear search",
                            tint = colors.muted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        when {
            query.isBlank() -> item {
                Spacer(Modifier.height(20.dp))
                Text(
                    "Search every question and answer, in both languages.",
                    style = CashmereType.body,
                    color = colors.muted,
                )
            }

            hits.isEmpty() -> item {
                Spacer(Modifier.height(24.dp))
                Text("No cards match", style = CashmereType.cardTitle, color = colors.ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Try a shorter word.",
                    style = CashmereType.body,
                    color = colors.muted,
                )
            }

            else -> {
                item {
                    Spacer(Modifier.height(20.dp))
                    Text(
                        if (hits.size == 1) "1 card matches" else "${count(hits.size)} cards match",
                        style = CashmereType.small,
                        color = colors.muted,
                    )
                }
                items(hits, key = { "${it.deck.id}:${it.card.id}" }) { hit ->
                    Spacer(Modifier.height(10.dp))
                    SearchRow(
                        hit = hit,
                        lang = lang,
                        onClick = { onOpenCard(hit.deck.id, hit.card.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchRow(hit: SearchHit, lang: AppLang, onClick: () -> Unit) {
    val colors = LocalCashmereColors.current
    val (pop, onPop) = colors.pop(hit.deck.id)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .clickable(onClickLabel = "Open card", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            hit.deck.tag(lang),
            style = urduAware(hit.deck.tag(lang), CashmereType.small),
            color = onPop,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(pop)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            hit.card.q(lang),
            style = urduAware(hit.card.q(lang), CashmereType.cardTitle),
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "${hit.deck.title(lang)}, Card ${hit.card.n} of ${hit.deck.cards.size}",
            style = urduAware(hit.deck.title(lang), CashmereType.small),
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------- nav & settings

/** One tab's share of the ink capsule: 336dp interior / 4 slots. */
private val NavSlot = 84.dp

/** The ink capsule's inset from its own rounded edge to the row of tabs. */
private val NavInset = 8.dp

/** Height of the floating glass bar. */
private val NavBarHeight = 68.dp

/** Frosted-glass blur for the bottom bar track: hides anything behind it. */
private val BottomNavBlur = 20.dp

/**
 * Liquid-glass bottom bar (Backdrop "Glass Bottom Bar").
 *
 * The bar samples the [backdrop] recorded from the content underneath and
 * redraws it through the app's own order — colour lift ⇒ lens
 * refraction — with only a light tint for readability. No flat translucent
 * fill, no hand-drawn sheen: the glass is the effect.
 */
/**
 * The shared liquid-glass sliding bar used by BOTH the Home bottom navigation
 * bar and the language/theme toggles. Clear glass, no tint; one travelling
 * glass chip springs (dampingRatio 0.9 / MediumLow) to the selected slot.
 * `slots` fill the row; `slotWidth` * slotCount sizes the capsule.
 */
@Composable
private fun GlassSlidingBar(
    selected: Int,
    slotCount: Int,
    slotWidth: Dp,
    backdrop: Backdrop,
    barHeight: Dp = 64.dp,
    inset: Dp = NavInset,
    barCorner: Dp = 32.dp,
    chipCorner: Dp = 19.dp,
    barLensHeight: Dp = 16.dp,
    barLensAmount: Dp = 32.dp,
    chipLensHeight: Dp = 12.dp,
    chipLensAmount: Dp = 18.dp,
    // Press-to-scale (Backdrop interactive glass tutorial): when enabled, a
    // press springs the glass to a slightly larger scale while `layerBlock`
    // keeps the sampled backdrop correctly positioned (it does not scale).
    // Default off ⇒ the bottom navigation bar rendering is unchanged.
    pressToScale: Boolean = false,
    modifier: Modifier = Modifier,
    /** Frost tint laid over the blurred backdrop so tab labels stay legible. */
    barTint: Color = Color.White.copy(alpha = 0.42f),
    /** When set, the travelling chip is a solid pill in this colour instead of glass. */
    chipColor: Color? = null,
    /** Ink drawn inside the solid chip: icon, label and top gloss. */
    chipInk: Color = Color.White,
    slots: @Composable RowScope.() -> Unit,
) {
    val slide by animateDpAsState(
        targetValue = slotWidth * selected,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
        label = "glass-slide",
    )

    // Same interaction + spring system as the interactive glass bottom bar:
    // `Animatable` progress driven by `awaitEachGesture`, spring released back.
    val animationScope = rememberCoroutineScope()
    val progressAnimation = remember { Animatable(0f) }
    val pressSpring = remember { spring(dampingRatio = 0.5f, stiffness = 300f, visibilityThreshold = 0.001f) }

    // `layerBlock`, NOT `graphicsLayer`, applies the scale so the backdrop
    // sampled through the glass stays put while only the glass surface scales.
    val glassLayerBlock: (GraphicsLayerScope.() -> Unit)? =
        if (pressToScale) {
            {
                val progress = progressAnimation.value
                val maxScale = if (size.width > 0f) (size.width + 16f.dp.toPx()) / size.width else 1f
                val scale = lerp(1f, maxScale, progress)
                scaleX = scale
                scaleY = scale
            }
        } else {
            null
        }

    val pressModifier =
        if (pressToScale) {
            Modifier.pointerInput(animationScope) {
                val animationSpec = pressSpring
                awaitEachGesture {
                    // press
                    awaitFirstDown()
                    animationScope.launch {
                        progressAnimation.animateTo(1f, animationSpec)
                    }
                    // release
                    waitForUpOrCancellation()
                    animationScope.launch {
                        progressAnimation.animateTo(0f, animationSpec)
                    }
                }
            }
        } else {
            Modifier
        }

    Box(
        modifier
            .width(slotWidth * slotCount + inset * 2)
            .height(barHeight)
            .then(pressModifier),
    ) {
        // Track — frosted glass with a crisp silhouette. The lift shadow is the
        // platform's own (so it may sit outside the shape), then the glass is
        // clipped to the capsule: the blur samples saturated content from
        // behind and would otherwise bleed a coloured fringe past the edge.
        Box(
            Modifier
                .matchParentSize()
                .shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(barCorner),
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.18f),
                    spotColor = Color.Black.copy(alpha = 0.26f),
                )
                .clip(RoundedCornerShape(barCorner))
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedCornerShape(barCorner) },
                    effects = {
                        // Real frosted glass: blur whatever is behind the bar so
                        // its text/screenshots aren't readable through it, then
                        // lens refraction on top. No vibrancy: on a saturated
                        // lime ground it tints the bar's edges green.
                        blur(BottomNavBlur.toPx())
                        lens(
                            refractionHeight = barLensHeight.toPx(),
                            refractionAmount = barLensAmount.toPx(),
                            depthEffect = false,
                        )
                    },
                    highlight = { Highlight(width = 1.dp, alpha = 0.7f) },
                    shadow = null,
                    layerBlock = glassLayerBlock,
                ),
        )
        // Frost tint: a thin milk wash over the blur so the tab labels stay
        // legible whatever scrolls underneath, while the glass still reads.
        Box(
            Modifier
                .matchParentSize()
                .padding(1.dp)
                .clip(RoundedCornerShape(barCorner - 1.dp))
                .background(barTint),
        )
        // Clip the moving parts to the track's own silhouette: the pill's soft
        // shadow must read as depth *inside* the glass, never as a glow that
        // spills past the bar's edge.
        Box(
            Modifier
                .matchParentSize()
                .padding(inset)
                .clip(RoundedCornerShape(barCorner - inset)),
        ) {
            // One travelling pill, springs to the selected slot.
            Box(
                Modifier
                    .offset(x = slide)
                    .width(slotWidth)
                    .fillMaxHeight(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 2.dp, vertical = 6.dp)
                        .then(
                            if (chipColor != null) {
                                Modifier
                                    .clip(RoundedCornerShape(chipCorner))
                                    .background(chipColor)
                                    .border(
                                        width = 1.dp,
                                        color = chipInk.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(chipCorner),
                                    )
                            } else {
                                Modifier.drawBackdrop(
                                    backdrop = backdrop,
                                    shape = { RoundedCornerShape(chipCorner) },
                                    effects = {
                                        vibrancy()
                                        lens(
                                            refractionHeight = chipLensHeight.toPx(),
                                            refractionAmount = chipLensAmount.toPx(),
                                        )
                                    },
                                    highlight = { Highlight(width = 1.dp, alpha = 0.8f) },
                                    shadow = null,
                                    layerBlock = glassLayerBlock,
                                )
                            },
                        ),
                ) {
                    if (chipColor != null) {
                        // Top gloss: a short, soft light line, not a gradient.
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(0.62f)
                                .height(1.dp)
                                .background(chipInk.copy(alpha = 0.16f)),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxSize()) { slots() }
        }
    }
}
@Composable
private fun GlassBottomBar(
    selected: Int,
    colors: PaperColors,
    backdrop: Backdrop,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cash = LocalCashmereColors.current
    val dark = colors.paper.luminance() < 0.5f
    // Shared liquid-glass sliding bar; 4 slots tile 336dp + inset.
    Box(
        modifier
            .fillMaxWidth()
            .padding(bottom = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassSlidingBar(
            selected = selected,
            slotCount = 4,
            slotWidth = NavSlot,
            barHeight = NavBarHeight,
            backdrop = backdrop,
            barTint = if (dark) {
                Color(0xFF0B120E).copy(alpha = 0.52f)
            } else {
                Color.White.copy(alpha = 0.55f)
            },
            chipColor = cash.popLime,
            chipInk = cash.onPopLime,
        ) {
            NavTab(
                R.drawable.ic_grid,
                "Decks",
                selected == 0,
                cash.onPopLime,
                colors.muted,
                Modifier.weight(1f),
            ) { onSelect(0) }
            NavTab(
                R.drawable.ic_search,
                "Search",
                selected == 1,
                cash.onPopLime,
                colors.muted,
                Modifier.weight(1f),
            ) { onSelect(1) }
            NavTab(
                R.drawable.ic_mic,
                "Interview",
                selected == 2,
                cash.onPopLime,
                colors.muted,
                Modifier.weight(1f),
            ) { onSelect(2) }
            NavTab(
                R.drawable.ic_sliders,
                "Settings",
                selected == 3,
                cash.onPopLime,
                colors.muted,
                Modifier.weight(1f),
            ) { onSelect(3) }
        }
    }
}

@Composable
private fun NavTab(
    icon: Int,
    label: String,
    active: Boolean,
    activeInk: Color,
    inactiveInk: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // Hold the ink for a beat in both directions: it should not turn dark while
    // the lime pill is still underneath, nor arrive before the pill does.
    val ink by animateColorAsState(
        targetValue = if (active) activeInk else inactiveInk,
        animationSpec = tween(durationMillis = 240, delayMillis = 110),
        label = "nav-ink",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (active) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "nav-icon-scale",
    )
    Column(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(22.dp))
            .selectable(
                selected = active,
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = ink,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = PaperType.nav,
            color = ink,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun ThemeBody(
    lang: AppLang,
    theme: ThemeMode,
    colors: PaperColors,
    onToggleLang: () -> Unit,
    onToggleTheme: () -> Unit,
    accountLabel: String?,
    onSignOut: () -> Unit,
) {
    val cash = LocalCashmereColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 124.dp),
    ) {
        item {
            Text("Settings", style = CashmereType.screenTitle, color = cash.ink)
        }

        item {
            Spacer(Modifier.height(24.dp))
            CashmereSection("Language") {
                CashmereSegmented(
                    options = listOf("English", "اردو"),
                    selectedIndex = if (lang == AppLang.UR) 1 else 0,
                    onSelect = { index ->
                        if ((index == 1) != (lang == AppLang.UR)) onToggleLang()
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Card text only; labels stay English",
                    style = CashmereType.small,
                    color = cash.muted,
                )
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            CashmereSection("Appearance") {
                CashmereSegmented(
                    options = listOf("Light", "Dark"),
                    selectedIndex = if (theme == ThemeMode.DARK) 1 else 0,
                    onSelect = { index ->
                        if ((index == 1) != (theme == ThemeMode.DARK)) onToggleTheme()
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Follows your phone",
                    style = CashmereType.small,
                    color = cash.muted,
                )
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            CashmereSection("Privacy") {
                val context = LocalContext.current
                val analyticsScope = rememberCoroutineScope()
                var shareAnonymousUsage by remember { mutableStateOf(InstallTracker.isConsented(context)) }
                CashmereSegmented(
                    options = listOf("Off", "On"),
                    selectedIndex = if (shareAnonymousUsage) 1 else 0,
                    onSelect = { index ->
                        val on = index == 1
                        if (on != shareAnonymousUsage) {
                            shareAnonymousUsage = on
                            InstallTracker.setConsent(context, on)
                            // Firebase Analytics rides this same switch: off by
                            // default, on only while the user keeps it on.
                            Analytics.setEnabled(on)
                            if (on) analyticsScope.launch { InstallTracker.onAppStart(context) }
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Off by default. Nothing is sent.",
                    style = CashmereType.small,
                    color = cash.muted,
                )
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            CashmereSection("Account") {
                Text(
                    accountLabel ?: "Not signed in",
                    style = CashmereType.cardTitle,
                    color = cash.ink,
                )
                if (accountLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Saves progress across devices",
                        style = CashmereType.small,
                        color = cash.muted,
                    )
                    Spacer(Modifier.height(12.dp))
                    ActionChip("Sign out", onClick = onSignOut, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}





