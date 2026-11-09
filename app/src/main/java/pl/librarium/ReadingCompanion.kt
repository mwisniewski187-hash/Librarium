package pl.librarium

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Companion art is drawn locally in Compose Canvas (no remote sprites, tracking, or web access).
 * Portraits share an intentional soft-toy visual language, but have distinct silhouettes.
 */
@Composable
internal fun CompanionPortrait(
    pet: ReaderPet, modifier: Modifier = Modifier,
    animated: Boolean = true, reducedMotion: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "companion")
    val levitate by transition.animateFloat(
        initialValue = -3f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse), label = "float"
    )
    val blink by transition.animateFloat(
        initialValue = 1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(keyframes {
            durationMillis = 4200
            1f at 0
            1f at 3300
            0.12f at 3400
            1f at 3530
            1f at 4200
        }, repeatMode = RepeatMode.Restart), label = "blink"
    )
    val poseY = if (animated && !reducedMotion) levitate else 0f
    val eyeHeight = if (animated && !reducedMotion) blink else 1f
    val colors = listOf(
        Color(0xFFD2A78B), Color(0xFFF1A16A), Color(0xFFBD9FC8),
        Color(0xFFCFB7DD), Color(0xFFAF967F), Color(0xFF83BDA3),
        Color(0xFFE6DACE), Color(0xFFDF9EAF)
    )
    val base = colors[pet.species]
    val coat = when (pet.evolution % 4) {
        1 -> Color(0xFFE0BB63)
        2 -> Color(0xFF9CADD7)
        3 -> Color(0xFFA2C8B3)
        else -> base
    }
    val soft = Color.White.copy(alpha = .72f)
    val ink = Color(0xFF293244)
    val blush = Color(0xFFE99498)

    Canvas(modifier) {
        val unit = size.minDimension / 140f
        fun circle(x: Float, y: Float, radius: Float, color: Color) {
            drawCircle(color, radius * unit, Offset(x * unit, (y + poseY) * unit))
        }
        fun oval(x: Float, y: Float, w: Float, h: Float, color: Color) {
            drawOval(color, topLeft = Offset(x * unit, (y + poseY) * unit),
                size = Size(w * unit, h * unit))
        }
        fun triangle(x1: Float, y1: Float, x2: Float, y2: Float,
                     x3: Float, y3: Float, color: Color) {
            val path = Path().apply {
                moveTo(x1 * unit, (y1 + poseY) * unit)
                lineTo(x2 * unit, (y2 + poseY) * unit)
                lineTo(x3 * unit, (y3 + poseY) * unit)
                close()
            }
            drawPath(path, color)
        }

        // Small ground shadow stays still when the animal floats.
        drawOval(Color(0xFF637489).copy(alpha = .12f),
            topLeft = Offset(33f * unit, 126f * unit),
            size = Size(74f * unit, 9f * unit))

        // Tail and wings belong behind the body.
        if (pet.species == 1 || pet.species == 0) {
            oval(95f, 82f, 30f, 27f, coat)
            oval(109f, 86f, 15f, 13f, soft)
        }
        oval(39f, 78f, 62f, 50f, coat)
        oval(51f, 93f, 38f, 29f, soft)

        when (pet.species) {
            0, 1 -> {
                triangle(30f, 48f, 37f, 8f, 65f, 31f, coat)
                triangle(76f, 31f, 104f, 8f, 111f, 48f, coat)
                triangle(38f, 36f, 41f, 21f, 54f, 34f, Color(0xFFF3CCD2))
                triangle(86f, 34f, 99f, 21f, 102f, 36f, Color(0xFFF3CCD2))
            }
            2 -> {
                triangle(35f, 47f, 27f, 15f, 65f, 34f, coat)
                triangle(75f, 34f, 113f, 15f, 105f, 47f, coat)
            }
            3 -> {
                oval(38f, 0f, 22f, 60f, coat)
                oval(80f, 0f, 22f, 60f, coat)
                oval(45f, 7f, 8f, 42f, Color(0xFFF5D8DE))
                oval(87f, 7f, 8f, 42f, Color(0xFFF5D8DE))
            }
            4, 6 -> {
                circle(38f, 37f, 17f, if (pet.species == 6) ink else coat)
                circle(102f, 37f, 17f, if (pet.species == 6) ink else coat)
                circle(38f, 37f, 9f, Color(0xFFDEBEC2))
                circle(102f, 37f, 9f, Color(0xFFDEBEC2))
            }
            5 -> {
                triangle(36f, 36f, 29f, 6f, 57f, 30f, Color(0xFFDEBD7C))
                triangle(83f, 30f, 111f, 6f, 104f, 36f, Color(0xFFDEBD7C))
                triangle(62f, 30f, 70f, 14f, 78f, 30f, Color(0xFF6DAD94))
            }
            7 -> {
                // Axolotl frills.
                circle(28f, 43f, 12f, blush)
                circle(112f, 43f, 12f, blush)
                circle(20f, 58f, 9f, blush)
                circle(120f, 58f, 9f, blush)
            }
        }

        circle(70f, 65f, 41f, coat)
        if (pet.species == 6) {
            oval(42f, 48f, 24f, 29f, ink.copy(alpha = .78f))
            oval(74f, 48f, 24f, 29f, ink.copy(alpha = .78f))
        }
        if (pet.species == 2) {
            circle(53f, 61f, 18f, soft)
            circle(87f, 61f, 18f, soft)
        }
        oval(37f, 75f, 18f, 9f, blush.copy(alpha = .48f))
        oval(85f, 75f, 18f, 9f, blush.copy(alpha = .48f))
        oval(48f, 56f + (1f - eyeHeight) * 6f, 10f, 10f * eyeHeight, ink)
        oval(82f, 56f + (1f - eyeHeight) * 6f, 10f, 10f * eyeHeight, ink)
        if (pet.species == 5) {
            oval(62f, 76f, 16f, 12f, Color(0xFF5F9C84))
        } else {
            triangle(65f, 78f, 75f, 78f, 70f, 84f, Color(0xFF775A60))
        }
        oval(67f, 86f, 6f, 3f, Color(0xFF775A60))
        if (pet.species == 0 || pet.species == 1) {
            drawLine(ink.copy(alpha = .45f), Offset(46f * unit, (81f + poseY) * unit),
                Offset(25f * unit, (76f + poseY) * unit), unit)
            drawLine(ink.copy(alpha = .45f), Offset(94f * unit, (81f + poseY) * unit),
                Offset(115f * unit, (76f + poseY) * unit), unit)
        }
        // A unique halo for every later evolution.
        if (pet.evolution > 0) {
            val accent = listOf(Color(0xFFD7A44C), Color(0xFF8E9CD7),
                Color(0xFF76C1B4), Color(0xFFD29BB9))[pet.evolution % 4]
            circle(111f, 20f, 8f, accent)
            circle(111f, 20f, 3f, Color.White)
        }
    }
}

/** Native home widget, responsive on phones and large landscape tablets. */
@Composable
internal fun ReadingCompanionCard(
    level: ReaderLevel,
    selectedPetLevel: Int,
    onChoosePet: (Int) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    val current = ReadingRewards.petForLevel(selectedPetLevel.coerceIn(1, level.level))
    var collectionVisible by remember { mutableStateOf(false) }
    var petReaction by remember { mutableIntStateOf(0) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = scheme.primaryContainer.copy(alpha = .72f),
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = .22f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = if (wide) 22.dp else 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp), tint = scheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("TOWARZYSZ LEKTURY", fontSize = 10.sp, letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
                }
                Spacer(Modifier.height(7.dp))
                Text(current.name, fontSize = if (wide) 23.sp else 19.sp,
                    fontFamily = FontFamily.Serif, color = scheme.onPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text("Poziom " + level.level + "  ·  " + level.totalMinutes + " min czytania",
                    fontSize = 11.sp, color = scheme.onPrimaryContainer.copy(alpha = .75f))
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { level.fraction },
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                        .clip(RoundedCornerShape(9.dp)),
                    color = scheme.primary,
                    trackColor = scheme.onPrimaryContainer.copy(alpha = .12f))
                Spacer(Modifier.height(6.dp))
                Text("Jeszcze " + level.remainingMinutes + " min do kolejnego pupila",
                    fontSize = 10.sp, color = scheme.onPrimaryContainer.copy(alpha = .85f))
                if (petReaction > 0) {
                    Text(listOf("Mrrr! ♥", "Miło Cię widzieć!", "Jeszcze jeden rozdział?",
                        "Dobrze się razem czyta.")[((petReaction - 1) % 4)],
                        fontSize = 11.sp, fontWeight = FontWeight.Medium,
                        color = scheme.primary)
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { collectionVisible = true },
                    contentPadding = PaddingValues(0.dp)) {
                    Text("Kolekcja pupili · " + level.level + " odblokowanych", fontSize = 11.sp)
                }
            }
            Surface(onClick = { petReaction++ },
                shape = RoundedCornerShape(20.dp),
                color = scheme.surface.copy(alpha = .6f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CompanionPortrait(current,
                        modifier = Modifier.size(if (wide) 140.dp else 106.dp),
                        reducedMotion = reducedMotion)
                    Text("Dotknij, aby pogłaskać", fontSize = 9.sp,
                        color = scheme.onSurfaceVariant)
                }
            }
        }
    }

    if (collectionVisible) {
        AlertDialog(
            onDismissRequest = { collectionVisible = false },
            title = { Text("Twoja kolekcja", fontFamily = FontFamily.Serif) },
            text = {
                Column {
                    Text("Co poziom dostajesz nowego pupila. Wybierz tego, który ma Ci towarzyszyć.",
                        fontSize = 12.sp, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 390.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        items(level.level.coerceAtMost(10_000) + 3) { position ->
                            val unlock = position + 1
                            val pet = ReadingRewards.petForLevel(unlock)
                            val available = unlock <= level.level
                            val selected = unlock == current.unlockLevel
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                                    .background(if (selected) scheme.primaryContainer else scheme.surfaceVariant)
                                    .clickable(enabled = available) {
                                        onChoosePet(unlock)
                                        collectionVisible = false
                                    }
                                    .padding(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(53.dp), contentAlignment = Alignment.Center) {
                                    if (available) CompanionPortrait(pet, Modifier.size(53.dp),
                                        animated = false, reducedMotion = true)
                                    else Icon(Icons.Rounded.Lock, null, Modifier.size(21.dp),
                                        tint = scheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(pet.name, fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = scheme.onSurface)
                                    Text(if (available) "Odblokowano na poz. " + unlock
                                        else "Odblokowanie: poziom " + unlock,
                                        fontSize = 10.sp, color = scheme.onSurfaceVariant)
                                }
                                if (selected) Text("Wybrany", fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold, color = scheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { collectionVisible = false }) { Text("Zamknij") }
            }
        )
    }
}
