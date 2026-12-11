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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
    accessoryId: String = ReadingGame.equippedAccessory(LocalContext.current),
    evolutionStage: Int = CompanionEvolution.activeDisplayStage(LocalContext.current, pet.unlockLevel)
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
    val evoStageLayer = remember(evolutionStage) {
        PremiumMascotArt.evolutionStageLayer(evolutionStage)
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
            if (evoStageLayer != null) add(evoStageLayer)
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
            if (isEyes && eyesClosed) {
                // Draw a single dark blink row in the middle of the eye band.
                val row = layer.rows.getOrNull(13)
                if (row != null) {
                    var x = 0
                    while (x < row.length) {
                        if (row[x] != '.') {
                            var end = x + 1
                            while (end < row.length && row[end] != '.') end++
                            drawPixel(x + dx, 13 + dy, Color(0xFF281F36), end - x)
                            x = end
                        } else x++
                    }
                }
                continue
            }
            drawPixelLayer(layer, cell, offsetX, offsetY, dx, dy)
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

private fun DrawScope.drawPixelLayer(
    layer: PremiumMascotArt.PixelLayer,
    cell: Float,
    offsetX: Float,
    offsetY: Float,
    dx: Int = 0,
    dy: Int = 0
) {
    for (y in layer.rows.indices) {
        val row = layer.rows[y]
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
            val gx = x + dx
            val gy = y + dy
            val w = end - x
            if (gx + w > 0 && gx < 32 && gy in 0..31) {
                drawRect(
                    color = parsePixelColor(hex),
                    topLeft = Offset(offsetX + gx * cell, offsetY + gy * cell),
                    size = Size(w * cell + 0.4f, cell + 0.4f)
                )
            }
            x = end
        }
    }
}

/** Static 32x32 evolution stage overlay (guild scroll/clasp or archmage crown & wings). */
@Composable
internal fun CompanionEvolutionStageOverlay(
    stage: Int,
    modifier: Modifier = Modifier
) {
    val layer = remember(stage) { PremiumMascotArt.evolutionStageLayer(stage) } ?: return
    Canvas(modifier) {
        val cell = size.minDimension / 32f
        val offsetX = (size.width - cell * 32f) / 2f
        val offsetY = (size.height - cell * 32f) / 2f
        drawPixelLayer(layer, cell, offsetX, offsetY)
    }
}


/**
 * 32x32-grid pixel-art props drawn beside the companion's paws: an open book on the left,
 * a steaming herb cup on the right and (from evolution stage II) a floating evolution crystal.
 * Overlay it on the portrait frame; it never intercepts touches.
 */
@Composable
internal fun PixelPetActivityProps(
    showCrystal: Boolean,
    modifier: Modifier = Modifier,
    steamFrame: Int = 0
) {
    Canvas(modifier) {
        val cell = size.minDimension / 32f
        val ox = (size.width - cell * 32f) / 2f
        val oy = (size.height - cell * 32f) / 2f
        fun p(x: Int, y: Int, w: Int, h: Int, color: Color) {
            drawRect(
                color = color,
                topLeft = Offset(ox + x * cell, oy + y * cell),
                size = Size(w * cell + 0.4f, h * cell + 0.4f)
            )
        }

        // Open pixel book (left of the paws)
        p(0, 29, 10, 1, Color(0xFF4A2A1A))
        p(1, 26, 4, 3, Color(0xFFF6EAD0))
        p(5, 26, 1, 3, Color(0xFF8C5E22))
        p(6, 26, 4, 3, Color(0xFFEADBB8))
        p(2, 27, 2, 1, Color(0xFFB9A07A))
        p(7, 27, 2, 1, Color(0xFFB9A07A))
        p(1, 25, 4, 1, Color(0xFFD6A856))
        p(6, 25, 4, 1, Color(0xFFD6A856))

        // Steaming herb cup (right of the paws)
        p(22, 30, 8, 1, Color(0xFF6E4A22))
        p(23, 27, 5, 3, Color(0xFFC8864A))
        p(23, 27, 5, 1, Color(0xFFE5A867))
        p(24, 27, 3, 1, Color(0xFF58A26E))
        p(28, 28, 1, 2, Color(0xFFC8864A))
        val lift = steamFrame % 2
        p(24, 25 - lift, 1, 1, Color.White.copy(alpha = 0.72f))
        p(26, 24 + lift, 1, 1, Color.White.copy(alpha = 0.55f))

        // Evolution crystal floating above the left shoulder (stage II and III)
        if (showCrystal) {
            p(3, 3, 2, 1, Color(0xFFE6D6FF))
            p(2, 4, 4, 4, Color(0xFFB486F4))
            p(3, 4, 1, 2, Color.White)
            p(2, 7, 4, 1, Color(0xFF6CC8F2))
            p(3, 8, 2, 1, Color(0xFF6A4FB0))
        }
    }
}

/** Compact pixel speech bubble with a stepped tail, used for contextual familiar dialogue. */
@Composable
internal fun PixelSpeechBubble(text: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF1F182C).copy(alpha = 0.94f))
                .border(1.5.dp, Color(0xFFE5BC54))
        ) {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFEEBD),
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        Canvas(Modifier.size(width = 12.dp, height = 6.dp)) {
            val u = size.height / 3f
            drawRect(Color(0xFFE5BC54), Offset(0f, 0f), Size(size.width, u))
            drawRect(Color(0xFF1F182C), Offset(u, 0f), Size(size.width - 2 * u, u))
            drawRect(Color(0xFFE5BC54), Offset(u, u), Size(size.width - 2 * u, u))
            drawRect(Color(0xFFE5BC54), Offset(2 * u, 2 * u), Size(size.width - 4 * u, u))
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
    modifier: Modifier = Modifier,
    latestBookTitle: String = "",
    streakDays: Int = 0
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
    var evoRefresh by remember { mutableIntStateOf(0) }
    var sleeping by remember { mutableStateOf(false) }
    val mood = remember(petReaction) { ReadingGame.petCareState(context).mood }
    val dialogue = remember(current.name, latestBookTitle, mood, streakDays) {
        ReadingGame.petDialogueLine(current.name, latestBookTitle, mood, streakDays)
    }
    val stage = ReadingGame.petEvolutionStage(level.level)
    val evoState = remember(current.unlockLevel, petReaction, evoRefresh) {
        CompanionEvolution.stateFor(context, current.unlockLevel)
    }
    val auraId = remember(petReaction) { ReadingGame.equippedAura(context).id }

    val info: @Composable (Modifier) -> Unit = { infoModifier ->
        Column(infoModifier) {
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
            Text(
                ReadingGame.petEvolutionTitle(level.level),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = scheme.primary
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
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFF2C223E))
                        .border(1.5.dp, Color(0xFFE5BC54))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        "${evoState.displayStage.numeral} · ${evoState.displayStage.titlePl}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFE594)
                    )
                }
                val bondLabel = evoState.nextStage?.let { next ->
                    "Więź ${evoState.bondXp}/${next.requiredBondXp} XP"
                } ?: "Więź ${evoState.bondXp} XP · MAX"
                Text(
                    bondLabel,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.88f)
                )
            }
            Spacer(Modifier.height(4.dp))
            PixelSegmentedProgress(
                fraction = evoState.progressToNext,
                segments = 10,
                activeColor = Color(0xFFE5BC54),
                trackColor = scheme.surfaceVariant,
                borderColor = scheme.outline,
                modifier = Modifier.fillMaxWidth().height(12.dp)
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
    }

    val portraitPanel: @Composable () -> Unit = {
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
                PixelSpeechBubble(dialogue, Modifier.width(152.dp))
                Box(
                    modifier = Modifier
                        .size(152.dp)
                        .background(Color(0xFF1A1428))
                        .border(1.dp, Color(0xFF6A5291)),
                    contentAlignment = Alignment.Center
                ) {
                    PixelDitherBackdrop(
                        modifier = Modifier.matchParentSize(),
                        tint = Color(0xFF7B63A8).copy(alpha = 0.22f)
                    )
                    if (auraId != "none") {
                        PixelAuraCanvas(
                            auraId = auraId,
                            animated = !reducedMotion,
                            modifier = Modifier.matchParentSize()
                        )
                    }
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
                    CompanionEvolutionStageOverlay(
                        stage = evoState.displayStage.stage,
                        modifier = Modifier.matchParentSize()
                    )
                    PixelPetActivityProps(
                        showCrystal = stage >= 2,
                        modifier = Modifier.matchParentSize(),
                        steamFrame = petReaction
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

    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        containerColor = scheme.primaryContainer,
        borderColor = Color(0xFFE5BC54),
        shadowColor = scheme.onBackground.copy(alpha = 0.34f)
    ) {
        if (wide) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                info(Modifier.weight(1f))
                portraitPanel()
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                info(Modifier.fillMaxWidth())
                portraitPanel()
            }
        }
    }

    if (collectionVisible) {
        Dialog(
            onDismissRequest = {
                collectionVisible = false
                evoRefresh++
            },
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
                            onClick = {
                                collectionVisible = false
                                evoRefresh++
                            },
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
                                evoRefresh++
                            }
                        )
                    }
                }
            }
        }
    }
}
