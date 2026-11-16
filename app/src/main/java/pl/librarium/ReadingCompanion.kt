package pl.librarium

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

private val hexColorCache = HashMap<String, Color>()

private fun parsePixelColor(hex: String): Color =
    hexColorCache.getOrPut(hex) {
        val clean = hex.removePrefix("#")
        val rgb = clean.toLongOrNull(16) ?: 0xFFFFFFFFL
        Color((0xFF000000L or rgb).toInt())
    }

/**
 * Fallback/Compose-native 32x32 retro-RPG pixel-art portrait.
 * Shares the exact same pixel grids and evolution ornaments as `PremiumMascotArt`.
 */
@Composable
internal fun CompanionPortrait(
    pet: ReaderPet,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    reducedMotion: Boolean = false,
    reactionKey: Int = 0,
    accessoryId: String = ReadingGame.equippedAccessory(LocalContext.current)
) {
    val motion = animated && !reducedMotion
    val jump = remember(pet.unlockLevel) { Animatable(0f) }
    val affection = remember(pet.unlockLevel) { Animatable(0f) }
    LaunchedEffect(reactionKey, reducedMotion) {
        if (reactionKey > 0 && !reducedMotion) {
            affection.snapTo(1f)
            jump.snapTo(0f)
            jump.animateTo(-2.5f, tween(140, easing = FastOutSlowInEasing))
            jump.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
            affection.animateTo(0f, tween(650))
        }
    }

    val pixelBob: Int
    val eyesClosed: Boolean
    val tailShift: Int
    if (motion) {
        val transition = rememberInfiniteTransition(label = "pixel-companion")
        val bob by transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(1400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pixel-bob"
        )
        val blink by transition.animateFloat(
            initialValue = 1f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                keyframes {
                    durationMillis = 4400
                    1f at 0
                    1f at 3700
                    0f at 3750
                    0f at 3920
                    1f at 3970
                    1f at 4400
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "pixel-blink"
        )
        val sway by transition.animateFloat(
            initialValue = -1f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pixel-tail"
        )
        pixelBob = if (bob >= 0.5f) -1 else 0
        eyesClosed = blink < 0.5f
        tailShift = sway.roundToInt()
    } else {
        pixelBob = 0
        eyesClosed = false
        tailShift = 0
    }

    val sprite = remember(pet.species) {
        PremiumMascotArt.speciesSprites[pet.species.coerceIn(0, PremiumMascotArt.speciesSprites.lastIndex)]
    }
    val ornament = remember(pet.evolution) { PremiumMascotArt.ornamentLayer(pet.evolution) }
    val gear = remember(accessoryId) {
        if (accessoryId.isBlank()) null else PremiumMascotArt.gearLayer(accessoryId)
    }
    val aura = remember(sprite.auraColor) { parsePixelColor(sprite.auraColor) }

    Canvas(modifier) {
        val cell = size.minDimension / 32f
        val offsetX = (size.width - cell * 32f) / 2f
        val offsetY = (size.height - cell * 32f) / 2f
        val jumpPx = jump.value.roundToInt()

        fun drawPixel(gx: Int, gy: Int, color: Color, widthCells: Int = 1) {
            if (gx + widthCells <= 0 || gx >= 32 || gy < 0 || gy >= 32) return
            drawRect(
                color = color,
                topLeft = Offset(offsetX + gx * cell, offsetY + gy * cell),
                size = Size(widthCells * cell + 0.4f, cell + 0.4f)
            )
        }

        // Subtle RPG pedestal shadow & aura frame
        drawRect(
            color = aura.copy(alpha = 0.14f),
            topLeft = Offset(offsetX + 5f * cell, offsetY + 4f * cell),
            size = Size(22f * cell, 25f * cell)
        )
        drawPixel(8, 30, Color(0xFF2A2038).copy(alpha = 0.30f), 16)

        val layers = buildList {
            addAll(sprite.layers)
            if (ornament != null) add(ornament)
            if (gear != null) add(gear)
        }
        for (layer in layers) {
            val isTailOrWing = layer.cssClass == "mascot-tail" || layer.cssClass == "mascot-wing"
            val isEyes = layer.cssClass == "mascot-eyes"
            val dx = if (layer.cssClass == "mascot-tail") tailShift else 0
            val dy = when {
                layer.cssClass == "mascot-ornament" -> pixelBob + jumpPx
                isTailOrWing -> pixelBob + jumpPx
                else -> pixelBob + jumpPx
            }
            for (y in layer.rows.indices) {
                val row = layer.rows[y]
                if (isEyes && eyesClosed) {
                    // Draw a single dark blink row in the middle of the eye band.
                    if (y == 13) {
                        var x = 0
                        while (x < row.length) {
                            if (row[x] != '.') {
                                var end = x + 1
                                while (end < row.length && row[end] != '.') end++
                                drawPixel(x + dx, y + dy, Color(0xFF281F36), end - x)
                                x = end
                            } else x++
                        }
                    }
                    continue
                }
                var x = 0
                while (x < row.length) {
                    val ch = row[x]
                    val hex = layer.palette[ch]
                    if (hex == null) {
                        x++
                        continue
                    }
                    var end = x + 1
                    while (end < row.length && row[end] == ch) end++
                    drawPixel(x + dx, y + dy, parsePixelColor(hex), end - x)
                    x = end
                }
            }
        }

        // Floating pixel heart when petted
        if (affection.value > 0.05f) {
            val a = affection.value.coerceIn(0f, 1f)
            val rise = ((1f - a) * 3f).roundToInt()
            val heartColor = Color(0xFFEF88B7).copy(alpha = a)
            drawPixel(24, 4 - rise, heartColor, 2)
            drawPixel(27, 4 - rise, heartColor, 2)
            drawPixel(24, 5 - rise, heartColor, 5)
            drawPixel(24, 6 - rise, heartColor, 5)
            drawPixel(25, 7 - rise, heartColor, 3)
            drawPixel(26, 8 - rise, heartColor, 1)
        }
    }
}

/** Cozy 16-bit Pixel-Art RPG home companion card, responsive on phones and large landscape tablets. */
@Composable
internal fun ReadingCompanionCard(
    level: ReaderLevel,
    selectedPetLevel: Int,
    onChoosePet: (Int) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    val safePetLevel = if (ReadingRewards.isPetUnlocked(context, selectedPetLevel, level.level)) {
        selectedPetLevel
    } else {
        selectedPetLevel.coerceIn(1, level.level)
    }
    val current = ReadingRewards.petForLevel(safePetLevel)
    val unlockedCount = level.level + ReadingRewards.unlockedPetsWithSparks(context).count { it > level.level }
    var collectionVisible by remember { mutableStateOf(false) }
    var petReaction by remember { mutableIntStateOf(0) }
    var sleeping by remember { mutableStateOf(false) }

    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        containerColor = scheme.primaryContainer,
        borderColor = Color(0xFFE5BC54),
        shadowColor = scheme.onBackground.copy(alpha = 0.34f)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = if (wide) 20.dp else 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.SPARK,
                        tint = scheme.primary,
                        secondaryTint = Color(0xFFFFE594),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "TOWARZYSZ LEKTURY",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onPrimaryContainer
                    )
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF2C223E))
                            .border(1.5.dp, Color(0xFFE5BC54))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            "LVL ${level.level}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFE594)
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    current.name,
                    fontSize = if (wide) 22.sp else 18.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onPrimaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Poziom " + level.level + "  ·  " + level.totalMinutes + " min czytania",
                    fontSize = 11.sp,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.82f)
                )
                Spacer(Modifier.height(10.dp))
                PixelSegmentedProgress(
                    fraction = level.fraction,
                    segments = 14,
                    activeColor = scheme.primary,
                    trackColor = scheme.surfaceVariant,
                    borderColor = scheme.outline,
                    modifier = Modifier.fillMaxWidth().height(14.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Jeszcze " + level.remainingMinutes + " min do kolejnego pupila",
                    fontSize = 10.sp,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.88f)
                )
                if (petReaction > 0) {
                    val reactions = when (current.species) {
                        0 -> listOf("Mrrr!", "Koko mruczy.", "Jeszcze jeden rozdział?")
                        1 -> listOf("Figa merda ogonem!", "Czas na przygodę!", "Lisek się cieszy.")
                        2 -> listOf("Hu-huu!", "Luna czuwa.", "Mądra decyzja: czytać dalej.")
                        3 -> listOf("Hop, hop!", "Puszek nadstawia uszy.", "Marchewka po rozdziale?")
                        4 -> listOf("Bruno przytula.", "Miś odpoczywa.", "Ciepła herbatka?")
                        5 -> listOf("Iskra błyszczy!", "Mały smoczy ogień!", "Smok pilnuje książek.")
                        6 -> listOf("Momo macha łapką.", "Bambusowa przerwa?", "Panda się uśmiecha.")
                        else -> listOf("Bul, bul!", "Bąbel tańczy.", "Aksolotl pozdrawia!")
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.HEART,
                            tint = Color(0xFFE8608A),
                            secondaryTint = Color(0xFFFFC8DA),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            reactions[(petReaction - 1) % reactions.size],
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(9.dp))
                PixelRpgChip(
                    label = "Kolekcja pupili · $unlockedCount odblokowanych",
                    selected = collectionVisible,
                    onClick = { collectionVisible = true },
                    leadingIcon = PixelIconKind.COMPANION
                )
            }

            PixelPanelSurface(
                containerColor = Color(0xFF241D35),
                borderColor = Color(0xFFE5BC54),
                shadowColor = Color(0xFF130D1E)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (wide) 168.dp else 118.dp)
                            .background(Color(0xFF1A1428))
                            .border(1.dp, Color(0xFF6A5291)),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelDitherBackdrop(
                            modifier = Modifier.matchParentSize(),
                            tint = Color(0xFF7B63A8).copy(alpha = 0.22f)
                        )
                        PremiumCompanionPortrait(
                            current,
                            modifier = Modifier.fillMaxSize(),
                            reducedMotion = reducedMotion,
                            reactionKey = petReaction,
                            sleeping = sleeping,
                            onTap = {
                                sleeping = false
                                petReaction++
                            }
                        )
                    }
                    Text(
                        "Dotknij, aby pogłaskać",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFE7DAF8)
                    )
                    PixelRpgChip(
                        label = if (sleeping) "Obudź" else "Uśpij",
                        selected = sleeping,
                        onClick = { sleeping = !sleeping },
                        leadingIcon = PixelIconKind.CANDLE
                    )
                }
            }
        }
    }

    if (collectionVisible) {
        Dialog(
            onDismissRequest = { collectionVisible = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            PixelPanelSurface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 780.dp)
                    .fillMaxHeight(0.86f),
                containerColor = scheme.surface,
                borderColor = Color(0xFFE5BC54),
                shadowColor = Color(0xFF140D06)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelIcon16(
                                kind = PixelIconKind.COMPANION,
                                tint = scheme.primary,
                                secondaryTint = Color(0xFFE5BC54),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "Twoja kolekcja",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = scheme.onSurface
                            )
                        }
                        PixelRpgButton(
                            text = "Zamknij",
                            onClick = { collectionVisible = false },
                            icon = PixelIconKind.CLOSE,
                            primary = false
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CompanionGallery(
                            readerLevel = level.level,
                            selectedPetLevel = current.unlockLevel,
                            onChoose = { unlock ->
                                onChoosePet(unlock)
                                collectionVisible = false
                            }
                        )
                    }
                }
            }
        }
    }
}
