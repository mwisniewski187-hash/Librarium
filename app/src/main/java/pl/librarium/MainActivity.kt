package pl.librarium

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.work.WorkInfo
import androidx.work.WorkManager
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.librarium.data.BookImporter
import pl.librarium.data.BookReview
import pl.librarium.data.CatalogWishlistItem
import pl.librarium.data.HeroProfilePrefs
import pl.librarium.data.LibraryBackup
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook
import pl.librarium.data.LocalCoverThumbnails
import pl.librarium.data.PixelHeroCardExporter
import pl.librarium.data.PixelQuoteCardExporter
import pl.librarium.data.ReaderNote
import pl.librarium.data.ReadingInsights
import pl.librarium.data.ReadingNoteExport
import pl.librarium.data.ReadingStatus
import pl.librarium.data.WebDavAutoSync
import pl.librarium.data.WebDavBackup
import pl.librarium.network.AnnaArchiveClient
import pl.librarium.network.AnnaDownloadResolution
import pl.librarium.network.BookDownloadWorker
import pl.librarium.network.CatalogBook
import pl.librarium.network.CatalogCredentialsStore
import pl.librarium.network.CatalogFormatFilter
import pl.librarium.network.CatalogLanguageFilter
import pl.librarium.network.InAppCatalogSheet
import pl.librarium.network.MirrorHealth
import pl.librarium.network.OpdsCatalog
import pl.librarium.network.RemoteCatalog
import pl.librarium.network.SafeSourceUrl
import pl.librarium.network.ShadowCatalogClient
import pl.librarium.network.UnifiedBookSearch
import pl.librarium.network.ZLibrarySession
import pl.librarium.reader.MultiFormatConverter
import pl.librarium.reader.PixelSfxEngine
import pl.librarium.reader.ReaderScreen
import pl.librarium.reader.SfxTone
import pl.librarium.widget.EXTRA_WIDGET_BOOK_ID
import pl.librarium.widget.LibrariumWidgets
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.roundToLong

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

internal val LocalPixelCovers16Bit = compositionLocalOf { true }

private fun claimHomeDailyPetGift(context: android.content.Context, petUnlockLevel: Int) {
    val gift = ReadingGame.claimDailyPetGift(context)
    if (gift.claimed) {
        CompanionEvolution.awardBondXp(context, petUnlockLevel, 10)
        PixelSfxEngine.play(context, SfxTone.GIFT_CHIME)
    }
}

private val Brass = Color(0xFFD4A74A)
private val ParchmentInk = Color(0xFFF6E7CE)

private const val CATALOG_PREFS = "catalog_prefs"
private const val KEY_RECENT_CATALOG_QUERIES = "recent_queries_json"
private const val ALCHEMY_SHIELD_UI_PREFS = "reading_alchemy_shields"
private const val KEY_SHIELDED_DATES = "shielded_dates"

private fun shieldedDates(context: android.content.Context): Set<String> =
    context.getSharedPreferences(ALCHEMY_SHIELD_UI_PREFS, android.content.Context.MODE_PRIVATE)
        .getStringSet(KEY_SHIELDED_DATES, emptySet())
        .orEmpty()

private fun recordShieldedDate(context: android.content.Context, dateStr: String) {
    val prefs = context.getSharedPreferences(ALCHEMY_SHIELD_UI_PREFS, android.content.Context.MODE_PRIVATE)
    val cutoff = LocalDate.now().minusDays(35)
    val next = (prefs.getStringSet(KEY_SHIELDED_DATES, emptySet()).orEmpty() + dateStr)
        .filter { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()?.let { !it.isBefore(cutoff) } == true
        }
        .toSet()
    prefs.edit(commit = true) { putStringSet(KEY_SHIELDED_DATES, next) }
}

private fun streakWithAlchemyShield(
    context: android.content.Context,
    dailySeries: List<Long>,
    dailyGoalMinutes: Int,
    consumeIfNeeded: Boolean,
    today: LocalDate = LocalDate.now()
): Pair<Int, Boolean> {
    val baseStreak = ReadingInsights.from(dailySeries, dailyGoalMinutes).currentStreakDays
    if (dailySeries.size < 3) return baseStreak to false
    val patched = dailySeries.toMutableList()
    val savedDates = shieldedDates(context)
    for (offset in 1 until patched.size) {
        val idx = patched.lastIndex - offset
        if (patched[idx] <= 0L) {
            val dateStr = today.minusDays(offset.toLong()).toString()
            if (dateStr in savedDates) {
                patched[idx] = 60L
            }
        }
    }
    var shieldConsumedNow = false
    val yesterdayIdx = patched.lastIndex - 1
    val dayBeforeIdx = patched.lastIndex - 2
    if (patched[yesterdayIdx] <= 0L && patched[dayBeforeIdx] > 0L) {
        val yesterdayStr = today.minusDays(1L).toString()
        if (consumeIfNeeded && patched.last() > 0L && ReadingAlchemy.consumeStreakShield(context)) {
            recordShieldedDate(context, yesterdayStr)
            patched[yesterdayIdx] = 60L
            shieldConsumedNow = true
        } else if (!consumeIfNeeded && patched.last() <= 0L && ReadingAlchemy.streakShieldCount(context) > 0) {
            patched[yesterdayIdx] = 60L
        }
    }
    val effectiveStreak = ReadingInsights.from(patched, dailyGoalMinutes).currentStreakDays
    return maxOf(baseStreak, effectiveStreak) to shieldConsumedNow
}

private fun loadRecentCatalogQueries(prefs: SharedPreferences): List<String> {
    val raw = prefs.getString(KEY_RECENT_CATALOG_QUERIES, "").orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = org.json.JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }.take(8)
    }.getOrDefault(emptyList())
}

private fun saveRecentCatalogQuery(prefs: SharedPreferences, rawQuery: String): List<String> {
    val clean = rawQuery.trim().replace(Regex("\\s+"), " ").take(120)
    if (clean.isEmpty()) return loadRecentCatalogQueries(prefs)
    val existing = loadRecentCatalogQueries(prefs)
        .filterNot { it.equals(clean, ignoreCase = true) }
    val updated = (listOf(clean) + existing).take(8)
    val arr = org.json.JSONArray()
    updated.forEach { arr.put(it) }
    prefs.edit { putString(KEY_RECENT_CATALOG_QUERIES, arr.toString()) }
    return updated
}

class MainActivity : ComponentActivity() {
    private var libraryDb: LibraryDb? = null
    private var widgetLaunchBookId by mutableStateOf<String?>(null)
    private var widgetLaunchSeq by mutableIntStateOf(0)

    private fun extractWidgetBookId(intent: Intent?): String? =
        intent?.getStringExtra(EXTRA_WIDGET_BOOK_ID)?.trim()?.takeIf { it.isNotEmpty() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetLaunchBookId = extractWidgetBookId(intent)
        libraryDb?.close()
        val db = LibraryDb(this)
        libraryDb = db
        setContent {
            val settings = remember { getSharedPreferences("settings", MODE_PRIVATE) }
            val dark = remember { mutableStateOf(settings.getBoolean("darkUi", false)) }
            var uiPalette by remember { mutableIntStateOf(settings.getInt("uiPalette", 0).coerceIn(0, 11)) }
            var uiSkin by remember { mutableStateOf(UiSkinStore.load(this)) }
            LibrariumTheme(dark.value, uiPalette, uiSkin) {
                LibrariumApp(
                    db = db,
                    darkMode = dark.value,
                    onDarkMode = {
                        dark.value = it
                        settings.edit { putBoolean("darkUi", it) }
                        LibrariumWidgets.refreshAll(this)
                    },
                    uiPalette = uiPalette,
                    onUiPalette = {
                        val level = ReadingRewards.progress(
                            ReadingRewards.totalEffectiveSeconds(this) { db.readingTimeSeconds() }
                        ).level
                        if (ReadingRewards.isThemeUnlocked(this, it, level)) {
                            uiPalette = it
                            settings.edit { putInt("uiPalette", uiPalette) }
                            LibrariumWidgets.refreshAll(this)
                        }
                    },
                    uiSkin = uiSkin,
                    onUiSkin = { next ->
                        uiSkin = next
                        UiSkinStore.save(this, next)
                        LibrariumWidgets.refreshAll(this)
                    },
                    onReloadTheme = {
                        dark.value = settings.getBoolean("darkUi", false)
                        uiPalette = settings.getInt("uiPalette", 0).coerceIn(0, 11)
                        uiSkin = UiSkinStore.load(this)
                    },
                    pendingWidgetBookId = widgetLaunchBookId,
                    widgetLaunchSeq = widgetLaunchSeq,
                    onConsumeWidgetBookId = { widgetLaunchBookId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetBookId(intent)?.let { bookId ->
            widgetLaunchBookId = bookId
            widgetLaunchSeq++
        }
    }

    override fun onDestroy() {
        libraryDb?.close()
        libraryDb = null
        super.onDestroy()
    }
}

private enum class Tab { LIBRARY, COMPANION, DISCOVER, DOWNLOADS, SETTINGS }

private data class BrowserSheetRequest(
    val url: String,
    val title: String,
    val expectedTitle: String = ""
)

@Composable
private fun PixelRpgModalDialog(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    icon: PixelIconKind? = null,
    maxWidth: Dp = 540.dp,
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
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    fontSize = 11.sp,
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
private fun PixelLibraryCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val boxColor = if (checked) scheme.primary else scheme.surfaceVariant
    val borderColor = if (checked) Brass else scheme.outline
    val checkColor = scheme.onPrimary
    Box(
        modifier = modifier
            .size(24.dp)
            .background(boxColor)
            .border(2.dp, borderColor)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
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

private val INKWELL_QUILL_GRID = listOf(
    "............2211",
    "...........23211",
    "..........23311.",
    ".........23311..",
    "........23311...",
    ".......23311....",
    "......23311.....",
    ".....23311......",
    "....2221........",
    "..11111111......",
    ".1222222221.....",
    ".1111111111.....",
    "111122111111....",
    "111122111111....",
    "111111111111....",
    ".1111111111....."
)

@Composable
private fun PixelInkwellAndQuill(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val rows = INKWELL_QUILL_GRID.size
        val cols = INKWELL_QUILL_GRID.first().length
        val side = size.minDimension
        val cellX = side / cols
        val cellY = side / rows
        val originX = (size.width - side) / 2f
        val originY = (size.height - side) / 2f
        val bottleInk = Color(0xFF1A1F33)
        val brassGold = Color(0xFFE5B856)
        val featherIvory = Color(0xFFF6E7CE)
        for (y in 0 until rows) {
            val row = INKWELL_QUILL_GRID[y]
            val top = (originY + y * cellY).roundToInt().toFloat()
            val bottom = (originY + (y + 1) * cellY).roundToInt().toFloat()
            val h = (bottom - top).coerceAtLeast(1f)
            for (x in 0 until cols) {
                val color = when (row[x]) {
                    '1' -> bottleInk
                    '2' -> brassGold
                    '3' -> featherIvory
                    else -> continue
                }
                val left = (originX + x * cellX).roundToInt().toFloat()
                val right = (originX + (x + 1) * cellX).roundToInt().toFloat()
                drawRect(color, Offset(left, top), Size((right - left).coerceAtLeast(1f), h))
            }
        }
    }
}

@Composable
private fun LibrariumApp(
    db: LibraryDb,
    darkMode: Boolean,
    onDarkMode: (Boolean) -> Unit,
    uiPalette: Int,
    onUiPalette: (Int) -> Unit,
    uiSkin: AppUiSkin,
    onUiSkin: (AppUiSkin) -> Unit,
    onReloadTheme: () -> Unit = {},
    pendingWidgetBookId: String? = null,
    widgetLaunchSeq: Int = 0,
    onConsumeWidgetBookId: () -> Unit = {}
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
    var pixelCovers16Bit by remember { mutableStateOf(LocalCoverThumbnails.isPixelCoversEnabled(context)) }
    var clubRefreshKey by remember { mutableIntStateOf(0) }
    var stateRevision by remember { mutableIntStateOf(0) }
    var levelToCelebrate by remember { mutableIntStateOf(0) }
    var liveRpgBanner by remember { mutableStateOf("") }
    val importer = remember { BookImporter(context, db) }
    val remote = remember { RemoteCatalog(context) }
    val preferences = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf(Tab.LIBRARY) }
    var books by remember { mutableStateOf(db.allBooks()) }
    var bookReviews by remember { mutableStateOf(db.allBookReviews()) }
    var bookToCelebrate by remember { mutableStateOf<LocalBook?>(null) }
    var celebrateSparks by remember { mutableIntStateOf(0) }
    var celebrateXpMinutes by remember { mutableIntStateOf(0) }
    var quoteCardPreview by remember { mutableStateOf<Pair<ReaderNote, LocalBook?>?>(null) }
    var pendingPngNote by remember { mutableStateOf<Pair<ReaderNote, LocalBook?>?>(null) }
    var showHeroCardDialog by remember { mutableStateOf(false) }
    var showVocabGrimoire by remember { mutableStateOf(false) }
    var pendingAnkiTsv by remember { mutableStateOf("") }
    var heroNicknameVersion by remember { mutableIntStateOf(0) }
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
    LaunchedEffect(pendingWidgetBookId, widgetLaunchSeq) {
        val targetId = pendingWidgetBookId ?: return@LaunchedEffect
        val matched = books.firstOrNull { it.id == targetId }
            ?: db.allBooks().firstOrNull { it.id == targetId }
        if (matched != null) {
            reading = matched
        }
        onConsumeWidgetBookId()
    }
    var dictionaryCount by remember { mutableIntStateOf(db.dictionarySize()) }
    fun refresh() {
        val prevLevel = ReadingRewards.progress(rewardedSeconds).level
        books = db.allBooks()
        bookReviews = db.allBookReviews()
        rewardedSeconds = ReadingRewards.totalEffectiveSeconds(context) { db.readingTimeSeconds() }
        val level = ReadingRewards.progress(rewardedSeconds).level
        if (level > prevLevel) {
            levelToCelebrate = level
            PixelSfxEngine.play(context, SfxTone.LEVEL_UP)
        }
        selectedPetLevel = ReadingRewards.selectedPet(context, level)
        equippedRelics = ReadingGame.equippedRelics(context)
        equippedAura = ReadingGame.equippedAura(context)
        pixelCovers16Bit = LocalCoverThumbnails.isPixelCoversEnabled(context)
        dictionaryCount = db.dictionarySize()
        stateRevision++
        onReloadTheme()
        LibrariumWidgets.refreshAll(context)
    }
    fun celebrateBookFinished(target: LocalBook, awardedFinish: Boolean, playVictorySfx: Boolean = true) {
        if (playVictorySfx) {
            PixelSfxEngine.play(context, SfxTone.BOOK_VICTORY)
        }
        if (awardedFinish) {
            CompanionEvolution.awardBondXp(
                context,
                ReadingRewards.petForLevel(selectedPetLevel).unlockLevel,
                25
            )
        }
        val xpMult = ReadingAlchemy.xpMultiplier(context)
        val finishXp = if (awardedFinish) {
            if (xpMult > 1.0f) (15 * xpMult).roundToInt().coerceAtLeast(15) else 15
        } else 0
        val finishSparks = if (awardedFinish) 5 else 0
        bookToCelebrate = target
        celebrateSparks = finishSparks
        celebrateXpMinutes = finishXp
        LibrariumWidgets.refreshAll(context)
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
                try {
                    importer.importBundledSample()
                    refresh()
                } catch (e: Exception) {
                    message = "Nie udało się załadować książki demonstracyjnej: ${e.message}"
                }
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch {
            var imported = 0
            val errors = mutableListOf<String>()
            uris.forEach { uri ->
                try {
                    importer.importUri(uri)
                    imported++
                } catch (e: Exception) {
                    errors += (e.message ?: "błąd importu")
                }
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
                message = "Dodano $loaded haseł słownika offline."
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
            } finally {
                backupBusy = false
            }
        }
    }
    val backupReader = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !backupBusy) restoreArchive = uri
    }
    val quotePngWriter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val target = pendingPngNote
        pendingPngNote = null
        if (uri != null && target != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val (note, bookItem) = target
                        val quoteText = note.quote.ifBlank { note.comment }.ifBlank { bookItem?.title.orEmpty() }
                        val pet = ReadingRewards.petForLevel(selectedPetLevel)
                        val pngBytes = PixelQuoteCardExporter.exportPngBytes(
                            quote = quoteText,
                            bookTitle = bookItem?.title ?: "Librarium",
                            author = bookItem?.author.orEmpty(),
                            pet = pet,
                            skin = uiSkin
                        )
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(pngBytes)
                        } ?: error("Nie można zapisać pliku")
                    }.isSuccess
                }
                message = if (ok) "Zapisano kartę cytatu PNG." else "Nie udało się zapisać karty PNG."
            }
        }
    }
    val heroPngWriter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val statuses = db.readingStatuses()
                        val dailySeries = db.dailyReadingSeconds(30)
                        val goalMinutes = context.getSharedPreferences(
                            "reading_goals",
                            android.content.Context.MODE_PRIVATE
                        ).getInt("daily_minutes", 30).coerceAtLeast(1)
                        val streakDays = ReadingInsights.from(dailySeries, goalMinutes).currentStreakDays
                        val data = HeroProfilePrefs.buildHeroCardData(
                            context = context,
                            completedBooksCount = statuses.values.count { it == ReadingStatus.FINISHED },
                            totalReadingSeconds = db.readingTimeSeconds(),
                            activeSkin = uiSkin,
                            streakDays = streakDays,
                            totalBooksCount = books.size,
                            notesCount = db.allReaderNotes().size
                        )
                        val pngBytes = PixelHeroCardExporter.exportPngBytes(data)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(pngBytes)
                        } ?: error("Nie można zapisać pliku")
                    }.isSuccess
                }
                message = if (ok) "Zapisano Kartę Bohatera PNG." else "Nie udało się zapisać Karty Bohatera PNG."
            }
        }
    }
    val ankiTsvWriter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/tab-separated-values")
    ) { uri ->
        val tsv = pendingAnkiTsv
        pendingAnkiTsv = ""
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(tsv.toByteArray(Charsets.UTF_8))
                        } ?: error("Nie można zapisać pliku")
                    }.isSuccess
                }
                message = if (ok) "Wyeksportowano talię Anki (.tsv)." else "Nie udało się zapisać pliku Anki TSV."
            }
        }
    }

    fun shareQuoteCardPng(note: ReaderNote, bookItem: LocalBook?) {
        scope.launch {
            runCatching {
                val uri = withContext(Dispatchers.IO) {
                    val quoteText = note.quote.ifBlank { note.comment }.ifBlank { bookItem?.title.orEmpty() }
                    val pet = ReadingRewards.petForLevel(selectedPetLevel)
                    val file = PixelQuoteCardExporter.writeTempShareFile(
                        context = context,
                        quote = quoteText,
                        bookTitle = bookItem?.title ?: "Librarium",
                        author = bookItem?.author.orEmpty(),
                        pet = pet,
                        skin = uiSkin
                    )
                    PixelQuoteCardExporter.shareUriForFile(context, file)
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "${bookItem?.title ?: "Librarium"} — Karta cytatu")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Udostępnij kartę cytatu"))
            }.onFailure { err ->
                message = "Nie udało się utworzyć karty PNG: ${err.message ?: "błąd"}"
            }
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
            book = current,
            db = db,
            onClose = { reading = null; liveRpgBanner = ""; refresh() },
            onReadingLogged = { elapsedSeconds ->
                val oldLevel = ReadingRewards.progress(rewardedSeconds).level
                val xpMult = ReadingAlchemy.xpMultiplier(context)
                val creditedSeconds = if (elapsedSeconds >= 60) elapsedSeconds.coerceAtMost(90 * 60) else 0
                ReadingRewards.credit(context, elapsedSeconds)
                if (creditedSeconds > 0 && xpMult > 1.0f) {
                    val extraBonusSeconds = (creditedSeconds * (xpMult - 1.0f)).roundToLong().coerceAtLeast(0L)
                    if (extraBonusSeconds > 0L) {
                        ReadingRewards.addBonusXpSeconds(context, extraBonusSeconds)
                    }
                }
                val sessionMinutes = elapsedSeconds / 60
                if (sessionMinutes > 0) {
                    ReadingGame.recordBossReadingProgress(context, sessionMinutes)
                    CompanionEvolution.awardBondXp(
                        context,
                        ReadingRewards.petForLevel(selectedPetLevel).unlockLevel,
                        sessionMinutes * 2
                    )
                }
                val dailyGoal = context.getSharedPreferences("reading_goals", android.content.Context.MODE_PRIVATE)
                    .getInt("daily_minutes", 30).coerceAtLeast(1)
                val (streak, shieldUsed) = streakWithAlchemyShield(
                    context = context,
                    dailySeries = db.dailyReadingSeconds(30),
                    dailyGoalMinutes = dailyGoal,
                    consumeIfNeeded = true
                )
                val streakAwarded = if (streak >= 2) ReadingGame.claimStreakXp(context, streak) else false
                val finishedAwarded = db.readingStatuses()[current.id] == ReadingStatus.FINISHED &&
                    ReadingGame.recordBookFinished(context, current.id)
                if (finishedAwarded) {
                    CompanionEvolution.awardBondXp(
                        context,
                        ReadingRewards.petForLevel(selectedPetLevel).unlockLevel,
                        25
                    )
                    PixelSfxEngine.play(context, SfxTone.BOOK_VICTORY)
                }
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
                    PixelSfxEngine.play(context, SfxTone.LEVEL_UP)
                    liveRpgBanner = "✦ Poziom $nextLevel! Nowe nagrody w Klubie RPG!"
                } else if (unlockedSecrets.isNotEmpty() || elapsedSeconds >= 60 || streakAwarded || finishedAwarded || shieldUsed) {
                    val mins = (elapsedSeconds / 60).coerceAtLeast(0)
                    val effectiveMins = if (xpMult > 1.0f) (mins * xpMult).roundToInt() else mins
                    liveRpgBanner = buildString {
                        append("✦ Zapisano sesję")
                        if (effectiveMins > 0) append(" (+$effectiveMins min XP)")
                        if (shieldUsed) append(" · Tarcza Serii ochroniła passę!")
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
                    CompanionEvolution.awardBondXp(
                        context,
                        ReadingRewards.petForLevel(selectedPetLevel).unlockLevel,
                        6
                    )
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
                        PixelSfxEngine.play(context, SfxTone.LEVEL_UP)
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
                CompanionEvolution.awardBondXp(
                    context,
                    ReadingRewards.petForLevel(selectedPetLevel).unlockLevel,
                    minutes.coerceAtLeast(1) * 2
                )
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
                    PixelSfxEngine.play(context, SfxTone.LEVEL_UP)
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
                    PixelSfxEngine.play(context, SfxTone.LEVEL_UP)
                    liveRpgBanner = "✦ Quiz fiszek ukończony! Awans na poziom $nextLevel!"
                } else {
                    liveRpgBanner = buildString {
                        append("✦ Quiz fiszek ukończony! +5 min XP")
                        if (unlockedSecrets.isNotEmpty()) append(" · sekretna odznaka!")
                    }
                }
            },
            onBookFinished = {
                db.setReadingStatus(current.id, ReadingStatus.FINISHED)
                val awardedFinish = ReadingGame.recordBookFinished(context, current.id)
                reading = null
                liveRpgBanner = ""
                refresh()
                celebrateBookFinished(current, awardedFinish, playVictorySfx = false)
            }
        )
    } else {
        val dailyGoalMinutes = remember(tab, rewardedSeconds) {
            context.getSharedPreferences("reading_goals", android.content.Context.MODE_PRIVATE)
                .getInt("daily_minutes", 30).coerceAtLeast(1)
        }
        val dailySeries = remember(rewardedSeconds, books) { db.dailyReadingSeconds(30) }
        val todaySeconds = dailySeries.lastOrNull() ?: 0L
        val todayMinutes = (todaySeconds / 60L).toInt()
        val streakDays = remember(dailySeries, dailyGoalMinutes, stateRevision) {
            streakWithAlchemyShield(context, dailySeries, dailyGoalMinutes, consumeIfNeeded = false).first
        }
        val petCare = remember(rewardedSeconds, clubRefreshKey, tab, stateRevision) {
            ReadingGame.petCareState(context)
        }
        val sparksBalance = remember(rewardedSeconds, clubRefreshKey, tab, stateRevision) {
            ReadingGame.sparks(context)
        }
        val activeBuffs = remember(rewardedSeconds, clubRefreshKey, tab, stateRevision) {
            ReadingAlchemy.activeBuffs(context)
        }

        EditorialNavigationFrame(
            selected = tab.ordinal,
            onSelect = { index -> tab = Tab.entries[index] },
            partyHud = {
                PixelRpgPartyHudBar(
                    level = rewardLevel,
                    selectedPetLevel = selectedPetLevel,
                    sparks = sparksBalance,
                    moodPercent = petCare.mood,
                    todayMinutes = todayMinutes,
                    dailyGoalMinutes = dailyGoalMinutes,
                    streakDays = streakDays,
                    onOpenClub = { tab = Tab.COMPANION },
                    activeBuffs = activeBuffs
                )
            }
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                topBar = {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (LocalConfiguration.current.screenWidthDp < 840) {
                                EditorialBrand()
                            } else {
                                Column {
                                    PixelBitmapText(
                                        text = "LIBRARIUM",
                                        color = MaterialTheme.colorScheme.primary,
                                        pixelSize = 2.dp
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = when (tab) {
                                            Tab.LIBRARY -> "Biblioteka i ostatnio czytane"
                                            Tab.COMPANION -> "Klub RPG, pupil i zadania"
                                            Tab.DISCOVER -> "Katalogi książek i archiwa"
                                            Tab.DOWNLOADS -> "Pobrane pliki i kolejka"
                                            Tab.SETTINGS -> "Wygląd, czytnik i kopie"
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (tab == Tab.LIBRARY) {
                                PixelRpgButton(
                                    text = "Dodaj książkę",
                                    onClick = { picker.launch(IMPORT_MIME_TYPES) },
                                    icon = PixelIconKind.PLUS,
                                    primary = true
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(5.dp).background(Brass))
                            Box(Modifier.width(28.dp).height(2.dp).background(MaterialTheme.colorScheme.primary))
                            Box(Modifier.weight(1f).height(2.dp).background(MaterialTheme.colorScheme.outlineVariant))
                            Box(Modifier.size(5.dp).background(Brass))
                        }
                    }
                }
            ) { padding ->
                CompositionLocalProvider(LocalPixelCovers16Bit provides pixelCovers16Bit) {
                Box(Modifier.fillMaxSize().padding(padding)) {
                    val reducedMotion = context.getSharedPreferences(
                        "reader_settings", android.content.Context.MODE_PRIVATE
                    ).getBoolean("reduceMotion", false)
                    when (tab) {
                        Tab.LIBRARY -> LibraryScreen(
                            books = books,
                            db = db,
                            todaySeconds = todaySeconds,
                            dailyGoalMinutes = dailyGoalMinutes,
                            recentDailySeconds = dailySeries,
                            rewardLevel = rewardLevel,
                            selectedPetLevel = selectedPetLevel,
                            onChoosePet = { level ->
                                if (ReadingRewards.choosePet(context, level, rewardLevel.level)) {
                                    selectedPetLevel = level
                                    LibrariumWidgets.refreshAll(context)
                                }
                            },
                            showCompanion = true,
                            reducedMotion = reducedMotion,
                            equippedRelicsCount = equippedRelics.size,
                            equippedAura = equippedAura,
                            pixelCovers16Bit = pixelCovers16Bit,
                            onPixelCovers16Bit = { enabled ->
                                pixelCovers16Bit = enabled
                                LocalCoverThumbnails.setPixelCoversEnabled(context, enabled)
                            },
                            onOpen = { reading = it },
                            onImport = { picker.launch(IMPORT_MIME_TYPES) },
                            remove = { db.deleteBook(it); refresh() },
                            onMetadataUpdated = { refresh() },
                            onOpenCompanion = { tab = Tab.COMPANION },
                            bookReviews = bookReviews,
                            onBookFinishedCelebrate = { targetBook, awarded ->
                                celebrateBookFinished(targetBook, awarded)
                            },
                            onEditReview = { targetBook ->
                                bookToCelebrate = targetBook
                                celebrateSparks = 0
                                celebrateXpMinutes = 0
                            },
                            onExportQuoteCardPng = { note, noteBook ->
                                quoteCardPreview = note to noteBook
                            },
                            dueFlashcardCount = remember(books, stateRevision) { db.dueFlashcardCount() },
                            totalFlashcardCount = remember(books, stateRevision) { db.flashcardCount() },
                            onOpenVocabGrimoire = { showVocabGrimoire = true }
                        )
                        Tab.COMPANION -> {
                            val statuses = remember(books) { db.readingStatuses() }
                            val allNotesCount = remember(books) { db.allReaderNotes().size }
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
                                            LibrariumWidgets.refreshAll(context)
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
                                        ?: books.firstOrNull()?.title.orEmpty(),
                                    onOpenHeroCard = { showHeroCardDialog = true },
                                    onOpenVocabGrimoire = { showVocabGrimoire = true }
                                )
                            }
                        }
                        Tab.DISCOVER -> DiscoverScreen(
                            db = db,
                            libraryBooks = books,
                            remote = remote,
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
                                } finally {
                                    temporary.delete()
                                }
                            },
                            onOpenBrowserSheet = { url, sheetTitle, expectedTitle ->
                                browserSheet = BrowserSheetRequest(url, sheetTitle, expectedTitle)
                            }
                        )
                        Tab.DOWNLOADS -> DownloadsScreen(
                            downloads = downloadJobs,
                            onLibrary = { tab = Tab.LIBRARY },
                            onCancel = { workManager.cancelWorkById(it) }
                        )
                        Tab.SETTINGS -> SettingsStudio(
                            zDomain = zDomain,
                            onZDomain = { updateZDomain(it) },
                            opdsTemplate = opdsTemplate,
                            onOpdsTemplate = {
                                opdsTemplate = it
                                preferences.edit { putString("opdsTemplate", it) }
                            },
                            annaDomain = annaDomain,
                            onAnnaDomain = { updateAnnaDomain(it) },
                            darkMode = darkMode,
                            onDarkMode = onDarkMode,
                            uiPalette = uiPalette,
                            onUiPalette = onUiPalette,
                            uiSkin = uiSkin,
                            onUiSkin = onUiSkin,
                            pixelCovers16Bit = pixelCovers16Bit,
                            onPixelCovers16Bit = { enabled ->
                                pixelCovers16Bit = enabled
                                LocalCoverThumbnails.setPixelCoversEnabled(context, enabled)
                            },
                            rewardLevel = rewardLevel,
                            readingSeconds = db.readingTimeSeconds(),
                            dailySeconds = dailySeries,
                            dictionaryEntries = dictionaryCount,
                            onDictionaryImport = {
                                dictionaryPicker.launch(
                                    arrayOf("text/plain", "text/tab-separated-values", "application/octet-stream")
                                )
                            },
                            onImport = { picker.launch(IMPORT_MIME_TYPES) },
                            onBackupExport = { if (!backupBusy) backupWriter.launch("Librarium-backup.zip") },
                            onBackupImport = {
                                if (!backupBusy) {
                                    backupReader.launch(
                                        arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
                                    )
                                }
                            },
                            backupBusy = backupBusy,
                            onWebDavUpload = { url, username, password, archivePassword ->
                                if (!backupBusy) scope.launch {
                                    backupBusy = true
                                    try {
                                        val count = webDavManager.upload(url, username, password, archivePassword)
                                        message = "Wysłano kopię WebDAV: $count książek."
                                    } catch (e: Exception) {
                                        message = "Błąd wysyłania WebDAV: " + (e.message ?: "nieznany")
                                    } finally {
                                        backupBusy = false
                                    }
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
                                    } finally {
                                        backupBusy = false
                                    }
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
                            flashcardCount = db.flashcardCount(),
                            chronicleBooks = books,
                            chronicleReviews = bookReviews,
                            onOpenBook = { reading = it },
                            onEditReview = { targetBook ->
                                bookToCelebrate = targetBook
                                celebrateSparks = 0
                                celebrateXpMinutes = 0
                            },
                            onOpenHeroCard = { showHeroCardDialog = true }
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
                        PixelRpgModalDialog(
                            onDismiss = { restoreArchive = null },
                            title = "Przywracanie biblioteki",
                            icon = PixelIconKind.SHIELD,
                            actions = {
                                PixelRpgButton(
                                    text = "Anuluj",
                                    onClick = { restoreArchive = null },
                                    primary = false
                                )
                                PixelRpgButton(
                                    text = "Sprawdź i przywróć",
                                    onClick = {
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
                                            } finally {
                                                backupBusy = false
                                            }
                                        }
                                    },
                                    icon = PixelIconKind.SCROLL,
                                    primary = true,
                                    enabled = !backupBusy
                                )
                            }
                        ) {
                            Text(
                                text = "Librarium sprawdzi integralność archiwum i połączy dane z obecną biblioteką. Istniejące książki nie zostaną usunięte. Wybierz wyłącznie zaufaną kopię ZIP.",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    val pendingCard = quoteCardPreview
                    if (pendingCard != null) {
                        val (note, noteBook) = pendingCard
                        val quoteText = note.quote.ifBlank { note.comment }.ifBlank { noteBook?.title.orEmpty() }
                        val petName = ReadingRewards.petForLevel(selectedPetLevel).name
                        PixelRpgModalDialog(
                            onDismiss = { quoteCardPreview = null },
                            title = "Karta cytatu 16-bit (PNG)",
                            subtitle = "${noteBook?.title ?: "Librarium"} · ${uiSkin.label} · $petName",
                            icon = PixelIconKind.PALETTE,
                            maxWidth = 500.dp,
                            actions = {
                                PixelRpgButton(
                                    text = "Zamknij",
                                    onClick = { quoteCardPreview = null },
                                    primary = false
                                )
                                PixelRpgButton(
                                    text = "Zapisz PNG",
                                    icon = PixelIconKind.DOWNLOADS,
                                    primary = false,
                                    onClick = {
                                        quoteCardPreview = null
                                        pendingPngNote = pendingCard
                                        val safeBase = (noteBook?.title ?: "librarium")
                                            .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_")
                                            .trim('_')
                                            .ifBlank { "librarium" }
                                            .take(32)
                                        quotePngWriter.launch("${safeBase}_cytat.png")
                                    }
                                )
                                PixelRpgButton(
                                    text = "Udostępnij PNG",
                                    icon = PixelIconKind.SPARK,
                                    primary = true,
                                    onClick = {
                                        quoteCardPreview = null
                                        shareQuoteCardPng(note, noteBook)
                                    }
                                )
                            }
                        ) {
                            PixelPanelSurface(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                borderColor = Brass
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "„${quoteText.take(260)}”",
                                        fontFamily = FontFamily.Serif,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!noteBook?.author.isNullOrBlank()) {
                                        Text(
                                            text = "— ${noteBook?.author}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Wygeneruje grafikę 1080×1350 px w stylu 16-bit z wybraną skórką i towarzyszem.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (showHeroCardDialog) {
                        val heroStatuses = remember(books, stateRevision) { db.readingStatuses() }
                        val heroNotesCount = remember(books, stateRevision) { db.allReaderNotes().size }
                        val heroDailySeries = remember(books, stateRevision) { db.dailyReadingSeconds(30) }
                        val heroGoalMinutes = context.getSharedPreferences(
                            "reading_goals",
                            android.content.Context.MODE_PRIVATE
                        ).getInt("daily_minutes", 30).coerceAtLeast(1)
                        val heroStreakDays = remember(heroDailySeries, heroGoalMinutes) {
                            ReadingInsights.from(heroDailySeries, heroGoalMinutes).currentStreakDays
                        }
                        val heroData = remember(
                            heroNicknameVersion,
                            rewardedSeconds,
                            selectedPetLevel,
                            uiSkin,
                            books,
                            stateRevision
                        ) {
                            HeroProfilePrefs.buildHeroCardData(
                                context = context,
                                completedBooksCount = heroStatuses.values.count { it == ReadingStatus.FINISHED },
                                totalReadingSeconds = db.readingTimeSeconds(),
                                activeSkin = uiSkin,
                                streakDays = heroStreakDays,
                                totalBooksCount = books.size,
                                notesCount = heroNotesCount
                            )
                        }
                        HeroCardDialog(
                            data = heroData,
                            onNicknameChange = { nextNick ->
                                HeroProfilePrefs.setNickname(context, nextNick)
                                heroNicknameVersion++
                            },
                            onSharePng = {
                                scope.launch {
                                    runCatching {
                                        val uri = withContext(Dispatchers.IO) {
                                            val file = PixelHeroCardExporter.writeTempShareFile(context, heroData)
                                            PixelHeroCardExporter.shareUriForFile(context, file)
                                        }
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "image/png"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, "Karta Bohatera Librarium")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Udostępnij Kartę Bohatera PNG")
                                        )
                                    }.onFailure { err ->
                                        message = "Nie udało się utworzyć karty PNG: ${err.message ?: "błąd"}"
                                    }
                                }
                            },
                            onSavePng = {
                                heroPngWriter.launch("librarium-karta-bohatera.png")
                            },
                            onDismiss = { showHeroCardDialog = false }
                        )
                    }

                    if (showVocabGrimoire) {
                        VocabGrimoireDialog(
                            db = db,
                            onExportAnkiTsv = { tsv ->
                                pendingAnkiTsv = tsv
                                ankiTsvWriter.launch("librarium-grimuar-anki.tsv")
                            },
                            onAwardReviewReward = { sparks, bondXp ->
                                val selectedPet = ReadingRewards.petForLevel(selectedPetLevel)
                                ReadingGame.awardBonusSparks(context, sparks)
                                CompanionEvolution.awardBondXp(context, selectedPet.unlockLevel, bondXp)
                                LibrariumWidgets.refreshAll(context)
                                stateRevision++
                                liveRpgBanner = "✦ Grimuar Słów: +$sparks iskier · +$bondXp więzi"
                            },
                            onDismiss = {
                                showVocabGrimoire = false
                                stateRevision++
                            }
                        )
                    }

                    if (message.isNotEmpty()) {
                        PixelRpgModalDialog(
                            onDismiss = { message = "" },
                            title = "Librarium",
                            icon = PixelIconKind.SCROLL,
                            maxWidth = 460.dp,
                            actions = {
                                PixelRpgButton(
                                    text = "OK",
                                    onClick = { message = "" },
                                    primary = true
                                )
                            }
                        ) {
                            Text(
                                text = message,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            }
        }
        val celebratingBook = bookToCelebrate
        if (celebratingBook != null) {
            val existingReview = bookReviews[celebratingBook.id]
            val bookSeconds = remember(celebratingBook.id, rewardedSeconds) {
                db.bookReadingSeconds(celebratingBook.id)
            }
            BookCompletionDialog(
                book = celebratingBook,
                readingSeconds = bookSeconds,
                existingReview = existingReview,
                selectedPetLevel = selectedPetLevel,
                readerLevel = rewardLevel.level,
                sparksAwarded = celebrateSparks,
                xpMinutesAwarded = celebrateXpMinutes,
                onSaveReview = { rating, reviewText ->
                    db.saveBookReview(
                        bookId = celebratingBook.id,
                        rating = rating,
                        review = reviewText,
                        finishedAt = existingReview?.finishedAt?.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                    bookToCelebrate = null
                    celebrateSparks = 0
                    celebrateXpMinutes = 0
                    refresh()
                    message = "Zapisano ocenę ($rating/5) w Kronice!"
                },
                onDismiss = {
                    bookToCelebrate = null
                    celebrateSparks = 0
                    celebrateXpMinutes = 0
                }
            )
        } else if (levelToCelebrate > 0) {
            ReadingLevelCelebration(
                level = levelToCelebrate,
                reducedMotion = context.getSharedPreferences(
                    "reader_settings",
                    android.content.Context.MODE_PRIVATE
                ).getBoolean("reduceMotion", false),
                onClose = { levelToCelebrate = 0 }
            )
        }
    }
}

@Composable
private fun PageHeading(eyebrow: String, title: String, detail: String) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(7.dp).background(Brass))
            Box(Modifier.width(16.dp).height(3.dp).background(scheme.primary))
            PixelBitmapText(
                text = eyebrow.uppercase(),
                color = scheme.primary,
                pixelSize = 2.dp
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            fontFamily = FontFamily.Monospace,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            color = scheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = detail,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = scheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).background(Brass))
            Box(Modifier.width(36.dp).height(2.dp).background(Brass))
            Box(Modifier.weight(1f).height(2.dp).background(scheme.outlineVariant))
            Box(Modifier.size(6.dp).background(Brass))
        }
    }
}

@Composable
internal fun PixelWaxSeal(
    status: ReadingStatus,
    modifier: Modifier = Modifier
) {
    val (outerWax, darkRim, highlight, emblem) = when (status) {
        ReadingStatus.READING -> listOf(
            Color(0xFFC83737),
            Color(0xFF7D1B1B),
            Color(0xFFFF9A8B),
            Color(0xFFFFE594)
        )
        ReadingStatus.FINISHED -> listOf(
            Color(0xFFE5B84B),
            Color(0xFF8C6218),
            Color(0xFFFFF3B8),
            Color(0xFF4A2E0B)
        )
        ReadingStatus.PLANNED -> listOf(
            Color(0xFF2E8B57),
            Color(0xFF174F30),
            Color(0xFF7CE0A3),
            Color(0xFFE8FFF0)
        )
    }
    Canvas(modifier.size(18.dp)) {
        val u = size.minDimension / 9f
        fun px(x: Int, y: Int, w: Int, h: Int, c: Color) {
            drawRect(c, Offset(x * u, y * u), Size(w * u + 0.3f, h * u + 0.3f))
        }
        // Ribbon tails beneath the wax seal
        px(2, 7, 2, 2, darkRim)
        px(5, 7, 2, 2, darkRim)
        // Stepped octagonal 16-bit wax body
        px(2, 0, 5, 1, darkRim)
        px(1, 1, 7, 1, darkRim)
        px(0, 2, 9, 4, darkRim)
        px(1, 6, 7, 1, darkRim)
        px(2, 7, 5, 1, darkRim)

        px(2, 1, 5, 1, outerWax)
        px(1, 2, 7, 4, outerWax)
        px(2, 6, 5, 1, outerWax)
        // Specular highlight
        px(2, 2, 2, 1, highlight)
        px(1, 3, 1, 1, highlight)
        // Center stamped rune emblem
        px(4, 2, 1, 3, emblem)
        px(3, 3, 3, 1, emblem)
    }
}

private fun estimateBookTomeProgress(book: LocalBook, status: ReadingStatus): Float {
    if (status == ReadingStatus.FINISHED) return 1f
    return when (book.format.lowercase()) {
        "pdf", "cbz" -> when {
            book.pdfPage > 0 -> ((book.pdfPage + 1) / 40f).coerceIn(0.12f, 0.94f)
            book.lastReadAt > 0L -> 0.14f
            else -> 0.08f
        }
        else -> when {
            book.chapter > 0 -> ((book.chapter + 1) / 16f).coerceIn(0.14f, 0.94f)
            book.lastReadAt > 0L || book.scrollY > 0 -> 0.14f
            else -> 0.08f
        }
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
    latestBookTitle: String = "",
    streakDays: Int = 0,
    onPetStateChanged: () -> Unit = {},
    onOpenCompanion: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    val scheme = MaterialTheme.colorScheme
    val pet = ReadingRewards.petForLevel(selectedPetLevel)
    val rankTitle = ReadingRewards.unlockedMilestones(level.level).lastOrNull()?.second ?: "Nowicjusz"
    var petReaction by remember { mutableIntStateOf(0) }
    val accessoryId = remember(petReaction, selectedPetLevel, level.level) {
        ReadingGame.equippedAccessory(context)
    }
    val activeAura = remember(petReaction, equippedAura) {
        ReadingGame.equippedAura(context)
    }
    val careState = remember(petReaction, level.level) {
        ReadingGame.petCareState(context)
    }
    val canClaimGift = remember(petReaction, level.level) {
        ReadingGame.canClaimDailyPetGift(context)
    }
    val effectiveSparks = remember(petReaction, sparks) {
        ReadingGame.sparks(context).takeIf { petReaction > 0 } ?: sparks
    }
    val evoStage = ReadingGame.petEvolutionStage(level.level)
    val evoTitle = ReadingGame.petEvolutionTitle(level.level)
    val dialogue = remember(pet.name, latestBookTitle, careState.mood, streakDays, petReaction) {
        ReadingGame.petDialogueLine(pet.name, latestBookTitle, careState.mood, streakDays)
    }
    val portraitSize = if (wide) 96.dp else 78.dp

    PixelPanelSurface(
        modifier = Modifier.fillMaxWidth(),
        containerColor = scheme.surface,
        borderColor = Brass,
        onClick = onOpenCompanion
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (wide) 14.dp else 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(portraitSize)
                    .background(Color(0xFF1E162B))
                    .border(2.dp, Brass)
                    .clickable {
                        ReadingGame.petPet(context)
                        PixelSfxEngine.play(context, SfxTone.PET_PURR)
                        petReaction++
                        onPetStateChanged()
                    },
                contentAlignment = Alignment.Center
            ) {
                PixelDitherBackdrop(
                    modifier = Modifier.matchParentSize(),
                    tint = Brass.copy(alpha = 0.08f)
                )
                if (activeAura != PetAura.NONE) {
                    PixelAuraCanvas(
                        auraId = activeAura.id,
                        animated = !reducedMotion,
                        modifier = Modifier.matchParentSize()
                    )
                }
                CompanionPortrait(
                    pet = pet,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    animated = !reducedMotion,
                    reducedMotion = reducedMotion,
                    reactionKey = petReaction,
                    accessoryId = accessoryId
                )
                PixelPetActivityProps(
                    showCrystal = evoStage >= 2,
                    modifier = Modifier.matchParentSize(),
                    steamFrame = petReaction
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = pet.name,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = scheme.onSurface,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .background(scheme.primaryContainer)
                            .border(1.dp, scheme.outline)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "POZ. ${level.level} · $rankTitle",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onPrimaryContainer,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF281F36))
                            .border(1.dp, Brass)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = evoTitle,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFE594),
                            maxLines = 1
                        )
                    }
                    Row(
                        modifier = Modifier
                            .background(scheme.tertiaryContainer)
                            .border(1.dp, Brass)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.SPARK,
                            tint = scheme.onTertiaryContainer,
                            secondaryTint = Brass,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "$effectiveSparks",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onTertiaryContainer
                        )
                    }
                }
                PixelSpeechBubble(
                    text = dialogue,
                    modifier = Modifier.fillMaxWidth()
                )
                PixelSegmentedProgress(
                    fraction = level.fraction,
                    modifier = Modifier.fillMaxWidth().height(9.dp),
                    segments = 14
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PixelRpgChip(
                        label = "Głaszcz",
                        selected = false,
                        leadingIcon = PixelIconKind.HEART,
                        onClick = {
                            ReadingGame.petPet(context)
                            PixelSfxEngine.play(context, SfxTone.PET_PURR)
                            petReaction++
                            onPetStateChanged()
                        }
                    )
                    PixelRpgChip(
                        label = "Zmień kapelusz",
                        selected = accessoryId.isNotBlank(),
                        leadingIcon = PixelIconKind.CROWN,
                        onClick = {
                            ReadingGame.cycleEquippedAccessory(context)
                            petReaction++
                            onPetStateChanged()
                        }
                    )
                    if (canClaimGift) {
                        PixelRpgChip(
                            label = "[!] Dar",
                            selected = true,
                            leadingIcon = PixelIconKind.SPARK,
                            onClick = {
                                claimHomeDailyPetGift(context, pet.unlockLevel)
                                petReaction++
                                onPetStateChanged()
                            }
                        )
                    }
                    val extras = buildString {
                        append("Dziś $todayMinutes/$goalMinutes min · Książki: $bookCount")
                        if (equippedRelicsCount > 0) append(" · Relikty: $equippedRelicsCount")
                        if (activeAura != PetAura.NONE) append(" · ${activeAura.label}")
                    }
                    Text(
                        text = extras,
                        fontSize = 10.sp,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            PixelRpgButton(
                text = "Klub RPG",
                onClick = onOpenCompanion,
                icon = PixelIconKind.COMPANION,
                primary = false
            )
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
        drawRect(Color(0xFFC88D56), Offset.Zero, Size(size.width, u))
        drawRect(Color(0xFF7D4E2D), Offset(0f, u), Size(size.width, (size.height - 2f * u).coerceAtLeast(u)))
        drawRect(Color(0xFF472814), Offset(0f, size.height - u), Size(size.width, u))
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
        if (showBrassPlate && size.width >= u * 16f) {
            val plateW = (u * 8f).coerceAtMost(size.width * 0.22f)
            val plateX = (size.width - plateW) / 2f
            val plateY = (size.height - u * 3f).coerceAtLeast(u) / 2f
            drawRect(Color(0xFF4A2E14), Offset(plateX - u * 0.5f, plateY - u * 0.5f), Size(plateW + u, u * 3f + u))
            drawRect(Color(0xFFD6A449), Offset(plateX, plateY), Size(plateW, u * 3f))
            drawRect(Color(0xFFF6D98D), Offset(plateX, plateY), Size(plateW, u))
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
    readingProgress: Float? = null,
    rewardLevel: ReaderLevel = ReadingRewards.progress(0L),
    streakDays: Int = 0,
    onPetStateChanged: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val skin = LocalUiSkin.current
    val deskPalette = when (LocalUiPalette.current) {
        1 -> listOf(Color(0xFF342242), Color(0xFF4F3462), Color(0xFF6B4B7D))
        2 -> listOf(Color(0xFF3D2A1B), Color(0xFF5A3F29), Color(0xFF77553B))
        3 -> listOf(Color(0xFF13332C), Color(0xFF1E5045), Color(0xFF2E7162))
        4 -> listOf(Color(0xFF4D211D), Color(0xFF75352E), Color(0xFF984B42))
        5 -> listOf(Color(0xFF1C264A), Color(0xFF2D3E6E), Color(0xFF425992))
        6 -> listOf(Color(0xFF4B3414), Color(0xFF704E20), Color(0xFF966C30))
        7 -> listOf(Color(0xFF1D3B2C), Color(0xFF2E5943), Color(0xFF43775D))
        8 -> listOf(Color(0xFF30244D), Color(0xFF4A3873), Color(0xFF67519A))
        9 -> listOf(Color(0xFF103A47), Color(0xFF185669), Color(0xFF26768D))
        10 -> listOf(Color(0xFF522033), Color(0xFF7A324D), Color(0xFFA04869))
        11 -> listOf(Color(0xFF1D3525), Color(0xFF2E513A), Color(0xFF437052))
        else -> when (skin) {
            AppUiSkin.RETRO_EINK_DITHER -> listOf(Color(0xFF3E141B), Color(0xFF5D2029), Color(0xFF7B2E38))
            AppUiSkin.CLASSIC_EDITORIAL -> listOf(Color(0xFF173524), Color(0xFF234F37), Color(0xFF316C4C))
            else -> listOf(Color(0xFF3A2313), Color(0xFF56341C), Color(0xFF704525))
        }
    }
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
    var petReaction by remember { mutableIntStateOf(0) }
    val accessoryId = remember(petReaction, selectedPetLevel, rewardLevel.level) {
        ReadingGame.equippedAccessory(context)
    }
    val equippedAura = remember(petReaction, selectedPetLevel, rewardLevel.level) {
        ReadingGame.equippedAura(context)
    }
    val careState = remember(petReaction, selectedPetLevel, rewardLevel.level) {
        ReadingGame.petCareState(context)
    }
    val canClaimGift = remember(petReaction, selectedPetLevel, rewardLevel.level) {
        ReadingGame.canClaimDailyPetGift(context)
    }
    val effectiveLevel = maxOf(rewardLevel.level, selectedPetLevel)
    val evoStage = ReadingGame.petEvolutionStage(effectiveLevel)
    val evoTitle = ReadingGame.petEvolutionTitle(effectiveLevel)
    val dialogue = remember(pet.name, book.title, careState.mood, streakDays, petReaction) {
        ReadingGame.petDialogueLine(pet.name, book.title, careState.mood, streakDays)
    }
    val deskBorder = Color(0xFF6E4322)
    val deskTrim = Color(0xFFE6C27A)
    val goldButtonScheme = MaterialTheme.colorScheme.copy(
        primary = Color(0xFFE5B856),
        onPrimary = Color(0xFF23150B),
        outline = Color(0xFF472C19)
    )

    PixelPanelSurface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (wide) 288.dp else 258.dp),
        skin = skin,
        containerColor = deskPalette.first(),
        borderColor = deskBorder,
        shadowColor = Color.Black.copy(alpha = 0.45f),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (wide) 274.dp else 244.dp)
                    .background(Brush.horizontalGradient(deskPalette))
                    .drawBehind {
                        val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
                        drawRect(deskTrim.copy(alpha = 0.45f), Offset.Zero, Size(size.width, u))
                        val step = 28.dp.toPx()
                        var y = step
                        while (y < size.height) {
                            drawRect(Color.Black.copy(alpha = 0.16f), Offset(0f, y), Size(size.width, 2f))
                            drawRect(Color(0xFFFFE9BE).copy(alpha = 0.05f), Offset(0f, y + 2f), Size(size.width, 1f))
                            y += step
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                PixelDitherBackdrop(
                    modifier = Modifier.matchParentSize(),
                    tint = Color(0xFFFFF2D6).copy(alpha = 0.035f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (wide) 20.dp else 12.dp,
                            end = if (wide) 20.dp else 12.dp,
                            top = if (wide) 14.dp else 10.dp,
                            bottom = if (wide) 12.dp else 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(Color.Black.copy(alpha = 0.34f))
                                    .border(1.5.dp, deskTrim.copy(alpha = 0.78f)),
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIcon16(
                                    kind = PixelIconKind.CANDLE,
                                    tint = if (readToday) ParchmentInk else Color(0xFF9AA3B5),
                                    secondaryTint = if (readToday) Color(0xFFFFA834) else Color(0xFF566073),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "TERAZ CZYTASZ",
                                color = ParchmentInk,
                                letterSpacing = 1.0.sp,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (wide) {
                                Text(
                                    text = if (readToday) "• ŚWIECA PŁONIE" else "• BIURKO SKRYBY",
                                    color = deskTrim,
                                    letterSpacing = 0.7.sp,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = book.title,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (wide) 22.sp else 16.sp,
                            lineHeight = if (wide) 27.sp else 20.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = Color(0xFFFFF4DC)
                        )
                        Text(
                            text = book.author.ifBlank { "Nieznany autor" },
                            fontSize = 12.sp,
                            color = Color(0xFFE5D2B2),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 5.dp)
                        ) {
                            Text(
                                text = when (book.format.lowercase()) {
                                    "pdf" -> if (wide) "PDF  •  STRONA ${book.pdfPage + 1}" else "PDF • STR. ${book.pdfPage + 1}"
                                    "cbz" -> if (wide) "CBZ  •  STRONA ${book.pdfPage + 1}" else "CBZ • STR. ${book.pdfPage + 1}"
                                    else -> if (wide) "${book.format.uppercase()}  •  ROZDZIAŁ ${book.chapter + 1}" else "${book.format.uppercase()} • R.${book.chapter + 1}"
                                },
                                fontSize = if (wide) 10.sp else 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = deskTrim,
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF281F36).copy(alpha = 0.85f))
                                    .border(1.dp, deskTrim.copy(alpha = 0.80f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "${(book.chapter + 1) * 5} XP",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFE594),
                                    maxLines = 1
                                )
                            }
                        }
                        PixelSegmentedProgress(
                            fraction = estimatedProgress,
                            modifier = Modifier.fillMaxWidth().height(11.dp),
                            segments = if (wide) 16 else 10,
                            activeColor = deskTrim,
                            trackColor = Color.Black.copy(alpha = 0.38f),
                            borderColor = deskTrim.copy(alpha = 0.80f)
                        )
                        val actionControls: @Composable () -> Unit = {
                            MaterialTheme(colorScheme = goldButtonScheme) {
                                PixelRpgButton(
                                    text = "Czytaj dalej",
                                    onClick = onClick,
                                    icon = PixelIconKind.BOOK,
                                    primary = true
                                )
                            }
                            if (canClaimGift) {
                                Row(
                                    modifier = Modifier
                                        .background(Color(0xFF281F36))
                                        .border(1.5.dp, Color(0xFFE5BC54))
                                        .clickable {
                                            claimHomeDailyPetGift(context, pet.unlockLevel)
                                            petReaction++
                                            onPetStateChanged()
                                        }
                                        .padding(horizontal = 7.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.SPARK,
                                        tint = Color(0xFFFFE594),
                                        secondaryTint = Color(0xFFE5BC54),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "[!] Dar (+10✦)",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFFE594),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (wide) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) { actionControls() }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { actionControls() }
                        }
                    }
                    Spacer(Modifier.width(if (wide) 14.dp else 8.dp))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(if (wide) 12.dp else 6.dp)
                    ) {
                        // Prominent Large Companion Sanctuary Showcase (126.dp tablet, 96.dp phone)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PixelSpeechBubble(
                                text = dialogue,
                                modifier = Modifier.width(if (wide) 174.dp else 102.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(if (wide) 126.dp else 96.dp)
                                    .background(Color(0xFF1D152B).copy(alpha = 0.90f))
                                    .border(2.5.dp, deskTrim)
                                    .clickable {
                                        ReadingGame.petPet(context)
                                        PixelSfxEngine.play(context, SfxTone.PET_PURR)
                                        petReaction++
                                        onPetStateChanged()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PixelDitherBackdrop(
                                    modifier = Modifier.matchParentSize(),
                                    tint = deskTrim.copy(alpha = 0.08f)
                                )
                                if (equippedAura != PetAura.NONE) {
                                    PixelAuraCanvas(
                                        auraId = equippedAura.id,
                                        animated = !reducedMotion,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                                CompanionPortrait(
                                    pet = pet,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (wide) 6.dp else 4.dp),
                                    animated = !reducedMotion,
                                    reducedMotion = reducedMotion,
                                    reactionKey = petReaction,
                                    accessoryId = accessoryId
                                )
                                PixelPetActivityProps(
                                    showCrystal = evoStage >= 2,
                                    modifier = Modifier.matchParentSize(),
                                    steamFrame = petReaction
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(if (wide) 22.dp else 18.dp)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .border(1.dp, deskTrim.copy(alpha = 0.75f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelInkwellAndQuill(Modifier.size(if (wide) 16.dp else 13.dp))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF1F182C).copy(alpha = 0.92f))
                                    .border(1.dp, deskTrim.copy(alpha = 0.85f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (wide) "${pet.name} · $evoTitle" else "${pet.name} · ♥${careState.mood}%",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFEEBD),
                                    maxLines = 1
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(if (wide) 124.dp else 72.dp)
                                .height(if (wide) 182.dp else 112.dp)
                                .border(2.dp, deskTrim.copy(alpha = 0.85f)),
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
        fontFamily = FontFamily.Monospace,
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

@Composable
private fun PixelLibraryRatingBadge(
    rating: Int,
    modifier: Modifier = Modifier
) {
    val clamped = rating.coerceIn(1, 5)
    Row(
        modifier = modifier
            .background(Color(0xFF281F36))
            .border(1.dp, Brass)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Canvas(Modifier.size(9.dp)) {
            val u = size.minDimension / 7f
            fun px(x: Int, y: Int, w: Int, h: Int, c: Color) {
                drawRect(c, Offset(x * u, y * u), Size(w * u + 0.3f, h * u + 0.3f))
            }
            val gold = Color(0xFFE5BC54)
            val glint = Color(0xFFFFF5B8)
            px(3, 0, 1, 7, gold)
            px(0, 3, 7, 1, gold)
            px(2, 1, 3, 5, gold)
            px(1, 2, 5, 3, gold)
            px(3, 1, 1, 2, glint)
            px(2, 2, 1, 1, glint)
        }
        Text(
            text = "$clamped/5",
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFFE594),
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PixelBookSpine(
    book: LocalBook,
    status: ReadingStatus = ReadingStatus.PLANNED,
    rating: Int? = null,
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
        Color(0xFF3B151D) to Color(0xFFF3DEC0)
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
                PixelWaxSeal(status = status, modifier = Modifier.size(12.dp))
                if (isFavorite) {
                    Box(Modifier.size(6.dp).background(Color(0xFFFFB28B)))
                }
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(goldBand))
            if (seriesTag.isNotEmpty()) {
                Text(
                    text = seriesTag,
                    color = goldBand,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            VerticalSpineText(
                text = book.title.ifBlank { "Książka" },
                color = Color(0xFFF6E7CE)
            )
        }

        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PixelSegmentedProgress(
                fraction = estimateBookTomeProgress(book, status),
                modifier = Modifier.fillMaxWidth().height(4.dp),
                segments = 4,
                activeColor = goldBand,
                trackColor = Color.Black.copy(alpha = 0.35f),
                borderColor = goldBand.copy(alpha = 0.7f)
            )
            if (rating != null && rating in 1..5) {
                Text(
                    text = "★$rating/5",
                    color = Color(0xFFFFE594),
                    fontSize = 6.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
            Text(
                text = "${(book.chapter + 1) * 5} XP",
                color = goldBand,
                fontSize = 6.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Box(Modifier.fillMaxWidth().height(2.dp).background(goldBand))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(goldBand)
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = book.format.trim().ifEmpty { "TXT" }.uppercase().take(4),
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
            .border(1.dp, Color.Black.copy(alpha = 0.40f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(4.dp).background(contentColor))
        Text(
            text = label,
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
    books: List<LocalBook>,
    db: LibraryDb,
    todaySeconds: Long,
    dailyGoalMinutes: Int,
    recentDailySeconds: List<Long> = emptyList(),
    rewardLevel: ReaderLevel = ReadingRewards.progress(0L),
    selectedPetLevel: Int = 1,
    onChoosePet: (Int) -> Unit = {},
    showCompanion: Boolean = false,
    reducedMotion: Boolean = false,
    equippedRelicsCount: Int = 0,
    equippedAura: PetAura = PetAura.NONE,
    pixelCovers16Bit: Boolean? = null,
    onPixelCovers16Bit: ((Boolean) -> Unit)? = null,
    onOpen: (LocalBook) -> Unit,
    onImport: () -> Unit,
    remove: (LocalBook) -> Unit,
    onMetadataUpdated: () -> Unit,
    onOpenCompanion: () -> Unit = {},
    bookReviews: Map<String, BookReview> = emptyMap(),
    onBookFinishedCelebrate: (LocalBook, Boolean) -> Unit = { _, _ -> },
    onEditReview: (LocalBook) -> Unit = {},
    onExportQuoteCardPng: (ReaderNote, LocalBook?) -> Unit = { _, _ -> },
    dueFlashcardCount: Int = 0,
    totalFlashcardCount: Int = 0,
    onOpenVocabGrimoire: () -> Unit = {}
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    var filter by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Wszystkie") }
    val libraryContext = androidx.compose.ui.platform.LocalContext.current
    val libraryPrefs = remember(libraryContext) {
        libraryContext.getSharedPreferences("library_view", android.content.Context.MODE_PRIVATE)
    }
    var localPixelCovers by remember(libraryContext) {
        mutableStateOf(LocalCoverThumbnails.isPixelCoversEnabled(libraryContext))
    }
    val effectivePixelCovers = pixelCovers16Bit ?: localPixelCovers
    fun togglePixelCovers() {
        val next = !effectivePixelCovers
        localPixelCovers = next
        LocalCoverThumbnails.setPixelCoversEnabled(libraryContext, next)
        onPixelCovers16Bit?.invoke(next)
    }
    var sort by remember {
        mutableStateOf(
            libraryPrefs.getString("sort", "Ostatnio dodane").orEmpty()
                .takeIf { it in listOf("Ostatnio dodane", "Ostatnio czytane", "Tytuł A–Z", "Autor A–Z", "Seria i tom") }
                ?: "Ostatnio dodane"
        )
    }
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
    var dramatisBook by remember { mutableStateOf<LocalBook?>(null) }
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
        LibraryShelf.arrange(
            books, "", underlying, sort,
            title = { it.title }, author = { it.author }, format = { it.format },
            lastReadAt = { it.lastReadAt }, addedAt = { it.addedAt }
        ).filter { book ->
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
            putExtra(
                Intent.EXTRA_SUBJECT,
                if (asJson) "Librarium — notatki (JSON)" else "Librarium — notatki (Markdown)"
            )
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, "Eksportuj notatki"))
    }
    CompositionLocalProvider(LocalPixelCovers16Bit provides effectivePixelCovers) {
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
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(
                start = if (wide) 32.dp else 18.dp,
                end = if (wide) 32.dp else 18.dp,
                bottom = 42.dp
            )
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            PageHeading("Księgozbiór", "Moja biblioteka.", "Wróć do lektury lub dodaj nową książkę.")
                        }
                        Spacer(Modifier.width(10.dp))
                        PixelRpgIconButton(
                            icon = PixelIconKind.PLUS,
                            contentDescription = "Dodaj książkę",
                            onClick = onImport,
                            active = true,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                    val streakDays = remember(recentDailySeconds, goal) {
                        if (recentDailySeconds.isEmpty()) 0
                        else ReadingInsights.from(recentDailySeconds, goal).currentStreakDays
                    }
                    if (recent != null) {
                        Spacer(Modifier.height(4.dp))
                        ContinueReadingCard(
                            book = recent,
                            onClick = { onOpen(recent) },
                            wide = wide,
                            readToday = todaySeconds > 0L,
                            selectedPetLevel = selectedPetLevel,
                            reducedMotion = reducedMotion,
                            readingProgress = if (readingStatuses[recent.id] == ReadingStatus.FINISHED) 1f else null,
                            rewardLevel = rewardLevel,
                            streakDays = streakDays,
                            onPetStateChanged = onMetadataUpdated
                        )
                        Spacer(Modifier.height(10.dp))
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
                            latestBookTitle = recent?.title.orEmpty(),
                            streakDays = streakDays,
                            onPetStateChanged = onMetadataUpdated,
                            onOpenCompanion = onOpenCompanion
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Twoje książki",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Wyświetlane: ${filtered.size} z ${books.size}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    PixelRpgSearchBar(
                        value = filter,
                        onValueChange = { filter = it },
                        placeholder = "Szukaj po tytule, autorze, serii lub tagu",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(
                            "Wszystkie", "Czytam", "Do przeczytania", "Przeczytane", "Ulubione",
                            "EPUB", "PDF", "FB2", "MOBI/AZW", "CBZ", "TXT/HTML"
                        ).forEach { option ->
                            PixelRpgChip(
                                label = option,
                                selected = category == option,
                                onClick = { category = option }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        PixelRpgChip(
                            label = "Wszystkie półki",
                            selected = collectionFilter == null,
                            onClick = { collectionFilter = null }
                        )
                        collections.forEach { shelf ->
                            PixelRpgChip(
                                label = "${shelf.name} (${shelf.bookCount})",
                                selected = collectionFilter == shelf.id,
                                onClick = { collectionFilter = shelf.id },
                                leadingIcon = PixelIconKind.FOLDER
                            )
                        }
                        availableSeries.forEach { seriesName ->
                            PixelRpgChip(
                                label = "Seria: $seriesName",
                                selected = seriesFilter == seriesName,
                                onClick = { seriesFilter = if (seriesFilter == seriesName) null else seriesName },
                                leadingIcon = PixelIconKind.BOOK
                            )
                        }
                        PixelRpgButton(
                            text = "Zarządzaj",
                            onClick = { showCollections = true },
                            icon = PixelIconKind.FOLDER,
                            primary = false
                        )
                        PixelRpgButton(
                            text = "Dziennik notatek",
                            onClick = { showJournal = true },
                            icon = PixelIconKind.SCROLL,
                            primary = false
                        )
                        val grimoireDueCount = remember(books, dueFlashcardCount, totalFlashcardCount) {
                            db.dueFlashcardCount()
                        }
                        val grimoireTotalCount = remember(books, dueFlashcardCount, totalFlashcardCount) {
                            db.flashcardCount()
                        }
                        val grimoirePillCount = if (grimoireDueCount > 0) grimoireDueCount else grimoireTotalCount
                        PixelRpgChip(
                            label = "Grimuar · $grimoirePillCount",
                            selected = grimoireDueCount > 0,
                            onClick = onOpenVocabGrimoire,
                            leadingIcon = PixelIconKind.DICTIONARY
                        )
                    }
                    if (multiSelect) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = "${selectedIds.size} zazn.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            PixelRpgButton(
                                text = "Zaznacz widoczne",
                                onClick = { selectedIds = filtered.map { it.id }.toSet() },
                                primary = false
                            )
                            ReadingStatus.entries.forEach { status ->
                                PixelRpgButton(
                                    text = status.label,
                                    enabled = selectedIds.isNotEmpty(),
                                    primary = false,
                                    onClick = {
                                        val chosenIds = selectedIds.toList()
                                        var anyAwarded = false
                                        chosenIds.forEach { id ->
                                            db.setReadingStatus(id, status)
                                            if (status == ReadingStatus.FINISHED) {
                                                if (ReadingGame.recordBookFinished(context, id)) {
                                                    anyAwarded = true
                                                }
                                            }
                                        }
                                        reloadOrganizer()
                                        onMetadataUpdated()
                                        if (status == ReadingStatus.FINISHED) {
                                            val firstFinished = books.firstOrNull { it.id in chosenIds }
                                            if (firstFinished != null) {
                                                onBookFinishedCelebrate(firstFinished, anyAwarded)
                                            }
                                        }
                                        selectedIds = emptySet()
                                        multiSelect = false
                                    }
                                )
                            }
                            Box {
                                PixelRpgButton(
                                    text = "Dodaj do półki",
                                    onClick = { bulkShelfMenu = true },
                                    enabled = selectedIds.isNotEmpty() && collections.isNotEmpty(),
                                    icon = PixelIconKind.FOLDER,
                                    primary = false
                                )
                                DropdownMenu(
                                    expanded = bulkShelfMenu,
                                    onDismissRequest = { bulkShelfMenu = false },
                                    shape = RectangleShape,
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline)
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
                            PixelRpgButton(
                                text = "Do ulubionych",
                                onClick = {
                                    favoriteIds = favoriteIds + selectedIds
                                    shelfPrefs.edit { putStringSet("favorites", favoriteIds) }
                                    selectedIds = emptySet()
                                    multiSelect = false
                                },
                                enabled = selectedIds.isNotEmpty(),
                                icon = PixelIconKind.HEART,
                                primary = false
                            )
                            PixelRpgButton(
                                text = "Anuluj",
                                onClick = {
                                    multiSelect = false
                                    selectedIds = emptySet()
                                },
                                icon = PixelIconKind.CLOSE,
                                primary = false
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = if (wide) Modifier.fillMaxWidth()
                        else Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box {
                            PixelRpgButton(
                                text = sort,
                                onClick = { sortMenu = true },
                                icon = PixelIconKind.SORT,
                                primary = false
                            )
                            DropdownMenu(
                                expanded = sortMenu,
                                onDismissRequest = { sortMenu = false },
                                shape = RectangleShape,
                                containerColor = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                listOf("Ostatnio dodane", "Ostatnio czytane", "Tytuł A–Z", "Autor A–Z", "Seria i tom").forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            sort = option
                                            libraryPrefs.edit { putString("sort", option) }
                                            sortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        if (wide) Spacer(Modifier.weight(1f))
                        PixelRpgChip(
                            label = if (effectivePixelCovers) "16-bit" else "Oryg.",
                            selected = effectivePixelCovers,
                            onClick = { togglePixelCovers() }
                        )
                        PixelRpgButton(
                            text = if (multiSelect) "Anuluj wybór" else "Zaznacz",
                            onClick = {
                                multiSelect = !multiSelect
                                selectedIds = emptySet()
                            },
                            icon = PixelIconKind.CHECKLIST,
                            primary = multiSelect
                        )
                        ShelfDisplayMode.entries.forEach { mode ->
                            val active = shelfMode == mode
                            val icon = when (mode) {
                                ShelfDisplayMode.BOOKSHELF_LEDGE -> PixelIconKind.GRID
                                ShelfDisplayMode.PIXEL_SPINES -> PixelIconKind.SPINES
                                ShelfDisplayMode.GRIMOIRE_LIST -> PixelIconKind.LIST
                            }
                            PixelRpgIconButton(
                                icon = icon,
                                contentDescription = mode.label,
                                active = active,
                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                onClick = {
                                    shelfMode = mode
                                    libraryPrefs.edit(commit = true) {
                                        putString("shelfMode", mode.id)
                                        putBoolean("grid", mode != ShelfDisplayMode.GRIMOIRE_LIST)
                                    }
                                }
                            )
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.outline
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(35.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.LIBRARY,
                                tint = MaterialTheme.colorScheme.secondary,
                                secondaryTint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (books.isEmpty()) "Twoja półka czeka na pierwszą książkę" else "Nie znaleziono książek",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            if (books.isEmpty()) {
                                PixelRpgButton(
                                    text = "Dodaj książkę (EPUB, PDF, FB2, MOBI, AZW3, CBZ, TXT)",
                                    onClick = onImport,
                                    icon = PixelIconKind.PLUS,
                                    primary = true
                                )
                            } else {
                                Text(
                                    text = "Zmień filtr lub wpisaną frazę",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (shelfMode == ShelfDisplayMode.PIXEL_SPINES) {
                gridItems(spineRows, key = { row -> "spine-" + row.first().id }) { rowBooks ->
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        borderColor = MaterialTheme.colorScheme.outline
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 0.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                rowBooks.forEach { book ->
                                    PixelBookSpine(
                                        book = book,
                                        status = readingStatuses[book.id] ?: ReadingStatus.PLANNED,
                                        rating = bookReviews[book.id]?.rating,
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
                }
            } else {
                gridItems(filtered, key = { it.id }) { book ->
                    if (shelfMode == ShelfDisplayMode.BOOKSHELF_LEDGE) {
                        val bookStatus = readingStatuses[book.id] ?: ReadingStatus.PLANNED
                        val tomeProgress = estimateBookTomeProgress(book, bookStatus)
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
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BookmarkRibbonChip(
                                    label = ribbonLabel,
                                    accent = ribbonColor,
                                    contentColor = ParchmentInk
                                )
                                Row(
                                    modifier = Modifier.padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val reviewRating = bookReviews[book.id]?.rating
                                    if (reviewRating != null && reviewRating in 1..5) {
                                        PixelLibraryRatingBadge(rating = reviewRating)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .background(Color(0xFF281F36))
                                            .border(1.dp, Brass)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "${(book.chapter + 1) * 5} XP",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFFE594)
                                        )
                                    }
                                    PixelWaxSeal(
                                        status = bookStatus,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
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
                                        LocalBookCover(
                                            book = book,
                                            pixelCovers16Bit = effectivePixelCovers,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(0.71f)
                                                .border(1.5.dp, MaterialTheme.colorScheme.outline)
                                        )
                                        if (multiSelect) {
                                            PixelLibraryCheckbox(
                                                checked = book.id in selectedIds,
                                                onCheckedChange = { selectBook(book.id) },
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(4.dp)
                                            )
                                        }
                                        PixelRpgIconButton(
                                            icon = PixelIconKind.MORE,
                                            contentDescription = "Opcje książki",
                                            onClick = { menuFor = book },
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(32.dp)
                                        )
                                        PixelRpgIconButton(
                                            icon = if (isFav) PixelIconKind.HEART else PixelIconKind.HEART_OUTLINE,
                                            contentDescription = if (isFav) "Usuń z ulubionych" else "Dodaj do ulubionych",
                                            onClick = { toggleFavorite(book.id) },
                                            active = isFav,
                                            tint = if (isFav) Color(0xFFE05246) else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .size(32.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(9.dp))
                                    Text(
                                        text = book.title,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (wide) 14.sp else 13.sp,
                                        lineHeight = if (wide) 18.sp else 17.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = book.author.ifBlank { "Nieznany autor" },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (book.series.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        val seriesNum = if (book.seriesIndex > 0) " #${book.seriesIndex.toString().removeSuffix(".0")}" else ""
                                        Box(
                                            modifier = Modifier
                                                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "${book.series.trim()}$seriesNum",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    PixelSegmentedProgress(
                                        fraction = tomeProgress,
                                        modifier = Modifier.fillMaxWidth().height(7.dp),
                                        segments = 8
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = book.format.uppercase(),
                                            fontSize = 9.sp,
                                            letterSpacing = 1.2.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = bookStatus.label,
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                                PixelOakShelfLedge(showBrassPlate = true)
                            }
                        }
                    } else {
                        val bookStatus = readingStatuses[book.id] ?: ReadingStatus.PLANNED
                        val tomeProgress = estimateBookTomeProgress(book, bookStatus)
                        val isFav = book.id in favoriteIds
                        PixelPanelSurface(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = MaterialTheme.colorScheme.outline,
                            onClick = {
                                if (multiSelect) selectBook(book.id) else onOpen(book)
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (multiSelect) {
                                    PixelLibraryCheckbox(
                                        checked = book.id in selectedIds,
                                        onCheckedChange = { selectBook(book.id) }
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                LocalBookCover(
                                    book = book,
                                    pixelCovers16Bit = effectivePixelCovers,
                                    modifier = Modifier
                                        .width(61.dp)
                                        .height(86.dp)
                                        .border(1.5.dp, MaterialTheme.colorScheme.outline)
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        PixelWaxSeal(
                                            status = bookStatus,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = book.title,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        val reviewRating = bookReviews[book.id]?.rating
                                        if (reviewRating != null && reviewRating in 1..5) {
                                            PixelLibraryRatingBadge(rating = reviewRating)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .background(Color(0xFF281F36))
                                                .border(1.dp, Brass)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "${(book.chapter + 1) * 5} XP",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFFE594)
                                            )
                                        }
                                    }
                                    Text(
                                        text = book.author.ifBlank { "Nieznany autor" },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                    if (book.series.isNotBlank()) {
                                        val seriesNum = if (book.seriesIndex > 0) " #${book.seriesIndex.toString().removeSuffix(".0")}" else ""
                                        Text(
                                            text = "Seria: ${book.series.trim()}$seriesNum",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    PixelSegmentedProgress(
                                        fraction = tomeProgress,
                                        modifier = Modifier.widthIn(max = 180.dp).fillMaxWidth().height(7.dp),
                                        segments = 10
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = book.format.uppercase() + " · " + bookStatus.label,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontSize = 10.sp
                                    )
                                }
                                PixelRpgIconButton(
                                    icon = if (isFav) PixelIconKind.HEART else PixelIconKind.HEART_OUTLINE,
                                    contentDescription = if (isFav) "Usuń z ulubionych" else "Dodaj do ulubionych",
                                    active = isFav,
                                    tint = if (isFav) Color(0xFFE05246) else MaterialTheme.colorScheme.secondary,
                                    onClick = { toggleFavorite(book.id) }
                                )
                                Spacer(Modifier.width(6.dp))
                                PixelRpgIconButton(
                                    icon = PixelIconKind.MORE,
                                    contentDescription = "Opcje",
                                    onClick = { menuFor = book }
                                )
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
        onStatusChange = { nextStatus ->
            val prevStatus = readingStatuses[chosen.id] ?: ReadingStatus.PLANNED
            db.setReadingStatus(chosen.id, nextStatus)
            val newlyFinished = nextStatus == ReadingStatus.FINISHED && prevStatus != ReadingStatus.FINISHED
            val awardedFinish = if (nextStatus == ReadingStatus.FINISHED) {
                ReadingGame.recordBookFinished(context, chosen.id)
            } else false
            reloadOrganizer()
            onMetadataUpdated()
            if (newlyFinished) {
                menuFor = null
                onBookFinishedCelebrate(chosen, awardedFinish)
            }
        },
        onMembership = { collectionId, include ->
            db.setBookInCollection(chosen.id, collectionId, include)
            reloadOrganizer()
        },
        onOpen = { menuFor = null; onOpen(chosen) },
        onRemove = { menuFor = null; confirmDelete = chosen },
        onExport = { shareNotes(chosen.id) },
        onExportJson = { shareNotes(chosen.id, asJson = true) },
        onDismiss = { menuFor = null },
        onEditMetadata = { menuFor = null; editingBook = chosen },
        bookReview = bookReviews[chosen.id],
        onOpenCompletionReview = {
            menuFor = null
            onEditReview(chosen)
        },
        onExportQuoteCard = { note ->
            onExportQuoteCardPng(note, chosen)
        },
        onOpenCharacters = {
            menuFor = null
            dramatisBook = chosen
        }
    )

    val activeDramatisBook = dramatisBook
    if (activeDramatisBook != null) {
        DramatisPersonaeDialog(
            db = db,
            bookId = activeDramatisBook.id,
            bookTitle = activeDramatisBook.title,
            currentChapter = activeDramatisBook.chapter,
            onDismiss = { dramatisBook = null }
        )
    }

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
        PixelRpgModalDialog(
            onDismiss = { editingBook = null },
            title = "Edytuj informacje o książce",
            subtitle = "Zmiany dotyczą tylko biblioteki Librarium. Oryginalny plik książki pozostaje bez zmian.",
            icon = PixelIconKind.EDIT,
            actions = {
                PixelRpgButton(
                    text = "Anuluj",
                    onClick = { editingBook = null },
                    primary = false
                )
                PixelRpgButton(
                    text = "Zapisz",
                    enabled = valid,
                    icon = PixelIconKind.SCROLL,
                    primary = true,
                    onClick = {
                        val extras = db.updateBookExtras(
                            currentEdit.id,
                            newSeries,
                            newSeriesIndex.toDoubleOrNull() ?: 0.0,
                            newTags.split(",")
                        )
                        if (extras && db.updateBookMetadata(currentEdit.id, newTitle, newAuthor)) {
                            editingBook = null
                            reloadOrganizer()
                            onMetadataUpdated()
                        } else {
                            saveError = true
                        }
                    }
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelRpgTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it.take(240); saveError = false },
                    label = if (!valid && newTitle.isBlank()) "Tytuł (wymagany)" else "Tytuł",
                    modifier = Modifier.fillMaxWidth()
                )
                PixelRpgTextField(
                    value = newAuthor,
                    onValueChange = { newAuthor = it.take(240); saveError = false },
                    label = "Autor",
                    modifier = Modifier.fillMaxWidth()
                )
                PixelRpgTextField(
                    value = newSeries,
                    onValueChange = { newSeries = it.take(220) },
                    label = "Seria (opcjonalnie)",
                    modifier = Modifier.fillMaxWidth()
                )
                PixelRpgTextField(
                    value = newSeriesIndex,
                    onValueChange = { newSeriesIndex = it.take(12) },
                    label = "Numer tomu (opcjonalnie)",
                    modifier = Modifier.fillMaxWidth()
                )
                PixelRpgTextField(
                    value = newTags,
                    onValueChange = { newTags = it.take(1000) },
                    label = "Tagi oddzielone przecinkami",
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
                if (saveError) {
                    Text(
                        text = "Nie udało się zapisać danych.",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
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
        books = books,
        onExport = { shareNotes() },
        onExportJson = { shareNotes(asJson = true) },
        onDismiss = { showJournal = false },
        onExportQuoteCard = { note ->
            val noteBook = books.firstOrNull { it.id == note.bookId }
            onExportQuoteCardPng(note, noteBook)
        }
    )
    val deleting = confirmDelete
    if (deleting != null) {
        PixelRpgModalDialog(
            onDismiss = { confirmDelete = null },
            title = "Usunąć książkę i plik?",
            icon = PixelIconKind.TRASH,
            maxWidth = 460.dp,
            actions = {
                PixelRpgButton(
                    text = "Anuluj",
                    onClick = { confirmDelete = null },
                    primary = false
                )
                PixelRpgButton(
                    text = "Usuń",
                    onClick = {
                        if (deleting.id in favoriteIds) toggleFavorite(deleting.id)
                        remove(deleting)
                        reloadOrganizer()
                        confirmDelete = null
                    },
                    icon = PixelIconKind.TRASH,
                    primary = true
                )
            }
        ) {
            Text(
                text = "Książka „${deleting.title}” wraz z lokalnym plikiem zostanie trwale usunięta.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** Crisp, asynchronous, offline covers with Coil's image memory cache and 16-bit procedural fallback. */
@Composable
internal fun LocalBookCover(
    book: LocalBook,
    modifier: Modifier,
    pixelCovers16Bit: Boolean = LocalPixelCovers16Bit.current
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lastModified = remember(book.filePath) { java.io.File(book.filePath).lastModified() }
    val cachedCover by produceState<java.io.File?>(
        initialValue = null, book.filePath, book.format, lastModified, pixelCovers16Bit
    ) {
        value = LocalCoverThumbnails.get(context, book, pixelized = pixelCovers16Bit)
    }
    Box(modifier) {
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
    ProceduralPixelBookCover(
        title = title,
        format = format,
        modifier = modifier,
        isSeries = isSeries
    )
}

@Composable
private fun PixelDuplicateSeal(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(Color(0xFF173D2B))
            .border(1.5.dp, Color(0xFF4CD98A))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "✓ MASZ NA PÓŁCE",
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFFA7F7C8),
            maxLines = 1
        )
    }
}

@Composable
private fun CatalogBookDetailsDialog(
    book: CatalogBook,
    duplicateBook: LocalBook?,
    mirrorHealth: MirrorHealth?,
    busy: Boolean,
    canDownload: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onOpenWebView: (String) -> Unit
) {
    val latencyText = when {
        mirrorHealth == null -> "Nie zmierzono"
        mirrorHealth.reachable -> "${mirrorHealth.latencyMs} ms (online)"
        else -> "Niedostępne"
    }
    val webTarget = book.detailsUrl ?: book.downloadUrl
    PixelRpgModalDialog(
        onDismiss = onDismiss,
        title = book.title,
        subtitle = book.author.ifBlank { "Nieznany autor" },
        icon = PixelIconKind.BOOK,
        maxWidth = 560.dp,
        actions = {
            if (!webTarget.isNullOrBlank() && webTarget.startsWith("https://", ignoreCase = true)) {
                PixelRpgButton(
                    text = "WebView",
                    onClick = {
                        onDismiss()
                        onOpenWebView(webTarget)
                    },
                    icon = PixelIconKind.DISCOVER,
                    primary = false
                )
            }
            PixelRpgButton(
                text = "Zamknij",
                onClick = onDismiss,
                primary = false
            )
            PixelRpgButton(
                text = "Pobierz",
                onClick = {
                    onDismiss()
                    onDownload()
                },
                icon = PixelIconKind.DOWNLOADS,
                primary = true,
                enabled = !busy && canDownload
            )
        }
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (duplicateBook != null) {
                PixelDuplicateSeal()
            }
            Text("Źródło: ${book.provider}", fontSize = 12.sp)
            Text("Format: ${book.format.uppercase()} · Język: ${book.language.ifBlank { "—" }}", fontSize = 12.sp)
            Text("Rozmiar: ${book.fileSize.ifBlank { "—" }}", fontSize = 12.sp)
            Text(
                text = "Opóźnienie lustra: $latencyText",
                fontSize = 12.sp,
                color = if (mirrorHealth?.reachable == true) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = book.description.ifBlank { "Brak dodatkowego opisu dla tego wydania." },
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PixelMirrorHealthPlaque(
    host: String,
    reachable: Boolean,
    latencyMs: Long,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ledColor = if (reachable) Color(0xFF43B56C) else Color(0xFFD9534F)
    val label = if (reachable) "$host · $latencyMs ms" else "$host · offline"
    Row(
        modifier = Modifier
            .background(scheme.surfaceVariant)
            .border(1.5.dp, if (reachable) scheme.primary else scheme.outline)
            .clickable(enabled = reachable, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(ledColor)
                .border(1.dp, Color.Black.copy(alpha = 0.45f))
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (reachable) scheme.onSurface else scheme.error
        )
    }
}

@Composable
private fun DiscoverScreen(
    db: LibraryDb,
    libraryBooks: List<LocalBook>,
    remote: RemoteCatalog,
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
    val opds = remember { OpdsCatalog() }
    val shadow = remember { ShadowCatalogClient() }
    val annaClient = remember { AnnaArchiveClient() }
    val catalogPrefs = remember(context) {
        context.getSharedPreferences(CATALOG_PREFS, android.content.Context.MODE_PRIVATE)
    }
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
    var recentQueries by remember(catalogPrefs) {
        mutableStateOf(loadRecentCatalogQueries(catalogPrefs))
    }
    var wishlistItems by remember(db) { mutableStateOf(db.wishlistItems()) }
    var wishlistExpanded by remember { mutableStateOf(false) }
    var showAddWishlistDialog by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<CatalogBook>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var accountBusy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var zMirrorHealth by remember { mutableStateOf<List<MirrorHealth>>(emptyList()) }
    var annaMirrorHealth by remember { mutableStateOf<List<MirrorHealth>>(emptyList()) }
    var probingMirrors by remember { mutableStateOf(false) }
    var selectedDetailBook by remember { mutableStateOf<CatalogBook?>(null) }
    fun reloadWishlist() {
        wishlistItems = db.wishlistItems()
    }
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
                } finally {
                    accountBusy = false
                }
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
                        } finally {
                            accountBusy = false
                        }
                    }
                }
            }
            else -> download(b)
        }
    }
    fun search(overrideQuery: String? = null) {
        val activeQuery = (overrideQuery ?: query).trim()
        if (activeQuery.isEmpty()) return
        if (overrideQuery != null) query = activeQuery
        recentQueries = saveRecentCatalogQuery(catalogPrefs, activeQuery)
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
                    0 -> UnifiedBookSearch.search(
                        query = activeQuery,
                        remote = remote,
                        opdsTemplate = opdsTemplate,
                        annaDomain = annaDomain,
                        zDomain = zDomain,
                        zSession = zSession,
                        annaClient = annaClient,
                        shadowClient = shadow
                    )
                    1 -> remote.searchGutenberg(activeQuery)
                    2 -> remote.searchWolneLektury(activeQuery)
                    3 -> remote.searchOpenLibrary(activeQuery)
                    4 -> opds.search(opdsTemplate, activeQuery, opdsUser, opdsPassword)
                    5 -> shadow.search(effectiveZHost(), activeQuery, zSession)
                    6 -> annaClient.search(
                        query = activeQuery,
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
                "Gildia Poszukiwaczy Zwojów",
                "Odkryj coś nowego.",
                "Wyszukuj w otwartych bibliotekach, OPDS, Z-Library i Anna’s Archive."
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sources.forEachIndexed { index, label ->
                PixelRpgChip(
                    label = label,
                    selected = selected == index,
                    onClick = { selected = index; results = emptyList(); error = ""; status = "" },
                    leadingIcon = if (selected == index) PixelIconKind.DISCOVER else null
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelRpgSearchBar(
                value = query,
                onValueChange = { query = it },
                placeholder = "Tytuł, autor lub ISBN...",
                modifier = Modifier.weight(1f),
                onSearchAction = { search() }
            )
            PixelRpgButton(
                text = "Szukaj",
                onClick = { search() },
                icon = PixelIconKind.DISCOVER,
                primary = true
            )
        }
        if (recentQueries.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Ostatnie:",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                recentQueries.forEach { past ->
                    PixelRpgChip(
                        label = past,
                        selected = query.trim().equals(past, ignoreCase = true),
                        leadingIcon = PixelIconKind.SEARCH,
                        onClick = { search(past) }
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelRpgChip(
                label = if (wishlistExpanded) "Poszukiwane Zwoje (${wishlistItems.size}) ▲"
                else "Poszukiwane Zwoje (${wishlistItems.size}) ▼",
                selected = wishlistExpanded,
                leadingIcon = PixelIconKind.SCROLL,
                onClick = { wishlistExpanded = !wishlistExpanded }
            )
            PixelRpgButton(
                text = "+ Dodaj ręcznie",
                onClick = { showAddWishlistDialog = true },
                icon = PixelIconKind.PLUS,
                primary = false
            )
        }
        if (wishlistExpanded) {
            PixelPanelSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = Brass
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Poszukiwane Zwoje (Lista życzeń)",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Kliknij „Szukaj”, aby od razu przeszukać katalogi.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        PixelRpgButton(
                            text = "Dodaj",
                            onClick = { showAddWishlistDialog = true },
                            icon = PixelIconKind.PLUS,
                            primary = false
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (wishlistItems.isEmpty()) {
                        Text(
                            text = "Brak zapisanych tytułów. Dodaj książkę ręcznie lub z wyników wyszukiwania.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            wishlistItems.forEach { wish: CatalogWishlistItem ->
                                val owned = LibraryDb.findDuplicateBook(libraryBooks, wish.title, wish.author)
                                PixelPanelSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = wish.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val sub = listOfNotNull(
                                                wish.author.takeIf { it.isNotBlank() },
                                                wish.format.takeIf { it.isNotBlank() }?.uppercase(),
                                                wish.sourceHint.takeIf { it.isNotBlank() }
                                            ).joinToString(" · ")
                                            if (sub.isNotBlank()) {
                                                Text(
                                                    text = sub,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (owned != null) {
                                                Spacer(Modifier.height(3.dp))
                                                PixelDuplicateSeal()
                                            }
                                        }
                                        PixelRpgButton(
                                            text = "Szukaj",
                                            onClick = { search(wish.title) },
                                            icon = PixelIconKind.SEARCH,
                                            primary = true
                                        )
                                        PixelRpgIconButton(
                                            icon = PixelIconKind.TRASH,
                                            contentDescription = "Usuń z listy życzeń",
                                            tint = MaterialTheme.colorScheme.error,
                                            onClick = {
                                                db.removeWishlistItem(wish.id)
                                                reloadWishlist()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (selected == 4 && opdsTemplate.isBlank()) {
            Text(
                text = "Podaj szablon wyszukiwania OPDS w Ustawieniach z parametrem {searchTerms}.",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp),
                fontSize = 12.sp
            )
        }
        if (selected == 4 && opdsTemplate.isNotBlank()) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Calibre-Web / prywatny katalog OPDS — opcjonalne logowanie HTTP Basic przez HTTPS.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PixelRpgTextField(
                        value = opdsUser,
                        onValueChange = { opdsUser = it.take(200) },
                        label = "Login OPDS (opcjonalny)",
                        modifier = Modifier.fillMaxWidth()
                    )
                    PixelRpgTextField(
                        value = opdsPassword,
                        onValueChange = { opdsPassword = it },
                        label = "Hasło OPDS",
                        isPassword = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (selected == 5) {
            val zHost = effectiveZHost()
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CatalogCredentialsStore.KNOWN_ZLIBRARY_HOSTS.forEach { host ->
                            PixelRpgChip(
                                label = host,
                                selected = zHost.equals(host, ignoreCase = true),
                                onClick = { onZDomainUpdated(host); status = "Wybrano lustro: $host" }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelRpgButton(
                            text = "Loguj w przeglądarce",
                            onClick = {
                                onOpenBrowserSheet("https://$zHost", "Z-Library", query.ifBlank { "Z-Library" })
                            },
                            icon = PixelIconKind.DISCOVER,
                            primary = true
                        )
                        PixelRpgButton(
                            text = if (probingMirrors) "Sprawdzam…" else "Sprawdź lustra",
                            enabled = !accountBusy && !probingMirrors,
                            icon = PixelIconKind.SPARK,
                            primary = false,
                            onClick = {
                                scope.launch {
                                    probingMirrors = true; error = ""
                                    status = "Sprawdzam opóźnienie luster Z-Library…"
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
                                    } finally {
                                        probingMirrors = false
                                    }
                                }
                            }
                        )
                    }
                    if (zMirrorHealth.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            zMirrorHealth.forEach { mh ->
                                val host = mh.mirrorUrl.removePrefix("https://")
                                PixelMirrorHealthPlaque(
                                    host = host,
                                    reachable = mh.reachable,
                                    latencyMs = mh.latencyMs,
                                    onClick = { onZDomainUpdated(host) }
                                )
                            }
                        }
                    }
                    ZLibraryAccountPanel(
                        connected = zSession != null,
                        busy = accountBusy,
                        onDiagnostics = {
                            scope.launch {
                                accountBusy = true; status = ""; error = ""
                                try {
                                    status = shadow.diagnostics(zHost)
                                } catch (e: Exception) {
                                    error = e.message ?: "Test EAPI nie powiódł się"
                                } finally {
                                    accountBusy = false
                                }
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
                                } finally {
                                    accountBusy = false
                                }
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
                                } finally {
                                    accountBusy = false
                                }
                            }
                        },
                        onDisconnect = {
                            onZSessionChanged(null)
                            status = "Sesja Z-Library zamknięta."
                        }
                    )
                }
            }
        }
        if (selected == 6) {
            val aHost = effectiveAnnaHost()
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS.forEach { host ->
                            PixelRpgChip(
                                label = host,
                                selected = aHost.equals(host, ignoreCase = true),
                                onClick = { onAnnaDomainUpdated(host); status = "Wybrano lustro: $host" }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        PixelRpgTextField(
                            value = annaMemberKey,
                            onValueChange = { onAnnaMemberKey(it) },
                            label = "Klucz członkowski Anna’s Archive (opcjonalny)",
                            isPassword = true,
                            modifier = Modifier.weight(1f)
                        )
                        PixelRpgButton(
                            text = "Przeglądarka",
                            onClick = {
                                val searchUrl = if (query.isBlank()) "https://$aHost"
                                else "https://$aHost/search?q=" + java.net.URLEncoder.encode(query.trim(), "UTF-8")
                                onOpenBrowserSheet(searchUrl, "Anna’s Archive", query.ifBlank { "Anna’s Archive" })
                            },
                            icon = PixelIconKind.DISCOVER,
                            primary = true
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelRpgButton(
                            text = if (probingMirrors) "Sprawdzam…" else "Sprawdź lustra",
                            enabled = !probingMirrors && !accountBusy,
                            icon = PixelIconKind.SPARK,
                            primary = false,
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
                                    } finally {
                                        probingMirrors = false
                                    }
                                }
                            }
                        )
                        annaMirrorHealth.forEach { mh ->
                            val host = mh.mirrorUrl.removePrefix("https://")
                            PixelMirrorHealthPlaque(
                                host = host,
                                reachable = mh.reachable,
                                latencyMs = mh.latencyMs,
                                onClick = { onAnnaDomainUpdated(host) }
                            )
                        }
                    }
                }
            }
        }
        if (status.isNotBlank()) {
            Text(
                text = status,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp),
                fontSize = 12.sp
            )
        }
        if (accountBusy || searching || probingMirrors) {
            PixelSegmentedProgress(
                fraction = 0.65f,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 4.dp)
                    .height(12.dp),
                segments = 18
            )
        }
        if (error.isNotBlank()) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                fontSize = 12.sp
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Język:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CatalogLanguageFilter.entries.forEach { choice ->
                val chipLabel = if (choice == CatalogLanguageFilter.EN) "English" else choice.label
                PixelRpgChip(
                    label = chipLabel,
                    selected = languageFilter == choice,
                    onClick = { languageFilter = choice }
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Format:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CatalogFormatFilter.entries.forEach { choice ->
                PixelRpgChip(
                    label = choice.label,
                    selected = formatFilter == choice,
                    onClick = { formatFilter = choice }
                )
            }
        }
        if (!searching && results.isEmpty() && error.isEmpty()) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.SCROLL,
                        tint = MaterialTheme.colorScheme.primary,
                        secondaryTint = Brass,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Wpisz tytuł lub autora i wybierz źródło wyszukiwania.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        val visibleResults = remember(results, languageFilter, formatFilter) {
            UnifiedBookSearch.filterResults(results, languageFilter, formatFilter)
        }
        if (results.isNotEmpty()) {
            Text(
                text = "Znaleziono ${visibleResults.size} wydań",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 5.dp)
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(visibleResults, key = { "${it.provider}-${it.id}-${it.format}" }) { b ->
                val canDownload = b.format.lowercase() in MultiFormatConverter.ALL_IMPORT_FORMATS &&
                    (b.downloadUrl != null || b.provider == "Z-Library" || b.provider == "Anna’s Archive")
                val duplicate = remember(b.title, b.author, libraryBooks) {
                    LibraryDb.findDuplicateBook(libraryBooks, b.title, b.author)
                }
                val alreadyInWishlist = remember(b.title, b.author, wishlistItems) {
                    val keyTitle = LibraryDb.normalizeKey(b.title)
                    val keyAuthor = LibraryDb.normalizeKey(b.author)
                    wishlistItems.any { item ->
                        LibraryDb.normalizeKey(item.title) == keyTitle &&
                            (LibraryDb.normalizeKey(item.author).isEmpty() ||
                                keyAuthor.isEmpty() ||
                                LibraryDb.normalizeKey(item.author) == keyAuthor)
                    }
                }
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = MaterialTheme.colorScheme.outline,
                    onClick = { selectedDetailBook = b }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BookCover(
                            title = b.title,
                            format = b.format,
                            modifier = Modifier
                                .width(72.dp)
                                .height(100.dp)
                                .border(1.5.dp, MaterialTheme.colorScheme.outline)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = b.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = b.author,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                            if (duplicate != null) {
                                Spacer(Modifier.height(4.dp))
                                PixelDuplicateSeal()
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = buildString {
                                    append("${b.provider} · ${b.format.uppercase()} · ${b.language}")
                                    if (b.fileSize.isNotBlank()) append(" · ${b.fileSize}")
                                },
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PixelRpgButton(
                                    text = when {
                                        !canDownload -> "Niedostępne"
                                        b.provider == "Z-Library" && zSession != null -> "Pobierz"
                                        b.provider == "Z-Library" -> "Pobierz / Zaloguj"
                                        else -> "Pobierz"
                                    },
                                    onClick = { startBookDownload(b) },
                                    icon = PixelIconKind.DOWNLOADS,
                                    primary = true,
                                    enabled = !accountBusy && canDownload
                                )
                                PixelRpgButton(
                                    text = if (alreadyInWishlist) "Na liście ✓" else "+ Lista życzeń",
                                    onClick = {
                                        if (!alreadyInWishlist) {
                                            db.addToWishlist(
                                                title = b.title,
                                                author = b.author,
                                                format = b.format,
                                                sourceHint = b.provider
                                            )
                                            reloadWishlist()
                                            status = "Dodano „${b.title}” do Poszukiwanych Zwojów."
                                        }
                                    },
                                    icon = PixelIconKind.SCROLL,
                                    primary = false,
                                    enabled = !alreadyInWishlist
                                )
                                PixelRpgButton(
                                    text = "Szczegóły",
                                    onClick = { selectedDetailBook = b },
                                    icon = PixelIconKind.BOOK,
                                    primary = false
                                )
                            }
                            if (b.description.isNotEmpty()) {
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = b.description,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val detailBook = selectedDetailBook
    if (detailBook != null) {
        val canDownloadDetail = detailBook.format.lowercase() in MultiFormatConverter.ALL_IMPORT_FORMATS &&
            (detailBook.downloadUrl != null || detailBook.provider == "Z-Library" || detailBook.provider == "Anna’s Archive")
        val detailDuplicate = remember(detailBook.title, detailBook.author, libraryBooks) {
            LibraryDb.findDuplicateBook(libraryBooks, detailBook.title, detailBook.author)
        }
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
            duplicateBook = detailDuplicate,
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

    if (showAddWishlistDialog) {
        var wishTitle by remember { mutableStateOf("") }
        var wishAuthor by remember { mutableStateOf("") }
        var wishFormat by remember { mutableStateOf("") }
        PixelRpgModalDialog(
            onDismiss = { showAddWishlistDialog = false },
            title = "Dodaj do Poszukiwanych Zwojów",
            subtitle = "Zapisz tytuł lub autora na lokalnej liście życzeń.",
            icon = PixelIconKind.SCROLL,
            maxWidth = 480.dp,
            actions = {
                PixelRpgButton(
                    text = "Anuluj",
                    onClick = { showAddWishlistDialog = false },
                    primary = false
                )
                PixelRpgButton(
                    text = "Dodaj",
                    icon = PixelIconKind.PLUS,
                    primary = true,
                    enabled = wishTitle.trim().isNotEmpty(),
                    onClick = {
                        db.addToWishlist(
                            title = wishTitle,
                            author = wishAuthor,
                            format = wishFormat,
                            sourceHint = "Wpis własny"
                        )
                        reloadWishlist()
                        wishlistExpanded = true
                        showAddWishlistDialog = false
                    }
                )
            }
        ) {
            PixelRpgTextField(
                value = wishTitle,
                onValueChange = { wishTitle = it.take(240) },
                label = "Tytuł książki (wymagany)",
                modifier = Modifier.fillMaxWidth()
            )
            PixelRpgTextField(
                value = wishAuthor,
                onValueChange = { wishAuthor = it.take(200) },
                label = "Autor (opcjonalnie)",
                modifier = Modifier.fillMaxWidth()
            )
            PixelRpgTextField(
                value = wishFormat,
                onValueChange = { wishFormat = it.take(32) },
                label = "Preferowany format, np. epub (opcjonalnie)",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DownloadsScreen(
    downloads: List<WorkInfo>,
    onLibrary: () -> Unit,
    onCancel: (java.util.UUID) -> Unit
) {
    val ordered = remember(downloads) { downloads.reversed() }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal = 22.dp)) {
            PageHeading("Transfery", "Pobrania", "Kolejka pobierania i automatycznego importu do biblioteki.")
        }
        if (ordered.isEmpty()) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(45.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.DOWNLOADS,
                        tint = MaterialTheme.colorScheme.primary,
                        secondaryTint = Brass,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Brak rozpoczętych pobrań.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 25.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    PixelPanelSurface(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        borderColor = MaterialTheme.colorScheme.outline
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PixelIcon16(
                                    kind = PixelIconKind.DOWNLOADS,
                                    tint = MaterialTheme.colorScheme.primary,
                                    secondaryTint = Brass,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = title,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = status,
                                color = if (job.state == WorkInfo.State.FAILED)
                                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(9.dp))
                            if (job.state == WorkInfo.State.RUNNING) {
                                PixelSegmentedProgress(
                                    fraction = progress / 100f,
                                    modifier = Modifier.fillMaxWidth().height(14.dp),
                                    segments = 16
                                )
                            } else if (job.state == WorkInfo.State.ENQUEUED) {
                                PixelSegmentedProgress(
                                    fraction = 0.15f,
                                    modifier = Modifier.fillMaxWidth().height(14.dp),
                                    segments = 16
                                )
                            }
                            if (!job.state.isFinished) {
                                Spacer(Modifier.height(10.dp))
                                PixelRpgButton(
                                    text = "Anuluj",
                                    onClick = { onCancel(job.id) },
                                    icon = PixelIconKind.CLOSE,
                                    primary = false
                                )
                            }
                        }
                    }
                }
                item {
                    PixelRpgButton(
                        text = "Przejdź do biblioteki",
                        onClick = onLibrary,
                        icon = PixelIconKind.LIBRARY,
                        primary = true,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }
}
