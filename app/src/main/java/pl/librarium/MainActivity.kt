package pl.librarium

import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.librarium.reader.EpubArchive
import kotlinx.coroutines.launch
import androidx.work.WorkInfo
import androidx.work.WorkManager
import pl.librarium.network.BookDownloadWorker
import pl.librarium.data.BookImporter
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook
import pl.librarium.network.CatalogBook
import pl.librarium.network.RemoteCatalog
import pl.librarium.reader.ReaderScreen

private val Ink = Color(0xFF172D2C)
private val Brass = Color(0xFFB99A63)
private val Paper = Color(0xFFF7F5EF)
private val Muted = Color(0xFF67706E)
private val Forest = Color(0xFF24463D)
private val Cream = Color(0xFFF0E7D5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = LibraryDb(this)
        setContent {
            val dark = remember { mutableStateOf(getSharedPreferences("settings", MODE_PRIVATE).getBoolean("darkUi", false)) }
            val scheme = if (dark.value) darkColorScheme(
                primary = Color(0xFFDEC18B), onPrimary = Color(0xFF26352C),
                secondary = Color(0xFFC5D3C9), onSecondary = Color(0xFF1C3029),
                background = Color(0xFF101A18), onBackground = Color(0xFFF1F0E8),
                surface = Color(0xFF192822), onSurface = Color(0xFFF1F0E8),
                surfaceVariant = Color(0xFF293D33), onSurfaceVariant = Color(0xFFADBDB0),
                outlineVariant = Color(0xFF3B4C42)
            ) else lightColorScheme(
                primary = Forest, onPrimary = Color.White,
                secondary = Color(0xFFA27B47), onSecondary = Color.White,
                background = Paper, onBackground = Ink,
                surface = Color(0xFFFEFDF9), onSurface = Ink,
                surfaceVariant = Color(0xFFEDECE5), onSurfaceVariant = Color(0xFF66756B),
                outlineVariant = Color(0xFFD9DED3)
            )
            MaterialTheme(
                colorScheme = scheme,
                shapes = Shapes(
                    small = RoundedCornerShape(10.dp),
                    medium = RoundedCornerShape(16.dp),
                    large = RoundedCornerShape(26.dp)
                ),
                typography = Typography(
                    headlineLarge = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Serif, fontSize = 38.sp, lineHeight = 43.sp),
                    headlineMedium = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Serif, fontSize = 29.sp, lineHeight = 35.sp),
                    titleLarge = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, lineHeight = 29.sp)
                )
            ) {
                LibrariumApp(db, dark.value) {
                    dark.value = it
                    getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("darkUi", it).apply()
                }
            }
        }
    }
}

private enum class Tab { LIBRARY, DISCOVER, DOWNLOADS, SETTINGS }

@Composable
private fun LibrariumApp(db: LibraryDb, darkMode: Boolean, onDarkMode: (Boolean) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val importer = remember { BookImporter(context, db) }
    val remote = remember { RemoteCatalog(context) }
    val preferences = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf(Tab.LIBRARY) }
    var books by remember { mutableStateOf(db.allBooks()) }
    var reading by remember { mutableStateOf<LocalBook?>(null) }
    var message by remember { mutableStateOf("") }
    var zDomain by remember { mutableStateOf(preferences.getString("zDomain", "").orEmpty()) }
    val workManager = remember(context) { WorkManager.getInstance(context) }
    val downloadJobs by remember(workManager) {
        workManager.getWorkInfosByTagFlow(BookDownloadWorker.TAG)
    }.collectAsState(initial = emptyList())
    val finishedJobs = downloadJobs.count { it.state == WorkInfo.State.SUCCEEDED }
    LaunchedEffect(finishedJobs) {
        books = withContext(Dispatchers.IO) { db.allBooks() }
    }
    // React to the actual usable window width, including multi-window on a 13-inch tablet.
    val isWideWindow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840

    fun refresh() { books = db.allBooks() }
    LaunchedEffect(Unit) {
        val firstLaunch = !preferences.getBoolean("initial_sample_import_attempted", false)
        if (firstLaunch) {
            // Mark the attempt even if import fails: removing the sample must not re-add it.
            preferences.edit().putBoolean("initial_sample_import_attempted", true).apply()
            if (books.isEmpty()) {
                try { importer.importBundledSample(); refresh() }
                catch (e: Exception) { message = "Nie udało się załadować książki demonstracyjnej: ${e.message}" }
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch {
            var imported = 0
            val errors = mutableListOf<String>()
            uris.forEach { uri ->
                try { importer.importUri(uri); imported++ }
                catch (e: Exception) { errors += (e.message ?: "błąd importu") }
            }
            refresh()
            message = "Zaimportowano: $imported" + if (errors.isEmpty()) "" else " • ${errors.first()}"
        }
    }
    fun beginDownload(book: CatalogBook) {
        try {
            BookDownloadWorker.enqueue(context, book)
            tab = Tab.DOWNLOADS
        } catch (e: Exception) {
            message = e.message ?: "Nie można dodać pobierania"
        }
    }

    val current = reading
    if (current != null) {
        ReaderScreen(
            book = current, db = db,
            onClose = { reading = null; refresh() }
        )
    } else {
        Row(Modifier.fillMaxSize()) {
            if (isWideWindow) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    Spacer(Modifier.height(16.dp))
                    listOf(
                        Triple(Tab.LIBRARY, "Biblioteka", Icons.Rounded.MenuBook),
                        Triple(Tab.DISCOVER, "Odkrywaj", Icons.Rounded.TravelExplore),
                        Triple(Tab.DOWNLOADS, "Pobieranie", Icons.Rounded.FileDownload),
                        Triple(Tab.SETTINGS, "Ustawienia", Icons.Rounded.Tune)
                    ).forEach { (item, label, icon) ->
                        NavigationRailItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) },
                            alwaysShowLabel = true
                        )
                    }
                }
            }
            Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!isWideWindow) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    val tabs = listOf(
                        Triple(Tab.LIBRARY, "Biblioteka", Icons.Rounded.MenuBook),
                        Triple(Tab.DISCOVER, "Odkrywaj", Icons.Rounded.TravelExplore),
                        Triple(Tab.DOWNLOADS, "Pobieranie", Icons.Rounded.FileDownload),
                        Triple(Tab.SETTINGS, "Ustawienia", Icons.Rounded.Tune)
                    )
                    tabs.forEach { (item, label, icon) ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) },
                            alwaysShowLabel = true
                        )
                    }
                }
            },
            topBar = {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Forest),
                            contentAlignment = Alignment.Center) {
                            Text("L", fontFamily = FontFamily.Serif, fontSize = 28.sp, color = Color(0xFFEBD4A8))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column {
                            Text("LIBRARIUM", fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface, letterSpacing = 2.2.sp)
                            Text("TWOJA PRZESTRZEŃ DO CZYTANIA", fontSize = 8.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        if (tab == Tab.LIBRARY) {
                            IconButton(onClick = { picker.launch(arrayOf("application/epub+zip", "application/pdf", "application/octet-stream")) }) {
                                Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Dodaj książkę")
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    Tab.LIBRARY -> LibraryScreen(books,
                        todaySeconds = db.dailyReadingSeconds().lastOrNull() ?: 0L,
                        dailyGoalMinutes = context.getSharedPreferences("reading_goals", android.content.Context.MODE_PRIVATE).getInt("daily_minutes", 30),
                        onOpen = { reading = it },
                        onImport = { picker.launch(arrayOf("application/epub+zip", "application/pdf", "application/octet-stream")) },
                        remove = { db.deleteBook(it); refresh() }
                    )
                    Tab.DISCOVER -> DiscoverScreen(remote, zDomain, ::beginDownload)
                    Tab.DOWNLOADS -> DownloadsScreen(downloadJobs, onLibrary = { tab = Tab.LIBRARY },
                        onCancel = { workManager.cancelWorkById(it) })
                    Tab.SETTINGS -> SettingsScreen(
                        zDomain = zDomain, onZDomain = {
                            zDomain = it
                            preferences.edit().putString("zDomain", it).apply()
                        },
                        darkMode = darkMode, onDarkMode = onDarkMode,
                        readingSeconds = db.readingTimeSeconds(),
                        dailySeconds = db.dailyReadingSeconds(),
                        onImport = { picker.launch(arrayOf("application/epub+zip", "application/pdf")) }
                    )
                }
                if (message.isNotEmpty()) {
                    AlertDialog(
                        onDismissRequest = { message = "" },
                        confirmButton = { TextButton(onClick = { message = "" }) { Text("OK") } },
                        title = { Text("Librarium") }, text = { Text(message) }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun PageHeading(eyebrow: String, title: String, detail: String) {
    Column(Modifier.padding(vertical = 17.dp)) {
        Text(eyebrow.uppercase(), color = MaterialTheme.colorScheme.secondary,
            fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(Modifier.height(7.dp))
        Text(title, style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(4.dp))
        Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun LibraryStat(value: String, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(icon, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(value, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface)
                Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(book: LocalBook, onClick: () -> Unit, wide: Boolean) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(25.dp),
        modifier = Modifier.fillMaxWidth().height(if (wide) 246.dp else 206.dp),
        color = Forest, shadowElevation = 4.dp
    ) {
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
            listOf(Color(0xFF152F2B), Color(0xFF315849), Color(0xFF27483F))))) {
            // Quiet concentric shapes add depth without distracting from the cover.
            Box(Modifier.size(290.dp).align(Alignment.TopEnd).offset(x = 65.dp, y = (-92).dp)
                .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(150.dp)))
            Box(Modifier.size(215.dp).align(Alignment.TopEnd).offset(x = 26.dp, y = (-38).dp)
                .border(1.dp, Color.White.copy(alpha = .08f), RoundedCornerShape(110.dp)))
            Row(Modifier.fillMaxSize().padding(if (wide) 26.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically) {
                LocalBookCover(book, Modifier.width(if (wide) 126.dp else 96.dp)
                    .height(if (wide) 183.dp else 145.dp)
                    .shadow(12.dp, RoundedCornerShape(9.dp)))
                Spacer(Modifier.width(if (wide) 28.dp else 18.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text("WRÓĆ DO HISTORII", color = Color(0xFFE2C690),
                        letterSpacing = 1.9.sp, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text(book.title, fontFamily = FontFamily.Serif, fontSize = if (wide) 31.sp else 22.sp,
                        lineHeight = if (wide) 35.sp else 26.sp, color = Color.White,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Text(book.author.ifBlank { "Nieznany autor" }, fontSize = 12.sp,
                        color = Color(0xFFCFD9D1), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(if (wide) 24.dp else 17.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE2C690)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ArrowForward, null, tint = Forest, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("Czytaj dalej", fontWeight = FontWeight.Medium, color = Color.White, fontSize = 12.sp)
                        if (wide) {
                            Spacer(Modifier.width(16.dp))
                            Text(if (book.format == "pdf") "Strona ${book.pdfPage + 1}"
                                else "Rozdział ${book.chapter + 1}", color = Color(0xFFCFD9D1), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    books: List<LocalBook>, todaySeconds: Long, dailyGoalMinutes: Int,
    onOpen: (LocalBook) -> Unit, onImport: () -> Unit, remove: (LocalBook) -> Unit
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    var filter by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Wszystkie") }
    var sort by remember { mutableStateOf("Ostatnio dodane") }
    var sortMenu by remember { mutableStateOf(false) }
    var gridMode by remember { mutableStateOf(true) }
    var menuFor by remember { mutableStateOf<LocalBook?>(null) }
    var confirmDelete by remember { mutableStateOf<LocalBook?>(null) }
    val recent = books.filter { it.lastReadAt > 0L }.maxByOrNull { it.lastReadAt } ?: books.firstOrNull()
    val minutes = (todaySeconds / 60L).toInt()
    val goal = dailyGoalMinutes.coerceAtLeast(1)
    val filtered = remember(books, filter, sort, category) {
        LibraryShelf.arrange(books, filter, category, sort,
            title = { it.title }, author = { it.author }, format = { it.format },
            lastReadAt = { it.lastReadAt }, addedAt = { it.addedAt })
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            modifier = Modifier.fillMaxSize().widthIn(max = 1390.dp),
            columns = if (gridMode) GridCells.Adaptive(if (wide) 172.dp else 134.dp)
                else GridCells.Fixed(1),
            horizontalArrangement = Arrangement.spacedBy(if (wide) 22.dp else 13.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(
                start = if (wide) 36.dp else 20.dp,
                end = if (wide) 36.dp else 20.dp, bottom = 42.dp
            )
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            PageHeading("Twoja czytelnia", "Biblioteka", "Dobre historie zasługują na własne miejsce.")
                        }
                        FilledTonalIconButton(onClick = onImport, modifier = Modifier.size(46.dp)) {
                            Icon(Icons.Rounded.Add, "Dodaj książkę")
                        }
                    }
                    if (recent != null) {
                        Spacer(Modifier.height(6.dp))
                        ContinueReadingCard(recent, { onOpen(recent) }, wide)
                        Spacer(Modifier.height(20.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) {
                            LibraryStat("${books.size}", "Książki", Icons.Rounded.AutoStories)
                        }
                        Box(Modifier.weight(1f)) {
                            LibraryStat("${minutes} min", "Dzisiaj", Icons.Rounded.Timer)
                        }
                        if (wide) Box(Modifier.weight(1f)) {
                            LibraryStat("${(minutes * 100 / goal).coerceAtMost(100)}%", "Cel dzienny", Icons.Rounded.LocalFireDepartment)
                        }
                    }
                    Spacer(Modifier.height(25.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Twoja półka", fontFamily = FontFamily.Serif, fontSize = 25.sp,
                            color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.weight(1f))
                        Text("${filtered.size} z ${books.size}", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = filter, onValueChange = { filter = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Szukaj po tytule lub autorze") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = if (filter.isNotEmpty()) {{
                            IconButton(onClick = { filter = "" }) { Icon(Icons.Rounded.Close, "Wyczyść") }
                        }} else null,
                        singleLine = true, shape = RoundedCornerShape(18.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Wszystkie", "Czytane", "EPUB", "PDF").forEach { option ->
                            FilterChip(selected = category == option,
                                onClick = { category = option }, label = { Text(option, fontSize = 11.sp) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            TextButton(onClick = { sortMenu = true }) {
                                Icon(Icons.Rounded.Sort, null, Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(sort, fontSize = 11.sp)
                            }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                listOf("Ostatnio dodane", "Ostatnio czytane", "Tytuł A–Z", "Autor A–Z").forEach { option ->
                                    DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; sortMenu = false })
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { gridMode = true }) {
                            Icon(Icons.Rounded.GridView, "Widok siatki",
                                tint = if (gridMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { gridMode = false }) {
                            Icon(Icons.Rounded.ViewList, "Widok listy",
                                tint = if (!gridMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(Modifier.fillMaxWidth().padding(35.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.AutoStories, null, Modifier.size(53.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.height(12.dp))
                            Text(if (books.isEmpty()) "Twoja półka czeka na pierwszą książkę" else "Nie znaleziono książek",
                                fontFamily = FontFamily.Serif, fontSize = 20.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                            if (books.isEmpty()) Button(onClick = onImport) { Text("Importuj EPUB lub PDF") }
                            else Text("Zmień filtr lub wpisaną frazę", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                gridItems(filtered, key = { it.id }) { book ->
                    if (gridMode) {
                        Column(Modifier.fillMaxWidth().clickable { onOpen(book) }) {
                            Box {
                                LocalBookCover(book, Modifier.fillMaxWidth().aspectRatio(.71f)
                                    .shadow(9.dp, RoundedCornerShape(9.dp)))
                                IconButton(
                                    onClick = { menuFor = book },
                                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(32.dp)
                                        .background(Color(0xCC132521), RoundedCornerShape(10.dp))
                                ) { Icon(Icons.Rounded.MoreVert, "Opcje książki", tint = Color.White) }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(book.title, color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = FontFamily.Serif, fontSize = if (wide) 17.sp else 14.sp,
                                lineHeight = if (wide) 21.sp else 18.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(book.author.ifBlank { "Nieznany autor" },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(5.dp))
                            Text(book.format.uppercase(), fontSize = 9.sp, letterSpacing = 1.5.sp,
                                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(15.dp),
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(book) }
                        ) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                LocalBookCover(book, Modifier.width(61.dp).height(86.dp))
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(book.title, color = MaterialTheme.colorScheme.onSurface,
                                        fontFamily = FontFamily.Serif, fontSize = 17.sp, maxLines = 2)
                                    Text(book.author, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    Spacer(Modifier.height(5.dp))
                                    Text(book.format.uppercase(), color = MaterialTheme.colorScheme.secondary, fontSize = 9.sp)
                                }
                                IconButton(onClick = { menuFor = book }) { Icon(Icons.Rounded.MoreVert, "Opcje") }
                            }
                        }
                    }
                }
            }
        }
    }
    val chosen = menuFor
    if (chosen != null) AlertDialog(
        onDismissRequest = { menuFor = null },
        title = { Text(chosen.title) },
        text = { Text("Co chcesz zrobić z tą książką?") },
        confirmButton = { TextButton(onClick = { menuFor = null; onOpen(chosen) }) { Text("Otwórz") } },
        dismissButton = {
            TextButton(onClick = { menuFor = null; confirmDelete = chosen }) {
                Text("Usuń", color = MaterialTheme.colorScheme.error)
            }
        }
    )
    val deleting = confirmDelete
    if (deleting != null) AlertDialog(
        onDismissRequest = { confirmDelete = null },
        title = { Text("Usunąć książkę i plik?") },
        text = { Text("Książka „${deleting.title}” wraz z lokalnym plikiem zostanie trwale usunięta.") },
        confirmButton = { TextButton(onClick = { remove(deleting); confirmDelete = null }) {
            Text("Usuń", color = MaterialTheme.colorScheme.error)
        } },
        dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Anuluj") } }
    )
}

/** Shared cache: avoids repeated EPUB ZIP/PDF rasterization while scrolling a large tablet shelf. */
private object CoverBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }
}

@Composable
private fun LocalBookCover(book: LocalBook, modifier: Modifier) {
    val bitmap by produceState<Bitmap?>(initialValue = null, book.filePath) {
        value = withContext(Dispatchers.IO) {
            val file = java.io.File(book.filePath)
            val key = "${book.filePath}:${file.length()}:${file.lastModified()}"
            CoverBitmapCache.get(key) ?: runCatching {
                if (book.format == "epub") {
                    val bytes = EpubArchive(file).use { it.coverBytes() }
                    bytes?.let {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(it, 0, it.size, opts)
                        val sample = (opts.outWidth / 500).coerceAtLeast(1)
                        BitmapFactory.decodeByteArray(it, 0, it.size,
                            BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                } else {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { d ->
                        PdfRenderer(d).use { renderer ->
                            renderer.openPage(0).use { page ->
                                val factor = (430f / page.width).coerceAtMost(1.5f)
                                val bmp = Bitmap.createBitmap(
                                    (page.width * factor).toInt().coerceAtLeast(1),
                                    (page.height * factor).toInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888)
                                android.graphics.Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        }
                    }
                }
            }.getOrNull()?.also { CoverBitmapCache.put(key, it) }
        }
    }
    if (bitmap == null) BookCover(book.title, book.format, modifier)
    else Image(bitmap!!.asImageBitmap(), contentDescription = "Okładka: ${book.title}",
        modifier = modifier.clip(RoundedCornerShape(7.dp)), contentScale = ContentScale.Crop)
}

@Composable
private fun BookCover(title: String, format: String, modifier: Modifier = Modifier) {
    val palettes = listOf(
        Color(0xFF365A4A) to Color(0xFF142C28),
        Color(0xFF926E5A) to Color(0xFF3C292A),
        Color(0xFF747B98) to Color(0xFF2B344D),
        Color(0xFF9E815D) to Color(0xFF433528),
        Color(0xFF706A84) to Color(0xFF302F43),
        Color(0xFF5A7D7B) to Color(0xFF28413D)
    )
    val index = ((title.hashCode().toLong() and 0x7FFFFFFFL) % palettes.size).toInt()
    val pair = palettes[index]
    Box(modifier.clip(RoundedCornerShape(7.dp)).background(Brush.verticalGradient(listOf(pair.first, pair.second)))) {
        Box(Modifier.fillMaxSize().padding(7.dp).border(.75.dp, Color(0x55E4D2A6), RoundedCornerShape(2.dp)))
        Column(Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween) {
            Text("L I B R A R I U M", color = Color(0xFFDEC99F), fontSize = 6.sp,
                fontWeight = FontWeight.Medium, maxLines = 1)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.AutoStories, contentDescription = null,
                    tint = Color(0xFFE9D5A9), modifier = Modifier.size(23.dp))
                Spacer(Modifier.height(9.dp))
                Text(title, color = Color.White, fontFamily = FontFamily.Serif,
                    fontSize = 13.sp, lineHeight = 16.sp, maxLines = 5,
                    textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
            }
            Text(format.uppercase(), color = Color(0xFFE2CCA0),
                fontSize = 8.sp, letterSpacing = 1.5.sp)
        }
    }
}

@Composable
private fun DiscoverScreen(remote: RemoteCatalog, zDomain: String, download: (CatalogBook) -> Unit) {
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<CatalogBook>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    fun search() {
        if (query.isBlank()) return
        searching = true; error = ""; results = emptyList()
        scope.launch {
            try {
                results = if (selected == 0) remote.searchGutenberg(query)
                else remote.searchZLibrary(zDomain, query)
            } catch (e: Exception) { error = e.message ?: "Nie udało się pobrać wyników" }
            finally { searching = false }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 22.dp)) {
            PageHeading("Katalog książek", "Odkrywaj", "Znajdź historię, którą trudno będzie odłożyć.")
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.TravelExplore, null, tint = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.width(13.dp))
                    Column {
                        Text("Otwórz nowy rozdział", fontFamily = FontFamily.Serif, fontSize = 19.sp)
                        Text("Wyszukaj, pobierz i czytaj bez opuszczania Librarium.",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(Modifier.padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            FilterChip(selected = selected == 0, onClick = { selected = 0; results = emptyList(); error = "" }, label = { Text("Gutenberg") })
            FilterChip(selected = selected == 1, onClick = { selected = 1; results = emptyList(); error = "" }, label = { Text("Z-Library β") })
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
            placeholder = { Text("Tytuł lub autor...") },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { IconButton(onClick = { search() }) { Icon(Icons.Rounded.ArrowForward, "Szukaj") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() })
        )
        if (selected == 1 && zDomain.isBlank()) {
            Text("W Ustawieniach podaj domenę Z-Library. Integracja jest eksperymentalna i może nie działać.",
                color = Brass, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp), fontSize = 12.sp)
        }
        if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(22.dp))
        if (!searching && results.isEmpty() && error.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 55.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.TravelExplore, null, Modifier.size(66.dp), tint = Brass)
                Spacer(Modifier.height(15.dp))
                Text("Twoja następna książka czeka.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
        }
        LazyColumn(contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 28.dp)) {
            items(results, key = { "${it.provider}-${it.id}" }) { b ->
                Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    BookCover(b.title, b.format, Modifier.width(72.dp).height(100.dp))
                    Spacer(Modifier.width(15.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(b.author, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        Spacer(Modifier.height(8.dp))
                        Text("${b.format.uppercase()} • ${b.language}", color = Brass, fontSize = 10.sp)
                        Spacer(Modifier.height(7.dp))
                        Button(
                            onClick = { download(b) }, enabled = b.downloadUrl != null && b.format in listOf("epub", "pdf"),
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Rounded.Download, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (b.downloadUrl == null) "Link niedostępny" else "Pobierz", fontSize = 12.sp)
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
            }
        }
    }
}

@Composable
private fun DownloadsScreen(downloads: List<WorkInfo>, onLibrary: () -> Unit,
                            onCancel: (java.util.UUID) -> Unit) {
    val ordered = remember(downloads) { downloads.reversed() }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal = 22.dp)) {
            PageHeading("Transfery", "Pobieranie", "Twoja lista transferów, zawsze pod kontrolą.")
        }
        if (ordered.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(45.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.CloudDownload, null, Modifier.size(64.dp), tint = Brass)
                Spacer(Modifier.height(20.dp))
                Text("Brak rozpoczętych pobrań.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 25.dp)) {
                items(ordered, key = { it.id }) { job ->
                    val title = job.tags.firstOrNull { it.startsWith(BookDownloadWorker.TITLE_TAG) }
                        ?.removePrefix(BookDownloadWorker.TITLE_TAG) ?: "Ebook"
                    val progress = job.progress.getInt(BookDownloadWorker.KEY_PROGRESS, 0).coerceIn(0, 100)
                    val status = when (job.state) {
                        WorkInfo.State.ENQUEUED -> "Oczekiwanie na sieć"
                        WorkInfo.State.RUNNING -> "Pobieranie i importowanie • $progress%"
                        WorkInfo.State.SUCCEEDED -> "Gotowe — w bibliotece"
                        WorkInfo.State.FAILED -> "Błąd: ${job.outputData.getString(BookDownloadWorker.KEY_ERROR) ?: "nieznany"}"
                        WorkInfo.State.CANCELLED -> "Anulowano"
                        else -> "Przetwarzanie"
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp)) {
                        Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Spacer(Modifier.height(6.dp))
                        Text(status, color = if (job.state == WorkInfo.State.FAILED)
                            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Spacer(Modifier.height(9.dp))
                        if (job.state == WorkInfo.State.RUNNING) {
                            LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                        } else if (job.state == WorkInfo.State.ENQUEUED) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (!job.state.isFinished) TextButton(onClick = { onCancel(job.id) }) { Text("Anuluj") }
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 22.dp))
                }
                item {
                    Button(onClick = onLibrary, modifier = Modifier.padding(22.dp)) { Text("Przejdź do biblioteki") }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(zDomain: String, onZDomain: (String) -> Unit,
                           darkMode: Boolean, onDarkMode: (Boolean) -> Unit,
                           readingSeconds: Long, dailySeconds: List<Long>, onImport: () -> Unit) {
    val appContext = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
        Box(Modifier.padding(horizontal = 22.dp)) {
            PageHeading("Personalizacja", "Ustawienia", "Czytanie na Twoich zasadach.")
        }
        Surface(
            shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)
        ) {
          Column {
            ListItem(
            headlineContent = { Text("Ciemny interfejs") },
            supportingContent = { Text("Wybór motywu aplikacji") },
            trailingContent = { Switch(checked = darkMode, onCheckedChange = onDarkMode) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
          }
        }
        Spacer(Modifier.height(18.dp))
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("Czytnik EPUB · 13-calowy tablet", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(7.dp))
                Text("Otwórz książkę i dotknij ikony Aa, aby skonfigurować jej własne motywy, animacje kartki, dwie strony, marginesy, interlinię, jasność i krój pisma.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Papier", "Sepia", "AMOLED", "Szałwia").forEach { name ->
                        Text(name, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp,
                            modifier = Modifier.padding(end = 6.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        val readerPrefs = remember(appContext) {
            appContext.getSharedPreferences("reader_settings", android.content.Context.MODE_PRIVATE)
        }
        var defaultPalette by remember { mutableIntStateOf(readerPrefs.getInt("mode", 0).coerceIn(0, 5)) }
        var defaultAnimation by remember { mutableIntStateOf(readerPrefs.getInt("turnAnimation", 1).coerceIn(0, 2)) }
        var defaultFont by remember { mutableFloatStateOf(readerPrefs.getInt("font", 110).toFloat()) }
        var defaultLeading by remember { mutableFloatStateOf(readerPrefs.getInt("lineHeight", 172).toFloat()) }
        var defaultMargins by remember { mutableFloatStateOf(readerPrefs.getInt("innerPadding", 28).toFloat()) }
        var defaultSpread by remember { mutableStateOf(readerPrefs.getBoolean("twoPages", true)) }
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("Domyślne ustawienia nowych książek", style = MaterialTheme.typography.titleLarge)
                Text("Własne ustawienia istniejącej książki mają pierwszeństwo. Zmienisz je ikoną Aa w czytniku.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                Spacer(Modifier.height(14.dp))
                Text("Kolory papieru i tekstu", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                pl.librarium.reader.ReadingPalettes.choices.chunked(3).forEachIndexed { row, themes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        themes.forEachIndexed { column, palette ->
                            val index = row * 3 + column
                            FilterChip(selected = defaultPalette == index,
                                onClick = { defaultPalette = index; readerPrefs.edit().putInt("mode", index).apply() },
                                label = { Text(palette.name, fontSize = 10.sp) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Animacja przewracania stron", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Brak", "Przesuwanie", "Kartka").forEachIndexed { index, label ->
                        FilterChip(selected = defaultAnimation == index, onClick = {
                            defaultAnimation = index; readerPrefs.edit().putInt("turnAnimation", index).apply()
                        }, label = { Text(label, fontSize = 10.sp) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dwie strony w poziomie (tablet)", fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Switch(checked = defaultSpread, onCheckedChange = {
                        defaultSpread = it; readerPrefs.edit().putBoolean("twoPages", it).apply()
                    })
                }
                Text("Domyślny rozmiar tekstu: ${defaultFont.toInt()}%", fontSize = 12.sp)
                Slider(value = defaultFont, onValueChange = {
                    defaultFont = it; readerPrefs.edit().putInt("font", it.toInt()).apply()
                }, valueRange = 80f..180f)
                Text("Interlinia: ${defaultLeading.toInt()}%", fontSize = 12.sp)
                Slider(value = defaultLeading, onValueChange = {
                    defaultLeading = it; readerPrefs.edit().putInt("lineHeight", it.toInt()).apply()
                }, valueRange = 130f..210f)
                Text("Marginesy: ${defaultMargins.toInt()} dp", fontSize = 12.sp)
                Slider(value = defaultMargins, onValueChange = {
                    defaultMargins = it; readerPrefs.edit().putInt("innerPadding", it.toInt()).apply()
                }, valueRange = 12f..64f)
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("ŹRÓDŁA ONLINE", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp, modifier = Modifier.padding(horizontal = 22.dp))
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            zDomain, onZDomain, label = { Text("Domena Z-Library (opcjonalnie)") },
            placeholder = { Text("twoja-domena.example") },
            supportingText = { Text("Wpisz wyłącznie zaufaną domenę. Nie wpisuj loginu ani hasła. Dostawca eksperymentalny.") },
            singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onImport, modifier = Modifier.padding(horizontal = 22.dp)) {
            Icon(Icons.Rounded.FileOpen, null)
            Spacer(Modifier.width(9.dp))
            Text("Importuj książki z telefonu")
        }
        Spacer(Modifier.height(25.dp))
        Text("STATYSTYKI CZYTANIA", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp, modifier = Modifier.padding(horizontal = 22.dp))
        ListItem(headlineContent = { Text("Łączny czas czytania") },
            supportingContent = { Text("${readingSeconds / 3600} godz. ${(readingSeconds % 3600) / 60} min") },
            leadingContent = { Icon(Icons.Rounded.Timer, null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent))
        val goalPrefs = remember(appContext) { appContext.getSharedPreferences("reading_goals", android.content.Context.MODE_PRIVATE) }
        var dailyGoal by remember { mutableIntStateOf(goalPrefs.getInt("daily_minutes", 30).coerceIn(5, 180)) }
        val todayMinutes = (dailySeconds.lastOrNull() ?: 0L) / 60L
        val fraction = (todayMinutes.toFloat() / dailyGoal).coerceIn(0f, 1f)
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            Text("Dzienny cel: $todayMinutes / $dailyGoal min", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(9.dp))
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text(if (fraction >= 1f) "Cel na dziś osiągnięty" else "Pozostało ${(dailyGoal - todayMinutes).coerceAtLeast(0)} min", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60).forEach { minutes ->
                    FilterChip(selected = dailyGoal == minutes, onClick = {
                        dailyGoal = minutes
                        goalPrefs.edit().putInt("daily_minutes", minutes).apply()
                    }, label = { Text("$minutes min") })
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Ostatnie 7 dni", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.Bottom) {
                dailySeconds.takeLast(7).forEachIndexed { day, seconds ->
                    val minutes = (seconds / 60L).toInt()
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${minutes}m", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().height((8 + (minutes.coerceAtMost(120) * 0.5f)).dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (minutes >= dailyGoal) Brass else MaterialTheme.colorScheme.primary.copy(alpha = .32f)))
                        Text(if (day == dailySeconds.takeLast(7).lastIndex) "Dziś" else "-${dailySeconds.takeLast(7).lastIndex-day}", fontSize = 10.sp)
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Text("Statystyki są zapisywane wyłącznie lokalnie. Sesja jest liczona po wyjściu z czytnika.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Spacer(Modifier.height(15.dp))
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(19.dp),
            modifier = Modifier.padding(horizontal = 22.dp)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoStories, null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Librarium Atelier", fontFamily = FontFamily.Serif, fontSize = 19.sp)
                    Text("Wersja 0.8.0 • Projektowana do czytania", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
