package pl.librarium

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SPRITE_GOLEM_24 = listOf(
    "........................",
    ".......1111111111.......",
    "......144433333221......",
    ".....14333111133221.....",
    ".....13316611661321.....",
    ".....13316511561321.....",
    ".....13221111112221.....",
    "..11111333333333211111..",
    ".1444313337777332133221.",
    ".1433213276666722132221.",
    ".1332213276556722132211.",
    ".1322113227667222112221.",
    ".13221.1322772221.12221.",
    ".1221..1322552221..1221.",
    "..11...1222222221...11..",
    ".......1222112221.......",
    "......13221..12221......",
    "......13221..12221......",
    "......12221..12221......",
    ".....132221..122221.....",
    ".....122221..122221.....",
    ".....111111..111111.....",
    "........................",
    "........................"
)

private val SPRITE_DRAGON_24 = listOf(
    "........................",
    ".....15..........51.....",
    "....1561..1111..1651....",
    ".....151.144331.151.....",
    "......111433332111......",
    "..11...1436136121...11..",
    ".1731..1333333321..1371.",
    ".17321.1325555221.12371.",
    "173221113256652211122371",
    "133222333255552233222331",
    "132212332256652233212231",
    ".121.13222555522231.121.",
    "..1..13222566522221..1..",
    ".....13222555522221.....",
    "......122225522221......",
    "......132211112221......",
    ".....13221....12221.....",
    ".....1321......1221.....",
    "....15321......12251....",
    "....15511......11551....",
    ".......1122222211.......",
    ".........1176711........",
    "........................",
    "........................"
)

private val SPRITE_ARCHMAGE_24 = listOf(
    "........................",
    "........14444441........",
    ".......1411111141.......",
    "........13333321........",
    ".......1332222221.......",
    "......132177777121......",
    "......132175757121......",
    "......122177777121......",
    "...161.12211111221......",
    "..1666113443344221......",
    "...1611332455422221.....",
    "...1411322244222321.....",
    "...141.13222222221......",
    "...141.12224442221......",
    "...141.12225452221......",
    "...141.12222422221......",
    "...1411222224222221.....",
    "...1411223222223221.....",
    "...1411222222222221.....",
    "...141.12242224221......",
    "...141.12222222221......",
    "...111.11111111111......",
    "........................",
    "........................"
)

private val SPRITE_LEVIATHAN_24 = listOf(
    "........................",
    "..........1661..........",
    ".........16..61.........",
    ".......1411661141.......",
    "......145333333541......",
    ".....14332233223341.....",
    ".....13326622662331.....",
    "....1432222772222341....",
    "....1322151551512231....",
    ".....12211111111221.....",
    "..141.132274472231.141..",
    ".1453113222442223113541.",
    ".1322333222772223332231.",
    ".1222222211111122222221.",
    "..132221........122231..",
    "..14321...1441...12341..",
    "...1321..145331..1231...",
    "....1221132222311221....",
    ".....13322244222331.....",
    "......122225522221......",
    ".......1122222211.......",
    ".........114411.........",
    "........................",
    "........................"
)

internal fun bossSpriteGrid(bossId: String): List<String> = when (bossId) {
    "distraction_golem" -> SPRITE_GOLEM_24
    "procrastination_dragon" -> SPRITE_DRAGON_24
    "oblivion_archmage" -> SPRITE_ARCHMAGE_24
    "insomnia_leviathan" -> SPRITE_LEVIATHAN_24
    else -> SPRITE_DRAGON_24
}

private fun bossSpritePalette(bossId: String): Map<Char, Color> = when (bossId) {
    "distraction_golem" -> mapOf(
        '1' to Color(0xFF171B26),
        '2' to Color(0xFF4B546B),
        '3' to Color(0xFF7985A3),
        '4' to Color(0xFFA8B4D0),
        '5' to Color(0xFF39A6C8),
        '6' to Color(0xFF6FF2FF),
        '7' to Color(0xFFE5BC54)
    )
    "oblivion_archmage" -> mapOf(
        '1' to Color(0xFF140E24),
        '2' to Color(0xFF3D2568),
        '3' to Color(0xFF6642A2),
        '4' to Color(0xFFE5BC54),
        '5' to Color(0xFFE87AFF),
        '6' to Color(0xFF8CE8FF),
        '7' to Color(0xFF1F1734)
    )
    "insomnia_leviathan" -> mapOf(
        '1' to Color(0xFF0B1524),
        '2' to Color(0xFF173A54),
        '3' to Color(0xFF266B82),
        '4' to Color(0xFF4CC2C4),
        '5' to Color(0xFFA6FFF4),
        '6' to Color(0xFFFFCA58),
        '7' to Color(0xFF7A4E9E)
    )
    else -> mapOf(
        '1' to Color(0xFF260C14),
        '2' to Color(0xFF8E1F32),
        '3' to Color(0xFFCA3546),
        '4' to Color(0xFFEE6458),
        '5' to Color(0xFFE5BC54),
        '6' to Color(0xFFFFE985),
        '7' to Color(0xFFF08A3C)
    )
}

/** Deterministic 24x24 pixel-art sprite for each of the four Guild Bosses. */
@Composable
internal fun BossPixelSprite(
    bossId: String,
    modifier: Modifier = Modifier,
    defeated: Boolean = false
) {
    val grid = remember(bossId) { bossSpriteGrid(bossId) }
    val palette = remember(bossId) { bossSpritePalette(bossId) }
    Canvas(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .background(if (defeated) Color(0xFF1B2E26) else Color(0xFF221622))
            .border(2.dp, if (defeated) Color(0xFFE5BC54) else Color(0xFF7B4F30))
    ) {
        val unit = size.minDimension / 24f
        val ox = (size.width - unit * 24f) / 2f
        val oy = (size.height - unit * 24f) / 2f

        for (y in 0 until 24) {
            for (x in 0 until 24) {
                if ((x + y) % 2 == 0) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.035f),
                        topLeft = Offset(ox + x * unit, oy + y * unit),
                        size = Size(unit, unit)
                    )
                }
            }
        }

        for (y in grid.indices) {
            val row = grid[y]
            for (x in row.indices) {
                val baseColor = palette[row[x]] ?: continue
                val drawColor = if (defeated) baseColor.copy(alpha = 0.62f) else baseColor
                drawRect(
                    color = drawColor,
                    topLeft = Offset(ox + x * unit, oy + y * unit),
                    size = Size(unit + 0.35f, unit + 0.35f)
                )
            }
        }

        if (defeated) {
            for (i in 3..20) {
                drawRect(
                    color = Color(0xFFE5BC54),
                    topLeft = Offset(ox + i * unit, oy + (23 - i) * unit),
                    size = Size(unit * 1.25f, unit * 1.25f)
                )
            }
        }
    }
}

/** 16-bit Bestiary section displaying all four Guild Bosses, lore, weaknesses, and trophy badges. */
@Composable
internal fun BossBestiarySection(
    context: Context,
    bossState: GuildBossState,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val catalog = remember { ReadingGame.bestiaryCatalog() }
    val defeatCounts = remember(bossState) { ReadingGame.bossDefeatCounts(context) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelIcon16(
                kind = PixelIconKind.BOOK,
                tint = Color(0xFFE5BC54),
                secondaryTint = colors.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Bestiariusz Bossów",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = "Poznaj słabości strażników i zdobywaj złote trofea.",
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant
                )
            }
            PixelPanelSurface(
                containerColor = colors.primaryContainer,
                borderColor = Color(0xFFE5BC54)
            ) {
                Text(
                    text = "${bossState.defeatedCount}/${bossState.bosses.size} trofeów",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = colors.onPrimaryContainer
                )
            }
        }

        bossState.bosses.forEach { progress ->
            val boss = progress.boss
            val info = catalog.firstOrNull { it.bossId == boss.id }
            val defeats = maxOf(defeatCounts[boss.id] ?: 0, if (progress.defeated) 1 else 0)
            val hasTrophy = defeats >= 1

            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (hasTrophy) {
                    colors.primaryContainer.copy(alpha = 0.55f)
                } else {
                    colors.surfaceVariant
                },
                borderColor = if (hasTrophy) Color(0xFFE5BC54) else colors.outline,
                shadowColor = colors.onBackground.copy(alpha = 0.30f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BossPixelSprite(
                            bossId = boss.id,
                            modifier = Modifier.size(64.dp),
                            defeated = progress.defeated
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = boss.name,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${boss.title} · min. poz. ${boss.minLevel}",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = "Pokonano: ${defeats}×",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (hasTrophy) Color(0xFFE5BC54) else colors.onSurfaceVariant
                            )
                        }
                        if (hasTrophy && info != null) {
                            PixelPanelSurface(
                                containerColor = Color(0xFF281F36),
                                borderColor = Color(0xFFE5BC54)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PixelIcon16(
                                        kind = PixelIconKind.CROWN,
                                        tint = Color(0xFFE5BC54),
                                        secondaryTint = Color(0xFFFFF0B2),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = info.trophyNamePl,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color(0xFFFFE594)
                                    )
                                }
                            }
                        }
                    }

                    if (info != null) {
                        Text(
                            text = info.lorePl,
                            fontSize = 12.sp,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Słabość: ${info.weaknessPl}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.primary
                        )
                        if (hasTrophy) {
                            Text(
                                text = "Trofeum (${info.trophyNamePl}): ${info.passiveBonusPl}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4CA874)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 16-bit RPG Sanctuary daily encounter card with choice actions or completion seal. */
@Composable
internal fun SanctuaryDailyEventCard(
    event: DailySanctuaryEncounter,
    onPickChoice: (DailyEventChoice) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val archetypeIcon = when (event.archetypeId) {
        SanctuaryEventArchetype.WANDERING_MERCHANT.id -> PixelIconKind.SCROLL
        SanctuaryEventArchetype.RUNE_CHEST.id -> PixelIconKind.SPARK
        else -> PixelIconKind.BOOK
    }
    val isResolved = !event.resolvedChoiceId.isNullOrBlank()
    val resolvedChoice = event.resolvedChoiceId?.let { resolvedId ->
        event.choices.firstOrNull { it.id == resolvedId }
    }

    PixelPanelSurface(
        modifier = modifier.fillMaxWidth(),
        containerColor = colors.surface,
        borderColor = if (isResolved) Color(0xFF4CA874) else Color(0xFFE5BC54),
        shadowColor = colors.onBackground.copy(alpha = 0.30f)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelIcon16(
                    kind = archetypeIcon,
                    tint = Color(0xFFE5BC54),
                    secondaryTint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = event.titlePl,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Codzienne spotkanie w Sanktuarium",
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant
                    )
                }
                PixelPanelSurface(
                    containerColor = Color(0xFF281F36),
                    borderColor = if (isResolved) Color(0xFF4CA874) else Color(0xFFE5BC54)
                ) {
                    Text(
                        text = if (isResolved) "UKOŃCZONO" else "1× DZIŚ",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (isResolved) Color(0xFF8FF0B2) else Color(0xFFFFE594)
                    )
                }
            }

            Text(
                text = event.narrativePl,
                fontSize = 12.sp,
                color = colors.onSurface
            )

            if (isResolved) {
                PixelPanelSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.primaryContainer.copy(alpha = 0.65f),
                    borderColor = Color(0xFF4CA874)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelIcon16(
                            kind = PixelIconKind.CHECKLIST,
                            tint = Color(0xFF4CA874),
                            secondaryTint = Color(0xFFE5BC54),
                            modifier = Modifier.size(18.dp)
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (resolvedChoice != null) {
                                    "Pieczęć ukończenia: ${resolvedChoice.labelPl}"
                                } else {
                                    "Pieczęć ukończenia: Rozwiązano dziś ✓"
                                },
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            if (resolvedChoice != null) {
                                Text(
                                    text = formatChoiceRewards(resolvedChoice),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = colors.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    event.choices.forEach { choice ->
                        PixelPanelSurface(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = colors.surfaceVariant,
                            borderColor = colors.outline
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = choice.labelPl,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = choice.descriptionPl,
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = formatChoiceRewards(choice),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = colors.primary
                                    )
                                    PixelRpgButton(
                                        text = "Wybierz",
                                        onClick = { onPickChoice(choice) },
                                        icon = PixelIconKind.SPARK,
                                        primary = true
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

private fun formatChoiceRewards(choice: DailyEventChoice): String = buildList {
    if (choice.sparksReward > 0) add("+${choice.sparksReward} ✦")
    if (choice.bondXpReward > 0) add("+${choice.bondXpReward} XP")
    if (choice.bossDamageReward > 0) add("+${choice.bossDamageReward} dmg")
}.joinToString(" · ")
