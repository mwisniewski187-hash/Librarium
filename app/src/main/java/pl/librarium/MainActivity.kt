package pl.librarium

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.core.content.edit
import androidx.core.net.toUri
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
import coil3.request.crossfade
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.work.WorkInfo
import androidx.work.WorkManager
import pl.librarium.network.BookDownloadWorker
import pl.librarium.data.BookImporter
import pl.librarium.data.LibraryDb
import pl.librarium.data.LibraryBackup
import pl.librarium.data.WebDavBackup
import pl.librarium.data.WebDavAutoSync
import pl.librarium.data.LocalBook
import pl.librarium.data.ReadingStatus
import pl.librarium.data.BookCollection
import pl.librarium.data.BookShelfEntry
import pl.librarium.data.ReadingNoteExport
import pl.librarium.data.ReadingInsights
import kotlinx.coroutines.delay
import pl.librarium.network.AnnaArchiveClient
import pl.librarium.network.AnnaDownloadResolution
import pl.librarium.network.CatalogBook
import pl.librarium.network.CatalogCredentialsStore
import pl.librarium.network.CatalogFormatFilter
import pl.librarium.network.CatalogLanguageFilter
import pl.librarium.network.InAppCatalogSheet
import pl.librarium.network.MirrorHealth
import pl.librarium.network.RemoteCatalog
import pl.librarium.network.OpdsCatalog
import pl.librarium.network.SafeSourceUrl
import pl.librarium.network.ShadowCatalogClient
import pl.librarium.network.UnifiedBookSearch
import pl.librarium.network.ZLibrarySession
import pl.librarium.reader.MultiFormatConverter
import pl.librarium.reader.ReaderScreen

private val IMPORT_MIME_TYPES = arrayOf(
    "application/epub+zip",
    "application/pdf",
    "application/x-fictionbook+xml",
    "application/fictionbook+xml",
    "application/x-mobipocket-ebook",
    "application/vnd.amazon.ebook",
    "application/x-cbz",
    "application/vnd.comicbook+zip",
    "application/zip",
    "text/plain",
    "text/markdown",
    "text/html",
    "application/octet-stream",
    "*/*"
)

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
            val settings = remember { getSharedPreferences("settings", MODE_PRIVATE) }
            val dark = remember { mutableStateOf(settings.getBoolean("darkUi", false)) }
            var uiPalette by remember { mutableIntStateOf(settings.getInt("uiPalette", 0).coerceIn(0, 11)) }
            var uiSkin by remember { mutableStateOf(UiSkinStore.load(this)) }
            LibrariumTheme(dark.value, uiPalette, uiSkin) {
                LibrariumApp(
                    db = db, darkMode = dark.value,
                    onDarkMode = {
                        dark.value = it
                        settings.edit { putBoolean("darkUi", it) }
                    },
                    uiPalette = uiPalette,
                    onUiPalette = {
                        val level = ReadingRewards.progress(
                            ReadingRewards.totalEffectiveSeconds(this) { db.readingTimeSeconds() }
                        ).level
                        if (ReadingRewards.isThemeUnlocked(this, it, level)) {
                            uiPalette = it
                            settings.edit { putInt("uiPalette", uiPalette) }
                        }
                    },
                    uiSkin = uiSkin,
                    onUiSkin = { next ->
                        uiSkin = next
                        UiSkinStore.save(this, next)
                    },
                    onReloadTheme = {
                        dark.value = settings.getBoolean("darkUi", false)
                        uiPalette = settings.getInt("uiPalette", 0).coerceIn(0, 11)
                        uiSkin = UiSkinStore.load(this)
                    }
                )
            }
        }
    }
}

private enum class Tab { LIBRARY, COMPANION, DISCOVER, DOWNLOADS, SETTINGS }

private data class BrowserSheetRequest(
    val url: String,
    val title: String,
    val expectedTitle: String = ""
)

@Composable
private fun LibrariumApp(
    db: LibraryDb, darkMode: Boolean, onDarkMode: (Boolean) -> Unit,
    uiPalette: Int, onUiPalette: (Int) -> Unit,
    uiSkin: AppUiSkin, onUiSkin: (AppUiSkin) -> Unit,
    onReloadTheme: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialsStore = remember(context) { CatalogCredentialsStore(context) }
    var rewardedSeconds by remember {
        mutableLongStateOf(ReadingRewards.totalEffectiveSeconds(context) { db.readingTimeSeconds() })
    }
    val rewardLevel = ReadingRewards.progress(rewardedSeconds)
    var selectedPetLevel by remember {
        mutableIntStateOf(ReadingRewards.selectedPet(context, rewardLevel.level))
    }
    var equippedRelics by remember { mutableStateOf(ReadingGame.equippedRelics(context)) }
    var equippedAura by remember { mutableStateOf(ReadingGame.equippedAura(context)) }
    var clubRefreshKey by remember { mutableIntStateOf(0) }
    var levelToCelebrate by remember { mutableIntStateOf(0) }
    var liveRpgBanner by remember { mutableStateOf("") }
    val importer = remember { BookImporter(context, db) }
    val remote = remember { RemoteCatalog(context) }
    val preferences = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf(Tab.LIBRARY) }
    var books by remember { mutableStateOf(db.allBooks()) }
    var reading by remember { mutableStateOf<LocalBook?>(null) }
    var message by remember { mutableStateOf("") }
    var zDomain by remember {
        mutableStateOf(
            credentialsStore.loadZLibraryDomain().ifBlank { preferences.getString("zDomain", "").orEmpty() }
        )
    }
    var opdsTemplate by remember { mutableStateOf(preferences.getString("opdsTemplate", "").orEmpty()) }
    var annaDomain by remember {
        mutableStateOf(
            preferences.getString("annaDomain", "").orEmpty().ifBlank { credentialsStore.loadAnnaDomain() }
        )
    }
    var annaMemberKey by remember { mutableStateOf(credentialsStore.loadAnnaMemberKey()) }
    var zSession by remember { mutableStateOf(credentialsStore.loadZLibrarySession()) }
    var browserSheet by remember { mutableStateOf<BrowserSheetRequest?>(null) }
    val backupManager = remember(context, db) { LibraryBackup(context, db) }
    val webDavManager = remember(context, backupManager) { WebDavBackup(context, backupManager) }
    var autoSyncEnabled by remember { mutableStateOf(WebDavAutoSync.enabled(context)) }
    var backupBusy by remember { mutableStateOf(false) }
    var restoreArchive by remember { mutableStateOf<android.net.Uri?>(null) }
    val workManager = remember(context) { WorkManager.getInstance(context) }
    val downloadJobs by remember(workManager) {
        workManager.getWorkInfosByTagFlow(BookDownloadWorker.TAG)
    }.collectAsState(initial = emptyList())
    val finishedJobs = downloadJobs.count { it.state == WorkInfo.State.SUCCEEDED }
    LaunchedEffect(finishedJobs) {
        books = withContext(Dispatchers.IO) { db.allBooks() }
    }
    LaunchedEffect(liveRpgBanner) {
        if (liveRpgBanner.isNotBlank()) {
            delay(4500)
            liveRpgBanner = ""
        }
    }
    // NavigationSuiteScaffold adapts automatically to window size classes and posture.
    var dictionaryCount by remember { mutableIntStateOf(db.dictionarySize()) }
    fun refresh() {
        val prevLevel = ReadingRewards.progress(rewardedSeconds).level
        books = db.allBooks()
        rewardedSeconds = ReadingRewards.totalEffectiveSeconds(context) { db.readingTimeSeconds() }
        val level = ReadingRewards.progress(rewardedSeconds).level
        if (level > prevLevel) levelToCelebrate = level
        selectedPetLevel = ReadingRewards.selectedPet(context, level)
        equippedRelics = ReadingGame.equippedRelics(context)
        equippedAura = ReadingGame.equippedAura(context)
        dictionaryCount = db.dictionarySize()
        onReloadTheme()
    }
    fun updateZDomain(raw: String) {
        zDomain = raw
        preferences.edit { putString("zDomain", raw) }
        if (raw.isBlank() || SafeSourceUrl.normalizeDomainOrNull(raw) != null) {
            runCatching { credentialsStore.saveZLibraryDomain(raw) }
        }
    }
    fun updateAnnaDomain(raw: String) {
        annaDomain = raw
        preferences.edit { putString("annaDomain", raw) }
        if (raw.isBlank() || SafeSourceUrl.normalizeDomainOrNull(raw) != null) {
            runCatching { credentialsStore.saveAnnaDomain(raw) }
        }
    }
    fun updateAnnaMemberKey(raw: String) {
        annaMemberKey = raw
        credentialsStore.saveAnnaMemberKey(raw)
    }
    LaunchedEffect(Unit) {
        val firstLaunch = !preferences.getBoolean("initial_sample_import_attempted", false)
        if (firstLaunch) {
            // Mark the attempt even if import fails: removing the sample must not re-add it.
            preferences.edit { putBoolean("initial_sample_import_attempted", true) }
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
    val dictionaryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { db.importDictionary(it) }
                        ?: throw java.io.IOException("Nie udało się otworzyć pliku słownika")
                }
                dictionaryCount = db.dictionarySize()
                message = "Dodano " + loaded + " haseł słownika offline."
            } catch (e: Exception) {
                message = "Błąd słownika: " + (e.message ?: "plik niedostępny")
            }
        }
    }
    val backupWriter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null && !backupBusy) scope.launch {
            backupBusy = true
            try {
                val exported = backupManager.export(uri)
                message = "Zapisano kopię: $exported książek. Przechowuj archiwum w bezpiecznym miejscu."
            } catch (e: Exception) {
                message = "Eksport nie powiódł się: " + (e.message ?: "nieznany błąd") +
                    ". Nie używaj niekompletnego archiwum."
            } finally { backupBusy = false }
        }
    }
    val backupReader = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !backupBusy) restoreArchive = uri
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
        LaunchedEffect(current.id) {
            liveRpgBanner = ""
            ReadingGame.recordFormatRead(context, current.format)
            ReadingGame.recordReadingHour(context)
        }
        fun buildReaderGameStats(level: Int): GameStats {
            val allBooks = db.allBooks()
            val statuses = db.readingStatuses()
            return GameStats(
                lifetimeMinutes = ReadingRewards.progress(rewardedSeconds).totalMinutes,
                dailySeconds = db.dailyReadingSeconds(30),
                totalBooks = allBooks.size,
                finishedBooks = statuses.values.count { it == ReadingStatus.FINISHED },
                notes = db.allReaderNotes().size,
                level = level,
                chaptersCompleted = ReadingGame.chaptersCompletedTotal(context),
                todayChapters = ReadingGame.todayChaptersCount(context),
                dictionaryLookups = ReadingGame.dictionaryLookupsTotal(context),
                formatsCount = maxOf(
                    ReadingGame.formatsReadCount(context),
                    allBooks.map { it.format.lowercase() }.distinct().size.coerceAtLeast(1)
                )
            )
        }
        ReaderScreen(
            book = current, db = db,
            onClose = { reading = null; liveRpgBanner = ""; refresh() },
            onReadingLogged = { elapsedSeconds ->
                val oldLevel = ReadingRewards.progress(rewardedSeconds).level
                ReadingRewards.credit(context, elapsedSeconds)
                val sessionMinutes = elapsedSeconds / 60
                if (sessionMinutes > 0) {
                    ReadingGame.recordBossReadingProgress(context, sessionMinutes)
                }
                val dailyGoal = context.getSharedPreferences("reading_goals", android.content.Context.MODE_PRIVATE)
                    .getInt("daily_minutes", 30).coerceAtLeast(1)
                val streak = ReadingInsights.from(db.dailyReadingSeconds(30), dailyGoal).currentStreakDays
                val streakAwarded = if (streak >= 2) ReadingGame.claimStreakXp(context, streak) else false
                val finishedAwarded = db.readingStatuses()[current.id] == ReadingStatus.FINISHED &&
                    ReadingGame.recordBookFinished(context, current.id)
                val nextEffective = ReadingRewards.totalEffectiveSeconds(context) { db.readingTimeSeconds() }
                val nextLevel = ReadingRewards.progress(nextEffective).level
                val unlockedSecrets = ReadingGame.checkAndUnlockSecret(
                    context = context,
                    stats = buildReaderGameStats(nextLevel),
                    hourOfDay = java.time.LocalTime.now().hour
                )
                rewardedSeconds = nextEffective
                if (nextLevel > oldLevel) {
                    levelToCelebrate = nextLevel
                    liveRpgBanner = "✦ Poziom $nextLevel! Nowe nagrody w Klubie RPG!"
                } else if (unlockedSecrets.isNotEmpty() || elapsedSeconds >= 60 || streakAwarded || finishedAwarded) {
                    val mins = (elapsedSeconds / 60).coerceAtLeast(0)
                    liveRpgBanner = buildString {
                        append("✦ Zapisano sesję")
                        if (mins > 0) append(" (+$mins min XP)")
                        if (streakAwarded) append(" · bonus za serię!")
                        if (finishedAwarded) append(" · ukończono książkę!")
                        if (unlockedSecrets.isNotEmpty()) append(" · sekretna odznaka!")
                    }
                }
            },
            onChapterCompleted = {
                val oldLevel = ReadingRewards.progress(rewardedSeconds).level
                val currentChapter = db.allBooks().firstOrNull { it.id == current.id }?.chapter ?: current.chapter
                if (ReadingGame.recordChapterCompleted(context, current.id, currentChapter)) {
                    val nextEffective = ReadingRewards.totalEffectiveSeconds(context) { db.readingTimeSeconds() }
                    val nextLevel = ReadingRewards.progress(nextEffective).level
                    val unlockedSecrets = ReadingGame.checkAndUnlockSecret(
                        context = context,
                        stats = buildReaderGameStats(nextLevel),
                        hourOfDay = java.time.LocalTime.now().hour
                    )
                    rewardedSeconds = nextEffective
                    if (nextLevel > oldLevel) {
                        levelToCelebrate = nextLevel
                        liveRpgBanner = "✦ Rozdział ukończony! Awans na poziom $nextLevel!"
                    } else {
                        liveRpgBanner = buildString {
                            append("✦ Rozdział ukończony! +3 min XP")
                            if (unlockedSecrets.isNotEmpty()) append(" · sekretna odznaka!")
                        }
                    }
                }
            },
            liveRpgBanner = liveRpgBanner,
            onFocusSessionCompleted = { minutes ->
                val oldLevel = ReadingRewards.progress(rewardedSeconds).level
                val awardedXp = ReadingGame.completeFocusSession(context, minutes)
                val awardedSparks = ReadingGame.focusSparksReward(minutes)
                val nextEffective = ReadingRewards.totalEffectiveSeconds(context) { db.readingTimeSeconds() }
                val nextLevel = ReadingRewards.progress(nextEffective).level
                val unlockedSecrets = ReadingGame.checkAndUnlockSecret(
                    context = context,
                    stats = buildReaderGameStats(nextLevel),
                    hourOfDay = java.time.LocalTime.now().hour
                )
                rewardedSeconds = nextEffective
                if (nextLevel > oldLevel) {
                    levelToCelebrate = nextLevel
                    liveRpgBanner = "✦ Focus $minutes min! Awans na poziom $nextLevel (+$awardedSparks ✦)"
                } else {
                    liveRpgBanner = buildString {
                        append("✦ Focus $minutes min: +$awardedXp min XP (1.5×) · +$awardedSparks ✦")
                        if (unlockedSecrets.isNotEmpty()) append(" · sekretna odznaka!")
                    }
                }
            },
            onFlashcardQuizReward = {
                val oldLevel = ReadingRewards.progress(rewardedSeconds).level
                ReadingGame.recordDictionaryLookup(context)
                val nextEffective = ReadingRewards.totalEffectiveSeconds(context) { db.readingTimeSeconds() }
                val nextLevel = ReadingRewards.progress(nextEffective).level
                val unlockedSecrets = ReadingGame.checkAndUnlockSecret(
                    context = context,
                    stats = buildReaderGameStats(nextLevel)
                )
                rewardedSeconds = nextEffective
                if (nextLevel > oldLevel) {
                    levelToCelebrate = nextLevel
                    liveRpgBanner = "✦ Quiz fiszek ukończony! Awans na poziom $nextLevel!"
                } else {
                    liveRpgBanner = buildString {
                        append("✦ Quiz fiszek ukończony! +5 min XP")
                        if (unlockedSecrets.isNotEmpty()) append(" · sekretna odznaka!")
                    }
                }
            }
        )
    } else {
        EditorialNavigationFrame(
            selected = tab.ordinal,
            onSelect = { index -> tab = Tab.entries[index] }
        ) {
            Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 26.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (LocalConfiguration.current.screenWidthDp < 840) {
                                EditorialBrand()
                            } else {
                                Column {
                                    Text("LIBRARIUM",
                                        fontSize = 11.sp, letterSpacing = .8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground)
                                    Text(
                                        when (tab) {
                                            Tab.LIBRARY -> "Biblioteka i ostatnio czytane"
                                            Tab.COMPANION -> "Klub RPG, pupil i zadania"
                                            Tab.DISCOVER -> "Katalogi książek i archiwa"
                                            Tab.DOWNLOADS -> "Pobrane pliki i kolejka"
                                            Tab.SETTINGS -> "Wygląd, czytnik i kopie"
                                        },
                                        fontSize = 10.sp, letterSpacing = .5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (tab == Tab.LIBRARY) {
                                val pixelStyled = LocalUiSkin.current.isPixelStyled
                                FilledTonalButton(
                                    onClick = { picker.launch(IMPORT_MIME_TYPES) },
                                    shape = RoundedCornerShape(if (pixelStyled) 0.dp else 13.dp),
                                    border = if (pixelStyled) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null,
                                    contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(17.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text("Dodaj książkę", fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp)
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = .15f))
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                val reducedMotion = context.getSharedPreferences(
                    "reader_settings", android.content.Context.MODE_PRIVATE
                ).getBoolean("reduceMotion", false)
                when (tab) {
                    Tab.LIBRARY -> LibraryScreen(books, db,
                        todaySeconds = db.dailyReadingSeconds().lastOrNull() ?: 0L,
                        dailyGoalMinutes = context.getSharedPreferences("reading_goals", android.content.Context.MODE_PRIVATE).getInt("daily_minutes", 30),
                        recentDailySeconds = db.dailyReadingSeconds(30),
                        rewardLevel = rewardLevel,
                        selectedPetLevel = selectedPetLevel,
                        onChoosePet = { level ->
                            if (ReadingRewards.choosePet(context, level, rewardLevel.level)) {
                                selectedPetLevel = level
                            }
                        },
                        showCompanion = true,
                        reducedMotion = reducedMotion,
                        equippedRelicsCount = equippedRelics.size,
                        equippedAura = equippedAura,
                        onOpen = { reading = it },
                        onImport = { picker.launch(IMPORT_MIME_TYPES) },
                        remove = { db.deleteBook(it); refresh() },
                        onMetadataUpdated = { refresh() },
                        onOpenCompanion = { tab = Tab.COMPANION }
                    )
                    Tab.COMPANION -> {
                        val statuses = remember(books) { db.readingStatuses() }
                        val allNotesCount = remember(books) { db.allReaderNotes().size }
                        val dailySeries = remember(rewardedSeconds, books) { db.dailyReadingSeconds(30) }
                        val formatsUsed = maxOf(
                            ReadingGame.formatsReadCount(context),
                            books.map { it.format.lowercase() }.distinct().size.coerceAtLeast(1)
                        )
                        key(clubRefreshKey) {
                            ReadingClubScreen(
                                stats = GameStats(
                                    lifetimeMinutes = rewardLevel.totalMinutes,
                                    dailySeconds = dailySeries,
                                    totalBooks = books.size,
                                    finishedBooks = statuses.values.count { it == ReadingStatus.FINISHED },
                                    notes = allNotesCount,
                                    level = rewardLevel.level,
                                    chaptersCompleted = ReadingGame.chaptersCompletedTotal(context),
                                    todayChapters = ReadingGame.todayChaptersCount(context),
                                    dictionaryLookups = ReadingGame.dictionaryLookupsTotal(context),
                                    formatsCount = formatsUsed
                                ),
                                rewardLevel = rewardLevel,
                                selectedPetLevel = selectedPetLevel,
                                onChoosePet = { level ->
                                    if (ReadingRewards.choosePet(context, level, rewardLevel.level)) {
                                        selectedPetLevel = level
                                    }
                                },
                                reducedMotion = reducedMotion,
                                onStateChanged = { refresh() },
                                onUnlockOrSelectTheme = { themeId ->
                                    onUiPalette(themeId)
                                    refresh()
                                },
                                activeThemeId = uiPalette,
                                latestBookTitle = books.filter { it.lastReadAt > 0L }.maxByOrNull { it.lastReadAt }?.title
                                    ?: books.firstOrNull()?.title.orEmpty()
                            )
                        }
                    }
                    Tab.DISCOVER -> DiscoverScreen(
                        remote = remote,
                        credentialsStore = credentialsStore,
                        zDomain = zDomain,
                        onZDomainUpdated = { updateZDomain(it) },
                        opdsTemplate = opdsTemplate,
                        annaDomain = annaDomain,
                        onAnnaDomainUpdated = { updateAnnaDomain(it) },
                        annaMemberKey = annaMemberKey,
                        onAnnaMemberKey = { updateAnnaMemberKey(it) },
                        zSession = zSession,
                        onZSessionChanged = { next ->
                            zSession = next
                            if (next != null) {
                                credentialsStore.saveZLibrarySession(next)
                                if (zDomain.isBlank()) updateZDomain(next.host)
                            } else {
                                credentialsStore.clearZLibrarySession()
                            }
                        },
                        download = ::beginDownload,
                        authenticatedImport = { book, headers ->
                            val temporary = remote.download(book, headers) {}
                            try {
                                importer.importDownloaded(temporary, book.title, book.author)
                                refresh()
                            } finally { temporary.delete() }
                        },
                        onOpenBrowserSheet = { url, sheetTitle, expectedTitle ->
                            browserSheet = BrowserSheetRequest(url, sheetTitle, expectedTitle)
                        }
                    )
                    Tab.DOWNLOADS -> DownloadsScreen(downloadJobs, onLibrary = { tab = Tab.LIBRARY },
                        onCancel = { workManager.cancelWorkById(it) })
                    Tab.SETTINGS -> SettingsStudio(
                        zDomain = zDomain, onZDomain = { updateZDomain(it) },
                        opdsTemplate = opdsTemplate, onOpdsTemplate = {
                            opdsTemplate = it
                            preferences.edit { putString("opdsTemplate", it) }
                        },
                        annaDomain = annaDomain, onAnnaDomain = { updateAnnaDomain(it) },
                        darkMode = darkMode, onDarkMode = onDarkMode,
                        uiPalette = uiPalette, onUiPalette = onUiPalette,
                        uiSkin = uiSkin, onUiSkin = onUiSkin,
                        rewardLevel = rewardLevel,
                        readingSeconds = db.readingTimeSeconds(),
                        dailySeconds = db.dailyReadingSeconds(30),
                        dictionaryEntries = dictionaryCount,
                        onDictionaryImport = { dictionaryPicker.launch(arrayOf("text/plain", "text/tab-separated-values", "application/octet-stream")) },
                        onImport = { picker.launch(IMPORT_MIME_TYPES) },
                        onBackupExport = { if (!backupBusy) backupWriter.launch("Librarium-backup.zip") },
                        onBackupImport = { if (!backupBusy) backupReader.launch(arrayOf(
                            "application/zip", "application/x-zip-compressed", "application/octet-stream"
                        )) },
                        backupBusy = backupBusy,
                        onWebDavUpload = { url, username, password, archivePassword ->
                            if (!backupBusy) scope.launch {
                                backupBusy = true
                                try {
                                    val count = webDavManager.upload(url, username, password, archivePassword)
                                    message = "Wysłano kopię WebDAV: " + count + " książek."
                                } catch (e: Exception) {
                                    message = "Błąd wysyłania WebDAV: " + (e.message ?: "nieznany")
                                } finally { backupBusy = false }
                            }
                        },
                        onWebDavRestore = { url, username, password, archivePassword ->
                            if (!backupBusy) scope.launch {
                                backupBusy = true
                                try {
                                    val status = webDavManager.restore(url, username, password, archivePassword)
                                    clubRefreshKey++
                                    refresh()
                                    message = "WebDAV: dodano " + status.booksAdded +
                                        " książek, przywrócono " + status.notesAdded + " notatek."
                                } catch (e: Exception) {
                                    message = "Błąd pobierania WebDAV: " + (e.message ?: "nieznany")
                                } finally { backupBusy = false }
                            }
                        },
                        autoSyncEnabled = autoSyncEnabled,
                        onAutoSyncEnable = { url, username, password, archivePassword ->
                            try {
                                WebDavAutoSync.enable(context, url, username, password, archivePassword)
                                autoSyncEnabled = true
                                message = "Włączono codzienną szyfrowaną kopię WebDAV (.lbr)."
                            } catch (e: Exception) {
                                message = "Nie można włączyć kopii: " + (e.message ?: "błąd")
                            }
                        },
                        onAutoSyncDisable = {
                            WebDavAutoSync.disable(context)
                            autoSyncEnabled = false
                            message = "Wyłączono automatyczne kopie WebDAV."
                        },
                        annaMemberKey = annaMemberKey,
                        onAnnaMemberKey = { updateAnnaMemberKey(it) },
                        zConnected = zSession != null,
                        onOpenZLibraryBrowser = {
                            val host = SafeSourceUrl.normalizeDomainOrNull(zDomain)
                                ?: zSession?.host
                                ?: CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS.first()
                            browserSheet = BrowserSheetRequest(
                                url = "https://$host/",
                                title = "Z-Library"
                            )
                        },
                        onDisconnectZLibrary = {
                            zSession = null
                            credentialsStore.clearZLibrarySession()
                            message = "Rozłączono zapisaną sesję Z-Library."
                        },
                        onThemeUnlocked = { refresh() },
                        yearlySeconds = db.yearlyReadingLogs(365),
                        booksFinishedThisYear = db.booksFinishedThisYear(),
                        flashcardCount = db.flashcardCount()
                    )
                }
                val sheetReq = browserSheet
                if (sheetReq != null) {
                    InAppCatalogSheet(
                        initialUrl = sheetReq.url,
                        title = sheetReq.title,
                        expectedTitle = sheetReq.expectedTitle,
                        onDismiss = { browserSheet = null },
                        onDownloadedFile = { file, suggestedTitle, _ ->
                            importer.importDownloaded(file, suggestedTitle, "")
                            refresh()
                        },
                        onZLibraryCookiesCaptured = { captured ->
                            zSession = captured
                            credentialsStore.saveZLibrarySession(captured)
                            if (zDomain.isBlank()) updateZDomain(captured.host)
                        }
                    )
                }
                val toRestore = restoreArchive
                if (toRestore != null) {
                    AlertDialog(
                        onDismissRequest = { restoreArchive = null },
                        title = { Text("Przywracanie biblioteki") },
                        text = { Text("Librarium sprawdzi integralność archiwum i połączy dane z obecną biblioteką. Istniejące książki nie zostaną usunięte. Wybierz wyłącznie zaufaną kopię ZIP.") },
                        confirmButton = {
                            TextButton(onClick = {
                                restoreArchive = null
                                scope.launch {
                                    backupBusy = true
                                    try {
                                        val result = backupManager.restore(toRestore)
                                        clubRefreshKey++
                                        refresh()
                                        message = "Przywrócono: dodano " + result.booksAdded +
                                            " książek, wykorzystano " + result.booksReused +
                                            " istniejących, zapisano " + result.notesAdded +
                                            " notatek i " + result.shelvesAdded + " półek."
                                    } catch (e: Exception) {
                                        message = "Nie udało się przywrócić kopii: " +
                                            (e.message ?: "błąd walidacji")
                                    } finally { backupBusy = false }
                                }
                            }, enabled = !backupBusy) { Text("Sprawdź i przywróć") }
                        },
                        dismissButton = {
                            TextButton(onClick = { restoreArchive = null }) { Text("Anuluj") }
                        }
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
    if (levelToCelebrate > 0) {
        ReadingLevelCelebration(
            level = levelToCelebrate,
            reducedMotion = context.getSharedPreferences("reader_settings",
                android.content.Context.MODE_PRIVATE).getBoolean("reduceMotion", false),
            onClose = { levelToCelebrate = 0 }
        )
    }
    }
}

@Composable
private fun PageHeading(eyebrow: String, title: String, detail: String) {
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    Column(Modifier.fillMaxWidth().padding(top = 15.dp, bottom = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isPixelStyled) {
                Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(4.dp))
                Box(Modifier.width(18.dp).height(3.dp).background(MaterialTheme.colorScheme.tertiary))
            } else {
                Box(Modifier.width(24.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary))
            }
            Spacer(Modifier.width(9.dp))
            Text(eyebrow.uppercase(), color = MaterialTheme.colorScheme.primary,
                fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(9.dp))
        Text(title, fontFamily = FontFamily.Serif, fontSize = 35.sp,
            lineHeight = 40.sp, color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(7.dp))
        Text(detail, fontSize = 13.sp, lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CompanionMiniBar(
    level: ReaderLevel,
    selectedPetLevel: Int,
    sparks: Int,
    todayMinutes: Int,
    goalMinutes: Int,
    bookCount: Int,
    reducedMotion: Boolean,
    equippedRelicsCount: Int = 0,
    equippedAura: PetAura = PetAura.NONE,
    onOpenCompanion: () -> Unit
) {
    val pet = ReadingRewards.petForLevel(selectedPetLevel)
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val rowContent: @Composable ColumnScope.() -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(48.dp)
                    .clip(RoundedCornerShape(if (isPixelStyled) 0.dp else 12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .65f))
                    .border(
                        if (isPixelStyled) 2.dp else 1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isPixelStyled) .55f else .28f),
                        RoundedCornerShape(if (isPixelStyled) 0.dp else 12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                CompanionPortrait(
                    pet = pet,
                    modifier = Modifier.size(38.dp),
                    animated = false,
                    reducedMotion = reducedMotion
                )
            }
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        pet.name,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        val rankTitle = ReadingRewards.unlockedMilestones(level.level)
                            .lastOrNull()?.second ?: "Nowicjusz"
                        Text(
                            "POZ. ${level.level} · $rankTitle",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 6.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            "✦ $sparks",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                if (isPixelStyled) {
                    PixelSegmentedProgress(
                        fraction = level.fraction,
                        modifier = Modifier.fillMaxWidth().height(12.dp),
                        segments = 14
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { level.fraction },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                val extras = buildString {
                    append("Dzisiaj $todayMinutes/$goalMinutes min · Książki: $bookCount")
                    if (equippedRelicsCount > 0) append(" · Relikty: $equippedRelicsCount")
                    if (equippedAura != PetAura.NONE) append(" · ${equippedAura.label}")
                }
                Text(
                    extras,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onOpenCompanion,
                shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Klub RPG", fontSize = 11.sp)
            }
        }
    }
    if (isPixelStyled) {
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = MaterialTheme.colorScheme.outline,
            onClick = onOpenCompanion,
            content = rowContent
        )
    } else {
        Surface(
            onClick = onOpenCompanion,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .75f)),
            shadowElevation = 2.dp
        ) {
            Column(content = rowContent)
        }
    }
}

@Composable
private fun PixelOakShelfLedge(
    modifier: Modifier = Modifier,
    showBrassPlate: Boolean = true
) {
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
        // Top rim highlight
        drawRect(Color(0xFFC88D56), Offset.Zero, Size(size.width, u))
        // Main oak plank body
        drawRect(Color(0xFF7D4E2D), Offset(0f, u), Size(size.width, (size.height - 2f * u).coerceAtLeast(u)))
        // Bottom shadow bevel
        drawRect(Color(0xFF472814), Offset(0f, size.height - u), Size(size.width, u))
        // Pixel wood-grain notches
        var gx = u * 4f
        var stepIdx = 0
        while (gx < size.width - u * 8f) {
            val grainW = (u * (3 + stepIdx % 3)).coerceAtMost(size.width - gx - u)
            val grainY = if (stepIdx % 2 == 0) u * 2f else size.height - u * 3f
            if (grainW > 0f) {
                drawRect(Color(0xFF5D371D), Offset(gx, grainY.coerceAtLeast(u)), Size(grainW, u))
            }
            gx += grainW + u * 6f
            stepIdx++
        }
        // Brass corner brackets & plate
        if (showBrassPlate && size.width >= u * 16f) {
            val plateW = (u * 8f).coerceAtMost(size.width * 0.22f)
            val plateX = (size.width - plateW) / 2f
            val plateY = (size.height - u * 3f).coerceAtLeast(u) / 2f
            drawRect(Color(0xFF4A2E14), Offset(plateX - u * 0.5f, plateY - u * 0.5f), Size(plateW + u, u * 3f + u))
            drawRect(Color(0xFFD6A449), Offset(plateX, plateY), Size(plateW, u * 3f))
            drawRect(Color(0xFFF6D98D), Offset(plateX, plateY), Size(plateW, u))
            // Left/right brass corner studs
            drawRect(Color(0xFFD6A449), Offset(u * 2f, u * 2f), Size(u * 1.5f, u * 1.5f))
            drawRect(Color(0xFFD6A449), Offset(size.width - u * 3.5f, u * 2f), Size(u * 1.5f, u * 1.5f))
        }
    }
}

@Composable
internal fun ContinueReadingCard(
    book: LocalBook,
    onClick: () -> Unit,
    wide: Boolean,
    readToday: Boolean = false,
    selectedPetLevel: Int = 1,
    reducedMotion: Boolean = false,
    readingProgress: Float? = null
) {
    val skin = LocalUiSkin.current
    val featureGradient = when (LocalUiPalette.current) {
        1 -> listOf(Color(0xFF3E304E), Color(0xFF69547B), Color(0xFF9378A0))
        2 -> listOf(Color(0xFF4C4037), Color(0xFF756150), Color(0xFF9D876F))
        3 -> listOf(Color(0xFF153F3B), Color(0xFF286B62), Color(0xFF6B9D8F))
        4 -> listOf(Color(0xFF64352E), Color(0xFFAA5E56), Color(0xFFD5927B))
        5 -> listOf(Color(0xFF232F59), Color(0xFF395687), Color(0xFF7D83BA))
        6 -> listOf(Color(0xFF61451F), Color(0xFF98702D), Color(0xFFCBA45F))
        7 -> listOf(Color(0xFF294A3A), Color(0xFF477563), Color(0xFF8DB8A5))
        8 -> listOf(Color(0xFF3E3062), Color(0xFF604F8D), Color(0xFF8C7AC0))
        9 -> listOf(Color(0xFF114B5A), Color(0xFF1B7287), Color(0xFF5BA8BA))
        10 -> listOf(Color(0xFF692F46), Color(0xFF9E506E), Color(0xFFD18AA5))
        11 -> listOf(Color(0xFF284333), Color(0xFF426750), Color(0xFF769D81))
        else -> listOf(Color(0xFF1C3252), Color(0xFF355481), Color(0xFF5475A8))
    }
    if (skin.isPixelStyled) {
        val estimatedProgress = readingProgress ?: when (book.format.lowercase()) {
            "pdf", "cbz" -> when {
                book.pdfPage > 0 -> ((book.pdfPage + 1) / 40f).coerceIn(0.10f, 0.94f)
                book.lastReadAt > 0L -> 0.08f
                else -> 0f
            }
            else -> when {
                book.chapter > 0 -> ((book.chapter + 1) / 16f).coerceIn(0.12f, 0.94f)
                book.lastReadAt > 0L || book.scrollY > 0 -> 0.08f
                else -> 0f
            }
        }
        val pet = ReadingRewards.petForLevel(selectedPetLevel)
        val deskBorder = if (skin == AppUiSkin.RETRO_EINK_DITHER) Color(0xFF25282E) else Color(0xFF8F6037)
        val deskTrim = if (skin == AppUiSkin.RETRO_EINK_DITHER) Color(0xFFEAEAE3) else Color(0xFFE6C27A)
        PixelPanelSurface(
            modifier = Modifier.fillMaxWidth(),
            skin = skin,
            containerColor = featureGradient.first(),
            borderColor = deskBorder,
            onClick = onClick
        ) {
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(featureGradient))
                ) {
                    PixelDitherBackdrop(
                        modifier = Modifier.matchParentSize(),
                        tint = Color.White.copy(alpha = 0.035f)
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (wide) 24.dp else 14.dp,
                                end = if (wide) 24.dp else 14.dp,
                                top = if (wide) 20.dp else 14.dp,
                                bottom = if (wide) 18.dp else 12.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(22.dp)
                                        .background(Color.Black.copy(alpha = 0.28f))
                                        .border(1.dp, deskTrim.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.CANDLE,
                                        tint = if (readToday) Color(0xFFF6E7C8) else Color(0xFF939FB4),
                                        secondaryTint = if (readToday) Color(0xFFFFA834) else Color(0xFF475061),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    "TERAZ CZYTASZ",
                                    color = Color(0xFFDCE7FA),
                                    letterSpacing = 1.0.sp,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (wide) {
                                    Text(
                                        if (readToday) "• ŚWIECA PŁONIE" else "• BIURKO SKRYBY",
                                        color = deskTrim,
                                        letterSpacing = 0.7.sp,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                book.title,
                                fontFamily = FontFamily.Serif,
                                fontSize = if (wide) 28.sp else 19.sp,
                                lineHeight = if (wide) 33.sp else 24.sp,
                                maxLines = if (wide) 2 else 3,
                                overflow = TextOverflow.Ellipsis,
                                color = Color.White
                            )
                            Text(
                                book.author.ifBlank { "Nieznany autor" },
                                fontSize = 12.sp,
                                color = Color(0xFFCCD9EC),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                when (book.format.lowercase()) {
                                    "pdf" -> "PDF  •  STRONA " + (book.pdfPage + 1)
                                    "cbz" -> "CBZ  •  STRONA " + (book.pdfPage + 1)
                                    else -> book.format.uppercase() + "  •  ROZDZIAŁ " + (book.chapter + 1)
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDDE7F7)
                            )
                            PixelSegmentedProgress(
                                fraction = estimatedProgress,
                                modifier = Modifier.fillMaxWidth().height(12.dp),
                                segments = if (wide) 16 else 12,
                                activeColor = deskTrim,
                                trackColor = Color.Black.copy(alpha = 0.35f),
                                borderColor = deskTrim.copy(alpha = 0.75f)
                            )
                            Box(
                                Modifier
                                    .background(Color.Black.copy(alpha = 0.30f))
                                    .border(1.5.dp, deskTrim)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Czytaj dalej",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        null,
                                        tint = deskTrim,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(if (wide) 18.dp else 10.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 6.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(if (wide) 44.dp else 36.dp)
                                    .background(Color.Black.copy(alpha = 0.28f))
                                    .border(1.5.dp, deskTrim.copy(alpha = 0.85f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CompanionPortrait(
                                    pet = pet,
                                    modifier = Modifier.size(if (wide) 36.dp else 30.dp),
                                    animated = false,
                                    reducedMotion = reducedMotion
                                )
                            }
                            Box(
                                Modifier
                                    .width(if (wide) 130.dp else 82.dp)
                                    .height(if (wide) 184.dp else 124.dp)
                                    .border(2.dp, deskTrim.copy(alpha = 0.8f)),
                                contentAlignment = Alignment.Center
                            ) {
                                LocalBookCover(book, Modifier.fillMaxSize())
                            }
                        }
                    }
                }
                PixelOakShelfLedge(showBrassPlate = true)
            }
        }
        return
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(if (wide) 246.dp else 211.dp),
        shape = RoundedCornerShape(22.dp), shadowElevation = 8.dp,
        color = LibraryNavy
    ) {
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(featureGradient))) {
            Box(Modifier.size(288.dp).align(Alignment.TopEnd)
                .offset(x = 48.dp, y = (-98).dp)
                .border(1.dp, Color.White.copy(alpha = .11f),
                    RoundedCornerShape(150.dp)))
            Box(Modifier.size(205.dp).align(Alignment.TopEnd)
                .offset(x = 5.dp, y = (-50).dp)
                .border(1.dp, Color.White.copy(alpha = .09f),
                    RoundedCornerShape(120.dp)))
            Row(
                Modifier.fillMaxSize().padding(
                    start = if (wide) 27.dp else 17.dp,
                    end = if (wide) 27.dp else 15.dp,
                    top = if (wide) 23.dp else 17.dp,
                    bottom = if (wide) 23.dp else 17.dp
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp))
                            .background(LibraryWarmAccent))
                        Spacer(Modifier.width(8.dp))
                        Text("TERAZ CZYTASZ", color = Color(0xFFDCE7FA),
                            letterSpacing = .9.sp, fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold)
                    }
                    Column {
                        Text(book.title, fontFamily = FontFamily.Serif,
                            fontSize = if (wide) 30.sp else 21.sp,
                            lineHeight = if (wide) 34.sp else 26.sp,
                            maxLines = 3, overflow = TextOverflow.Ellipsis,
                            color = Color.White)
                        Spacer(Modifier.height(7.dp))
                        Text(book.author.ifBlank { "Nieznany autor" },
                            fontSize = 12.sp, color = Color(0xFFCCD9EC),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(9.dp))
                        Text(
                            when (book.format.lowercase()) {
                                "pdf" -> "PDF  •  STRONA " + (book.pdfPage + 1)
                                "cbz" -> "CBZ  •  STRONA " + (book.pdfPage + 1)
                                else -> book.format.uppercase() + "  •  ROZDZIAŁ " + (book.chapter + 1)
                            },
                            fontSize = 10.sp, color = Color(0xFFDDE7F7)
                        )
                    }
                    Row(
                        Modifier.clip(RoundedCornerShape(11.dp))
                            .background(Color.White.copy(alpha = .15f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Czytaj dalej", color = Color.White,
                            fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Spacer(Modifier.width(9.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null,
                            tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.width(if (wide) 22.dp else 12.dp))
                Box(
                    Modifier.width(if (wide) 138.dp else 90.dp)
                        .height(if (wide) 194.dp else 139.dp)
                        .shadow(16.dp, RoundedCornerShape(5.dp))
                        .clip(RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    LocalBookCover(book, Modifier.fillMaxSize())
                }
            }
        }
    }
}

internal enum class ShelfDisplayMode(val id: String, val label: String) {
    BOOKSHELF_LEDGE("ledge", "Półki 16-bit"),
    PIXEL_SPINES("spines", "Grzbiety"),
    GRIMOIRE_LIST("list", "Lista");

    companion object {
        fun fromPrefs(prefs: SharedPreferences): ShelfDisplayMode {
            val saved = prefs.getString("shelfMode", null)
            if (!saved.isNullOrBlank()) {
                entries.firstOrNull { it.id.equals(saved, ignoreCase = true) }?.let { return it }
            }
            return if (prefs.getBoolean("grid", true)) BOOKSHELF_LEDGE else GRIMOIRE_LIST
        }
    }
}

private fun spineWidthDp(book: LocalBook): Int {
    val hash = book.title.hashCode() + book.format.hashCode() * 7 + if (book.series.isNotBlank()) 13 else 0
    return 38 + Math.floorMod(hash, 25)
}

@Composable
private fun VerticalSpineText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = color,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(
                Constraints(
                    minWidth = 0,
                    maxWidth = constraints.maxHeight,
                    minHeight = 0,
                    maxHeight = constraints.maxWidth
                )
            )
            layout(placeable.height, placeable.width) {
                placeable.placeWithLayer(
                    x = (placeable.height - placeable.width) / 2,
                    y = (placeable.width - placeable.height) / 2
                ) {
                    rotationZ = -90f
                }
            }
        }
    )
}

private val SPINE_COLOR_PAIRS = listOf(
    Color(0xFF233256) to Color(0xFFE7C77D),
    Color(0xFF1E4438) to Color(0xFFE4C57A),
    Color(0xFF3E294C) to Color(0xFFF0D59A),
    Color(0xFF5A272D) to Color(0xFFE9CFA0),
    Color(0xFF4C3623) to Color(0xFFECCE87),
    Color(0xFF243B4B) to Color(0xFFDCDFEA)
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PixelBookSpine(
    book: LocalBook,
    selected: Boolean,
    multiSelect: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onOptions: () -> Unit
) {
    val skin = LocalUiSkin.current
    val widthDp = spineWidthDp(book).dp
    val heightDp = (176 + Math.floorMod(book.id.hashCode(), 26)).dp
    val pair = if (skin == AppUiSkin.RETRO_EINK_DITHER) {
        Color(0xFF1F2227) to Color(0xFFF3F3EE)
    } else {
        SPINE_COLOR_PAIRS[Math.floorMod(book.title.hashCode(), SPINE_COLOR_PAIRS.size)]
    }
    val spineBg = pair.first
    val goldBand = pair.second
    val seriesTag = if (book.series.isNotBlank()) {
        if (book.seriesIndex > 0) "#${book.seriesIndex.toString().removeSuffix(".0")}" else "S"
    } else ""

    Column(
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
            .background(spineBg)
            .border(
                if (selected) 2.dp else 1.5.dp,
                if (selected) MaterialTheme.colorScheme.primary else Color(0xFF11131A)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onOptions
            )
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top options dot + optional multiSelect/favorite jewel + gold band
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(10.dp)
                        .background(if (multiSelect && selected) MaterialTheme.colorScheme.primary else goldBand.copy(alpha = 0.88f))
                        .clickable(onClick = onOptions)
                )
                if (isFavorite) {
                    Box(Modifier.size(6.dp).background(Color(0xFFFFB28B)))
                }
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(goldBand))
            if (seriesTag.isNotEmpty()) {
                Text(
                    seriesTag,
                    color = goldBand,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }

        // Rotated vertical spine title
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            VerticalSpineText(
                text = book.title.ifBlank { "Książka" },
                color = Color.White
            )
        }

        // Bottom gold band + format badge
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(goldBand))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(goldBand)
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    book.format.trim().ifEmpty { "TXT" }.uppercase().take(4),
                    color = spineBg,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BookmarkRibbonChip(
    label: String,
    accent: Color,
    contentColor: Color
) {
    Row(
        modifier = Modifier
            .padding(start = 10.dp)
            .background(accent)
            .border(1.dp, Color.Black.copy(alpha = 0.35f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(4.dp).background(contentColor))
        Text(
            label,
            color = contentColor,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

@Composable
internal fun LibraryScreen(
    books: List<LocalBook>, db: LibraryDb,
    todaySeconds: Long, dailyGoalMinutes: Int,
    recentDailySeconds: List<Long> = emptyList(),
    rewardLevel: ReaderLevel = ReadingRewards.progress(0L),
    selectedPetLevel: Int = 1,
    onChoosePet: (Int) -> Unit = {},
    showCompanion: Boolean = false,
    reducedMotion: Boolean = false,
    equippedRelicsCount: Int = 0,
    equippedAura: PetAura = PetAura.NONE,
    onOpen: (LocalBook) -> Unit, onImport: () -> Unit, remove: (LocalBook) -> Unit,
    onMetadataUpdated: () -> Unit,
    onOpenCompanion: () -> Unit = {}
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    var filter by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Wszystkie") }
    val libraryContext = androidx.compose.ui.platform.LocalContext.current
    val libraryPrefs = remember(libraryContext) {
        libraryContext.getSharedPreferences("library_view", android.content.Context.MODE_PRIVATE)
    }
    var sort by remember { mutableStateOf(
        libraryPrefs.getString("sort", "Ostatnio dodane").orEmpty()
            .takeIf { it in listOf("Ostatnio dodane", "Ostatnio czytane", "Tytuł A–Z", "Autor A–Z", "Seria i tom") }
            ?: "Ostatnio dodane"
    ) }
    var sortMenu by remember { mutableStateOf(false) }
    var multiSelect by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var bulkShelfMenu by remember { mutableStateOf(false) }
    fun selectBook(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }
    var shelfMode by remember { mutableStateOf(ShelfDisplayMode.fromPrefs(libraryPrefs)) }
    var menuFor by remember { mutableStateOf<LocalBook?>(null) }
    var editingBook by remember { mutableStateOf<LocalBook?>(null) }
    var confirmDelete by remember { mutableStateOf<LocalBook?>(null) }
    var showCollections by remember { mutableStateOf(false) }
    var showJournal by remember { mutableStateOf(false) }
    var collectionFilter by remember { mutableStateOf<Long?>(null) }
    var seriesFilter by remember { mutableStateOf<String?>(null) }
    val availableSeries = remember(books) {
        books.map { it.series.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    var collections by remember { mutableStateOf(db.collections()) }
    var memberships by remember { mutableStateOf(db.collectionMemberships()) }
    var tagsByBook by remember { mutableStateOf(db.bookTags()) }
    var readingStatuses by remember { mutableStateOf(db.readingStatuses()) }
    fun reloadOrganizer() {
        collections = db.collections()
        memberships = db.collectionMemberships()
        tagsByBook = db.bookTags()
        readingStatuses = db.readingStatuses()
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val shelfPrefs = remember(context) { context.getSharedPreferences("library_shelf", android.content.Context.MODE_PRIVATE) }
    var favoriteIds by remember { mutableStateOf(shelfPrefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet<String>()) }
    fun toggleFavorite(id: String) {
        favoriteIds = if (id in favoriteIds) favoriteIds - id else favoriteIds + id
        shelfPrefs.edit { putStringSet("favorites", favoriteIds) }
    }
    val recent = books.filter { it.lastReadAt > 0L }.maxByOrNull { it.lastReadAt } ?: books.firstOrNull()
    val minutes = (todaySeconds / 60L).toInt()
    val goal = dailyGoalMinutes.coerceAtLeast(1)
    val sparksBalance = remember(rewardLevel.totalMinutes, books.size) {
        ReadingGame.sparks(context)
    }
    val filtered = remember(books, filter, sort, category, favoriteIds, collectionFilter, seriesFilter, memberships, readingStatuses, tagsByBook) {
        val underlying = when (category) {
            "Ulubione", "Do przeczytania", "Czytam", "Przeczytane" -> "Wszystkie"
            else -> category
        }
        LibraryShelf.arrange(books, "", underlying, sort,
            title = { it.title }, author = { it.author }, format = { it.format },
            lastReadAt = { it.lastReadAt }, addedAt = { it.addedAt })
            .filter { book ->
                val hasCollection = collectionFilter == null ||
                    memberships.any { it.bookId == book.id && it.collectionId == collectionFilter }
                val hasSeries = seriesFilter == null ||
                    book.series.trim().equals(seriesFilter, ignoreCase = true)
                val hasStatus = when (category) {
                    "Ulubione" -> book.id in favoriteIds
                    "Do przeczytania" -> readingStatuses[book.id] == ReadingStatus.PLANNED
                    "Czytam" -> readingStatuses[book.id] == ReadingStatus.READING
                    "Przeczytane" -> readingStatuses[book.id] == ReadingStatus.FINISHED
                    else -> true
                }
                val text = filter.trim()
                val searchable = listOf(book.title, book.author, book.series) +
                    tagsByBook[book.id].orEmpty()
                val hasText = text.isEmpty() || searchable.any {
                    it.contains(text, ignoreCase = true)
                }
                hasCollection && hasSeries && hasStatus && hasText
            }.let { list ->
                if (sort == "Seria i tom") list.sortedWith(
                    compareBy<LocalBook> { it.series.ifBlank { "zzzzzz" }.lowercase() }
                        .thenBy { it.seriesIndex }.thenBy { it.title.lowercase() }
                ) else list
            }
    }
    fun shareNotes(bookId: String? = null, asJson: Boolean = false) {
        val list = if (bookId == null) db.allReaderNotes() else db.readerNotes(bookId)
        if (list.isEmpty()) return
        val body = if (asJson) ReadingNoteExport.json(list, books)
            else ReadingNoteExport.markdown(list, books)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (asJson) "application/json" else "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, if (asJson) "Librarium — notatki (JSON)"
                else "Librarium — notatki (Markdown)")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, "Eksportuj notatki"))
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val shelfInnerWidthDp = ((maxWidth.coerceAtMost(1390.dp).value) - (if (wide) 72f else 40f) - 24f).coerceAtLeast(180f)
        val spineRows = remember(filtered, shelfInnerWidthDp) {
            val rows = mutableListOf<List<LocalBook>>()
            var currentRow = mutableListOf<LocalBook>()
            var usedWidth = 0f
            for (book in filtered) {
                val w = spineWidthDp(book).toFloat()
                val added = if (currentRow.isEmpty()) w else w + 6f
                if (currentRow.isNotEmpty() && usedWidth + added > shelfInnerWidthDp) {
                    rows += currentRow
                    currentRow = mutableListOf(book)
                    usedWidth = w
                } else {
                    currentRow += book
                    usedWidth += added
                }
            }
            if (currentRow.isNotEmpty()) rows += currentRow
            rows
        }
        LazyVerticalGrid(
            modifier = Modifier.fillMaxSize().widthIn(max = 1390.dp),
            columns = if (shelfMode == ShelfDisplayMode.BOOKSHELF_LEDGE) GridCells.Adaptive(if (wide) 172.dp else 134.dp)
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
                            PageHeading("Księgozbiór", "Moja biblioteka.", "Wróć do lektury lub dodaj nową książkę.")
                        }
                        FilledTonalIconButton(
                            onClick = onImport,
                            shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 23.dp),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Icon(Icons.Rounded.Add, "Dodaj książkę")
                        }
                    }
                    if (recent != null) {
                        Spacer(Modifier.height(6.dp))
                        ContinueReadingCard(
                            book = recent,
                            onClick = { onOpen(recent) },
                            wide = wide,
                            readToday = todaySeconds > 0L,
                            selectedPetLevel = selectedPetLevel,
                            reducedMotion = reducedMotion,
                            readingProgress = if (readingStatuses[recent.id] == ReadingStatus.FINISHED) 1f else null
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    if (showCompanion) {
                        CompanionMiniBar(
                            level = rewardLevel,
                            selectedPetLevel = selectedPetLevel,
                            sparks = sparksBalance,
                            todayMinutes = minutes,
                            goalMinutes = goal,
                            bookCount = books.size,
                            reducedMotion = reducedMotion,
                            equippedRelicsCount = equippedRelicsCount,
                            equippedAura = equippedAura,
                            onOpenCompanion = onOpenCompanion
                        )
                        Spacer(Modifier.height(18.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Twoje książki", fontFamily = FontFamily.Serif, fontSize = 26.sp,
                            color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.weight(1f))
                        Text("Wyświetlane: " + filtered.size + " z " + books.size, fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = filter, onValueChange = { filter = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Szukaj po tytule, autorze, serii lub tagu") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = if (filter.isNotEmpty()) {{
                            IconButton(onClick = { filter = "" }) { Icon(Icons.Rounded.Close, "Wyczyść") }
                        }} else null,
                        singleLine = true,
                        shape = RoundedCornerShape(if (isPixelStyled) 0.dp else 13.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(
                            "Wszystkie", "Czytam", "Do przeczytania", "Przeczytane", "Ulubione",
                            "EPUB", "PDF", "FB2", "MOBI/AZW", "CBZ", "TXT/HTML"
                        ).forEach { option ->
                            FilterChip(selected = category == option,
                                onClick = { category = option }, label = { Text(option, fontSize = 11.sp) })
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        FilterChip(selected = collectionFilter == null,
                            onClick = { collectionFilter = null },
                            label = { Text("Wszystkie półki", fontSize = 11.sp) })
                        collections.forEach { shelf ->
                            FilterChip(selected = collectionFilter == shelf.id,
                                onClick = { collectionFilter = shelf.id },
                                label = { Text("${shelf.name} (${shelf.bookCount})", fontSize = 11.sp) })
                        }
                        availableSeries.forEach { seriesName ->
                            FilterChip(
                                selected = seriesFilter == seriesName,
                                onClick = { seriesFilter = if (seriesFilter == seriesName) null else seriesName },
                                label = { Text("Seria: $seriesName", fontSize = 11.sp) }
                            )
                        }
                        OutlinedButton(onClick = { showCollections = true }) {
                            Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Zarządzaj", fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { showJournal = true }) {
                            Icon(Icons.AutoMirrored.Rounded.StickyNote2, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Dziennik notatek", fontSize = 11.sp)
                        }
                    }
                    if (multiSelect) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(selectedIds.size.toString() + " zazn.", fontSize = 12.sp)
                            OutlinedButton(onClick = {
                                selectedIds = filtered.map { it.id }.toSet()
                            }) { Text("Zaznacz widoczne", fontSize = 11.sp) }
                            ReadingStatus.entries.forEach { status ->
                                OutlinedButton(
                                    enabled = selectedIds.isNotEmpty(),
                                    onClick = {
                                        selectedIds.forEach { id ->
                                            db.setReadingStatus(id, status)
                                            if (status == ReadingStatus.FINISHED) {
                                                ReadingGame.recordBookFinished(context, id)
                                            }
                                        }
                                        reloadOrganizer()
                                        onMetadataUpdated()
                                        selectedIds = emptySet()
                                        multiSelect = false
                                    }
                                ) { Text(status.label, fontSize = 11.sp) }
                            }
                            Box {
                                OutlinedButton(onClick = { bulkShelfMenu = true },
                                    enabled = selectedIds.isNotEmpty() && collections.isNotEmpty()) {
                                    Text("Dodaj do półki", fontSize = 11.sp)
                                }
                                DropdownMenu(
                                    expanded = bulkShelfMenu,
                                    onDismissRequest = { bulkShelfMenu = false }
                                ) {
                                    collections.forEach { shelf ->
                                        DropdownMenuItem(
                                            text = { Text(shelf.name) },
                                            onClick = {
                                                selectedIds.forEach { bookId ->
                                                    db.setBookInCollection(bookId, shelf.id, true)
                                                }
                                                bulkShelfMenu = false
                                                selectedIds = emptySet()
                                                multiSelect = false
                                                reloadOrganizer()
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedButton(onClick = {
                                favoriteIds = favoriteIds + selectedIds
                                shelfPrefs.edit { putStringSet("favorites", favoriteIds) }
                                selectedIds = emptySet()
                                multiSelect = false
                            }, enabled = selectedIds.isNotEmpty()) {
                                Text("Do ulubionych", fontSize = 11.sp)
                            }
                            TextButton(onClick = {
                                multiSelect = false
                                selectedIds = emptySet()
                            }) { Text("Anuluj") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            TextButton(onClick = { sortMenu = true }) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, null, Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(sort, fontSize = 11.sp)
                            }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                listOf("Ostatnio dodane", "Ostatnio czytane", "Tytuł A–Z", "Autor A–Z", "Seria i tom").forEach { option ->
                                    DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; libraryPrefs.edit { putString("sort", option) }; sortMenu = false })
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            multiSelect = !multiSelect
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Rounded.Checklist, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (multiSelect) "Anuluj wybór" else "Zaznacz", fontSize = 11.sp)
                        }
                        ShelfDisplayMode.entries.forEach { mode ->
                            val active = shelfMode == mode
                            val icon = when (mode) {
                                ShelfDisplayMode.BOOKSHELF_LEDGE -> Icons.Rounded.GridView
                                ShelfDisplayMode.PIXEL_SPINES -> Icons.Rounded.ViewColumn
                                ShelfDisplayMode.GRIMOIRE_LIST -> Icons.AutoMirrored.Rounded.ViewList
                            }
                            IconButton(onClick = {
                                shelfMode = mode
                                libraryPrefs.edit(commit = true) {
                                    putString("shelfMode", mode.id)
                                    putBoolean("grid", mode != ShelfDisplayMode.GRIMOIRE_LIST)
                                }
                            }) {
                                Icon(
                                    icon,
                                    mode.label,
                                    tint = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val emptyContent: @Composable ColumnScope.() -> Unit = {
                        Column(Modifier.fillMaxWidth().padding(35.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (isPixelStyled) {
                                PixelIcon16(PixelIconKind.LIBRARY, tint = MaterialTheme.colorScheme.secondary,
                                    secondaryTint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
                            } else {
                                Icon(Icons.Rounded.AutoStories, null, Modifier.size(53.dp), tint = MaterialTheme.colorScheme.secondary)
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(if (books.isEmpty()) "Twoja półka czeka na pierwszą książkę" else "Nie znaleziono książek",
                                fontFamily = FontFamily.Serif, fontSize = 20.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                            if (books.isEmpty()) Button(onClick = onImport) {
                                Text("Dodaj książkę (EPUB, PDF, FB2, MOBI, AZW3, CBZ, TXT)")
                            }
                            else Text("Zmień filtr lub wpisaną frazę", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (isPixelStyled) {
                        PixelPanelSurface(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = MaterialTheme.colorScheme.outline,
                            content = emptyContent
                        )
                    } else {
                        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                            Column(content = emptyContent)
                        }
                    }
                }
            } else if (shelfMode == ShelfDisplayMode.PIXEL_SPINES) {
                gridItems(spineRows, key = { row -> "spine-" + row.first().id }) { rowBooks ->
                    val shelfBody: @Composable ColumnScope.() -> Unit = {
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 0.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                rowBooks.forEach { book ->
                                    PixelBookSpine(
                                        book = book,
                                        selected = book.id in selectedIds,
                                        multiSelect = multiSelect,
                                        isFavorite = book.id in favoriteIds,
                                        onClick = {
                                            if (multiSelect) selectBook(book.id) else onOpen(book)
                                        },
                                        onOptions = { menuFor = book }
                                    )
                                }
                            }
                            PixelOakShelfLedge(showBrassPlate = true)
                        }
                    }
                    if (isPixelStyled) {
                        PixelPanelSurface(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            borderColor = MaterialTheme.colorScheme.outline,
                            content = shelfBody
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(content = shelfBody)
                        }
                    }
                }
            } else {
                gridItems(filtered, key = { it.id }) { book ->
                    if (shelfMode == ShelfDisplayMode.BOOKSHELF_LEDGE) {
                        val bookStatus = readingStatuses[book.id] ?: ReadingStatus.PLANNED
                        val isFav = book.id in favoriteIds
                        val ribbonLabel = when {
                            isFav -> "ULUBIONA"
                            bookStatus == ReadingStatus.READING -> "CZYTAM"
                            bookStatus == ReadingStatus.FINISHED -> "PRZECZYTANA"
                            else -> "W KOLEJCE"
                        }
                        val ribbonColor = when {
                            isFav -> Color(0xFFB3473C)
                            bookStatus == ReadingStatus.READING -> MaterialTheme.colorScheme.primary
                            bookStatus == ReadingStatus.FINISHED -> Color(0xFF2D6A4F)
                            else -> MaterialTheme.colorScheme.secondary
                        }
                        if (isPixelStyled) {
                            Column(Modifier.fillMaxWidth()) {
                                BookmarkRibbonChip(
                                    label = ribbonLabel,
                                    accent = ribbonColor,
                                    contentColor = Color.White
                                )
                                PixelPanelSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    borderColor = MaterialTheme.colorScheme.outline,
                                    onClick = {
                                        if (multiSelect) selectBook(book.id) else onOpen(book)
                                    }
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(9.dp)) {
                                        Box {
                                            LocalBookCover(book, Modifier.fillMaxWidth().aspectRatio(.71f))
                                            if (multiSelect) Checkbox(
                                                checked = book.id in selectedIds,
                                                onCheckedChange = { selectBook(book.id) },
                                                modifier = Modifier.align(Alignment.TopStart)
                                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = .90f))
                                            )
                                            IconButton(
                                                onClick = { menuFor = book },
                                                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(30.dp)
                                                    .background(LibraryNavy.copy(alpha = .85f))
                                                    .border(1.dp, Color.White.copy(alpha = .4f))
                                            ) { Icon(Icons.Rounded.MoreVert, "Opcje książki", tint = Color.White, modifier = Modifier.size(17.dp)) }
                                            IconButton(
                                                onClick = { toggleFavorite(book.id) },
                                                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(32.dp)
                                                    .background(LibraryNavy.copy(alpha = .85f))
                                                    .border(1.dp, Color.White.copy(alpha = .4f))
                                            ) {
                                                Icon(
                                                    if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                    if (isFav) "Usuń z ulubionych" else "Dodaj do ulubionych",
                                                    tint = if (isFav) Color(0xFFFFD1B0) else Color.White,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(9.dp))
                                        Text(book.title, color = MaterialTheme.colorScheme.onSurface,
                                            fontFamily = FontFamily.Serif, fontSize = if (wide) 16.sp else 14.sp,
                                            lineHeight = if (wide) 20.sp else 17.sp,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(book.author.ifBlank { "Nieznany autor" },
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (book.series.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            val seriesNum = if (book.seriesIndex > 0) " #${book.seriesIndex.toString().removeSuffix(".0")}" else ""
                                            Box(
                                                Modifier
                                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .85f))
                                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    "${book.series.trim()}$seriesNum",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(book.format.uppercase(), fontSize = 9.sp, letterSpacing = 1.4.sp,
                                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(7.dp))
                                            Text(bookStatus.label,
                                                fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1)
                                        }
                                    }
                                    PixelOakShelfLedge(showBrassPlate = true)
                                }
                            }
                        } else {
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f),
                                        RoundedCornerShape(17.dp))
                                    .clickable {
                                        if (multiSelect) selectBook(book.id) else onOpen(book)
                                    }
                                    .padding(10.dp)
                            ) {
                                Box {
                                    LocalBookCover(book, Modifier.fillMaxWidth().aspectRatio(.71f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .shadow(6.dp, RoundedCornerShape(8.dp)))
                                    if (multiSelect) Checkbox(
                                        checked = book.id in selectedIds,
                                        onCheckedChange = { selectBook(book.id) },
                                        modifier = Modifier.align(Alignment.TopStart)
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = .90f),
                                                RoundedCornerShape(8.dp))
                                    )
                                    IconButton(
                                        onClick = { menuFor = book },
                                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(32.dp)
                                            .background(LibraryNavy.copy(alpha = .83f), RoundedCornerShape(12.dp))
                                    ) { Icon(Icons.Rounded.MoreVert, "Opcje książki", tint = Color.White) }
                                    IconButton(
                                        onClick = { toggleFavorite(book.id) },
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(35.dp)
                                            .background(LibraryNavy.copy(alpha = .83f), RoundedCornerShape(12.dp))
                                    ) {
                                        Icon(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            if (isFav) "Usuń z ulubionych" else "Dodaj do ulubionych",
                                            tint = if (isFav) Color(0xFFFFD1B0) else Color.White)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(book.title, color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = FontFamily.Serif, fontSize = if (wide) 17.sp else 14.sp,
                                    lineHeight = if (wide) 21.sp else 18.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(book.author.ifBlank { "Nieznany autor" },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (book.series.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    val seriesNum = if (book.seriesIndex > 0) " #${book.seriesIndex.toString().removeSuffix(".0")}" else ""
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .7f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            "${book.series.trim()}$seriesNum",
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(book.format.uppercase(), fontSize = 9.sp, letterSpacing = 1.5.sp,
                                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(7.dp))
                                    Text(bookStatus.label,
                                        fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1)
                                }
                            }
                        }
                    } else {
                        val listRowContent: @Composable ColumnScope.() -> Unit = {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (multiSelect) Checkbox(
                                    checked = book.id in selectedIds,
                                    onCheckedChange = { selectBook(book.id) }
                                )
                                LocalBookCover(book, Modifier.width(61.dp).height(86.dp))
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(book.title, color = MaterialTheme.colorScheme.onSurface,
                                        fontFamily = FontFamily.Serif, fontSize = 17.sp, maxLines = 2)
                                    Text(book.author, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    if (book.series.isNotBlank()) {
                                        val seriesNum = if (book.seriesIndex > 0) " #${book.seriesIndex.toString().removeSuffix(".0")}" else ""
                                        Text(
                                            "Seria: ${book.series.trim()}$seriesNum",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(book.format.uppercase() + " · " +
                                        (readingStatuses[book.id] ?: ReadingStatus.PLANNED).label,
                                        color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                                }
                                IconButton(onClick = { toggleFavorite(book.id) }) {
                                    Icon(if (book.id in favoriteIds) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        if (book.id in favoriteIds) "Usuń z ulubionych" else "Dodaj do ulubionych",
                                        tint = MaterialTheme.colorScheme.secondary)
                                }
                                IconButton(onClick = { menuFor = book }) { Icon(Icons.Rounded.MoreVert, "Opcje") }
                            }
                        }
                        if (isPixelStyled) {
                            PixelPanelSurface(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = MaterialTheme.colorScheme.surface,
                                borderColor = MaterialTheme.colorScheme.outline,
                                onClick = {
                                    if (multiSelect) selectBook(book.id) else onOpen(book)
                                },
                                content = listRowContent
                            )
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(17.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (multiSelect) selectBook(book.id) else onOpen(book)
                                }
                            ) {
                                Column(content = listRowContent)
                            }
                        }
                    }
                }
            }
        }
    }
    val chosen = menuFor
    if (chosen != null) BookOrganizerDialog(
        book = chosen,
        status = readingStatuses[chosen.id] ?: ReadingStatus.PLANNED,
        collections = collections,
        membership = memberships.filter { it.bookId == chosen.id }.map { it.collectionId }.toSet(),
        notes = remember(chosen.id) { db.readerNotes(chosen.id) },
        tags = tagsByBook[chosen.id].orEmpty(),
        readingSeconds = remember(chosen.id) { db.bookReadingSeconds(chosen.id) },
        onStatusChange = {
            db.setReadingStatus(chosen.id, it)
            if (it == ReadingStatus.FINISHED) {
                ReadingGame.recordBookFinished(context, chosen.id)
            }
            reloadOrganizer()
            onMetadataUpdated()
        },
        onMembership = { collectionId, include ->
            db.setBookInCollection(chosen.id, collectionId, include); reloadOrganizer()
        },
        onOpen = { menuFor = null; onOpen(chosen) },
        onRemove = { menuFor = null; confirmDelete = chosen },
        onExport = { shareNotes(chosen.id) },
        onExportJson = { shareNotes(chosen.id, asJson = true) },
        onDismiss = { menuFor = null },
        onEditMetadata = { menuFor = null; editingBook = chosen }
    )
    val currentEdit = editingBook
    if (currentEdit != null) {
        var newTitle by remember(currentEdit.id) { mutableStateOf(currentEdit.title) }
        var newAuthor by remember(currentEdit.id) { mutableStateOf(currentEdit.author) }
        var newSeries by remember(currentEdit.id) { mutableStateOf(currentEdit.series) }
        var newSeriesIndex by remember(currentEdit.id) {
            mutableStateOf(if (currentEdit.seriesIndex <= 0) "" else currentEdit.seriesIndex.toString().removeSuffix(".0"))
        }
        var newTags by remember(currentEdit.id) {
            mutableStateOf(tagsByBook[currentEdit.id].orEmpty().joinToString(", "))
        }
        var saveError by remember(currentEdit.id) { mutableStateOf(false) }
        val valid = newTitle.trim().isNotEmpty() &&
            newTitle.trim().length <= 200 && newAuthor.trim().length <= 200 &&
            newSeries.trim().length <= 200 && newTags.length <= 1000 &&
            (newSeriesIndex.isBlank() || newSeriesIndex.toDoubleOrNull()?.let {
                it.isFinite() && it >= 0.0 && it <= 99999.0
            } == true)
        AlertDialog(
            onDismissRequest = { editingBook = null },
            title = { Text("Edytuj informacje o książce", fontFamily = FontFamily.Serif) },
            text = {
                Column(
                    Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Zmiany dotyczą tylko biblioteki Librarium. Oryginalny plik książki pozostaje bez zmian.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = newTitle, onValueChange = { newTitle = it.take(240); saveError = false },
                        label = { Text("Tytuł") }, singleLine = true, isError = !valid && newTitle.isBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newAuthor, onValueChange = { newAuthor = it.take(240); saveError = false },
                        label = { Text("Autor") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newSeries, onValueChange = { newSeries = it.take(220) },
                        label = { Text("Seria (opcjonalnie)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newSeriesIndex, onValueChange = { newSeriesIndex = it.take(12) },
                        label = { Text("Numer tomu (opcjonalnie)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newTags, onValueChange = { newTags = it.take(1000) },
                        label = { Text("Tagi oddzielone przecinkami") },
                        modifier = Modifier.fillMaxWidth(), maxLines = 3
                    )
                    if (saveError) Text("Nie udało się zapisać danych.",
                        color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = {
                    val extras = db.updateBookExtras(
                        currentEdit.id, newSeries,
                        newSeriesIndex.toDoubleOrNull() ?: 0.0,
                        newTags.split(",")
                    )
                    if (extras && db.updateBookMetadata(currentEdit.id, newTitle, newAuthor)) {
                        editingBook = null
                        reloadOrganizer()
                        onMetadataUpdated()
                    } else saveError = true
                }) { Text("Zapisz") }
            },
            dismissButton = {
                TextButton(onClick = { editingBook = null }) { Text("Anuluj") }
            }
        )
    }
    if (showCollections) CollectionManagementDialog(
        collections = collections,
        onCreate = { name ->
            val success = runCatching { db.createCollection(name) }.isSuccess
            if (success) reloadOrganizer()
            success
        },
        onRename = { id, name ->
            val success = runCatching { db.renameCollection(id, name) }.isSuccess
            if (success) reloadOrganizer()
            success
        },
        onDelete = { id ->
            db.deleteCollection(id)
            if (collectionFilter == id) collectionFilter = null
            reloadOrganizer()
        },
        onDismiss = { showCollections = false }
    )
    if (showJournal) NotesJournalDialog(
        notes = remember(showJournal) { db.allReaderNotes() },
        books = books, onExport = { shareNotes() },
        onExportJson = { shareNotes(asJson = true) },
        onDismiss = { showJournal = false }
    )
    val deleting = confirmDelete
    if (deleting != null) AlertDialog(
        onDismissRequest = { confirmDelete = null },
        title = { Text("Usunąć książkę i plik?") },
        text = { Text("Książka „${deleting.title}” wraz z lokalnym plikiem zostanie trwale usunięta.") },
        confirmButton = { TextButton(onClick = {
            if (deleting.id in favoriteIds) toggleFavorite(deleting.id)
            remove(deleting); reloadOrganizer(); confirmDelete = null
        }) {
            Text("Usuń", color = MaterialTheme.colorScheme.error)
        } },
        dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Anuluj") } }
    )
}

/** Smooth, asynchronous, offline covers with Coil's image memory cache. */
@Composable
internal fun LocalBookCover(book: LocalBook, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val lastModified = remember(book.filePath) { java.io.File(book.filePath).lastModified() }
    val cachedCover by produceState<java.io.File?>(
        initialValue = null, book.filePath, book.format, lastModified
    ) {
        value = pl.librarium.data.LocalCoverThumbnails.get(context, book)
    }
    Box(modifier.clip(RoundedCornerShape(if (isPixelStyled) 0.dp else 8.dp))) {
        // A typeset fallback always exists while the first-page thumbnail loads.
        BookCover(
            title = book.title,
            format = book.format,
            modifier = Modifier.fillMaxSize(),
            isSeries = book.series.isNotBlank()
        )
        val cover = cachedCover
        if (cover != null) {
            coil3.compose.AsyncImage(
                model = coil3.request.ImageRequest.Builder(context)
                    .data(cover)
                    .crossfade(200)
                    .build(),
                contentDescription = "Okładka: " + book.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun BookCover(
    title: String,
    format: String,
    modifier: Modifier = Modifier,
    isSeries: Boolean = false
) {
    if (LocalUiSkin.current.isPixelStyled) {
        ProceduralPixelBookCover(
            title = title,
            format = format,
            modifier = modifier,
            isSeries = isSeries
        )
        return
    }
    val jackets = listOf(
        Color(0xFF273C60) to Color(0xFFB9C9EE),
        Color(0xFF6A536A) to Color(0xFFE5C8D9),
        Color(0xFF386275) to Color(0xFFB5DEEB),
        Color(0xFF795C4E) to Color(0xFFE8CEAA),
        Color(0xFF4D556E) to Color(0xFFC7CEEB),
        Color(0xFF5D6871) to Color(0xFFCFDDE5),
        Color(0xFF554C77) to Color(0xFFC8BDE8)
    )
    val index = ((title.hashCode().toLong() and 0x7FFFFFFFL) % jackets.size).toInt()
    val (ink, highlight) = jackets[index]
    Box(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(ink, ink.copy(alpha = .85f))))
    ) {
        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(5.dp)
            .background(highlight.copy(alpha = .68f)))
        Box(Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = (-40).dp)
            .size(132.dp).border(1.dp, highlight.copy(alpha = .26f),
                RoundedCornerShape(68.dp)))
        Column(
            Modifier.fillMaxSize().padding(
                start = 13.dp, end = 18.dp, top = 14.dp, bottom = 12.dp
            ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoStories, null, Modifier.size(14.dp), tint = highlight)
                Spacer(Modifier.width(6.dp))
                Text("Librarium", fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold, color = highlight,
                    modifier = Modifier.weight(1f), maxLines = 1)
            }
            Column {
                Text(title, color = Color.White, fontFamily = FontFamily.Serif,
                    fontSize = 17.sp, lineHeight = 21.sp,
                    maxLines = 5, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(9.dp))
                Box(Modifier.width(30.dp).height(2.dp)
                    .background(highlight))
            }
            Text(format.uppercase() + "   •   BIBLIOTEKA",
                color = highlight, fontSize = 8.sp,
                letterSpacing = .6.sp, maxLines = 1)
        }
    }
}

@Composable
private fun CatalogBookDetailsDialog(
    book: CatalogBook,
    mirrorHealth: MirrorHealth?,
    busy: Boolean,
    canDownload: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onOpenWebView: (String) -> Unit
) {
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val latencyText = when {
        mirrorHealth == null -> "Nie zmierzono"
        mirrorHealth.reachable -> "${mirrorHealth.latencyMs} ms (online)"
        else -> "Niedostępne"
    }
    val webTarget = book.detailsUrl ?: book.downloadUrl
    if (isPixelStyled) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 560.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PixelIcon16(PixelIconKind.BOOK, tint = MaterialTheme.colorScheme.primary,
                            secondaryTint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
                        Text(
                            book.title,
                            fontFamily = FontFamily.Serif,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Column(
                        Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            book.author.ifBlank { "Nieznany autor" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HorizontalDivider()
                        Text("Źródło: ${book.provider}", fontSize = 12.sp)
                        Text("Format: ${book.format.uppercase()} · Język: ${book.language.ifBlank { "—" }}", fontSize = 12.sp)
                        Text("Rozmiar: ${book.fileSize.ifBlank { "—" }}", fontSize = 12.sp)
                        Text(
                            "Opóźnienie lustra: $latencyText",
                            fontSize = 12.sp,
                            color = if (mirrorHealth?.reachable == true) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        Text(
                            book.description.ifBlank { "Brak dodatkowego opisu dla tego wydania." },
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!webTarget.isNullOrBlank() && webTarget.startsWith("https://", ignoreCase = true)) {
                            OutlinedButton(onClick = {
                                onDismiss()
                                onOpenWebView(webTarget)
                            }) {
                                Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WebView")
                            }
                        }
                        TextButton(onClick = onDismiss) { Text("Zamknij") }
                        Button(
                            onClick = {
                                onDismiss()
                                onDownload()
                            },
                            enabled = !busy && canDownload
                        ) {
                            Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pobierz")
                        }
                    }
                }
            }
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                book.title,
                fontFamily = FontFamily.Serif,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    book.author.ifBlank { "Nieznany autor" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                HorizontalDivider()
                Text("Źródło: ${book.provider}", fontSize = 12.sp)
                Text("Format: ${book.format.uppercase()} · Język: ${book.language.ifBlank { "—" }}", fontSize = 12.sp)
                Text("Rozmiar: ${book.fileSize.ifBlank { "—" }}", fontSize = 12.sp)
                Text("Opóźnienie lustra: $latencyText", fontSize = 12.sp,
                    color = if (mirrorHealth?.reachable == true) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                Text(
                    book.description.ifBlank { "Brak dodatkowego opisu dla tego wydania." },
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onDownload()
                },
                enabled = !busy && canDownload
            ) {
                Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pobierz")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!webTarget.isNullOrBlank() && webTarget.startsWith("https://", ignoreCase = true)) {
                    OutlinedButton(onClick = {
                        onDismiss()
                        onOpenWebView(webTarget)
                    }) {
                        Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WebView")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Zamknij") }
            }
        }
    )
}

@Composable
private fun DiscoverScreen(
    remote: RemoteCatalog,
    credentialsStore: CatalogCredentialsStore,
    zDomain: String,
    onZDomainUpdated: (String) -> Unit,
    opdsTemplate: String,
    annaDomain: String,
    onAnnaDomainUpdated: (String) -> Unit,
    annaMemberKey: String,
    onAnnaMemberKey: (String) -> Unit,
    zSession: ZLibrarySession?,
    onZSessionChanged: (ZLibrarySession?) -> Unit,
    download: (CatalogBook) -> Unit,
    authenticatedImport: suspend (CatalogBook, Map<String, String>) -> Unit,
    onOpenBrowserSheet: (String, String, String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val opds = remember { OpdsCatalog() }
    val shadow = remember { ShadowCatalogClient() }
    val annaClient = remember { AnnaArchiveClient() }
    val sources = listOf(
        "Wszystkie", "Gutenberg", "Wolne Lektury", "Open Library",
        "OPDS", "Z-Library", "Anna’s Archive"
    )
    fun openExternalBrowser(target: String) {
        try {
            SafeSourceUrl.https(target)
            context.startActivity(Intent(Intent.ACTION_VIEW, target.toUri()))
        } catch (_: Exception) { /* Invalid or unconfigured provider URL. */ }
    }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableIntStateOf(0) }
    var languageFilter by remember { mutableStateOf(CatalogLanguageFilter.ALL) }
    var formatFilter by remember { mutableStateOf(CatalogFormatFilter.ALL) }
    var opdsUser by remember { mutableStateOf("") }
    var opdsPassword by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<CatalogBook>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var accountBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var zMirrorHealth by remember { mutableStateOf<List<MirrorHealth>>(emptyList()) }
    var annaMirrorHealth by remember { mutableStateOf<List<MirrorHealth>>(emptyList()) }
    var probingMirrors by remember { mutableStateOf(false) }
    var selectedDetailBook by remember { mutableStateOf<CatalogBook?>(null) }
    fun effectiveZHost(): String =
        zDomain.ifBlank { CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS.first() }
    fun effectiveAnnaHost(): String =
        annaDomain.ifBlank { CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS.first() }
    fun startBookDownload(b: CatalogBook) {
        when (b.provider) {
            "Anna’s Archive" -> scope.launch {
                accountBusy = true; error = ""
                status = "Szukam bezpośredniego linku w Anna’s Archive…"
                try {
                    when (val res = annaClient.resolveDownload(
                        domain = effectiveAnnaHost(),
                        md5 = b.id,
                        memberKey = annaMemberKey
                    )) {
                        is AnnaDownloadResolution.DirectUrl -> {
                            if (res.resolvedDomain.isNotBlank()) {
                                onAnnaDomainUpdated(res.resolvedDomain)
                            }
                            status = "Pobieram z: ${res.sourceLabel}…"
                            authenticatedImport(
                                b.copy(downloadUrl = res.url),
                                emptyMap()
                            )
                            status = "Zaimportowano do biblioteki."
                        }
                        is AnnaDownloadResolution.RequiresBrowser -> {
                            status = res.reason
                            onOpenBrowserSheet(res.detailsUrl, "Anna’s Archive", b.title)
                        }
                    }
                } catch (e: Exception) {
                    val fallbackUrl = b.detailsUrl
                        ?: "https://${effectiveAnnaHost()}/md5/${b.id}"
                    status = e.message ?: "Otwieram stronę pobierania w aplikacji…"
                    onOpenBrowserSheet(fallbackUrl, "Anna’s Archive", b.title)
                } finally { accountBusy = false }
            }
            "Z-Library" -> {
                val active = zSession
                if (active == null) {
                    val target = b.detailsUrl ?: "https://${effectiveZHost()}"
                    onOpenBrowserSheet(target, "Z-Library", b.title)
                } else {
                    scope.launch {
                        accountBusy = true; error = ""
                        status = "Pobieram plik Z-Library…"
                        try {
                            val link = shadow.resolveZLibraryFile(
                                active.host.ifBlank { effectiveZHost() },
                                b.id,
                                active
                            )
                            authenticatedImport(
                                b.copy(downloadUrl = link),
                                shadow.sessionHeaders(active)
                            )
                            status = "Zaimportowano książkę do biblioteki."
                        } catch (e: Exception) {
                            val target = b.detailsUrl ?: "https://${effectiveZHost()}"
                            status = e.message ?: "Otwieram Z-Library w aplikacji…"
                            onOpenBrowserSheet(target, "Z-Library", b.title)
                        } finally { accountBusy = false }
                    }
                }
            }
            else -> download(b)
        }
    }
    fun search() {
        if (query.isBlank()) return
        searching = true; error = ""; results = emptyList(); status = ""
        scope.launch {
            try {
                val annaFmt = when (formatFilter) {
                    CatalogFormatFilter.EPUB -> "epub"
                    CatalogFormatFilter.PDF -> "pdf"
                    CatalogFormatFilter.MOBI_AZW3 -> "mobi"
                    CatalogFormatFilter.CBZ -> "cbz"
                    CatalogFormatFilter.ALL -> null
                }
                results = when (selected) {
                    0 -> pl.librarium.network.UnifiedBookSearch.search(
                        query = query,
                        remote = remote,
                        opdsTemplate = opdsTemplate,
                        annaDomain = annaDomain,
                        zDomain = zDomain,
                        zSession = zSession,
                        annaClient = annaClient,
                        shadowClient = shadow
                    )
                    1 -> remote.searchGutenberg(query)
                    2 -> remote.searchWolneLektury(query)
                    3 -> remote.searchOpenLibrary(query)
                    4 -> opds.search(opdsTemplate, query, opdsUser, opdsPassword)
                    5 -> shadow.search(effectiveZHost(), query, zSession)
                    6 -> annaClient.search(
                        query = query,
                        preferredDomain = effectiveAnnaHost(),
                        formatFilter = annaFmt
                    )
                    else -> emptyList()
                }
            } catch (e: Exception) {
                error = e.message ?: "Nie udało się pobrać wyników"
            } finally {
                searching = false
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 22.dp)) {
            PageHeading(
                "Katalogi online",
                "Odkryj coś nowego.",
                "Wyszukuj w otwartych bibliotekach, OPDS, Z-Library i Anna’s Archive."
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sources.forEachIndexed { index, label ->
                FilterChip(
                    selected = selected == index,
                    onClick = { selected = index; results = emptyList(); error = ""; status = "" },
                    label = { Text(label, fontSize = 11.sp) }
                )
            }
        }
        if (isPixelStyled) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(6.dp),
                    placeholder = { Text("Tytuł, autor lub ISBN...") },
                    singleLine = true, shape = RoundedCornerShape(0.dp),
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        IconButton(onClick = { search() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Szukaj")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() })
                )
            }
        } else {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
                placeholder = { Text("Tytuł, autor lub ISBN...") },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    IconButton(onClick = { search() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Szukaj")
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() })
            )
        }
        if (selected == 4 && opdsTemplate.isBlank()) {
            Text(
                "Podaj szablon wyszukiwania OPDS w Ustawieniach z parametrem {searchTerms}.",
                color = Brass, modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp), fontSize = 12.sp
            )
        }
        if (selected == 4 && opdsTemplate.isNotBlank()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp)) {
                Text(
                    "Calibre-Web / prywatny katalog OPDS — opcjonalne logowanie HTTP Basic przez HTTPS.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = opdsUser, onValueChange = { opdsUser = it.take(200) },
                    label = { Text("Login OPDS (opcjonalny)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = opdsPassword, onValueChange = { opdsPassword = it },
                    label = { Text("Hasło OPDS") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
        }
        if (selected == 5) {
            val zHost = effectiveZHost()
            val zContent: @Composable ColumnScope.() -> Unit = {
                Column(Modifier.fillMaxWidth().padding(if (isPixelStyled) 14.dp else 0.dp)) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS.forEach { host ->
                            FilterChip(
                                selected = zHost.equals(host, ignoreCase = true),
                                onClick = { onZDomainUpdated(host); status = "Wybrano lustro: $host" },
                                label = { Text(host, fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            onOpenBrowserSheet("https://$zHost", "Z-Library", query.ifBlank { "Z-Library" })
                        }) {
                            Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Loguj w przeglądarce", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            enabled = !accountBusy && !probingMirrors,
                            onClick = {
                                scope.launch {
                                    probingMirrors = true; error = ""; status = "Sprawdzam opóźnienie luster Z-Library…"
                                    try {
                                        val candidates = (listOf(zHost) + CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS).distinct()
                                        val checked = shadow.checkMirrorsHealth(candidates)
                                        zMirrorHealth = checked
                                        val fastest = checked.firstOrNull { it.reachable }
                                        if (fastest != null) {
                                            val cleanHost = fastest.mirrorUrl.removePrefix("https://")
                                            onZDomainUpdated(cleanHost)
                                            status = "Najszybsze lustro Z-Library: $cleanHost (${fastest.latencyMs} ms)"
                                        } else {
                                            error = "Żadne znane lustro Z-Library nie odpowiedziało."
                                        }
                                    } catch (e: Exception) {
                                        error = e.message ?: "Błąd sprawdzania luster"
                                    } finally { probingMirrors = false }
                                }
                            }
                        ) { Text(if (probingMirrors) "Sprawdzam…" else "Sprawdź lustra", fontSize = 12.sp) }
                    }
                    if (zMirrorHealth.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            zMirrorHealth.forEach { mh ->
                                val host = mh.mirrorUrl.removePrefix("https://")
                                AssistChip(
                                    onClick = { if (mh.reachable) onZDomainUpdated(host) },
                                    label = {
                                        Text(
                                            if (mh.reachable) "● $host · ${mh.latencyMs} ms" else "○ $host · offline",
                                            fontSize = 10.sp,
                                            color = if (mh.reachable) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.error
                                        )
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    ZLibraryAccountPanel(
                        connected = zSession != null,
                        busy = accountBusy,
                        onDiagnostics = {
                            scope.launch {
                                accountBusy = true; status = ""; error = ""
                                try { status = shadow.diagnostics(zHost) }
                                catch (e: Exception) { error = e.message ?: "Test EAPI nie powiódł się" }
                                finally { accountBusy = false }
                            }
                        },
                        onLogin = { email, password ->
                            scope.launch {
                                accountBusy = true; error = ""; status = ""
                                try {
                                    val candidate = shadow.login(zHost, email, password)
                                    shadow.verifySession(zHost, candidate)
                                    onZSessionChanged(candidate)
                                    status = "Sesja Z-Library zapisana i zweryfikowana."
                                } catch (e: Exception) {
                                    error = "Logowanie EAPI: " + (e.message ?: "brak dostępu") +
                                        ". Możesz użyć przycisku \"Loguj w przeglądarce\" powyżej."
                                } finally { accountBusy = false }
                            }
                        },
                        onTokenSession = { id, key ->
                            scope.launch {
                                accountBusy = true; error = ""; status = ""
                                try {
                                    val candidate = shadow.session(zHost, id, key)
                                    shadow.verifySession(zHost, candidate)
                                    onZSessionChanged(candidate)
                                    status = "Sesja tokenowa zapisana i zweryfikowana."
                                } catch (e: Exception) {
                                    onZSessionChanged(null)
                                    error = e.message ?: "Sesja została odrzucona"
                                } finally { accountBusy = false }
                            }
                        },
                        onDisconnect = {
                            onZSessionChanged(null)
                            status = "Sesja Z-Library zamknięta."
                        }
                    )
                }
            }
            if (isPixelStyled) {
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline,
                    content = zContent
                )
            } else {
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp), content = zContent)
            }
        }
        if (selected == 6) {
            val aHost = effectiveAnnaHost()
            val annaContent: @Composable ColumnScope.() -> Unit = {
                Column(Modifier.fillMaxWidth().padding(if (isPixelStyled) 14.dp else 0.dp)) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS.forEach { host ->
                            FilterChip(
                                selected = aHost.equals(host, ignoreCase = true),
                                onClick = { onAnnaDomainUpdated(host); status = "Wybrano lustro: $host" },
                                label = { Text(host, fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = annaMemberKey,
                            onValueChange = { onAnnaMemberKey(it) },
                            label = { Text("Klucz członkowski Anna’s Archive (opcjonalny)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = {
                            val searchUrl = if (query.isBlank()) "https://$aHost"
                            else "https://$aHost/search?q=" + java.net.URLEncoder.encode(query.trim(), "UTF-8")
                            onOpenBrowserSheet(searchUrl, "Anna’s Archive", query.ifBlank { "Anna’s Archive" })
                        }) {
                            Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Przeglądarka", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            enabled = !probingMirrors && !accountBusy,
                            onClick = {
                                scope.launch {
                                    probingMirrors = true; error = ""
                                    status = "Sprawdzam status i opóźnienie luster Anna’s Archive…"
                                    try {
                                        val candidates = (listOf(aHost) + CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS).distinct()
                                        val checked = annaClient.checkMirrorsHealth(candidates)
                                        annaMirrorHealth = checked
                                        val fastest = checked.firstOrNull { it.reachable }
                                        if (fastest != null) {
                                            val cleanHost = fastest.mirrorUrl.removePrefix("https://")
                                            onAnnaDomainUpdated(cleanHost)
                                            status = "Najszybsze lustro: $cleanHost (${fastest.latencyMs} ms)"
                                        } else {
                                            error = "Żadne lustro Anna’s Archive nie odpowiedziało."
                                        }
                                    } catch (e: Exception) {
                                        error = e.message ?: "Błąd sprawdzania luster"
                                    } finally { probingMirrors = false }
                                }
                            }
                        ) { Text(if (probingMirrors) "Sprawdzam…" else "Sprawdź lustra", fontSize = 11.sp) }
                        annaMirrorHealth.forEach { mh ->
                            val host = mh.mirrorUrl.removePrefix("https://")
                            AssistChip(
                                onClick = { if (mh.reachable) onAnnaDomainUpdated(host) },
                                label = {
                                    Text(
                                        if (mh.reachable) "● $host · ${mh.latencyMs} ms" else "○ $host · offline",
                                        fontSize = 10.sp,
                                        color = if (mh.reachable) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.error
                                    )
                                }
                            )
                        }
                    }
                }
            }
            if (isPixelStyled) {
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline,
                    content = annaContent
                )
            } else {
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp), content = annaContent)
            }
        }
        if (status.isNotBlank()) Text(
            status, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp), fontSize = 12.sp
        )
        if (accountBusy || searching || probingMirrors) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(
            error, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp), fontSize = 12.sp
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Język:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CatalogLanguageFilter.entries.forEach { choice ->
                val chipLabel = if (choice == CatalogLanguageFilter.EN) "English" else choice.label
                FilterChip(
                    selected = languageFilter == choice,
                    onClick = { languageFilter = choice },
                    label = { Text(chipLabel, fontSize = 11.sp) }
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Format:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CatalogFormatFilter.entries.forEach { choice ->
                FilterChip(
                    selected = formatFilter == choice,
                    onClick = { formatFilter = choice },
                    label = { Text(choice.label, fontSize = 11.sp) }
                )
            }
        }
        if (!searching && results.isEmpty() && error.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(top = 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.TravelExplore, null, Modifier.size(58.dp), tint = Brass)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Wpisz tytuł lub autora i wybierz źródło wyszukiwania.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
        }
        val visibleResults = remember(results, languageFilter, formatFilter) {
            UnifiedBookSearch.filterResults(results, languageFilter, formatFilter)
        }
        if (results.isNotEmpty()) Text(
            "Znaleziono " + visibleResults.size + " wydań",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 5.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(if (isPixelStyled) 10.dp else 0.dp)
        ) {
            items(visibleResults, key = { "${it.provider}-${it.id}-${it.format}" }) { b ->
                val canDownload = b.format.lowercase() in MultiFormatConverter.ALL_IMPORT_FORMATS &&
                    (b.downloadUrl != null || b.provider == "Z-Library" || b.provider == "Anna’s Archive")
                val rowBody: @Composable ColumnScope.() -> Unit = {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isPixelStyled) 12.dp else 0.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BookCover(b.title, b.format, Modifier.width(72.dp).height(100.dp))
                        Spacer(Modifier.width(15.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                b.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                                maxLines = 3, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                b.author, fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                buildString {
                                    append("${b.provider} · ${b.format.uppercase()} · ${b.language}")
                                    if (b.fileSize.isNotBlank()) append(" · ${b.fileSize}")
                                },
                                color = Brass, fontSize = 10.sp
                            )
                            Spacer(Modifier.height(7.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Button(
                                    onClick = { startBookDownload(b) },
                                    enabled = !accountBusy && canDownload,
                                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, null, Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        when {
                                            !canDownload -> "Niedostępne"
                                            b.provider == "Z-Library" && zSession != null -> "Pobierz"
                                            b.provider == "Z-Library" -> "Pobierz / Zaloguj"
                                            else -> "Pobierz"
                                        },
                                        fontSize = 12.sp
                                    )
                                }
                                OutlinedButton(
                                    onClick = { selectedDetailBook = b },
                                    modifier = Modifier.height(34.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                ) {
                                    Text("Szczegóły", fontSize = 11.sp)
                                }
                            }
                            if (b.description.isNotEmpty()) Text(
                                b.description,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                }
                if (isPixelStyled) {
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.outline,
                        onClick = { selectedDetailBook = b },
                        content = rowBody
                    )
                } else {
                    Column(Modifier.fillMaxWidth().clickable { selectedDetailBook = b }, content = rowBody)
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
                }
            }
        }
    }
    val detailBook = selectedDetailBook
    if (detailBook != null) {
        val canDownloadDetail = detailBook.format.lowercase() in MultiFormatConverter.ALL_IMPORT_FORMATS &&
            (detailBook.downloadUrl != null || detailBook.provider == "Z-Library" || detailBook.provider == "Anna’s Archive")
        val mirrorHealth = when (detailBook.provider) {
            "Anna’s Archive" -> annaMirrorHealth.firstOrNull {
                it.mirrorUrl.removePrefix("https://").equals(effectiveAnnaHost(), ignoreCase = true)
            } ?: annaMirrorHealth.firstOrNull { it.reachable }
            "Z-Library" -> zMirrorHealth.firstOrNull {
                it.mirrorUrl.removePrefix("https://").equals(effectiveZHost(), ignoreCase = true)
            } ?: zMirrorHealth.firstOrNull { it.reachable }
            else -> null
        }
        CatalogBookDetailsDialog(
            book = detailBook,
            mirrorHealth = mirrorHealth,
            busy = accountBusy,
            canDownload = canDownloadDetail,
            onDismiss = { selectedDetailBook = null },
            onDownload = { startBookDownload(detailBook) },
            onOpenWebView = { targetUrl ->
                if (detailBook.provider == "Z-Library" || detailBook.provider == "Anna’s Archive") {
                    onOpenBrowserSheet(targetUrl, detailBook.provider, detailBook.title)
                } else {
                    openExternalBrowser(targetUrl)
                }
            }
        )
    }
}

@Composable
private fun DownloadsScreen(downloads: List<WorkInfo>, onLibrary: () -> Unit,
                            onCancel: (java.util.UUID) -> Unit) {
    val ordered = remember(downloads) { downloads.reversed() }
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal = 22.dp)) {
            PageHeading("Transfery", "Pobrania", "Kolejka pobierania i automatycznego importu do biblioteki.")
        }
        if (ordered.isEmpty()) {
            val emptyDownloads: @Composable ColumnScope.() -> Unit = {
                Column(Modifier.fillMaxWidth().padding(45.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isPixelStyled) {
                        PixelIcon16(PixelIconKind.DOWNLOADS, tint = MaterialTheme.colorScheme.primary,
                            secondaryTint = Brass, modifier = Modifier.size(56.dp))
                    } else {
                        Icon(Icons.Rounded.CloudDownload, null, Modifier.size(64.dp), tint = Brass)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("Brak rozpoczętych pobrań.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (isPixelStyled) {
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline,
                    content = emptyDownloads
                )
            } else {
                Column(Modifier.fillMaxWidth(), content = emptyDownloads)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = if (isPixelStyled) 22.dp else 0.dp,
                    end = if (isPixelStyled) 22.dp else 0.dp,
                    bottom = 25.dp
                ),
                verticalArrangement = Arrangement.spacedBy(if (isPixelStyled) 10.dp else 0.dp)
            ) {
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
                    val cardBody: @Composable ColumnScope.() -> Unit = {
                        Column(
                            Modifier.fillMaxWidth().padding(
                                horizontal = if (isPixelStyled) 16.dp else 22.dp,
                                vertical = 14.dp
                            )
                        ) {
                            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                status,
                                color = if (job.state == WorkInfo.State.FAILED)
                                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(9.dp))
                            if (job.state == WorkInfo.State.RUNNING) {
                                if (isPixelStyled) {
                                    PixelSegmentedProgress(
                                        fraction = progress / 100f,
                                        modifier = Modifier.fillMaxWidth().height(14.dp),
                                        segments = 16
                                    )
                                } else {
                                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                                }
                            } else if (job.state == WorkInfo.State.ENQUEUED) {
                                if (isPixelStyled) {
                                    PixelSegmentedProgress(
                                        fraction = 0.15f,
                                        modifier = Modifier.fillMaxWidth().height(14.dp),
                                        segments = 16
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }
                            if (!job.state.isFinished) TextButton(onClick = { onCancel(job.id) }) { Text("Anuluj") }
                        }
                    }
                    if (isPixelStyled) {
                        PixelPanelSurface(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = MaterialTheme.colorScheme.outline,
                            content = cardBody
                        )
                    } else {
                        Column(Modifier.fillMaxWidth(), content = cardBody)
                        HorizontalDivider(Modifier.padding(horizontal = 22.dp))
                    }
                }
                item {
                    Button(
                        onClick = onLibrary,
                        modifier = Modifier.padding(if (isPixelStyled) 8.dp else 22.dp)
                    ) { Text("Przejdź do biblioteki") }
                }
            }
        }
    }
}

