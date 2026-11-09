package pl.librarium.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Miniatury stron PDF") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text("Dotknij miniatury, aby przejść do strony. " +
                    "Oryginalny plik PDF nie jest modyfikowany.",
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 105.dp),
                    state = rememberLazyGridState(
                        initialFirstVisibleItemIndex = selected.coerceIn(0, (count - 1).coerceAtLeast(0))
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(count.coerceIn(0, 20000), key = { it }) { page ->
                        PdfThumbnailCell(file, page, selected == page, onSelect)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Zamknij") } }
    )
}

@Composable
private fun PdfThumbnailCell(file: File, page: Int, selected: Boolean, onSelect: (Int) -> Unit) {
    val bitmapState = remember(file, page) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(file, page) { mutableStateOf(false) }
    LaunchedEffect(file, page) {
        loadFailed = false
        val loaded = withContext(Dispatchers.IO) {
            runCatching { PdfTextTools.render(file, page, maxWidth = 230) }.getOrNull()
        }
        bitmapState.value = loaded
        loadFailed = loaded == null
    }
    DisposableEffect(bitmapState) {
        onDispose {
            // Read current state at disposal, not the initial null captured when
            // this cell first entered composition.
            bitmapState.value?.recycle()
            bitmapState.value = null
        }
    }
    Column(
        Modifier.clickable { onSelect(page) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.fillMaxWidth().height(146.dp)
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) {
            val ready = bitmapState.value
            when {
                ready != null && !ready.isRecycled ->
                    Image(ready.asImageBitmap(), "Strona " + (page + 1),
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                loadFailed ->
                    Text("Brak miniatury", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            (page + 1).toString(),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
