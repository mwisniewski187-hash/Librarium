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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import pl.librarium.data.BookCharacterEntry
import pl.librarium.data.LibraryDb
import java.util.Locale

internal enum class LoreCategory(val id: String, val labelPl: String, val badgeSymbol: String) {
    CHARACTER("character", "Postać", "⚔"),
    FACTION("faction", "Frakcja", "⚑"),
    LOCATION("location", "Miejsce", "⛰"),
    ARTIFACT("artifact", "Artefakt", "✦");

    fun pixelIcon(): PixelIconKind = when (this) {
        CHARACTER -> PixelIconKind.SWORD
        FACTION -> PixelIconKind.SHIELD
        LOCATION -> PixelIconKind.DISCOVER
        ARTIFACT -> PixelIconKind.SPARK
    }

    companion object {
        fun fromId(raw: String?): LoreCategory {
            val clean = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == clean } ?: CHARACTER
        }
    }
}

private data class EmblemSwatch(
    val labelPl: String,
    val fill: Color,
    val highlight: Color,
    val shade: Color
)

private val DRAMATIS_EMBLEM_PALETTE = listOf(
    EmblemSwatch("Karmazyn", Color(0xFFC9423B), Color(0xFFF07B73), Color(0xFF7D221D)),
    EmblemSwatch("Błękit", Color(0xFF3970B8), Color(0xFF73A9EE), Color(0xFF1F4270)),
    EmblemSwatch("Szmaragd", Color(0xFF348E5B), Color(0xFF69C992), Color(0xFF1B5736)),
    EmblemSwatch("Złoto", Color(0xFFD9A338), Color(0xFFFBE082), Color(0xFF8C6214)),
    EmblemSwatch("Ametyst", Color(0xFF7D4EA6), Color(0xFFB586E0), Color(0xFF4B2B69)),
    EmblemSwatch("Miedź", Color(0xFFC86D3B), Color(0xFFF1A374), Color(0xFF7C3E1C)),
    EmblemSwatch("Turkus", Color(0xFF2B8C94), Color(0xFF64CAD1), Color(0xFF18555B)),
    EmblemSwatch("Obsydian", Color(0xFF4A4E5D), Color(0xFF82889E), Color(0xFF252832))
)

private fun emblemSwatchFor(index: Int): EmblemSwatch =
    DRAMATIS_EMBLEM_PALETTE[index.coerceIn(0, DRAMATIS_EMBLEM_PALETTE.lastIndex)]

private data class EditorDraftState(
    val existingEntry: BookCharacterEntry?,
    val prefillName: String
)

/** 12x12 pixel-art heraldic shield emblem colored from the 8-color RPG palette. */
@Composable
private fun PixelLoreEmblem(
    category: LoreCategory,
    emblemColor: Int,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val swatch = emblemSwatchFor(emblemColor)
    val outline = Color(0xFF211812)
    val motifColor = Color(0xFFFFF4DA)

    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 12f
        fun px(x: Int, y: Int, w: Int = 1, h: Int = 1, color: Color) {
            drawRect(color, Offset(x * u, y * u), Size(w * u + 0.35f, h * u + 0.35f))
        }
        // Stepped heraldic shield outline
        px(2, 0, 8, 1, outline)
        px(1, 1, 1, 6, outline)
        px(10, 1, 1, 6, outline)
        px(2, 7, 1, 2, outline)
        px(9, 7, 1, 2, outline)
        px(3, 9, 2, 1, outline)
        px(7, 9, 2, 1, outline)
        px(5, 10, 2, 1, outline)
        // Shield field
        px(2, 1, 8, 6, swatch.fill)
        px(3, 7, 6, 2, swatch.fill)
        px(5, 9, 2, 1, swatch.fill)
        // Top-left bevel highlight & bottom-right shadow
        px(2, 1, 7, 1, swatch.highlight)
        px(2, 2, 1, 4, swatch.highlight)
        px(9, 2, 1, 5, swatch.shade)
        px(8, 7, 1, 2, swatch.shade)
        px(6, 9, 1, 1, swatch.shade)
        // Category crest pixel glyph
        when (category) {
            LoreCategory.CHARACTER -> {
                // Sword blade & crossguard
                px(5, 2, 2, 5, motifColor)
                px(3, 6, 6, 1, motifColor)
                px(5, 7, 2, 2, motifColor)
            }
            LoreCategory.FACTION -> {
                // Battle standard / banner
                px(3, 2, 1, 7, motifColor)
                px(4, 2, 5, 4, motifColor)
                px(5, 3, 2, 2, swatch.shade)
            }
            LoreCategory.LOCATION -> {
                // Twin mountain peaks
                px(4, 4, 1, 4, motifColor)
                px(3, 5, 1, 3, motifColor)
                px(5, 5, 1, 3, motifColor)
                px(7, 3, 1, 5, motifColor)
                px(6, 4, 1, 4, motifColor)
                px(8, 5, 1, 3, motifColor)
            }
            LoreCategory.ARTIFACT -> {
                // Four-point arcane star / gem
                px(5, 2, 2, 7, motifColor)
                px(3, 4, 6, 2, motifColor)
                px(4, 3, 4, 4, motifColor)
            }
        }
    }
}

@Composable
private fun DramatisEntryCard(
    entry: BookCharacterEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current
    val category = LoreCategory.fromId(entry.category)
    val swatch = emblemSwatchFor(entry.emblemColor)

    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        skin = skin,
        containerColor = scheme.surfaceVariant.copy(alpha = 0.72f),
        borderColor = scheme.outline
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            PixelLoreEmblem(
                category = category,
                emblemColor = entry.emblemColor,
                size = 44.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = entry.name,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(swatch.fill.copy(alpha = 0.20f))
                            .border(1.dp, swatch.fill)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${category.badgeSymbol} ${category.labelPl}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = scheme.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(scheme.primaryContainer.copy(alpha = 0.75f))
                            .border(1.dp, scheme.outlineVariant)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Rozdz. ${entry.firstChapter.coerceAtLeast(0) + 1}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = scheme.onPrimaryContainer
                        )
                    }
                }
                if (entry.description.isNotBlank()) {
                    Text(
                        text = entry.description,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.End
            ) {
                PixelRpgIconButton(
                    icon = PixelIconKind.EDIT,
                    contentDescription = "Edytuj ${entry.name}",
                    onClick = onEdit
                )
                PixelRpgIconButton(
                    icon = PixelIconKind.TRASH,
                    contentDescription = "Usuń ${entry.name}",
                    onClick = onDelete,
                    tint = scheme.error
                )
            }
        }
    }
}

/**
 * 16-bit RPG panel for managing per-book characters, factions, locations, and artifacts
 * (Dramatis Personae), with live search, category filtering, heraldic emblems, and inline editor.
 */
@Composable
internal fun DramatisPersonaePanel(
    bookTitle: String,
    entries: List<BookCharacterEntry>,
    currentChapter: Int,
    onSaveEntry: (existingId: Long, name: String, category: String, description: String, emblemColor: Int, firstChapter: Int) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    modifier: Modifier = Modifier,
    initialPrefillName: String = ""
) {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<LoreCategory?>(null) }
    var editorDraft by remember(initialPrefillName) {
        mutableStateOf(
            if (initialPrefillName.isNotBlank()) {
                EditorDraftState(existingEntry = null, prefillName = initialPrefillName.trim())
            } else {
                null
            }
        )
    }

    val filteredEntries = remember(entries, query, selectedCategory) {
        val needle = query.trim().lowercase(Locale.ROOT)
        entries
            .filter { entry ->
                val catMatches = selectedCategory == null || LoreCategory.fromId(entry.category) == selectedCategory
                val textMatches = needle.isEmpty() ||
                    entry.name.lowercase(Locale.ROOT).contains(needle) ||
                    entry.description.lowercase(Locale.ROOT).contains(needle) ||
                    LoreCategory.fromId(entry.category).labelPl.lowercase(Locale.ROOT).contains(needle)
                catMatches && textMatches
            }
            .sortedWith(
                compareBy<BookCharacterEntry> { it.firstChapter.coerceAtLeast(0) }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
                    .thenBy { it.id }
            )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            skin = skin,
            containerColor = scheme.primaryContainer.copy(alpha = 0.55f),
            borderColor = Color(0xFFE5BC54)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PixelBitmapText(
                        text = "KSIĘGA POSTACI",
                        color = scheme.primary,
                        pixelSize = 2.dp,
                        maxLines = 1
                    )
                    Text(
                        text = bookTitle.ifBlank { "Otwarta księga" },
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                PixelRpgButton(
                    text = "Dodaj wpis",
                    onClick = { editorDraft = EditorDraftState(existingEntry = null, prefillName = "") },
                    icon = PixelIconKind.PLUS,
                    primary = true
                )
            }
        }

        PixelRpgSearchBar(
            value = query,
            onValueChange = { query = it },
            placeholder = "Szukaj postaci, frakcji, miejsc...",
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelRpgChip(
                label = "Wszystkie",
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                leadingIcon = PixelIconKind.BOOK
            )
            for (category in LoreCategory.entries) {
                PixelRpgChip(
                    label = category.labelPl,
                    selected = selectedCategory == category,
                    onClick = {
                        selectedCategory = if (selectedCategory == category) null else category
                    },
                    leadingIcon = category.pixelIcon()
                )
            }
        }

        if (entries.isEmpty()) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                skin = skin,
                containerColor = scheme.surfaceVariant.copy(alpha = 0.55f),
                borderColor = scheme.outlineVariant
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Księga Postaci tej lektury jest jeszcze pusta.",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Zapisuj tu bohaterów, rody, miejsca i artefakty, aby nie zgubić wątku podczas długiej wyprawy.",
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant
                    )
                    PixelRpgButton(
                        text = "Dodaj pierwszy wpis",
                        onClick = { editorDraft = EditorDraftState(existingEntry = null, prefillName = "") },
                        icon = PixelIconKind.PLUS,
                        primary = true
                    )
                }
            }
        } else if (filteredEntries.isEmpty()) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                skin = skin,
                containerColor = scheme.surfaceVariant.copy(alpha = 0.55f),
                borderColor = scheme.outlineVariant
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Brak wpisów pasujących do filtra.",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant
                    )
                    PixelRpgButton(
                        text = "Wyczyść filtry",
                        onClick = {
                            query = ""
                            selectedCategory = null
                        },
                        icon = PixelIconKind.CLOSE,
                        primary = false
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (entry in filteredEntries) {
                    DramatisEntryCard(
                        entry = entry,
                        onEdit = {
                            editorDraft = EditorDraftState(existingEntry = entry, prefillName = "")
                        },
                        onDelete = { onDeleteEntry(entry.id) }
                    )
                }
            }
        }
    }

    val activeDraft = editorDraft
    if (activeDraft != null) {
        val editing = activeDraft.existingEntry
        CharacterEditorDialog(
            initialName = editing?.name ?: activeDraft.prefillName,
            initialCategory = LoreCategory.fromId(editing?.category),
            initialDescription = editing?.description.orEmpty(),
            initialEmblemColor = editing?.emblemColor ?: 0,
            initialFirstChapter = editing?.firstChapter ?: currentChapter.coerceAtLeast(0),
            isEditing = editing != null,
            onConfirm = { name, category, description, emblemColor, firstChapter ->
                onSaveEntry(
                    editing?.id ?: 0L,
                    name,
                    category,
                    description,
                    emblemColor,
                    firstChapter
                )
                editorDraft = null
            },
            onDismiss = { editorDraft = null }
        )
    }
}

/** Modal 16-bit RPG dialog wrapping [DramatisPersonaePanel] backed directly by [LibraryDb]. */
@Composable
internal fun DramatisPersonaeDialog(
    db: LibraryDb,
    bookId: String,
    bookTitle: String,
    currentChapter: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    prefillName: String = ""
) {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current
    var entries by remember(db, bookId) { mutableStateOf(db.charactersForBook(bookId)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            PixelPanelSurface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Dramatis Personae · ${entries.size}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = scheme.primary
                        )
                        PixelRpgIconButton(
                            icon = PixelIconKind.CLOSE,
                            contentDescription = "Zamknij Księgę Postaci",
                            onClick = onDismiss
                        )
                    }
                    HorizontalDivider(color = scheme.outlineVariant)
                    DramatisPersonaePanel(
                        bookTitle = bookTitle,
                        entries = entries,
                        currentChapter = currentChapter,
                        onSaveEntry = { existingId, name, category, description, emblemColor, firstChapter ->
                            db.upsertCharacter(
                                bookId = bookId,
                                name = name,
                                category = category,
                                description = description,
                                emblemColor = emblemColor,
                                firstChapter = firstChapter,
                                existingId = existingId
                            )
                            entries = db.charactersForBook(bookId)
                        },
                        onDeleteEntry = { id ->
                            db.deleteCharacter(id)
                            entries = db.charactersForBook(bookId)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        initialPrefillName = prefillName
                    )
                }
            }
        }
    }
}

/** 16-bit RPG editor dialog for creating or updating a [BookCharacterEntry]. */
@Composable
internal fun CharacterEditorDialog(
    initialName: String,
    initialCategory: LoreCategory,
    initialDescription: String,
    initialEmblemColor: Int,
    initialFirstChapter: Int,
    isEditing: Boolean,
    onConfirm: (name: String, category: String, description: String, emblemColor: Int, firstChapter: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current
    var name by remember(initialName) { mutableStateOf(initialName.take(120)) }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription.take(2000)) }
    var emblemColor by remember(initialEmblemColor) { mutableIntStateOf(initialEmblemColor.coerceIn(0, 7)) }
    var firstChapter by remember(initialFirstChapter) { mutableIntStateOf(initialFirstChapter.coerceAtLeast(0)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            PixelPanelSurface(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                skin = skin,
                containerColor = scheme.surface,
                borderColor = Color(0xFFE5BC54),
                shadowColor = Color(0xFF140D06)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelLoreEmblem(
                            category = category,
                            emblemColor = emblemColor,
                            size = 48.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PixelBitmapText(
                                text = if (isEditing) "EDYTUJ WPIS" else "NOWY WPIS",
                                color = scheme.primary,
                                pixelSize = 2.dp,
                                maxLines = 1
                            )
                            Text(
                                text = "${category.badgeSymbol} ${category.labelPl} · Rozdz. ${firstChapter + 1}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }

                    PixelRpgTextField(
                        value = name,
                        onValueChange = { name = it.take(120) },
                        label = "Nazwa postaci / frakcji / miejsca",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Kategoria",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (item in LoreCategory.entries) {
                                PixelRpgChip(
                                    label = item.labelPl,
                                    selected = category == item,
                                    onClick = { category = item },
                                    leadingIcon = item.pixelIcon()
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Herb (8 kolorów RPG)",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DRAMATIS_EMBLEM_PALETTE.forEachIndexed { index, swatch ->
                                val isSelected = emblemColor == index
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
                                        .background(swatch.fill)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.5.dp,
                                            color = if (isSelected) Color(0xFFE5BC54) else scheme.outline
                                        )
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = "Kolor herbu: ${swatch.labelPl}"
                                            selected = isSelected
                                        }
                                        .clickable(role = Role.Button) { emblemColor = index },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Box(
                                            Modifier
                                                .size(8.dp)
                                                .background(Color(0xFFFFF4DA))
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pierwsze pojawienie",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelRpgButton(
                                text = "-",
                                onClick = { firstChapter = (firstChapter - 1).coerceAtLeast(0) },
                                primary = false,
                                enabled = firstChapter > 0
                            )
                            Text(
                                text = "Rozdz. ${firstChapter + 1}",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = scheme.onSurface
                            )
                            PixelRpgButton(
                                text = "+",
                                onClick = { firstChapter += 1 },
                                primary = false
                            )
                        }
                    }

                    PixelRpgTextField(
                        value = description,
                        onValueChange = { description = it.take(2000) },
                        label = "Opis, relacje, motywacje (opcjonalnie)",
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                    }

                    HorizontalDivider(color = scheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelRpgButton(
                            text = "Anuluj",
                            onClick = onDismiss,
                            icon = PixelIconKind.CLOSE,
                            primary = false
                        )
                        PixelRpgButton(
                            text = "Zapisz",
                            onClick = {
                                val clean = name.trim()
                                if (clean.isNotEmpty()) {
                                    onConfirm(
                                        clean,
                                        category.id,
                                        description.trim(),
                                        emblemColor,
                                        firstChapter
                                    )
                                }
                            },
                            icon = PixelIconKind.CHECKLIST,
                            primary = true,
                            enabled = name.isNotBlank()
                        )
                    }
                }
            }
        }
    }
}
