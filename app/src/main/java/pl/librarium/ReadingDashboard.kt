package pl.librarium

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.librarium.data.LocalBook
import pl.librarium.data.ReadingInsights

/** Seven-day reading chart without network access or fabricated activity. */
@Composable
internal fun ReadingRhythmPanel(insights: ReadingInsights, dailyGoalMinutes: Int,
                                modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val goal = dailyGoalMinutes.coerceAtLeast(1)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = .65f)),
        shadowElevation = 2.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Twój rytm czytania", fontFamily = FontFamily.Serif,
                        fontSize = 21.sp, color = scheme.onSurface)
                    Text("Aktywność z ostatnich 7 dni",
                        fontSize = 11.sp, color = scheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.AutoStories, null,
                    tint = scheme.primary, modifier = Modifier.size(22.dp))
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
                Icon(Icons.Rounded.Whatshot, null, Modifier.size(18.dp), tint = scheme.primary)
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
                Surface(
                    onClick = { onOpen(book) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f)),
                    modifier = Modifier.width(194.dp).height(122.dp)
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        LocalBookCover(book, Modifier.width(66.dp).height(100.dp)
                            .clip(RoundedCornerShape(6.dp)))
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
