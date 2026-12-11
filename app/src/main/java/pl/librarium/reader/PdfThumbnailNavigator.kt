package pl.librarium.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import pl.librarium.LocalUiSkin
import pl.librarium.PixelIcon16
import pl.librarium.PixelIconKind
import pl.librarium.PixelPanelSurface
import pl.librarium.PixelRpgButton
import pl.librarium.PixelRpgIconButton
import java.io.File

/**
 * Thumbnail chooser opens pages lazily and renders no more than the visible cells.
 * Each low-resolution bitmap is recycled when its cell leaves composition.
 */
@Composable
fun PdfThumbnailNavigator(
    file: File,
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val skin = LocalUiSkin.current
    val scheme = MaterialTheme.colorScheme
    val safeCount = count.coerceIn(0, 20000)
    val safeSelected = selected.coerceIn(0, (safeCount - 1).coerceAtLeast(0))

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            PixelPanelSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .heightIn(max = 760.dp),
                skin = skin,
                containerColor = scheme.surface,
                borderColor = scheme.outline,
                shadowColor = Color(0xFF140D06).copy(alpha = 0.45f)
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(scheme.primary.copy(alpha = 0.14f))
                                .border(1.5.dp, scheme.outline),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.GRID,
                                tint = scheme.primary,
                                secondaryTint = Color(0xFFE5BC54),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Miniatury stron PDF",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (safeCount > 0) "STRONA ${safeSelected + 1} / $safeCount" else "BRAK STRON",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = scheme.onSurfaceVariant
                            )
                        }
                        PixelRpgIconButton(
                            icon = PixelIconKind.CLOSE,
                            contentDescription = "Zamknij",
                            onClick = onDismiss
                        )
                    }

                    Text(
                        text = "Dotknij miniatury, aby przejść do strony. " +
                            "Oryginalny plik PDF nie jest modyfikowany.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant
                    )

                    HorizontalDivider(thickness = 2.dp, color = scheme.outlineVariant)

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 105.dp),
                        state = rememberLazyGridState(initialFirstVisibleItemIndex = safeSelected),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 480.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(safeCount, key = { it }) { page ->
                            PdfThumbnailCell(
                                file = file,
                                page = page,
                                selected = selected == page,
                                onSelect = onSelect
                            )
                        }
                    }

                    HorizontalDivider(thickness = 2.dp, color = scheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        PixelRpgButton(
                            text = "Zamknij",
                            onClick = onDismiss,
                            icon = PixelIconKind.CLOSE,
                            primary = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfThumbnailCell(
    file: File,
    page: Int,
    selected: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val bitmapState = remember(file, page) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(file, page) { mutableStateOf(false) }

    LaunchedEffect(file, page) {
        loadFailed = false
        val loaded = withContext(Dispatchers.IO) {
            val rendered = runCatching { PdfTextTools.render(file, page, maxWidth = 230) }.getOrNull()
            if (rendered != null && !isActive) {
                if (!rendered.isRecycled) rendered.recycle()
                null
            } else {
                rendered
            }
        }
        if (loaded != null && !isActive) {
            if (!loaded.isRecycled) loaded.recycle()
        } else {
            bitmapState.value = loaded
            loadFailed = loaded == null
        }
    }

    DisposableEffect(bitmapState) {
        onDispose {
            // Read current state at disposal, not the initial null captured when
            // this cell first entered composition.
            val current = bitmapState.value
            if (current != null && !current.isRecycled) {
                current.recycle()
            }
            bitmapState.value = null
        }
    }

    Column(
        modifier = modifier.clickable { onSelect(page) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(146.dp)
                .background(if (selected) scheme.primaryContainer else scheme.surfaceVariant)
                .border(
                    width = if (selected) 2.dp else 1.5.dp,
                    color = if (selected) Color(0xFFE5BC54) else scheme.outline
                )
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) {
            val ready = bitmapState.value
            when {
                ready != null && !ready.isRecycled -> {
                    Image(
                        bitmap = ready.asImageBitmap(),
                        contentDescription = "Strona " + (page + 1),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
                loadFailed -> {
                    Text(
                        text = "Brak miniatury",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.HOURGLASS,
                            tint = scheme.primary,
                            secondaryTint = scheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = (page + 1).toString(),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) scheme.primary else scheme.onSurface
        )
    }
}
