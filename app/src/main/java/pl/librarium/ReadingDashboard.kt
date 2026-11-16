package pl.librarium

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.librarium.data.LocalBook
import pl.librarium.data.ReadingInsights
import kotlin.math.ceil

/** Shared 16-bit pixel or smooth editorial card wrapper for dashboard analytics panels. */
@Composable
private fun DashboardCard(
    modifier: Modifier = Modifier,
    cornerDp: Int = 19,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current
    if (skin.isPixelStyled) {
        PixelPanelSurface(
            modifier = modifier,
            skin = skin,
            containerColor = scheme.surface,
            borderColor = scheme.outline,
            onClick = onClick,
            content = content
        )
    } else if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(cornerDp.dp),
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = .68f)),
            shadowElevation = 2.dp
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(cornerDp.dp),
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = .68f)),
            shadowElevation = 2.dp
        ) {
            Column(content = content)
        }
    }
}

/** Seven-day reading chart without network access or fabricated activity. */
@Composable
internal fun ReadingRhythmPanel(insights: ReadingInsights, dailyGoalMinutes: Int,
                                modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val goal = dailyGoalMinutes.coerceAtLeast(1)
    DashboardCard(modifier = modifier.fillMaxWidth(), cornerDp = 20) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Twój rytm czytania", fontFamily = FontFamily.Serif,
                        fontSize = 21.sp, color = scheme.onSurface)
                    Text("Aktywność z ostatnich 7 dni",
                        fontSize = 11.sp, color = scheme.onSurfaceVariant)
                }
                if (isPixelStyled) {
                    PixelIcon16(PixelIconKind.BOOK, tint = scheme.primary,
                        secondaryTint = scheme.tertiary, modifier = Modifier.size(20.dp))
                } else {
                    Icon(Icons.Rounded.AutoStories, null,
                        tint = scheme.primary, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(17.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom) {
                insights.week.forEachIndexed { index, seconds ->
                    val minutes = (seconds / 60L).coerceAtMost(1440L).toFloat()
                    val portion = (minutes / goal.toFloat()).coerceIn(0f, 1f)
                    val completed = seconds >= goal.toLong() * 60L
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (minutes > 0f) minutes.toInt().toString() else "·",
                            fontSize = 9.sp, color = scheme.onSurfaceVariant)
                        Spacer(Modifier.height(5.dp))
                        if (isPixelStyled) {
                            val totalBlocks = 6
                            val litBlocks = if (minutes <= 0f) 0
                            else kotlin.math.round(portion * totalBlocks).toInt().coerceIn(1, totalBlocks)
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .height(51.dp)
                                    .background(scheme.surfaceVariant)
                                    .border(1.dp, scheme.outlineVariant)
                                    .padding(3.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom)
                            ) {
                                for (blockIndex in (totalBlocks - 1) downTo 0) {
                                    val lit = blockIndex < litBlocks
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .background(
                                                when {
                                                    !lit -> scheme.outlineVariant.copy(alpha = .28f)
                                                    completed -> scheme.primary
                                                    else -> scheme.tertiary
                                                }
                                            )
                                    )
                                }
                            }
                        } else {
                            Box(Modifier.fillMaxWidth().height(51.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(scheme.surfaceVariant),
                                contentAlignment = Alignment.BottomCenter) {
                                if (minutes > 0f) Box(
                                    Modifier.fillMaxWidth()
                                        .height((7f + 44f * portion).dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (completed) scheme.primary else scheme.tertiary)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(if (index == 6) "Dziś" else "-" + (6 - index) + "d",
                            fontSize = 9.sp,
                            color = if (index == 6) scheme.primary else scheme.onSurfaceVariant,
                            fontWeight = if (index == 6) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Spacer(Modifier.height(15.dp))
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = .7f))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (isPixelStyled) {
                    PixelIcon16(PixelIconKind.SPARK, tint = scheme.primary,
                        secondaryTint = scheme.secondary, modifier = Modifier.size(16.dp))
                } else {
                    Icon(Icons.Rounded.Whatshot, null, Modifier.size(18.dp), tint = scheme.primary)
                }
                Spacer(Modifier.width(5.dp))
                Text(insights.currentStreakDays.toString() + " dni",
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                Spacer(Modifier.width(7.dp))
                Text("serii", fontSize = 11.sp, color = scheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(insights.activeDaysLast7.toString() + "/7 dni aktywności",
                    fontSize = 11.sp, color = scheme.onSurfaceVariant)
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
    val isPixelStyled = LocalUiSkin.current.isPixelStyled

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ostatnio otwierane", fontFamily = FontFamily.Serif, fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.weight(1f))
            Text(recent.size.toString() + " książek", fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(13.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(13.dp),
                contentPadding = PaddingValues(end = 4.dp)) {
            items(recent, key = { it.id }) { book ->
                DashboardCard(
                    onClick = { onOpen(book) },
                    cornerDp = 16,
                    modifier = Modifier
                        .width(if (isPixelStyled) 202.dp else 194.dp)
                        .height(if (isPixelStyled) 128.dp else 122.dp)
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        LocalBookCover(book, Modifier.width(66.dp).height(100.dp)
                            .clip(RoundedCornerShape(if (isPixelStyled) 0.dp else 6.dp)))
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(book.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(6.dp))
                            Text(book.author.ifBlank { "Nieznany autor" }, fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.weight(1f))
                            Text(if (book.format == "pdf") "Str. " + (book.pdfPage + 1)
                                else "Rozdz. " + (book.chapter + 1),
                                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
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
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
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
            mins <= 0L -> scheme.surfaceVariant.copy(alpha = 0.72f)
            mins < (goalMin / 2).coerceAtLeast(5) -> scheme.primary.copy(alpha = 0.28f)
            mins < goalMin -> scheme.primary.copy(alpha = 0.54f)
            mins < goalMin * 2 -> scheme.primary.copy(alpha = 0.78f)
            else -> scheme.primary
        }
    }

    DashboardCard(modifier = modifier.fillMaxWidth(), cornerDp = 19) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Mapa aktywności (365 dni)",
                        fontFamily = FontFamily.Serif,
                        fontSize = 21.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        "$activeDays/365 aktywnych dni · ${totalMinutes / 60} h ${totalMinutes % 60} min w roku",
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                if (isPixelStyled) {
                    PixelIcon16(PixelIconKind.SPARK, tint = scheme.primary,
                        secondaryTint = scheme.secondary, modifier = Modifier.size(20.dp))
                } else {
                    Icon(Icons.Rounded.Whatshot, null, tint = scheme.primary, modifier = Modifier.size(21.dp))
                }
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = .7f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        week.forEach { sec ->
                            val cellModifier = Modifier
                                .size(10.dp)
                                .then(
                                    if (isPixelStyled) Modifier else Modifier.clip(RoundedCornerShape(2.5.dp))
                                )
                                .background(cellColor(sec))
                            Box(
                                if (isPixelStyled && sec >= 0L) {
                                    cellModifier.border(0.5.dp, scheme.outlineVariant.copy(alpha = .45f))
                                } else {
                                    cellModifier
                                }
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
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
                        Modifier
                            .size(10.dp)
                            .then(
                                if (isPixelStyled) Modifier.border(0.5.dp, scheme.outlineVariant.copy(alpha = .45f))
                                else Modifier.clip(RoundedCornerShape(2.5.dp))
                            )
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
    val isPixelStyled = LocalUiSkin.current.isPixelStyled
    val safeGoal = annualGoal.coerceIn(1, 365)
    val finished = booksFinishedThisYear.coerceAtLeast(0)
    val fraction = (finished.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val remaining = (safeGoal - finished).coerceAtLeast(0)
    DashboardCard(modifier = modifier.fillMaxWidth(), cornerDp = 19) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Roczne wyzwanie czytelnicze",
                        fontFamily = FontFamily.Serif,
                        fontSize = 21.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        if (remaining == 0) "Cel na ten rok osiągnięty!"
                        else "Jeszcze $remaining książek do rocznego celu",
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                if (isPixelStyled) {
                    PixelIcon16(PixelIconKind.CROWN, tint = scheme.primary,
                        secondaryTint = scheme.secondary, modifier = Modifier.size(22.dp))
                } else {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = scheme.primary, modifier = Modifier.size(22.dp))
                }
            }
            Text(
                "$finished / $safeGoal książek",
                fontFamily = FontFamily.Serif,
                fontSize = 28.sp,
                color = scheme.onSurface
            )
            if (isPixelStyled) {
                PixelSegmentedProgress(
                    fraction = fraction,
                    modifier = Modifier.fillMaxWidth().height(16.dp),
                    segments = 16
                )
            } else {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                )
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf(12, 24, 36, 52).forEach { goalOption ->
                    FilterChip(
                        selected = annualGoal == goalOption,
                        onClick = { onSelectGoal(goalOption) },
                        label = { Text("$goalOption książek") }
                    )
                }
            }
        }
    }
}
