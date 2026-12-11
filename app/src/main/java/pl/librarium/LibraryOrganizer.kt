package pl.librarium

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pl.librarium.data.BookCollection
import pl.librarium.data.BookReview
import pl.librarium.data.LocalBook
import pl.librarium.data.ReaderNote
import pl.librarium.data.ReadingStatus

@Composable
private fun RpgOrganizerDialog(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    icon: PixelIconKind? = null,
    maxWidth: Dp = 560.dp,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            PixelPanelSurface(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (icon != null) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .border(1.5.dp, MaterialTheme.colorScheme.outline),
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIcon16(
                                    kind = icon,
                                    tint = MaterialTheme.colorScheme.primary,
                                    secondaryTint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontFamily = FontFamily.Serif,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions
                    )
                }
            }
        }
    }
}

@Composable
private fun PixelRpgCheckbox(checked: Boolean) {
    val boxColor = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val borderColor = if (checked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
    val checkColor = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier
            .size(20.dp)
            .background(boxColor)
            .border(2.dp, borderColor),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Canvas(Modifier.size(12.dp)) {
                val u = size.minDimension / 5f
                drawRect(checkColor, Offset(0f, 2f * u), Size(u, u))
                drawRect(checkColor, Offset(u, 3f * u), Size(u, u))
                drawRect(checkColor, Offset(2f * u, 2f * u), Size(u, u))
                drawRect(checkColor, Offset(3f * u, u), Size(u, u))
                drawRect(checkColor, Offset(4f * u, 0f), Size(u, u))
            }
        }
    }
}

@Composable
internal fun CollectionManagementDialog(
    collections: List<BookCollection>,
    onCreate: (String) -> Boolean,
    onRename: (Long, String) -> Boolean,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BookCollection?>(null) }
    var deleting by remember { mutableStateOf<BookCollection?>(null) }

    RpgOrganizerDialog(
        onDismiss = onDismiss,
        title = "Twoje półki",
        subtitle = "Własne kolekcje. Książka może należeć do kilku półek.",
        icon = PixelIconKind.FOLDER,
        actions = {
            PixelRpgButton(
                text = "Gotowe",
                onClick = onDismiss,
                primary = true
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelRpgTextField(
                value = name,
                onValueChange = { name = it; invalid = false },
                label = "Nazwa półki",
                modifier = Modifier.weight(1f)
            )
            PixelRpgIconButton(
                icon = PixelIconKind.PLUS,
                contentDescription = "Utwórz półkę",
                active = true,
                tint = MaterialTheme.colorScheme.primary,
                onClick = {
                    if (onCreate(name)) {
                        name = ""
                        invalid = false
                    } else {
                        invalid = true
                    }
                }
            )
        }
        if (invalid) {
            Text(
                text = "Nazwa zajęta lub za krótka (minimum 2 znaki).",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.error
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (collections.isEmpty()) {
                Text("Brak kolekcji. Utwórz pierwszą.", fontSize = 12.sp)
            }
            collections.forEach { collection ->
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.FOLDER,
                            tint = MaterialTheme.colorScheme.secondary,
                            secondaryTint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = collection.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${collection.bookCount} książek",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        PixelRpgIconButton(
                            icon = PixelIconKind.EDIT,
                            contentDescription = "Zmień nazwę",
                            onClick = { editing = collection; name = collection.name }
                        )
                        Spacer(Modifier.width(4.dp))
                        PixelRpgIconButton(
                            icon = PixelIconKind.TRASH,
                            contentDescription = "Usuń półkę",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = { deleting = collection }
                        )
                    }
                }
            }
        }
    }

    val edit = editing
    if (edit != null) {
        RpgOrganizerDialog(
            onDismiss = { editing = null; name = "" },
            title = "Zmień nazwę",
            icon = PixelIconKind.EDIT,
            maxWidth = 440.dp,
            actions = {
                PixelRpgButton(
                    text = "Anuluj",
                    onClick = { editing = null; name = "" },
                    primary = false
                )
                PixelRpgButton(
                    text = "Zapisz",
                    onClick = {
                        if (onRename(edit.id, name)) {
                            editing = null
                            name = ""
                            invalid = false
                        } else {
                            invalid = true
                        }
                    },
                    primary = true
                )
            }
        ) {
            PixelRpgTextField(
                value = name,
                onValueChange = { name = it; invalid = false },
                label = "Nazwa",
                modifier = Modifier.fillMaxWidth()
            )
            if (invalid) {
                Text(
                    text = "Nazwa zajęta lub za krótka (minimum 2 znaki).",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    val deleted = deleting
    if (deleted != null) {
        RpgOrganizerDialog(
            onDismiss = { deleting = null },
            title = "Usunąć półkę?",
            icon = PixelIconKind.TRASH,
            maxWidth = 440.dp,
            actions = {
                PixelRpgButton(
                    text = "Anuluj",
                    onClick = { deleting = null },
                    primary = false
                )
                PixelRpgButton(
                    text = "Usuń półkę",
                    onClick = { onDelete(deleted.id); deleting = null },
                    icon = PixelIconKind.TRASH,
                    primary = true
                )
            }
        ) {
            Text(
                text = "Kolekcja „${deleted.name}” zniknie. Książki pozostaną w bibliotece.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PixelCrystalStars(
    rating: Int,
    modifier: Modifier = Modifier
) {
    val clamped = rating.coerceIn(0, 5)
    val activeColor = Color(0xFFE5BC54)
    val glintColor = Color(0xFFFFF3BE)
    val emptyColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (star in 1..5) {
            val filled = star <= clamped
            Canvas(Modifier.size(15.dp)) {
                val u = size.minDimension / 7f
                fun px(x: Int, y: Int, w: Int, h: Int, c: Color) {
                    drawRect(c, Offset(x * u, y * u), Size(w * u + 0.3f, h * u + 0.3f))
                }
                val c = if (filled) activeColor else emptyColor
                px(3, 0, 1, 7, c)
                px(0, 3, 7, 1, c)
                px(2, 1, 3, 5, c)
                px(1, 2, 5, 3, c)
                if (filled) {
                    px(3, 1, 1, 2, glintColor)
                    px(2, 2, 1, 1, glintColor)
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = "★ $clamped/5",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun QuoteCardExportAction(onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        PixelRpgButton(
            text = "Karta PNG",
            onClick = onClick,
            icon = PixelIconKind.PALETTE,
            primary = false
        )
    }
}

@Composable
internal fun BookOrganizerDialog(
    book: LocalBook,
    status: ReadingStatus,
    collections: List<BookCollection>,
    membership: Set<Long>,
    notes: List<ReaderNote>,
    readingSeconds: Long,
    onStatusChange: (ReadingStatus) -> Unit,
    onMembership: (Long, Boolean) -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    onExport: () -> Unit,
    onDismiss: () -> Unit,
    onEditMetadata: () -> Unit = {},
    tags: List<String> = emptyList(),
    onExportJson: () -> Unit = {},
    bookReview: BookReview? = null,
    onOpenCompletionReview: (() -> Unit)? = null,
    onExportQuoteCard: ((ReaderNote) -> Unit)? = null,
    onOpenCharacters: (() -> Unit)? = null
) {
    RpgOrganizerDialog(
        onDismiss = onDismiss,
        title = book.title,
        subtitle = book.author.ifBlank { "Nieznany autor" },
        icon = PixelIconKind.BOOK,
        maxWidth = 580.dp,
        actions = {
            PixelRpgButton(
                text = "Usuń książkę",
                onClick = onRemove,
                icon = PixelIconKind.TRASH,
                primary = false
            )
            PixelRpgButton(
                text = "Zamknij",
                onClick = onDismiss,
                primary = false
            )
            PixelRpgButton(
                text = "Czytaj",
                onClick = onOpen,
                icon = PixelIconKind.BOOK,
                primary = true
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "STATUS CZYTANIA",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                letterSpacing = 1.3.sp
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReadingStatus.entries.forEach { option ->
                    PixelRpgChip(
                        label = option.label,
                        selected = option == status,
                        onClick = { onStatusChange(option) }
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "PRZYPISZ DO PÓŁEK",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                letterSpacing = 1.3.sp
            )
            if (collections.isEmpty()) {
                Text(
                    text = "Nowe półki utworzysz na ekranie biblioteki.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            collections.forEach { entry ->
                val checked = entry.id in membership
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMembership(entry.id, !checked) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelRpgCheckbox(checked = checked)
                    Spacer(Modifier.width(9.dp))
                    Text(entry.name, fontSize = 13.sp)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "INFORMACJE O KSIĄŻCE",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                letterSpacing = 1.3.sp
            )
            Text(
                text = "Format: ${book.format.uppercase()} · Czas czytania: ${readingSeconds / 3600} h ${(readingSeconds % 3600) / 60} min",
                fontSize = 12.sp
            )
            Text(
                text = if (book.format == "pdf") "Strona ${book.pdfPage + 1}" else "Rozdział ${book.chapter + 1}",
                fontSize = 12.sp
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelRpgButton(
                    text = "Popraw tytuł i autora",
                    onClick = onEditMetadata,
                    icon = PixelIconKind.EDIT,
                    primary = false
                )
                if (onOpenCharacters != null) {
                    PixelRpgButton(
                        text = "Postacie",
                        onClick = onOpenCharacters,
                        icon = PixelIconKind.SHIELD,
                        primary = false
                    )
                }
                if (onOpenCompletionReview != null) {
                    PixelRpgButton(
                        text = "Oceń tom",
                        onClick = onOpenCompletionReview,
                        icon = PixelIconKind.CROWN,
                        primary = false
                    )
                }
            }
            if (bookReview != null) {
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    borderColor = Color(0xFFE5BC54)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "OCENA W KRONICE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            letterSpacing = 1.2.sp
                        )
                        PixelCrystalStars(rating = bookReview.rating)
                        if (bookReview.review.isNotBlank()) {
                            Text(
                                text = bookReview.review,
                                fontFamily = FontFamily.Serif,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
            if (book.series.isNotBlank()) {
                Text(
                    text = "Seria: " + book.series +
                        if (book.seriesIndex > 0.0) " · tom " + book.seriesIndex.toString().removeSuffix(".0") else "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            if (tags.isNotEmpty()) {
                Text(
                    text = "Tagi: " + tags.joinToString(", "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            Text("Notatki: ${notes.size}", fontSize = 12.sp)
            notes.take(3).forEach { note ->
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (note.quote.isNotBlank()) {
                            Text(
                                text = "„${note.quote}”",
                                fontFamily = FontFamily.Serif,
                                fontSize = 12.sp,
                                maxLines = 3
                            )
                        }
                        if (note.comment.isNotBlank()) {
                            Text(note.comment, fontSize = 11.sp, maxLines = 3)
                        }
                        if (onExportQuoteCard != null) {
                            QuoteCardExportAction { onExportQuoteCard(note) }
                        }
                    }
                }
            }
            if (notes.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelRpgButton(
                        text = "Markdown",
                        onClick = onExport,
                        icon = PixelIconKind.SCROLL,
                        primary = false
                    )
                    PixelRpgButton(
                        text = "JSON",
                        onClick = onExportJson,
                        icon = PixelIconKind.SCROLL,
                        primary = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun NotesJournalDialog(
    notes: List<ReaderNote>,
    books: List<LocalBook>,
    onExport: () -> Unit,
    onDismiss: () -> Unit,
    onExportJson: () -> Unit = {},
    onExportQuoteCard: ((ReaderNote) -> Unit)? = null
) {
    val titles = remember(books) { books.associateBy { it.id } }
    var query by remember { mutableStateOf("") }
    val visible = remember(notes, books, query) {
        notes.filter { note ->
            val book = titles[note.bookId]
            query.isBlank() || listOf(note.quote, note.comment, book?.title.orEmpty(), book?.author.orEmpty())
                .any { it.contains(query, ignoreCase = true) }
        }
    }

    RpgOrganizerDialog(
        onDismiss = onDismiss,
        title = "Dziennik czytelnika",
        subtitle = "${notes.size} notatek z całej biblioteki",
        icon = PixelIconKind.SCROLL,
        maxWidth = 600.dp,
        actions = {
            PixelRpgButton(
                text = "Zamknij",
                onClick = onDismiss,
                primary = false
            )
            PixelRpgButton(
                text = "JSON",
                onClick = onExportJson,
                icon = PixelIconKind.SCROLL,
                primary = false,
                enabled = notes.isNotEmpty()
            )
            PixelRpgButton(
                text = "Markdown",
                onClick = onExport,
                icon = PixelIconKind.SCROLL,
                primary = true,
                enabled = notes.isNotEmpty()
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelIcon16(
                kind = PixelIconKind.SEARCH,
                tint = MaterialTheme.colorScheme.primary,
                secondaryTint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            PixelRpgTextField(
                value = query,
                onValueChange = { query = it },
                label = "Szukaj w notatkach",
                modifier = Modifier.weight(1f)
            )
        }
        Column(
            modifier = Modifier
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (visible.isEmpty()) {
                Text("Brak notatek spełniających kryteria.", fontSize = 12.sp)
            }
            visible.forEach { n ->
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = titles[n.bookId]?.title ?: "Nieznana książka",
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        if (n.quote.isNotBlank()) {
                            Text(
                                text = "„${n.quote}”",
                                fontFamily = FontFamily.Serif,
                                fontSize = 13.sp
                            )
                        }
                        if (n.comment.isNotBlank()) {
                            Text(n.comment, fontSize = 12.sp)
                        }
                        if (onExportQuoteCard != null) {
                            QuoteCardExportAction { onExportQuoteCard(n) }
                        }
                    }
                }
            }
        }
    }
}
