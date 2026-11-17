package pl.librarium

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.librarium.data.LocalBook
import pl.librarium.data.ReadingInsights
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Shared 16-bit pixel RPG panel card wrapper for dashboard analytics panels. */
@Composable
private fun DashboardCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    PixelPanelSurface(
        modifier = modifier,
        skin = LocalUiSkin.current,
        containerColor = scheme.surface,
        borderColor = scheme.outline,
        onClick = onClick,
        content = content
    )
}

/** Seven-day 16-bit reading rhythm chart without network access or fabricated activity. */
@Composable
internal fun ReadingRhythmPanel(
    insights: ReadingInsights,
    dailyGoalMinutes: Int,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val goal = dailyGoalMinutes.coerceAtLeast(1)
    DashboardCard(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PixelBitmapText(
                        text = "RYTM CZYTANIA",
                        color = scheme.primary,
                        pixelSize = 2.dp
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Twój rytm czytania",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Aktywność z ostatnich 7 dni",
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(scheme.primaryContainer)
                        .border(2.dp, scheme.outline),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.BOOK,
                        tint = scheme.primary,
                        secondaryTint = scheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                insights.week.forEachIndexed { index, seconds ->
                    val minutes = (seconds / 60L).coerceAtMost(1440L).toFloat()
                    val portion = (minutes / goal.toFloat()).coerceIn(0f, 1f)
                    val completed = seconds >= goal.toLong() * 60L
                    val totalBlocks = 6
                    val litBlocks = if (minutes <= 0f) 0
                    else (portion * totalBlocks).roundToInt().coerceIn(1, totalBlocks)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (minutes > 0f) minutes.toInt().toString() else "·",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (completed) scheme.primary else scheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .background(scheme.surfaceVariant)
                                .border(1.5.dp, scheme.outline)
                                .padding(3.dp)
                        ) {
                            PixelDitherBackdrop(
                                modifier = Modifier.fillMaxSize(),
                                tint = scheme.onSurface.copy(alpha = 0.06f)
                            )
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
                            ) {
                                for (blockIndex in (totalBlocks - 1) downTo 0) {
                                    val lit = blockIndex < litBlocks
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .background(
                                                when {
                                                    !lit -> scheme.outlineVariant.copy(alpha = 0.28f)
                                                    completed -> scheme.primary
                                                    else -> scheme.tertiary
                                                }
                                            )
                                    ) {
                                        if (lit) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(2.dp)
                                                    .background(Color(0xFFFFF3D9).copy(alpha = 0.34f))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (index == 6) "Dziś" else "-" + (6 - index) + "d",
                            fontSize = 9.sp,
                            color = if (index == 6) scheme.primary else scheme.onSurfaceVariant,
                            fontWeight = if (index == 6) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.7f))
            Spacer(Modifier.height(11.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon16(
                    kind = PixelIconKind.FIRE,
                    tint = scheme.primary,
                    secondaryTint = Color(0xFFFFD87D),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = insights.currentStreakDays.toString() + " dni",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface
                )
                Spacer(Modifier.width(6.dp))
                Text("serii", fontSize = 11.sp, color = scheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(
                    text = insights.activeDaysLast7.toString() + "/7 dni aktywności",
                    fontSize = 11.sp,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Only books actually opened by the reader; newest first. */
@Composable
internal fun RecentBooksShelf(books: List<LocalBook>, onOpen: (LocalBook) -> Unit) {
    val recent = books.filter { it.lastReadAt > 0L }
        .sortedByDescending { it.lastReadAt }.distinctBy { it.id }.take(6)
    if (recent.size < 2) return

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Ostatnio otwierane",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = recent.size.toString() + " książek",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(recent, key = { it.id }) { book ->
                DashboardCard(
                    onClick = { onOpen(book) },
                    modifier = Modifier
                        .width(206.dp)
                        .height(130.dp)
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        LocalBookCover(
                            book = book,
                            modifier = Modifier
                                .width(66.dp)
                                .height(100.dp)
                                .border(1.5.dp, MaterialTheme.colorScheme.outline)
                        )
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = book.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = book.author.ifBlank { "Nieznany autor" },
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = if (book.format == "pdf") "Str. " + (book.pdfPage + 1)
                                else "Rozdz. " + (book.chapter + 1),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 365-day reading activity heatmap (53 weeks x 7 days), purely from local reading_sessions. */
@Composable
internal fun YearlyReadingHeatmap(
    yearlySeconds: List<Long>,
    dailyGoalMinutes: Int,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val goalMin = dailyGoalMinutes.coerceAtLeast(1)
    val days = remember(yearlySeconds) {
        val trimmed = if (yearlySeconds.size > 365) yearlySeconds.takeLast(365) else yearlySeconds
        if (trimmed.size < 365) List(365 - trimmed.size) { 0L } + trimmed else trimmed
    }
    val activeDays = remember(days) { days.count { it > 0L } }
    val totalMinutes = remember(days) { days.sum() / 60L }
    val weeks = remember(days) {
        val totalCells = ceil(days.size / 7.0).toInt() * 7
        val padded = List(totalCells - days.size) { -1L } + days
        padded.chunked(7)
    }

    fun cellColor(seconds: Long): Color {
        if (seconds < 0L) return Color.Transparent
        val mins = seconds / 60L
        return when {
            mins <= 0L -> scheme.surfaceVariant.copy(alpha = 0.78f)
            mins < (goalMin / 2).coerceAtLeast(5) -> scheme.primary.copy(alpha = 0.30f)
            mins < goalMin -> scheme.primary.copy(alpha = 0.56f)
            mins < goalMin * 2 -> scheme.primary.copy(alpha = 0.80f)
            else -> scheme.primary
        }
    }

    DashboardCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PixelBitmapText(
                        text = "KRONIKA 365 DNI",
                        color = scheme.primary,
                        pixelSize = 2.dp
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Mapa aktywności (365 dni)",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "$activeDays/365 aktywnych dni · ${totalMinutes / 60} h ${totalMinutes % 60} min w roku",
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(scheme.primaryContainer)
                        .border(2.dp, scheme.outline),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.SPARK,
                        tint = scheme.primary,
                        secondaryTint = scheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        week.forEach { sec ->
                            val baseCell = Modifier
                                .size(10.dp)
                                .background(cellColor(sec))
                            Box(
                                modifier = if (sec >= 0L) {
                                    baseCell.border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f))
                                } else {
                                    baseCell
                                }
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text("Mniej", fontSize = 10.sp, color = scheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                listOf(
                    0L,
                    5L * 60L,
                    (goalMin / 2L).coerceAtLeast(10L) * 60L,
                    goalMin.toLong() * 60L,
                    goalMin.toLong() * 2L * 60L
                ).forEach { sampleSec ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .border(0.75.dp, scheme.outlineVariant.copy(alpha = 0.55f))
                            .background(cellColor(sampleSec))
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Spacer(Modifier.width(3.dp))
                Text("Więcej", fontSize = 10.sp, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Annual reading challenge card backed by `reading_goals` (`annual_goal` 12/24/36/52). */
@Composable
internal fun AnnualReadingChallengeCard(
    booksFinishedThisYear: Int,
    annualGoal: Int,
    onSelectGoal: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val safeGoal = annualGoal.coerceIn(1, 365)
    val finished = booksFinishedThisYear.coerceAtLeast(0)
    val fraction = (finished.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val remaining = (safeGoal - finished).coerceAtLeast(0)
    DashboardCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PixelBitmapText(
                        text = "WYZWANIE ROCZNE",
                        color = scheme.primary,
                        pixelSize = 2.dp
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Roczne wyzwanie czytelnicze",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        text = if (remaining == 0) "Cel na ten rok osiągnięty!"
                        else "Jeszcze $remaining książek do rocznego celu",
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(scheme.primaryContainer)
                        .border(2.dp, scheme.outline),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.CROWN,
                        tint = scheme.primary,
                        secondaryTint = scheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "$finished / $safeGoal książek",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 26.sp,
                color = scheme.onSurface
            )
            PixelSegmentedProgress(
                fraction = fraction,
                modifier = Modifier.fillMaxWidth().height(16.dp),
                segments = 16
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(12, 24, 36, 52).forEach { goalOption ->
                    PixelRpgChip(
                        label = "$goalOption książek",
                        selected = annualGoal == goalOption,
                        onClick = { onSelectGoal(goalOption) },
                        leadingIcon = if (annualGoal == goalOption) PixelIconKind.CROWN else null
                    )
                }
            }
        }
    }
}

/** Combined Hero Attributes (WIS/STA/FOC/ERU) and 6-region World Map section for Dashboard & Statistics. */
@Composable
internal fun HeroAndWorldMapDashboardSection(
    stats: GameStats,
    modifier: Modifier = Modifier,
    selectedPetLevel: Int = 1,
    focusSessions: Int = 0,
    onStateChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    val safePetLevel = remember(selectedPetLevel, stats.level, revision) {
        if (ReadingRewards.isPetUnlocked(context, selectedPetLevel, stats.level)) {
            selectedPetLevel
        } else {
            selectedPetLevel.coerceIn(1, stats.level.coerceAtLeast(1))
        }
    }
    val pet = remember(safePetLevel) { ReadingRewards.petForLevel(safePetLevel) }
    val accessoryId = remember(revision, stats.level) { ReadingGame.equippedAccessory(context) }
    val auraId = remember(revision, stats.level) { ReadingGame.equippedAura(context).id }
    val claimedChests = remember(revision, stats.lifetimeMinutes, stats.chaptersCompleted) {
        ReadingGame.claimedWorldChests(context)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HeroAttributesCard(
            stats = stats,
            focusSessions = focusSessions
        )
        ReadingWorldMapCard(
            stats = stats,
            pet = pet,
            accessoryId = accessoryId,
            auraId = auraId,
            claimedChests = claimedChests,
            onClaimChest = { region ->
                if (ReadingGame.claimWorldMapChest(context, region.id, stats) > 0) {
                    revision++
                    onStateChanged()
                }
            }
        )
    }
}
