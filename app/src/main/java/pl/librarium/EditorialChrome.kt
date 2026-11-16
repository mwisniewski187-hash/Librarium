package pl.librarium

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Edition 32–45 chrome tokens shared across app shell and reader surfaces. */
internal val EditorialInk = Color(0xFF1C2C49)
internal val EditorialPaper = Color(0xFFF3F5F9)
internal val EditorialCoral = Color(0xFF7696CD) // legacy symbol; now a restrained blue accent
internal val EditorialBlue = Color(0xFF5A79AE)
internal val EditorialCream = Color(0xFFFFFFFF)
internal val EditorialMuted = Color(0xFF68758B)
internal val LibraryNavy = Color(0xFF203657)
internal val LibrarySoftBlue = Color(0xFFBDD0F2)
internal val LibraryWarmAccent = Color(0xFFEACFAD)

private data class Destination(
    val short: String,
    val subtitle: String,
    val icon: ImageVector,
    val pixelIcon: PixelIconKind
)

private val destinations = listOf(
    Destination("Biblioteka", "Moje książki", Icons.Rounded.AutoStories, PixelIconKind.LIBRARY),
    Destination("Klub RPG", "Pupil i zadania", Icons.Rounded.Pets, PixelIconKind.COMPANION),
    Destination("Katalogi", "Szukaj online", Icons.Rounded.Explore, PixelIconKind.DISCOVER),
    Destination("Pobrania", "Twoje transfery", Icons.Rounded.Download, PixelIconKind.DOWNLOADS),
    Destination("Ustawienia", "Dopasuj czytnik", Icons.Rounded.Tune, PixelIconKind.SETTINGS)
)

@Composable
internal fun EditorialNavigationFrame(
    selected: Int,
    onSelect: (Int) -> Unit,
    content: @Composable () -> Unit
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    val scheme = MaterialTheme.colorScheme
    val palette = LocalUiPalette.current
    val skin = LocalUiSkin.current

    val railTop = if (palette == 0 && skin == AppUiSkin.COZY_PIXEL_WOOD) {
        Color(0xFF4B301B)
    } else if (palette == 0 && skin == AppUiSkin.RETRO_EINK_DITHER) {
        Color(0xFF202226)
    } else when (palette) {
        1 -> Color(0xFF594365)
        2 -> Color(0xFF625344)
        3 -> Color(0xFF245B4D)
        4 -> Color(0xFF88463E)
        5 -> Color(0xFF334979)
        6 -> Color(0xFF8B682E)
        7 -> Color(0xFF386950)
        8 -> Color(0xFF4F4078)
        9 -> Color(0xFF155E70)
        10 -> Color(0xFF84415A)
        11 -> Color(0xFF345440)
        else -> Color(0xFF243C60)
    }
    val railBottom = if (palette == 0 && skin == AppUiSkin.COZY_PIXEL_WOOD) {
        Color(0xFF311E10)
    } else if (palette == 0 && skin == AppUiSkin.RETRO_EINK_DITHER) {
        Color(0xFF141518)
    } else when (palette) {
        1 -> Color(0xFF362A43)
        2 -> Color(0xFF40372F)
        3 -> Color(0xFF13392F)
        4 -> Color(0xFF522C30)
        5 -> Color(0xFF222E50)
        6 -> Color(0xFF524020)
        7 -> Color(0xFF1C4331)
        8 -> Color(0xFF31264D)
        9 -> Color(0xFF0E3E4C)
        10 -> Color(0xFF522638)
        11 -> Color(0xFF1F3628)
        else -> Color(0xFF192940)
    }
    val selectedIconColor = if (palette == 0 && skin == AppUiSkin.COZY_PIXEL_WOOD) {
        Color(0xFFF3D598)
    } else if (palette == 0 && skin == AppUiSkin.RETRO_EINK_DITHER) {
        Color(0xFFF2F2EC)
    } else when (palette) {
        1 -> Color(0xFFF0DDF3)
        2 -> Color(0xFFF1E4CE)
        3 -> Color(0xFFCDEFE0)
        4 -> Color(0xFFFFDDD2)
        5 -> Color(0xFFE0E0FA)
        6 -> Color(0xFFFFE9BC)
        7 -> Color(0xFFD4F3DF)
        8 -> Color(0xFFEBE1FF)
        9 -> Color(0xFFCDEFF5)
        10 -> Color(0xFFFFDCEB)
        11 -> Color(0xFFD4EED9)
        else -> LibrarySoftBlue
    }

    if (wide) {
        Row(Modifier.fillMaxSize().background(scheme.background)) {
            if (skin.isPixelStyled) {
                Box(
                    Modifier
                        .width(236.dp)
                        .fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(railTop, railBottom)))
                ) {
                    PixelDitherBackdrop(
                        modifier = Modifier.matchParentSize(),
                        tint = Color.White.copy(alpha = if (skin == AppUiSkin.RETRO_EINK_DITHER) 0.05f else 0.025f)
                    )
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 17.dp, vertical = 25.dp)
                    ) {
                        EditorialBrand(inverse = true)
                        Spacer(Modifier.height(42.dp))
                        Text(
                            "CZYTELNIA",
                            color = Color.White.copy(alpha = 0.60f),
                            fontSize = 10.sp,
                            letterSpacing = 1.15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        destinations.forEachIndexed { index, destination ->
                            val active = selected == index
                            if (active) {
                                PixelPanelSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    skin = skin,
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    borderColor = selectedIconColor,
                                    shadowColor = Color.Black.copy(alpha = 0.44f),
                                    onClick = { onSelect(index) }
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            Modifier
                                                .size(34.dp)
                                                .background(selectedIconColor)
                                                .border(1.5.dp, Color.White.copy(alpha = 0.48f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            PixelIcon16(
                                                kind = destination.pixelIcon,
                                                tint = railBottom,
                                                secondaryTint = railTop,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                destination.short,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                destination.subtitle,
                                                fontSize = 10.sp,
                                                color = Color.White.copy(alpha = 0.80f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(58.dp)
                                        .clickable { onSelect(index) }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier
                                            .size(34.dp)
                                            .background(Color.White.copy(alpha = 0.09f))
                                            .border(1.dp, Color.White.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PixelIcon16(
                                            kind = destination.pixelIcon,
                                            tint = Color.White.copy(alpha = 0.86f),
                                            secondaryTint = selectedIconColor.copy(alpha = 0.78f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(11.dp))
                                    Column {
                                        Text(
                                            destination.short,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            destination.subtitle,
                                            fontSize = 10.sp,
                                            color = Color.White.copy(alpha = 0.56f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        PixelPanelSurface(
                            modifier = Modifier.fillMaxWidth(),
                            skin = skin,
                            containerColor = Color.White.copy(alpha = 0.10f),
                            borderColor = selectedIconColor.copy(alpha = 0.65f),
                            shadowColor = Color.Black.copy(alpha = 0.40f)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                PixelIcon16(
                                    kind = PixelIconKind.CANDLE,
                                    tint = LibraryWarmAccent,
                                    secondaryTint = Color(0xFFFFF0BE),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(9.dp))
                                Text(
                                    "Znajdź chwilę\nna dobrą książkę.",
                                    fontSize = 16.sp,
                                    lineHeight = 20.sp,
                                    fontFamily = FontFamily.Serif,
                                    color = Color.White
                                )
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    "LIBRARIUM • v0.45",
                                    color = Color.White.copy(alpha = 0.70f),
                                    letterSpacing = 0.8.sp,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(selectedIconColor.copy(alpha = 0.42f))
                    )
                }
            } else {
                Column(
                    Modifier
                        .width(236.dp)
                        .fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(railTop, railBottom)))
                        .padding(horizontal = 17.dp, vertical = 25.dp)
                ) {
                    EditorialBrand(inverse = true)
                    Spacer(Modifier.height(48.dp))
                    Text(
                        "CZYTELNIA",
                        color = Color.White.copy(alpha = .52f),
                        fontSize = 10.sp,
                        letterSpacing = 1.15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    destinations.forEachIndexed { index, destination ->
                        val active = selected == index
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(if (active) Color.White.copy(alpha = .15f) else Color.Transparent)
                                .clickable { onSelect(index) }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(35.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (active) selectedIconColor else Color.White.copy(alpha = .09f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    destination.icon,
                                    destination.short,
                                    modifier = Modifier.size(19.dp),
                                    tint = if (active) railBottom else Color.White.copy(alpha = .72f)
                                )
                            }
                            Spacer(Modifier.width(11.dp))
                            Column {
                                Text(
                                    destination.short,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    destination.subtitle,
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = if (active) .72f else .49f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(17.dp))
                            .background(Color.White.copy(alpha = .09f))
                            .padding(17.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoStories,
                            null,
                            tint = LibraryWarmAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.height(11.dp))
                        Text(
                            "Znajdź chwilę\nna dobrą książkę.",
                            fontSize = 17.sp,
                            lineHeight = 21.sp,
                            fontFamily = FontFamily.Serif,
                            color = Color.White
                        )
                        Spacer(Modifier.height(7.dp))
                        Text(
                            "LIBRARIUM • v0.45",
                            color = Color.White.copy(alpha = .57f),
                            letterSpacing = .7.sp,
                            fontSize = 9.sp
                        )
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        }
    } else {
        Column(Modifier.fillMaxSize().background(scheme.background)) {
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            if (skin.isPixelStyled) {
                Column(Modifier.fillMaxWidth().background(scheme.surface)) {
                    Box(Modifier.fillMaxWidth().height(2.dp).background(scheme.outline))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.16f)))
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
                                        modifier = Modifier.width(52.dp).height(34.dp),
                                        skin = skin,
                                        containerColor = scheme.primaryContainer,
                                        borderColor = scheme.primary,
                                        shadowColor = scheme.onBackground.copy(alpha = 0.30f)
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            PixelIcon16(
                                                kind = destination.pixelIcon,
                                                tint = scheme.primary,
                                                secondaryTint = scheme.tertiary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        Modifier.width(52.dp).height(34.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PixelIcon16(
                                            kind = destination.pixelIcon,
                                            tint = scheme.onSurfaceVariant,
                                            secondaryTint = scheme.outline,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    destination.short,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (active) scheme.primary else scheme.onSurfaceVariant,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = scheme.surface,
                    shadowElevation = 13.dp,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(74.dp).padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEachIndexed { index, destination ->
                            val active = selected == index
                            Column(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(13.dp))
                                    .clickable { onSelect(index) }
                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    Modifier
                                        .width(46.dp)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(if (active) scheme.primaryContainer else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        destination.icon,
                                        contentDescription = destination.short,
                                        modifier = Modifier.size(20.dp),
                                        tint = if (active) scheme.primary else scheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    destination.short,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (active) scheme.primary else scheme.onSurfaceVariant,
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
    val labelColor = if (inverse) Color.White else scheme.onBackground
    Row(verticalAlignment = Alignment.CenterVertically) {
        val brandGradient = if (palette == 0 && skin == AppUiSkin.COZY_PIXEL_WOOD) {
            listOf(Color(0xFFF3D598), Color(0xFFC28E42))
        } else if (palette == 0 && skin == AppUiSkin.RETRO_EINK_DITHER) {
            listOf(Color(0xFFECECE7), Color(0xFFB4B6BC))
        } else when (palette) {
            1 -> listOf(Color(0xFFE5CAE8), Color(0xFFB88FC8))
            2 -> listOf(Color(0xFFF0DFC4), Color(0xFFD6B58D))
            3 -> listOf(Color(0xFFB7E5D6), Color(0xFF68AD9A))
            4 -> listOf(Color(0xFFF6C2AD), Color(0xFFD57D70))
            5 -> listOf(Color(0xFFC8CEFB), Color(0xFF7986C4))
            6 -> listOf(Color(0xFFF2D69B), Color(0xFFC79B50))
            7 -> listOf(Color(0xFFC3EAD4), Color(0xFF74AE91))
            8 -> listOf(Color(0xFFDAD0FA), Color(0xFF9F8ED6))
            9 -> listOf(Color(0xFFBCEFF5), Color(0xFF6BB7C8))
            10 -> listOf(Color(0xFFF8CFE0), Color(0xFFD086A5))
            11 -> listOf(Color(0xFFC2E3C9), Color(0xFF7CA487))
            else -> listOf(Color(0xFF9DB8E7), Color(0xFF6689C4))
        }
        if (skin.isPixelStyled) {
            PixelPanelSurface(
                modifier = Modifier.size(44.dp),
                skin = skin,
                containerColor = brandGradient.first(),
                borderColor = if (inverse) Color.White.copy(alpha = 0.72f) else scheme.outline,
                shadowColor = if (inverse) Color.Black.copy(alpha = 0.42f) else scheme.onBackground.copy(alpha = 0.28f)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    PixelIcon16(
                        kind = PixelIconKind.BOOK,
                        tint = LibraryNavy,
                        secondaryTint = brandGradient.last(),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        } else {
            Box(
                Modifier
                    .size(43.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Brush.linearGradient(brandGradient)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.AutoStories,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = LibraryNavy
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text(
                "Librarium",
                fontSize = 19.sp,
                letterSpacing = -.25.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                color = labelColor
            )
            Text(
                "CYFROWA BIBLIOTEKA",
                fontSize = 9.sp,
                letterSpacing = 1.1.sp,
                color = labelColor.copy(alpha = if (skin.isPixelStyled) .72f else .62f)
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
    val skin = LocalUiSkin.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (skin.isPixelStyled) {
                Box(Modifier.size(7.dp).background(scheme.primary))
                Spacer(Modifier.width(4.dp))
                Box(Modifier.width(18.dp).height(3.dp).background(scheme.tertiary))
            } else {
                Box(
                    Modifier
                        .width(25.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(EditorialCoral)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "$number  •  $eyebrow",
                fontSize = 10.sp,
                letterSpacing = 1.05.sp,
                color = scheme.onSurfaceVariant,
                fontWeight = if (skin.isPixelStyled) FontWeight.Bold else FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            if (action.isNotEmpty()) Text(
                action,
                fontSize = 10.sp,
                color = scheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(11.dp))
        Text(
            title,
            fontFamily = FontFamily.Serif,
            fontSize = 31.sp,
            lineHeight = 37.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onBackground
        )
        Spacer(Modifier.height(16.dp))
        if (skin.isPixelStyled) {
            Row(Modifier.fillMaxWidth()) {
                Box(Modifier.width(34.dp).height(2.dp).background(scheme.primary))
                Box(Modifier.weight(1f).height(2.dp).background(scheme.outlineVariant))
            }
        } else {
            HorizontalDivider(color = scheme.outlineVariant)
        }
    }
}
