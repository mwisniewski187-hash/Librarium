package pl.librarium

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Issue 31 visual language: typographic editorial UI, not stacked Material cards. */
internal val EditorialInk = Color(0xFF191D23)
internal val EditorialPaper = Color(0xFFF3F0E8)
internal val EditorialCoral = Color(0xFFD95238)
internal val EditorialBlue = Color(0xFF5C75BB)
internal val EditorialCream = Color(0xFFFFFBF3)
internal val EditorialMuted = Color(0xFF777770)

private data class Destination(val short: String, val subtitle: String, val icon: ImageVector)
private val destinations = listOf(
    Destination("Czytelnia", "Twoje książki", Icons.Rounded.MenuBook),
    Destination("Katalog", "Odkrywaj nowe", Icons.Rounded.TravelExplore),
    Destination("Transfery", "Pliki i pobieranie", Icons.Rounded.FileDownload),
    Destination("Studio", "Dopasuj Librarium", Icons.Rounded.Tune)
)

@Composable
internal fun EditorialNavigationFrame(
    selected: Int,
    onSelect: (Int) -> Unit,
    content: @Composable () -> Unit
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    val dark = MaterialTheme.colorScheme.background != EditorialPaper
    val ink = if (dark) MaterialTheme.colorScheme.surface else EditorialInk
    val paper = MaterialTheme.colorScheme.background

    if (wide) {
        Row(Modifier.fillMaxSize().background(paper)) {
            Column(
                Modifier.width(224.dp).fillMaxHeight().background(ink)
                    .padding(horizontal = 20.dp, vertical = 30.dp)
            ) {
                EditorialBrand(inverse = true)
                Spacer(Modifier.height(56.dp))
                Text("ROZDZIAŁY / 01—04", color = Color.White.copy(alpha = .43f),
                    fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                destinations.forEachIndexed { index, destination ->
                    val active = selected == index
                    Row(
                        Modifier.fillMaxWidth().height(66.dp)
                            .clickable { onSelect(index) }
                            .background(if (active) Color.White.copy(alpha = .10f) else Color.Transparent)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(3.dp).height(34.dp)
                            .background(if (active) EditorialCoral else Color.Transparent))
                        Spacer(Modifier.width(11.dp))
                        Icon(destination.icon, destination.short, modifier = Modifier.size(19.dp),
                            tint = if (active) Color(0xFFFFAE90) else Color.White.copy(alpha = .55f))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(destination.short,
                                color = if (active) Color.White else Color.White.copy(alpha = .67f),
                                fontSize = 15.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                            Text(destination.subtitle,
                                color = Color.White.copy(alpha = .41f), fontSize = 10.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                }
                Spacer(Modifier.weight(1f))
                HorizontalDivider(color = Color.White.copy(alpha = .17f))
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(EditorialCoral, RoundedCornerShape(1.dp)))
                    Spacer(Modifier.width(9.dp))
                    Text("CZYTAJ PO SWOJEMU", color = Color.White.copy(alpha = .70f),
                        fontSize = 9.sp, letterSpacing = .7.sp)
                }
                Spacer(Modifier.height(9.dp))
                Text("LIBRARIUM\nEDITION 31", color = Color.White.copy(alpha = .36f),
                    fontSize = 10.sp, lineHeight = 16.sp, letterSpacing = 1.4.sp)
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        }
    } else {
        Column(Modifier.fillMaxSize().background(paper)) {
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            Row(
                Modifier.fillMaxWidth().height(70.dp).background(ink)
                    .padding(horizontal = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEachIndexed { index, item ->
                    val active = selected == index
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clickable { onSelect(index) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(item.icon, contentDescription = item.short,
                            modifier = Modifier.size(23.dp),
                            tint = if (active) Color(0xFFFFA98B) else Color.White.copy(alpha = .56f))
                        Spacer(Modifier.height(3.dp))
                        Text(item.short, fontSize = 10.sp,
                            color = if (active) Color.White else Color.White.copy(alpha = .60f),
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.width(if (active) 20.dp else 4.dp).height(2.dp)
                            .background(if (active) EditorialCoral else Color.Transparent))
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorialBrand(inverse: Boolean = false) {
    val labelColor = if (inverse) Color.White else MaterialTheme.colorScheme.onBackground
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(42.dp).background(EditorialCoral, RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("L.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("LIBRARIUM", fontSize = 14.sp, letterSpacing = 1.7.sp,
                fontWeight = FontWeight.ExtraBold, color = labelColor)
            Text("THE READING JOURNAL", fontSize = 8.sp, letterSpacing = 1.sp,
                color = labelColor.copy(alpha = .53f))
        }
    }
}

@Composable
internal fun EditorialSectionHeading(
    number: String,
    eyebrow: String,
    title: String,
    action: String = ""
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(35.dp).height(2.dp).background(EditorialCoral))
            Spacer(Modifier.width(10.dp))
            Text("$number  /  $eyebrow", fontSize = 10.sp, letterSpacing = 1.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (action.isNotEmpty()) Text(action, fontSize = 10.sp,
                color = EditorialCoral, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontFamily = FontFamily.Serif, fontSize = 37.sp, lineHeight = 42.sp,
            fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = .20f))
    }
}
