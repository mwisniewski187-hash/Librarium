package pl.librarium

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.librarium.data.BookCollection
import pl.librarium.data.LocalBook
import pl.librarium.data.ReaderNote
import pl.librarium.data.ReadingStatus
import pl.librarium.data.ReadingHighlight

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
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Twoje półki", fontFamily = FontFamily.Serif) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Własne kolekcje. Książka może należeć do kilku półek.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(name, onValueChange = { name = it; invalid = false },
                        isError = invalid, label = { Text("Nazwa półki") },
                        singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = {
                        if (onCreate(name)) { name = ""; invalid = false } else invalid = true
                    }) { Icon(Icons.Rounded.Add, "Utwórz półkę") }
                }
                if (invalid) Text("Nazwa zajęta lub za krótka (minimum 2 znaki).",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                HorizontalDivider()
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    if (collections.isEmpty()) Text("Brak kolekcji. Utwórz pierwszą.",
                        fontSize = 12.sp)
                    collections.forEach { collection ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(collection.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text("${collection.bookCount} książek", fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { editing = collection; name = collection.name }) {
                                Icon(Icons.Rounded.Edit, "Zmień nazwę", Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleting = collection }) {
                                Icon(Icons.Rounded.DeleteOutline, "Usuń półkę", Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Gotowe") } }
    )
    val edit = editing
    if (edit != null) AlertDialog(onDismissRequest = { editing = null; name = "" },
        title = { Text("Zmień nazwę") },
        text = { OutlinedTextField(name, onValueChange = { name = it; invalid = false },
            label = { Text("Nazwa") }, isError = invalid, singleLine = true) },
        confirmButton = { TextButton(onClick = {
            if (onRename(edit.id, name)) { editing = null; name = ""; invalid = false }
            else invalid = true
        }) { Text("Zapisz") } },
        dismissButton = { TextButton(onClick = { editing = null; name = "" }) { Text("Anuluj") } }
    )
    val deleted = deleting
    if (deleted != null) AlertDialog(onDismissRequest = { deleting = null },
        title = { Text("Usunąć półkę?") },
        text = { Text("Kolekcja „${deleted.name}” zniknie. Książki pozostaną w bibliotece.") },
        confirmButton = { TextButton(onClick = { onDelete(deleted.id); deleting = null }) {
            Text("Usuń półkę", color = MaterialTheme.colorScheme.error)
        } },
        dismissButton = { TextButton(onClick = { deleting = null }) { Text("Anuluj") } }
    )
}

@Composable
internal fun BookOrganizerDialog(
    book: LocalBook, status: ReadingStatus,
    collections: List<BookCollection>, membership: Set<Long>,
    notes: List<ReaderNote>, highlights: List<ReadingHighlight>, readingSeconds: Long,
    onStatusChange: (ReadingStatus) -> Unit,
    onMembership: (Long, Boolean) -> Unit,
    onOpen: () -> Unit, onRemove: () -> Unit,
    onExport: () -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(onDismissRequest = onDismiss,
        title = {
            Column {
                Text(book.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    fontFamily = FontFamily.Serif, fontSize = 23.sp)
                Text(book.author.ifBlank { "Nieznany autor" }, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("STATUS CZYTANIA", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary, letterSpacing = 1.3.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReadingStatus.entries.forEach { option ->
                        FilterChip(selected = option == status,
                            onClick = { onStatusChange(option) },
                            label = { Text(option.label, fontSize = 10.sp) })
                    }
                }
                HorizontalDivider()
                Text("PRZYPISZ DO PÓŁEK", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary, letterSpacing = 1.3.sp)
                if (collections.isEmpty()) Text("Nowe półki utworzysz na ekranie biblioteki.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                collections.forEach { entry ->
                    Row(Modifier.fillMaxWidth().clickable {
                        onMembership(entry.id, entry.id !in membership)
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = entry.id in membership,
                            onCheckedChange = { onMembership(entry.id, it) })
                        Spacer(Modifier.width(5.dp))
                        Text(entry.name, fontSize = 13.sp)
                    }
                }
                HorizontalDivider()
                Text("INFORMACJE O KSIĄŻCE", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary, letterSpacing = 1.3.sp)
                Text("Format: ${book.format.uppercase()} · Czas czytania: ${readingSeconds / 3600} h ${(readingSeconds % 3600) / 60} min",
                    fontSize = 12.sp)
                Text(if (book.format == "pdf") "Strona ${book.pdfPage + 1}"
                    else "Rozdział ${book.chapter + 1}", fontSize = 12.sp)
                Text("Notatki: ${notes.size} · Podkreślenia: ${highlights.size}", fontSize = 12.sp)
                notes.take(3).forEach { note ->
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                            if (note.quote.isNotBlank()) Text("„${note.quote}”",
                                fontFamily = FontFamily.Serif, fontSize = 12.sp, maxLines = 3)
                            if (note.comment.isNotBlank()) Text(note.comment,
                                fontSize = 11.sp, maxLines = 3)
                        }
                    }
                }
                if (notes.isNotEmpty() || highlights.isNotEmpty()) OutlinedButton(onClick = onExport) {
                    Icon(Icons.Rounded.IosShare, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Eksportuj dziennik")
                }
            }
        },
        confirmButton = { TextButton(onClick = onOpen) { Text("Czytaj") } },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) {
                    Text("Usuń książkę", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text("Zamknij") }
            }
        }
    )
}

@Composable
internal fun NotesJournalDialog(
    notes: List<ReaderNote>, highlights: List<ReadingHighlight>,
    books: List<LocalBook>, onExport: () -> Unit, onDismiss: () -> Unit
) {
    val titles = remember(books) { books.associateBy { it.id } }
    var query by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Wszystkie") }
    val visibleNotes = remember(notes, books, query, mode) {
        if (mode == "Podkreślenia") emptyList() else notes.filter { note ->
            val book = titles[note.bookId]
            query.isBlank() || listOf(note.quote, note.comment, book?.title.orEmpty(),
                book?.author.orEmpty()).any { it.contains(query, ignoreCase = true) }
        }
    }
    val visibleMarks = remember(highlights, books, query, mode) {
        if (mode == "Notatki") emptyList() else highlights.filter { mark ->
            val book = titles[mark.bookId]
            query.isBlank() || listOf(mark.quote, mark.comment, book?.title.orEmpty(),
                book?.author.orEmpty()).any { it.contains(query, ignoreCase = true) }
        }
    }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Dziennik czytelnika", fontFamily = FontFamily.Serif) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("${notes.size} notatek · ${highlights.size} podkreśleń",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Szukaj w cytatach, komentarzach i książkach") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) })
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("Wszystkie", "Notatki", "Podkreślenia").forEach { label ->
                        FilterChip(selected = mode == label, onClick = { mode = label },
                            label = { Text(label, fontSize = 11.sp) })
                    }
                }
                Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (visibleNotes.isEmpty() && visibleMarks.isEmpty()) Text(
                        "Brak wpisów spełniających kryteria.", fontSize = 12.sp)
                    visibleMarks.take(100).forEach { h ->
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text((titles[h.bookId]?.title ?: "Nieznana książka") +
                                    " · podkreślenie", color = MaterialTheme.colorScheme.secondary,
                                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("„${h.quote}”", fontFamily = FontFamily.Serif,
                                    fontSize = 13.sp, maxLines = 7)
                                if (h.comment.isNotBlank()) Text(h.comment, fontSize = 12.sp)
                            }
                        }
                    }
                    visibleNotes.take(100).forEach { n ->
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(titles[n.bookId]?.title ?: "Nieznana książka",
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                if (n.quote.isNotBlank()) Text("„${n.quote}”",
                                    fontFamily = FontFamily.Serif, fontSize = 13.sp, maxLines = 7)
                                if (n.comment.isNotBlank()) Text(n.comment, fontSize = 12.sp)
                            }
                        }
                    }
                    if (visibleMarks.size > 100 || visibleNotes.size > 100) Text(
                        "Pokazano pierwsze 100 wyników z każdej kategorii. Zawęź wyszukiwanie.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onExport,
            enabled = notes.isNotEmpty() || highlights.isNotEmpty()) { Text("Udostępnij") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zamknij") } }
    )
}
