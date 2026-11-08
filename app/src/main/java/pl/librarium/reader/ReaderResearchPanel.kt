package pl.librarium.reader

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.librarium.data.HighlightColors
import pl.librarium.data.ReaderNote
import pl.librarium.data.ReadingHighlight

private fun highlightSwatch(value: String) = when (value) {
    "mint" -> Color(0xFF73D4AD)
    "rose" -> Color(0xFFF68EAE)
    "blue" -> Color(0xFF8DB6FF)
    else -> Color(0xFFE8BD61)
}

@Composable
fun ReaderResearchPanel(
    chapter: Int,
    notes: List<ReaderNote>,
    highlights: List<ReadingHighlight>,
    ink: Color,
    accent: Color,
    error: String,
    onAddNote: () -> Unit,
    onAddHighlight: () -> Unit,
    onExportMarkdown: () -> Unit,
    onExportJson: () -> Unit,
    onJumpToNote: (ReaderNote) -> Unit,
    onJumpToHighlight: (ReadingHighlight) -> Unit,
    onEditNote: (ReaderNote) -> Unit,
    onEditHighlight: (ReadingHighlight) -> Unit,
    onDeleteNote: (ReaderNote) -> Unit,
    onDeleteHighlight: (ReadingHighlight) -> Unit
) {
    var currentOnly by remember { mutableStateOf(false) }
    Text("Zbieraj cytaty, podkreślenia i komentarze bezpośrednio podczas czytania.",
        color = ink.copy(alpha = .8f), fontSize = 12.sp)
    Spacer(Modifier.height(12.dp))
    Button(onClick = onAddHighlight, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.BorderColor, null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Text("Podkreśl zaznaczony tekst")
    }
    OutlinedButton(onClick = onAddNote, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.StickyNote2, null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Text("Dodaj notatkę lub cytat")
    }
    if (error.isNotBlank()) Text(error, fontSize = 12.sp,
        color = accent, modifier = Modifier.padding(vertical = 6.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onExportMarkdown) { Text("Markdown", fontSize = 12.sp) }
        TextButton(onClick = onExportJson) { Text("JSON", fontSize = 12.sp) }
        FilterChip(selected = currentOnly, onClick = { currentOnly = !currentOnly },
            label = { Text("Bieżący rozdział", fontSize = 11.sp) })
    }
    Spacer(Modifier.height(14.dp))
    Text("PODKREŚLENIA · ${highlights.size}",
        color = accent, letterSpacing = 1.sp, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val visible = highlights.filter { !currentOnly || it.chapter == chapter }
    if (visible.isEmpty()) Text("Nie ma jeszcze podkreśleń. Zaznacz tekst w EPUB.",
        color = ink.copy(alpha = .74f), fontSize = 12.sp,
        modifier = Modifier.padding(vertical = 12.dp))
    visible.take(160).forEach { mark ->
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = ink.copy(alpha = .12f))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(13.dp).background(highlightSwatch(mark.color), RoundedCornerShape(4.dp)))
            Spacer(Modifier.width(8.dp))
            Text("ROZDZIAŁ ${mark.chapter + 1}", color = accent, fontSize = 10.sp)
        }
        Text("„${mark.quote}”", fontFamily = FontFamily.Serif, fontSize = 14.sp,
            lineHeight = 21.sp, color = ink, maxLines = 8)
        if (mark.comment.isNotBlank()) Text(mark.comment, fontSize = 12.sp, color = ink)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(onClick = { onJumpToHighlight(mark) }) { Text("Przejdź") }
            TextButton(onClick = { onEditHighlight(mark) }) { Text("Edytuj") }
            TextButton(onClick = { onDeleteHighlight(mark) }) { Text("Usuń") }
        }
    }
    if (visible.size > 160) Text("Widoczne pierwsze 160 wpisów. Włącz filtr rozdziału.",
        color = ink.copy(alpha = .7f), fontSize = 11.sp)
    Spacer(Modifier.height(20.dp))
    Text("NOTATKI · ${notes.size}", color = accent, letterSpacing = 1.sp,
        fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val shownNotes = notes.filter { !currentOnly || it.chapter == chapter }
    if (shownNotes.isEmpty()) Text("Brak notatek w tym widoku.", color = ink.copy(alpha = .7f),
        fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp))
    shownNotes.take(160).forEach { note ->
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = ink.copy(alpha = .12f))
        Spacer(Modifier.height(8.dp))
        Text("ROZDZIAŁ ${note.chapter + 1}", fontSize = 10.sp, color = accent)
        if (note.quote.isNotBlank()) Text("„${note.quote}”",
            fontFamily = FontFamily.Serif, color = ink, fontSize = 14.sp, maxLines = 8)
        if (note.comment.isNotBlank()) Text(note.comment, color = ink, fontSize = 12.sp)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(onClick = { onJumpToNote(note) }) { Text("Przejdź") }
            TextButton(onClick = { onEditNote(note) }) { Text("Edytuj") }
            TextButton(onClick = { onDeleteNote(note) }) { Text("Usuń") }
        }
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
fun HighlightEditorDialog(
    quote: String, initialColor: String, initialComment: String,
    isEdit: Boolean,
    onSave: (String, String) -> Unit, onDismiss: () -> Unit
) {
    var color by remember(quote, isEdit) { mutableStateOf(HighlightColors.normalize(initialColor)) }
    var comment by remember(quote, isEdit) { mutableStateOf(initialComment) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edytuj podkreślenie" else "Podkreśl fragment") },
        text = {
            Column(Modifier.heightIn(max = 450.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("„$quote”", fontFamily = FontFamily.Serif, fontSize = 14.sp, maxLines = 7)
                Text("Kolor", fontWeight = FontWeight.Medium)
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("gold" to "Złoty", "mint" to "Miętowy",
                        "rose" to "Różowy", "blue" to "Niebieski").forEach { (value, title) ->
                        FilterChip(selected = color == value, onClick = { color = value },
                            label = { Text(title, fontSize = 10.sp) },
                            leadingIcon = {
                                Box(Modifier.size(12.dp).background(highlightSwatch(value),
                                    RoundedCornerShape(4.dp)))
                            })
                    }
                }
                OutlinedTextField(value = comment, onValueChange = { comment = it.take(4000) },
                    label = { Text("Komentarz (opcjonalny)") },
                    minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(color, comment) }) { Text("Zapisz") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } }
    )
}

@Composable
fun EditReaderNoteDialog(
    note: ReaderNote, onSave: (String) -> Unit, onDismiss: () -> Unit
) {
    var comment by remember(note.id) { mutableStateOf(note.comment) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Edytuj notatkę") },
        text = {
            Column {
                if (note.quote.isNotBlank()) Text("„${note.quote}”",
                    fontFamily = FontFamily.Serif, fontSize = 13.sp, maxLines = 4)
                OutlinedTextField(value = comment, onValueChange = { comment = it.take(4000) },
                    label = { Text("Komentarz") }, minLines = 3,
                    modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(comment) }) { Text("Zapisz") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } }
    )
}
