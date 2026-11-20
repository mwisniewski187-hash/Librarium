package pl.librarium

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Warm RPG chrome tokens kept for backward-compatible callers across modules. */
internal val EditorialInk = Color(0xFF23150B)
internal val EditorialPaper = Color(0xFFDDC7A4)
internal val EditorialCoral = Color(0xFF7D431A)
internal val EditorialBlue = Color(0xFF2D6B4F)
internal val EditorialCream = Color(0xFFECDDC0)
internal val EditorialMuted = Color(0xFF5D432A)
internal val LibraryNavy = Color(0xFF2B1A0E)
internal val LibrarySoftBlue = Color(0xFFE5B856)
internal val LibraryWarmAccent = Color(0xFFF3D598)

private data class Destination(
    val short: String,
    val subtitle: String,
    val pixelIcon: PixelIconKind
)

private val destinations = listOf(
    Destination("Biblioteka", "Moje książki", PixelIconKind.LIBRARY),
    Destination("Klub RPG", "Pupil i zadania", PixelIconKind.COMPANION),
    Destination("Katalogi", "Szukaj online", PixelIconKind.DISCOVER),
    Destination("Pobrania", "Twoje transfery", PixelIconKind.DOWNLOADS),
    Destination("Ustawienia", "Dopasuj czytnik", PixelIconKind.SETTINGS)
)

private data class WoodRailPalette(
    val top: Color,
    val bottom: Color,
    val accent: Color,
    val plankShade: Color
)

private fun woodRailPalette(skin: AppUiSkin, palette: Int): WoodRailPalette = when {
    palette == 0 && skin == AppUiSkin.COZY_PIXEL_WOOD -> WoodRailPalette(
        top = Color(0xFF4C2E18),
        bottom = Color(0xFF2C190B),
        accent = Color(0xFFF3D082),
        plankShade = Color(0xFF1E1007)
    )
    palette == 0 && skin == AppUiSkin.RETRO_EINK_DITHER -> WoodRailPalette(
        top = Color(0xFF42171F),
        bottom = Color(0xFF250B10),
        accent = Color(0xFFF0C68A),
        plankShade = Color(0xFF190609)
    )
    palette == 0 && skin == AppUiSkin.CLASSIC_EDITORIAL -> WoodRailPalette(
        top = Color(0xFF1E3A2A),
        bottom = Color(0xFF102218),
        accent = Color(0xFFE5C46D),
        plankShade = Color(0xFF0A170F)
    )
    palette == 1 -> WoodRailPalette(Color(0xFF483155), Color(0xFF291B33), Color(0xFFF0D0E8), Color(0xFF1B1123))
    palette == 2 -> WoodRailPalette(Color(0xFF543F2C), Color(0xFF332519), Color(0xFFF1DAB6), Color(0xFF23180F))
    palette == 3 -> WoodRailPalette(Color(0xFF1B4A3E), Color(0xFF0F2D25), Color(0xFFCDEFD9), Color(0xFF0A1E19))
    palette == 4 -> WoodRailPalette(Color(0xFF6B322C), Color(0xFF3E1C1A), Color(0xFFFFD8C8), Color(0xFF2B1211))
    palette == 5 -> WoodRailPalette(Color(0xFF26355B), Color(0xFF172038), Color(0xFFD6DCFA), Color(0xFF0F1627))
    palette == 6 -> WoodRailPalette(Color(0xFF63481D), Color(0xFF3C2A0F), Color(0xFFFFE5A6), Color(0xFF281B09))
    palette == 7 -> WoodRailPalette(Color(0xFF284F3C), Color(0xFF163024), Color(0xFFD0F0DC), Color(0xFF0E2017))
    palette == 8 -> WoodRailPalette(Color(0xFF3E3060), Color(0xFF251B3B), Color(0xFFE6DCFF), Color(0xFF181128))
    palette == 9 -> WoodRailPalette(Color(0xFF124A59), Color(0xFF0B2E38), Color(0xFFC8ECF2), Color(0xFF071F26))
    palette == 10 -> WoodRailPalette(Color(0xFF682D44), Color(0xFF3E1828), Color(0xFFFFD6E6), Color(0xFF290F1A))
    palette == 11 -> WoodRailPalette(Color(0xFF27422F), Color(0xFF16281C), Color(0xFFCDE9D3), Color(0xFF0E1A12))
    else -> WoodRailPalette(
        top = Color(0xFF3C2515),
        bottom = Color(0xFF22140B),
        accent = Color(0xFFE5B856),
        plankShade = Color(0xFF160C06)
    )
}

/**
 * Compact wooden-and-brass 16-bit RPG top party status bar displaying pet portrait,
 * mood hearts, reader rank, EXP & MANA segmented gauges, sparks, reading streak flame,
 * and optional quick Pomodoro / Ambient Sound buttons.
 */
@SuppressLint("ModifierParameter")
@Composable
internal fun PixelRpgPartyHudBar(
    level: ReaderLevel,
    selectedPetLevel: Int,
    sparks: Int,
    moodPercent: Int,
    todayMinutes: Int,
    dailyGoalMinutes: Int,
    streakDays: Int,
    onOpenClub: () -> Unit = {},
    onQuickPomodoro: (() -> Unit)? = null,
    onQuickAmbient: (() -> Unit)? = null,
    ambientActive: Boolean = false,
    activeBuffs: List<ActiveBuff> = emptyList(),
    modifier: Modifier = Modifier
) {
    val skin = LocalUiSkin.current
    val palette = LocalUiPalette.current
    val rail = woodRailPalette(skin, palette)
    val pet = ReadingRewards.petForLevel(selectedPetLevel)
    val rankTitle = ReadingRewards.unlockedMilestones(level.level).lastOrNull()?.second ?: "Nowicjusz"
    val safeGoal = dailyGoalMinutes.coerceAtLeast(1)
    val manaFraction = (todayMinutes.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val clampedMood = moodPercent.coerceIn(0, 100)
    val fullHearts = when {
        clampedMood >= 80 -> 3
        clampedMood >= 45 -> 2
        else -> 1
    }
    val parchmentText = Color(0xFFF6E7CE)
    val goldAccent = Color(0xFFE5B856)

    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        skin = skin,
        containerColor = rail.top,
        borderColor = goldAccent,
        shadowColor = Color.Black.copy(alpha = 0.42f),
        onClick = onOpenClub
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wideHud = maxWidth >= 620.dp
            Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 10.dp,
                        top = 7.dp,
                        end = 10.dp,
                        bottom = if (activeBuffs.isEmpty()) 7.dp else 4.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 32x32 pet portrait inside a larger golden pixel frame with aura corner glints
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(rail.bottom)
                        .border(2.dp, goldAccent)
                        .drawBehind {
                            val g = 3.dp.toPx()
                            val glint = Color(0xFFFFF3BE).copy(alpha = 0.85f)
                            drawRect(glint, Offset(3.dp.toPx(), 3.dp.toPx()), Size(g, g))
                            drawRect(glint.copy(alpha = 0.55f), Offset(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()), Size(g, g))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    CompanionPortrait(
                        pet = pet,
                        modifier = Modifier.size(46.dp),
                        animated = false,
                        reducedMotion = true
                    )
                }

                // Party rank, mood hearts, EXP & MANA bars
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "LVL ${level.level} · $rankTitle",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (wideHud) 12.sp else 11.sp,
                            color = Color(0xFFFFE6A6),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (i in 0 until 3) {
                                PixelIcon16(
                                    kind = if (i < fullHearts) PixelIconKind.HEART else PixelIconKind.HEART_OUTLINE,
                                    tint = if (i < fullHearts) Color(0xFFE85A5A) else Color(0xFFB9A68B),
                                    secondaryTint = Color(0xFFFFD8D8),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            if (wideHud) {
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "$clampedMood%",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = parchmentText.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "EXP",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                color = goldAccent
                            )
                            PixelSegmentedProgress(
                                fraction = level.fraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(11.dp),
                                segments = if (wideHud) 10 else 6,
                                activeColor = goldAccent,
                                trackColor = rail.plankShade,
                                borderColor = Color(0xFF8A6838)
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "MANA",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                color = Color(0xFF7AD2F5)
                            )
                            PixelSegmentedProgress(
                                fraction = manaFraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(11.dp),
                                segments = if (wideHud) 10 else 6,
                                activeColor = Color(0xFF53B6DF),
                                trackColor = rail.plankShade,
                                borderColor = Color(0xFF8A6838)
                            )
                            if (wideHud) {
                                Text(
                                    text = "$todayMinutes/${safeGoal}m",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = parchmentText.copy(alpha = 0.86f)
                                )
                            }
                        }
                    }
                }

                // Sparks, streak flame, and quick reader utility buttons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .background(rail.bottom)
                            .border(1.5.dp, goldAccent)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.SPARK,
                            tint = goldAccent,
                            secondaryTint = Color(0xFFFFF3BE),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$sparks",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = parchmentText
                        )
                    }

                    Row(
                        modifier = Modifier
                            .background(rail.bottom)
                            .border(1.5.dp, Color(0xFFD97848))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.FIRE,
                            tint = Color(0xFFE87038),
                            secondaryTint = Color(0xFFFFE082),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$streakDays",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = parchmentText
                        )
                    }

                    if (onQuickPomodoro != null) {
                        PixelRpgIconButton(
                            icon = PixelIconKind.HOURGLASS,
                            contentDescription = "Focus Pomodoro",
                            onClick = onQuickPomodoro,
                            tint = goldAccent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    if (onQuickAmbient != null) {
                        PixelRpgIconButton(
                            icon = PixelIconKind.SOUND,
                            contentDescription = "Dźwięki tła",
                            onClick = onQuickAmbient,
                            active = ambientActive,
                            tint = parchmentText,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
            if (activeBuffs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 10.dp, end = 10.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeBuffs.forEach { buff ->
                        val (iconKind, accentColor) = when (buff.elixir) {
                            AlchemyElixir.XP_DOUBLE -> PixelIconKind.POTION to Color(0xFF6CD6FF)
                            AlchemyElixir.STREAK_SHIELD -> PixelIconKind.SHIELD to Color(0xFF6FE4A2)
                            AlchemyElixir.SPARKS_BOOST -> PixelIconKind.SPARK to Color(0xFFFFE594)
                            AlchemyElixir.BOSS_BLADE -> PixelIconKind.SWORD to Color(0xFFFF8692)
                        }
                        Row(
                            modifier = Modifier
                                .background(rail.bottom)
                                .border(1.5.dp, accentColor)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PixelIcon16(
                                kind = iconKind,
                                tint = accentColor,
                                secondaryTint = goldAccent,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = buff.elixir.badgeLabel,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                color = accentColor,
                                maxLines = 1
                            )
                            if (buff.remainingLabel.isNotBlank()) {
                                Text(
                                    text = buff.remainingLabel,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = parchmentText.copy(alpha = 0.90f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
internal fun EditorialNavigationFrame(
    selected: Int,
    onSelect: (Int) -> Unit,
    partyHud: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    val palette = LocalUiPalette.current
    val skin = LocalUiSkin.current
    val rail = woodRailPalette(skin, palette)
    val parchmentText = Color(0xFFF6E7CE)
    val goldTrim = Color(0xFFD4A74A)

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            // Carved oak wood & brass left RPG navigation rail
            Box(
                Modifier
                    .width(240.dp)
                    .fillMaxHeight()
                    .background(Brush.verticalGradient(listOf(rail.top, rail.bottom)))
                    .drawBehind {
                        // Horizontal oak plank grooves
                        val stepPx = 42.dp.toPx()
                        var y = stepPx
                        while (y < size.height) {
                            drawRect(rail.plankShade.copy(alpha = 0.40f), Offset(0f, y), Size(size.width, 2f))
                            drawRect(Color(0xFFFFF0CF).copy(alpha = 0.06f), Offset(0f, y + 2f), Size(size.width, 1f))
                            y += stepPx
                        }
                    }
            ) {
                PixelDitherBackdrop(
                    modifier = Modifier.matchParentSize(),
                    tint = Color(0xFFFFF2D6).copy(alpha = if (skin == AppUiSkin.RETRO_EINK_DITHER) 0.045f else 0.025f)
                )
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 22.dp)
                ) {
                    EditorialBrand(inverse = true)
                    Spacer(Modifier.height(18.dp))
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        Box(Modifier.size(6.dp).background(rail.accent))
                        Text(
                            "CZYTELNIA",
                            fontFamily = FontFamily.Monospace,
                            color = parchmentText.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    destinations.forEachIndexed { index, destination ->
                        val active = selected == index
                        if (active) {
                            PixelPanelSurface(
                                modifier = Modifier.fillMaxWidth(),
                                skin = skin,
                                containerColor = rail.accent.copy(alpha = 0.22f),
                                borderColor = rail.accent,
                                shadowColor = Color.Black.copy(alpha = 0.48f),
                                onClick = { onSelect(index) }
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier
                                            .size(34.dp)
                                            .background(rail.accent)
                                            .border(2.dp, goldTrim),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PixelIcon16(
                                            kind = destination.pixelIcon,
                                            tint = rail.bottom,
                                            secondaryTint = rail.top,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            destination.short,
                                            fontFamily = FontFamily.Monospace,
                                            color = parchmentText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            destination.subtitle,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            color = parchmentText.copy(alpha = 0.80f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    PixelIcon16(
                                        kind = PixelIconKind.FIRE,
                                        tint = Color(0xFFFFB74D),
                                        secondaryTint = Color(0xFFFFF199),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clickable { onSelect(index) }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .background(rail.plankShade.copy(alpha = 0.55f))
                                        .border(1.5.dp, rail.accent.copy(alpha = 0.34f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelIcon16(
                                        kind = destination.pixelIcon,
                                        tint = parchmentText.copy(alpha = 0.88f),
                                        secondaryTint = rail.accent.copy(alpha = 0.82f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        destination.short,
                                        fontFamily = FontFamily.Monospace,
                                        color = parchmentText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        destination.subtitle,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = parchmentText.copy(alpha = 0.58f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    }
                    Spacer(Modifier.height(8.dp))
                    SidebarCompanionShowcase(
                        selected = selected,
                        skin = skin,
                        rail = rail,
                        goldTrim = goldTrim,
                        parchmentText = parchmentText
                    )
                }
                // Carved brass right divider
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(goldTrim.copy(alpha = 0.72f))
                )
            }

            PixelScreenBackdrop(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                skin = skin
            ) {
                Column(Modifier.fillMaxSize()) {
                    if (partyHud != null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp)
                        ) {
                            partyHud()
                        }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        content()
                    }
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            PixelScreenBackdrop(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                skin = skin
            ) {
                Column(Modifier.fillMaxSize()) {
                    if (partyHud != null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, top = 8.dp, end = 10.dp, bottom = 2.dp)
                        ) {
                            partyHud()
                        }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        content()
                    }
                }
            }

            // Carved oak & brass bottom RPG dock
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(rail.top, rail.bottom)))
            ) {
                PixelDitherBackdrop(
                    modifier = Modifier.matchParentSize(),
                    tint = Color(0xFFFFF2D6).copy(alpha = 0.03f)
                )
                Column(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(2.dp).background(goldTrim))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFFFF0CF).copy(alpha = 0.20f)))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEachIndexed { index, destination ->
                            val active = selected == index
                            Column(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { onSelect(index) }
                                    .padding(vertical = 6.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (active) {
                                    PixelPanelSurface(
                                        modifier = Modifier
                                            .width(58.dp)
                                            .height(34.dp),
                                        skin = skin,
                                        containerColor = rail.accent.copy(alpha = 0.24f),
                                        borderColor = goldTrim,
                                        shadowColor = Color.Black.copy(alpha = 0.40f)
                                    ) {
                                        Row(
                                            Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            PixelIcon16(
                                                kind = PixelIconKind.FIRE,
                                                tint = Color(0xFFFFB74D),
                                                secondaryTint = Color(0xFFFFF199),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            PixelIcon16(
                                                kind = destination.pixelIcon,
                                                tint = parchmentText,
                                                secondaryTint = goldTrim,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        Modifier
                                            .width(52.dp)
                                            .height(34.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PixelIcon16(
                                            kind = destination.pixelIcon,
                                            tint = parchmentText.copy(alpha = 0.72f),
                                            secondaryTint = rail.accent.copy(alpha = 0.60f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    destination.short,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (active) goldTrim else parchmentText.copy(alpha = 0.76f),
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorialBrand(inverse: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalUiSkin.current
    val palette = LocalUiPalette.current
    val rail = woodRailPalette(skin, palette)
    val labelColor = if (inverse) Color(0xFFF6E7CE) else scheme.onBackground
    val goldAccent = Color(0xFFE5B856)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .drawBehind {
                    val u = 3.dp.toPx()
                    drawRect(goldAccent, Offset.Zero, Size(u, u))
                    drawRect(goldAccent, Offset(size.width - u, 0f), Size(u, u))
                    drawRect(goldAccent, Offset(0f, size.height - u), Size(u, u))
                    drawRect(goldAccent, Offset(size.width - u, size.height - u), Size(u, u))
                },
            contentAlignment = Alignment.Center
        ) {
            PixelPanelSurface(
                modifier = Modifier.size(44.dp),
                skin = skin,
                containerColor = rail.accent,
                borderColor = if (inverse) goldAccent else scheme.outline,
                shadowColor = Color.Black.copy(alpha = 0.42f)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    PixelIcon16(
                        kind = PixelIconKind.BOOK,
                        tint = rail.bottom,
                        secondaryTint = Color(0xFF8E3A24),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text(
                "Librarium",
                fontSize = 19.sp,
                letterSpacing = 0.2.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = labelColor
            )
            Text(
                "CYFROWA BIBLIOTEKA",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 1.1.sp,
                fontWeight = FontWeight.Bold,
                color = if (inverse) goldAccent.copy(alpha = 0.88f) else labelColor.copy(alpha = 0.72f)
            )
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
    val scheme = MaterialTheme.colorScheme
    val goldOrnament = Color(0xFFD4A74A)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(goldOrnament))
            Spacer(Modifier.width(3.dp))
            Box(Modifier.size(5.dp).background(scheme.primary))
            Spacer(Modifier.width(4.dp))
            Box(Modifier.width(18.dp).height(3.dp).background(scheme.tertiary))
            Spacer(Modifier.width(10.dp))
            Text(
                "$number  •  $eyebrow",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 1.05.sp,
                color = scheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            if (action.isNotEmpty()) {
                Text(
                    action,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = scheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            fontFamily = FontFamily.Monospace,
            fontSize = 27.sp,
            lineHeight = 33.sp,
            fontWeight = FontWeight.Bold,
            color = scheme.onBackground
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(6.dp).background(goldOrnament))
            Box(Modifier.width(32.dp).height(2.dp).background(scheme.primary))
            Box(Modifier.weight(1f).height(2.dp).background(scheme.outlineVariant))
            Box(Modifier.size(6.dp).background(goldOrnament))
        }
    }
}

private data class ShowcaseSnapshot(
    val readerLevel: Int,
    val pet: ReaderPet,
    val accessoryId: String,
    val auraId: String,
    val mood: Int
)

/**
 * "Strażnik Czytelni" – large golden-framed companion showcase pinned at the bottom of the
 * wide-screen sidebar. State is read-only (no migrations) and refreshed on every tab change.
 */
@Composable
private fun SidebarCompanionShowcase(
    selected: Int,
    skin: AppUiSkin,
    rail: WoodRailPalette,
    goldTrim: Color,
    parchmentText: Color
) {
    val context = LocalContext.current
    val snapshot = remember(selected) {
        val rewards = context.getSharedPreferences("reading_rewards", Context.MODE_PRIVATE)
        val seconds = ReadingRewards.totalEffectiveSeconds(
            context, rewards.getLong("lifetime_credited_seconds", 0L)
        )
        val level = ReadingRewards.progress(seconds).level
        ShowcaseSnapshot(
            readerLevel = level,
            pet = ReadingRewards.petForLevel(ReadingRewards.selectedPet(context, level)),
            accessoryId = ReadingGame.equippedAccessory(context),
            auraId = ReadingGame.equippedAura(context).id,
            mood = ReadingGame.petCareState(context).mood
        )
    }
    val hearts = when {
        snapshot.mood >= 80 -> 3
        snapshot.mood >= 45 -> 2
        else -> 1
    }
    PixelPanelSurface(
        modifier = Modifier.fillMaxWidth(),
        skin = skin,
        containerColor = rail.plankShade.copy(alpha = 0.65f),
        borderColor = goldTrim,
        shadowColor = Color.Black.copy(alpha = 0.45f)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "STRAŻNIK CZYTELNI",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold,
                color = rail.accent.copy(alpha = 0.9f)
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(rail.bottom)
                    .border(3.dp, goldTrim)
                    .drawBehind {
                        val g = 4.dp.toPx()
                        val glint = Color(0xFFFFF3BE).copy(alpha = 0.8f)
                        drawRect(glint, Offset(4.dp.toPx(), 4.dp.toPx()), Size(g, g))
                        drawRect(glint.copy(alpha = 0.5f), Offset(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()), Size(g, g))
                    },
                contentAlignment = Alignment.Center
            ) {
                if (snapshot.auraId != "none") {
                    PixelAuraCanvas(
                        auraId = snapshot.auraId,
                        animated = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                CompanionPortrait(
                    pet = snapshot.pet,
                    modifier = Modifier.size(84.dp),
                    animated = false,
                    reducedMotion = true,
                    accessoryId = snapshot.accessoryId
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0 until 3) {
                    PixelIcon16(
                        kind = if (i < hearts) PixelIconKind.HEART else PixelIconKind.HEART_OUTLINE,
                        tint = if (i < hearts) Color(0xFFE85A5A) else Color(0xFFB9A68B),
                        secondaryTint = Color(0xFFFFD8D8),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                ReadingGame.petEvolutionTitle(snapshot.readerLevel),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = goldTrim
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Znajdź chwilę\nna dobrą książkę.",
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = parchmentText
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "LIBRARIUM • v0.48",
                fontFamily = FontFamily.Monospace,
                color = rail.accent.copy(alpha = 0.88f),
                letterSpacing = 0.8.sp,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
