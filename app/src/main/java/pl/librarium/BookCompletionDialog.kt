package pl.librarium

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pl.librarium.data.BookReview
import pl.librarium.data.LocalBook
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CHRONICLE_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("pl"))

private fun formatChronicleDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Dzisiaj"
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.format(CHRONICLE_DATE_FORMATTER)
}

private fun formatReadingDuration(readingSeconds: Long): String {
    val safe = readingSeconds.coerceAtLeast(0L)
    val totalMinutes = safe / 60L
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return when {
        hours > 0L -> "$hours h $mins min"
        totalMinutes > 0L -> "$totalMinutes min"
        safe > 0L -> "< 1 min"
        else -> "0 min"
    }
}

private fun ratingTitlePl(rating: Int): String = when (rating.coerceIn(1, 5)) {
    1 -> "Słaba"
    2 -> "Przeciętna"
    3 -> "Dobra"
    4 -> "Świetna"
    else -> "Arcydzieło!"
}

/** 9x9 16-bit pixel crystal/star rating emblem rendered crisply on Compose [Canvas]. */
@Composable
private fun PixelRatingCrystal(
    filled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp
) {
    val outlineColor = if (filled) Color(0xFF472C19) else Color(0xFF3E3554)
    val bodyColor = if (filled) Color(0xFFE5B84B) else Color(0xFF2B243D)
    val highlightColor = if (filled) Color(0xFFFFF5B8) else Color(0xFF53486E)
    val facetDark = if (filled) Color(0xFFB57C20) else Color(0xFF1F192D)

    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 9f
        fun px(x: Int, y: Int, w: Int, h: Int, color: Color) {
            drawRect(color, Offset(x * u, y * u), Size(w * u + 0.35f, h * u + 0.35f))
        }
        // Stepped crystal silhouette outline
        px(4, 0, 1, 1, outlineColor)
        px(3, 1, 3, 1, outlineColor)
        px(2, 2, 5, 1, outlineColor)
        px(1, 3, 7, 3, outlineColor)
        px(2, 6, 5, 1, outlineColor)
        px(3, 7, 3, 1, outlineColor)
        px(4, 8, 1, 1, outlineColor)
        // Inner crystal body
        px(4, 1, 1, 1, bodyColor)
        px(3, 2, 3, 1, bodyColor)
        px(2, 3, 5, 3, bodyColor)
        px(3, 6, 3, 1, bodyColor)
        px(4, 7, 1, 1, bodyColor)
        // Top-left glint & bottom-right facet
        px(3, 2, 1, 2, highlightColor)
        px(2, 3, 1, 2, highlightColor)
        px(5, 4, 2, 2, facetDark)
        px(4, 6, 2, 1, facetDark)
    }
}

/**
 * Celebratory 16-bit RPG dialog displayed when a reader finishes a book, capturing a 1..5
 * crystal rating and short chronicle review beside their cheering companion.
 */
@Composable
internal fun BookCompletionDialog(
    book: LocalBook,
    readingSeconds: Long,
    existingReview: BookReview? = null,
    selectedPetLevel: Int = 1,
    readerLevel: Int = 1,
    sparksAwarded: Int = 15,
    xpMinutesAwarded: Int = 20,
    onSaveReview: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val pet = remember(selectedPetLevel) { ReadingRewards.petForLevel(selectedPetLevel.coerceAtLeast(1)) }
    val auraId = remember(selectedPetLevel) { ReadingGame.equippedAura(context).id }
    val stage = remember(readerLevel) { ReadingGame.petEvolutionStage(readerLevel.coerceAtLeast(1)) }

    var rating by remember(book.id, existingReview) {
        mutableIntStateOf(existingReview?.rating?.takeIf { it in 1..5 } ?: 5)
    }
    var reviewNote by remember(book.id, existingReview) {
        mutableStateOf(existingReview?.review.orEmpty())
    }
    var reactionPulse by remember(book.id) { mutableIntStateOf(1) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            PixelPanelSurface(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                containerColor = scheme.surface,
                borderColor = Color(0xFFE5BC54),
                shadowColor = Color(0xFF140D06)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .background(Color(0xFF1A1428))
                                .border(2.dp, Color(0xFFE5BC54))
                                .clickable { reactionPulse++ },
                            contentAlignment = Alignment.Center
                        ) {
                            PixelDitherBackdrop(
                                modifier = Modifier.matchParentSize(),
                                tint = Color(0xFF7B63A8).copy(alpha = 0.24f)
                            )
                            if (auraId != "none") {
                                PixelAuraCanvas(
                                    auraId = auraId,
                                    animated = false,
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                            CompanionPortrait(
                                pet = pet,
                                modifier = Modifier.fillMaxSize(),
                                animated = true,
                                reducedMotion = false,
                                reactionKey = reactionPulse
                            )
                            PixelPetActivityProps(
                                showCrystal = stage >= 2,
                                modifier = Modifier.matchParentSize(),
                                steamFrame = reactionPulse
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            PixelBitmapText(
                                text = "TOM UKOŃCZONY!",
                                color = scheme.primary,
                                pixelSize = 2.dp,
                                maxLines = 2
                            )
                            Text(
                                text = book.title.ifBlank { "Ukończona księga" },
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = book.author.ifBlank { "Nieznany autor" },
                                fontSize = 12.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    PixelSpeechBubble(
                        text = "${pet.name}: „Chwała skrybie! Ten tom trafia na karty Kroniki!”",
                        modifier = Modifier.fillMaxWidth()
                    )

                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = scheme.primaryContainer.copy(alpha = 0.72f),
                        borderColor = Color(0xFFE5BC54)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Podsumowanie wyprawy",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = scheme.onPrimaryContainer
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.HOURGLASS,
                                        tint = scheme.primary,
                                        secondaryTint = Color(0xFFE5BC54),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Czas: ${formatReadingDuration(readingSeconds)}",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = scheme.onPrimaryContainer
                                    )
                                }
                                if (sparksAwarded > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        PixelIcon16(
                                            kind = PixelIconKind.SPARK,
                                            tint = Color(0xFFE5BC54),
                                            secondaryTint = Color(0xFFFFF3BE),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "+$sparksAwarded ✦",
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = scheme.onPrimaryContainer
                                        )
                                    }
                                }
                                if (xpMinutesAwarded > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        PixelIcon16(
                                            kind = PixelIconKind.CROWN,
                                            tint = scheme.primary,
                                            secondaryTint = Color(0xFFE5BC54),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "+$xpMinutesAwarded min XP",
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = scheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ocena kryształowa",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = scheme.onSurface
                            )
                            Text(
                                text = "$rating / 5 · ${ratingTitlePl(rating)}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = scheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (star in 1..5) {
                                val lit = star <= rating
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 42.dp, minHeight = 42.dp)
                                        .background(
                                            if (lit) scheme.primaryContainer else scheme.surfaceVariant
                                        )
                                        .border(
                                            1.5.dp,
                                            if (lit) Color(0xFFE5BC54) else scheme.outlineVariant
                                        )
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = "Ocena $star z 5"
                                            selected = lit
                                        }
                                        .clickable(role = Role.Button) { rating = star }
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelRatingCrystal(filled = lit, size = 26.dp)
                                }
                            }
                        }
                    }

                    PixelRpgTextField(
                        value = reviewNote,
                        onValueChange = { reviewNote = it.take(1500) },
                        label = "Krótka recenzja w Kronice (opcjonalnie)",
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(color = scheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelRpgButton(
                            text = "Zamknij",
                            onClick = onDismiss,
                            icon = PixelIconKind.CLOSE,
                            primary = false
                        )
                        PixelRpgButton(
                            text = "Zapisz w Kronice",
                            onClick = { onSaveReview(rating, reviewNote.trim()) },
                            icon = PixelIconKind.CROWN,
                            primary = true
                        )
                    }
                }
            }
        }
    }
}

private data class ChronicleEntry(
    val book: LocalBook?,
    val review: BookReview?,
    val timestamp: Long
)

/**
 * 16-bit chronological chronicle of finished & reviewed books with crystal ratings,
 * finish dates, review excerpts, and quick open/review actions.
 */
@Composable
internal fun ReaderChroniclePanel(
    books: List<LocalBook>,
    reviews: Map<String, BookReview>,
    modifier: Modifier = Modifier,
    onOpenBook: (LocalBook) -> Unit = {},
    onEditReview: (LocalBook) -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val entries = remember(books, reviews) {
        if (books.isNotEmpty()) {
            books.map { book ->
                val rev = reviews[book.id]
                val ts = rev?.finishedAt?.takeIf { it > 0L }
                    ?: book.lastReadAt.takeIf { it > 0L }
                    ?: book.addedAt
                ChronicleEntry(book = book, review = rev, timestamp = ts)
            }.sortedByDescending { it.timestamp }
        } else {
            reviews.values
                .sortedByDescending { it.finishedAt }
                .map { rev -> ChronicleEntry(book = null, review = rev, timestamp = rev.finishedAt) }
        }
    }
    val ratedReviews = remember(entries) {
        entries.mapNotNull { it.review }.filter { it.rating in 1..5 }
    }
    val averageText = remember(ratedReviews) {
        if (ratedReviews.isEmpty()) "" else {
            val avg = ratedReviews.sumOf { it.rating }.toFloat() / ratedReviews.size.toFloat()
            String.format(Locale.ROOT, " · śr. %.1f/5", avg)
        }
    }

    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        containerColor = scheme.surface,
        borderColor = scheme.outline
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    PixelBitmapText(
                        text = "KRONIKA UKOŃCZONYCH TOMÓW",
                        color = scheme.primary,
                        pixelSize = 2.dp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Kronika czytelnicza",
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface
                    )
                    Text(
                        text = if (entries.isEmpty()) {
                            "Brak wpisów w Kronice"
                        } else {
                            "${entries.size} tomów · ${ratedReviews.size} ocenionych$averageText"
                        },
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(scheme.primaryContainer)
                        .border(2.dp, Color(0xFFE5BC54)),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.CROWN,
                        tint = scheme.primary,
                        secondaryTint = Color(0xFFE5BC54),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = scheme.outlineVariant)

            if (entries.isEmpty()) {
                Text(
                    text = "Ukończ książkę lub wystaw ocenę po lekturze, aby uwiecznić ją w swojej Kronice.",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    entries.forEach { entry ->
                        val book = entry.book
                        val review = entry.review
                        val cardBorder = if (review != null && review.rating >= 5) {
                            Color(0xFFE5BC54)
                        } else {
                            scheme.outlineVariant
                        }
                        PixelPanelSurface(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = scheme.surfaceVariant.copy(alpha = 0.55f),
                            borderColor = cardBorder
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = book?.title?.ifBlank { "Bez tytułu" }
                                                ?: "Tom ${review?.bookId.orEmpty()}",
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = scheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (book != null) {
                                            Text(
                                                text = book.author.ifBlank { "Nieznany autor" },
                                                fontSize = 11.sp,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .background(scheme.primaryContainer)
                                            .border(1.dp, scheme.outline)
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = formatChronicleDate(entry.timestamp),
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = scheme.onPrimaryContainer
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (review != null && review.rating in 1..5) {
                                        for (star in 1..5) {
                                            PixelRatingCrystal(filled = star <= review.rating, size = 16.dp)
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${review.rating}/5",
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = scheme.primary
                                        )
                                    } else {
                                        Text(
                                            text = "Brak oceny w Kronice",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            color = scheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (review != null && review.review.isNotBlank()) {
                                    Text(
                                        text = "„${review.review}”",
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = scheme.onSurface,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (book != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PixelRpgButton(
                                            text = "Otwórz",
                                            onClick = { onOpenBook(book) },
                                            icon = PixelIconKind.BOOK,
                                            primary = false
                                        )
                                        PixelRpgButton(
                                            text = if (review != null) "Edytuj ocenę" else "Oceń tom",
                                            onClick = { onEditReview(book) },
                                            icon = PixelIconKind.EDIT,
                                            primary = review == null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
