package pl.librarium

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pl.librarium.data.FlashcardReviewGrade
import pl.librarium.data.LibraryDb
import pl.librarium.data.VocabFlashcard
import pl.librarium.reader.PixelSfxEngine
import pl.librarium.reader.SfxTone
import java.util.Locale

private enum class GrimoireTab {
    DUEL,
    DECK
}

/** Exports vocabulary flashcards to UTF-8 TSV (`term\tdefinition\tbookTitle\tmastery`) safe for Anki import. */
internal object VocabTsvExporter {
    private val UNSAFE_TSV_CHARS = Regex("[\\t\\r\\n]+")

    fun exportTsv(cards: List<VocabFlashcard>): String {
        if (cards.isEmpty()) return ""
        return cards.joinToString(separator = "\n") { card ->
            val term = sanitizeField(card.term)
            val definition = sanitizeField(card.definition)
            val bookTitle = sanitizeField(card.bookTitle)
            "$term\t$definition\t$bookTitle\t${card.mastery}"
        }
    }

    private fun sanitizeField(raw: String): String =
        UNSAFE_TSV_CHARS.replace(raw, " ").trim()
}

/**
 * 16-bit Pixel-Art RPG Vocabulary Grimoire dialog featuring SM-2 spaced-repetition duel mode,
 * full deck search/creation/deletion, RPG review milestone rewards, and Anki TSV export.
 */
@Composable
internal fun VocabGrimoireDialog(
    db: LibraryDb,
    onExportAnkiTsv: (String) -> Unit,
    onAwardReviewReward: (sparks: Int, bondXp: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current

    var allCards by remember(db) { mutableStateOf(db.allFlashcardsSnapshot()) }
    var dueCards by remember(db) { mutableStateOf(db.dueFlashcards()) }
    var selectedTab by remember { mutableStateOf(GrimoireTab.DUEL) }
    var revealed by remember { mutableStateOf(false) }
    var reviewedInSession by remember { mutableIntStateOf(0) }
    var rewardBannerVisible by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var newTerm by remember { mutableStateOf("") }
    var newDefinition by remember { mutableStateOf("") }
    var newBookTitle by remember { mutableStateOf("") }

    fun refreshDeck() {
        allCards = db.allFlashcardsSnapshot()
        dueCards = db.dueFlashcards()
    }

    val filteredCards = remember(allCards, searchQuery) {
        val needle = searchQuery.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) {
            allCards
        } else {
            allCards.filter { card ->
                card.term.lowercase(Locale.ROOT).contains(needle) ||
                    card.definition.lowercase(Locale.ROOT).contains(needle) ||
                    card.bookTitle.lowercase(Locale.ROOT).contains(needle)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PixelPanelSurface(
            modifier = modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
                .heightIn(max = 880.dp),
            skin = skin,
            containerColor = scheme.surface,
            borderColor = Color(0xFFE5BC54),
            shadowColor = Color(0xFF140D06)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.DICTIONARY,
                        tint = Color(0xFFE5BC54),
                        secondaryTint = scheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Grimuar Słów 2.0",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = scheme.onSurface
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Do powtórki: ${dueCards.size}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = scheme.primary
                            )
                            Text(
                                text = "Talia: ${allCards.size}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                    PixelRpgIconButton(
                        icon = PixelIconKind.CLOSE,
                        contentDescription = "Zamknij",
                        onClick = onDismiss
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelRpgChip(
                        label = "Pojedynek Powtórkowy",
                        selected = selectedTab == GrimoireTab.DUEL,
                        onClick = {
                            PixelSfxEngine.play(context, SfxTone.CLICK)
                            selectedTab = GrimoireTab.DUEL
                        },
                        leadingIcon = PixelIconKind.SWORD
                    )
                    PixelRpgChip(
                        label = "Talia",
                        selected = selectedTab == GrimoireTab.DECK,
                        onClick = {
                            PixelSfxEngine.play(context, SfxTone.CLICK)
                            selectedTab = GrimoireTab.DECK
                        },
                        leadingIcon = PixelIconKind.SCROLL
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (selectedTab) {
                        GrimoireTab.DUEL -> {
                            DuelReviewSection(
                                dueCards = dueCards,
                                revealed = revealed,
                                reviewedInSession = reviewedInSession,
                                rewardBannerVisible = rewardBannerVisible,
                                onReveal = {
                                    PixelSfxEngine.play(context, SfxTone.CLICK)
                                    revealed = true
                                },
                                onGrade = { card, grade ->
                                    if (db.reviewFlashcardGraded(card.id, grade)) {
                                        val nextCount = reviewedInSession + 1
                                        reviewedInSession = nextCount
                                        if (nextCount % 3 == 0) {
                                            rewardBannerVisible = true
                                            PixelSfxEngine.play(context, SfxTone.GIFT_CHIME)
                                            onAwardReviewReward(2, 5)
                                        } else {
                                            rewardBannerVisible = false
                                            val tone = if (grade == FlashcardReviewGrade.GOOD || grade == FlashcardReviewGrade.EASY) {
                                                SfxTone.GIFT_CHIME
                                            } else {
                                                SfxTone.CLICK
                                            }
                                            PixelSfxEngine.play(context, tone)
                                        }
                                        revealed = false
                                        refreshDeck()
                                    }
                                },
                                onOpenDeck = { selectedTab = GrimoireTab.DECK }
                            )
                        }
                        GrimoireTab.DECK -> {
                            DeckManagementSection(
                                cards = filteredCards,
                                searchQuery = searchQuery,
                                onSearchQueryChange = { searchQuery = it },
                                newTerm = newTerm,
                                onNewTermChange = { newTerm = it.take(120) },
                                newDefinition = newDefinition,
                                onNewDefinitionChange = { newDefinition = it.take(1800) },
                                newBookTitle = newBookTitle,
                                onNewBookTitleChange = { newBookTitle = it.take(200) },
                                onAddCard = {
                                    val savedId = db.saveFlashcard(newTerm, newDefinition, newBookTitle)
                                    if (savedId > 0L) {
                                        PixelSfxEngine.play(context, SfxTone.GIFT_CHIME)
                                        newTerm = ""
                                        newDefinition = ""
                                        newBookTitle = ""
                                        refreshDeck()
                                    }
                                },
                                onDeleteCard = { card ->
                                    if (db.deleteFlashcard(card.id)) {
                                        PixelSfxEngine.play(context, SfxTone.CLICK)
                                        refreshDeck()
                                    }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = scheme.outlineVariant)

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 420.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelRpgButton(
                                text = "Eksport Anki TSV",
                                onClick = {
                                    val tsv = VocabTsvExporter.exportTsv(allCards)
                                    PixelSfxEngine.play(context, SfxTone.CLICK)
                                    onExportAnkiTsv(tsv)
                                },
                                icon = PixelIconKind.DOWNLOADS,
                                primary = false,
                                enabled = allCards.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            )
                            PixelRpgButton(
                                text = "Zamknij",
                                onClick = onDismiss,
                                icon = PixelIconKind.CLOSE,
                                primary = false
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelRpgButton(
                                text = "Eksport Anki TSV",
                                onClick = {
                                    val tsv = VocabTsvExporter.exportTsv(allCards)
                                    PixelSfxEngine.play(context, SfxTone.CLICK)
                                    onExportAnkiTsv(tsv)
                                },
                                icon = PixelIconKind.DOWNLOADS,
                                primary = false,
                                enabled = allCards.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            PixelRpgButton(
                                text = "Zamknij",
                                onClick = onDismiss,
                                icon = PixelIconKind.CLOSE,
                                primary = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuelReviewSection(
    dueCards: List<VocabFlashcard>,
    revealed: Boolean,
    reviewedInSession: Int,
    rewardBannerVisible: Boolean,
    onReveal: () -> Unit,
    onGrade: (VocabFlashcard, FlashcardReviewGrade) -> Unit,
    onOpenDeck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current
    val comboStep = reviewedInSession % 3

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            skin = skin,
            containerColor = scheme.surfaceVariant.copy(alpha = 0.72f),
            borderColor = scheme.outline
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Seria pojedynku: $comboStep/3 (co 3 fiszki +2 Iskry, +5 Więzi)",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Ocenione: $reviewedInSession",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                PixelSegmentedProgress(
                    fraction = if (rewardBannerVisible) 1f else comboStep / 3f,
                    segments = 3,
                    activeColor = Color(0xFFE5BC54),
                    modifier = Modifier.fillMaxWidth()
                )
                if (rewardBannerVisible) {
                    Text(
                        text = "Nagroda Grimuaru: +2 Iskry, +5 Więzi!",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = scheme.primary
                    )
                }
            }
        }

        val currentCard = dueCards.firstOrNull()
        if (currentCard == null) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                skin = skin,
                containerColor = scheme.primaryContainer.copy(alpha = 0.45f),
                borderColor = scheme.primary
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Wszystkie runy na dziś opanowane!",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Brak fiszek oczekujących na powtórkę. Dodaj nowe słówka w talii lub wyeksportuj zestaw do Anki.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant
                    )
                    PixelRpgButton(
                        text = "Przejdź do talii",
                        onClick = onOpenDeck,
                        icon = PixelIconKind.SCROLL,
                        primary = false
                    )
                }
            }
            return
        }

        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            skin = skin,
            containerColor = scheme.surfaceVariant.copy(alpha = 0.78f),
            borderColor = Color(0xFFE5BC54)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(scheme.primaryContainer.copy(alpha = 0.8f))
                            .border(1.dp, scheme.outline)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Poziom ${currentCard.mastery}/5",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = scheme.onPrimaryContainer
                        )
                    }
                    if (currentCard.bookTitle.isNotBlank()) {
                        Text(
                            text = currentCard.bookTitle,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = currentCard.term,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = scheme.onSurface
                )

                if (!revealed) {
                    PixelRpgButton(
                        text = "Odsłoń znaczenie",
                        onClick = onReveal,
                        icon = PixelIconKind.SPARK,
                        primary = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        skin = skin,
                        containerColor = scheme.surface,
                        borderColor = scheme.outlineVariant
                    ) {
                        Text(
                            text = currentCard.definition,
                            fontFamily = FontFamily.Serif,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            color = scheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelRpgButton(
                            text = FlashcardReviewGrade.AGAIN.labelPl,
                            onClick = { onGrade(currentCard, FlashcardReviewGrade.AGAIN) },
                            icon = PixelIconKind.CLOSE,
                            primary = false,
                            modifier = Modifier.weight(1f)
                        )
                        PixelRpgButton(
                            text = FlashcardReviewGrade.HARD.labelPl,
                            onClick = { onGrade(currentCard, FlashcardReviewGrade.HARD) },
                            icon = PixelIconKind.SHIELD,
                            primary = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelRpgButton(
                            text = FlashcardReviewGrade.GOOD.labelPl,
                            onClick = { onGrade(currentCard, FlashcardReviewGrade.GOOD) },
                            icon = PixelIconKind.CHECKLIST,
                            primary = true,
                            modifier = Modifier.weight(1f)
                        )
                        PixelRpgButton(
                            text = FlashcardReviewGrade.EASY.labelPl,
                            onClick = { onGrade(currentCard, FlashcardReviewGrade.EASY) },
                            icon = PixelIconKind.SPARK,
                            primary = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckManagementSection(
    cards: List<VocabFlashcard>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    newTerm: String,
    onNewTermChange: (String) -> Unit,
    newDefinition: String,
    onNewDefinitionChange: (String) -> Unit,
    newBookTitle: String,
    onNewBookTitleChange: (String) -> Unit,
    onAddCard: () -> Unit,
    onDeleteCard: (VocabFlashcard) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current
    val now = System.currentTimeMillis()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PixelRpgSearchBar(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = "Szukaj słówka lub definicji...",
            modifier = Modifier.fillMaxWidth()
        )

        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            skin = skin,
            containerColor = scheme.surfaceVariant.copy(alpha = 0.68f),
            borderColor = scheme.outline
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "NOWA FISZKA",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = scheme.primary
                )
                PixelRpgTextField(
                    value = newTerm,
                    onValueChange = onNewTermChange,
                    label = "Słówko / pojęcie",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PixelRpgTextField(
                    value = newDefinition,
                    onValueChange = onNewDefinitionChange,
                    label = "Znaczenie / definicja",
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
                PixelRpgTextField(
                    value = newBookTitle,
                    onValueChange = onNewBookTitleChange,
                    label = "Tytuł książki (opcjonalnie)",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PixelRpgButton(
                    text = "Dodaj fiszkę",
                    onClick = onAddCard,
                    icon = PixelIconKind.PLUS,
                    primary = true,
                    enabled = newTerm.isNotBlank() && newDefinition.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (cards.isEmpty()) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                skin = skin,
                containerColor = scheme.surfaceVariant.copy(alpha = 0.55f),
                borderColor = scheme.outlineVariant
            ) {
                Text(
                    text = "Brak fiszek w tym widoku.",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            cards.forEach { card ->
                val isDue = card.nextReviewAt <= now
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    skin = skin,
                    containerColor = scheme.surfaceVariant.copy(alpha = 0.72f),
                    borderColor = scheme.outline
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = card.term,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = card.definition,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = scheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(scheme.primaryContainer.copy(alpha = 0.75f))
                                        .border(1.dp, scheme.outlineVariant)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Poziom ${card.mastery}/5",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = scheme.onPrimaryContainer
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .background(
                                            if (isDue) scheme.primary.copy(alpha = 0.16f)
                                            else scheme.surface.copy(alpha = 0.8f)
                                        )
                                        .border(1.dp, if (isDue) scheme.primary else scheme.outlineVariant)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isDue) "Do powtórki" else "Zaplanowana",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = if (isDue) scheme.primary else scheme.onSurfaceVariant
                                    )
                                }
                                if (card.bookTitle.isNotBlank()) {
                                    Text(
                                        text = card.bookTitle,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        PixelRpgIconButton(
                            icon = PixelIconKind.TRASH,
                            contentDescription = "Usuń ${card.term}",
                            onClick = { onDeleteCard(card) },
                            tint = scheme.error
                        )
                    }
                }
            }
        }
    }
}
