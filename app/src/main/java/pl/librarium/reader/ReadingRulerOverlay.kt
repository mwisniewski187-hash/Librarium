package pl.librarium.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.librarium.AppUiSkin
import pl.librarium.LocalUiSkin
import pl.librarium.PixelIcon16
import pl.librarium.PixelIconKind
import pl.librarium.PixelPanelSurface
import pl.librarium.PixelRpgButton
import pl.librarium.PixelRpgChip
import pl.librarium.PixelRpgSlider
import pl.librarium.PixelRpgSwitch
import kotlin.math.roundToInt

private fun rulerFrameAccentForSkin(skin: AppUiSkin): Color = when (skin) {
    AppUiSkin.PIXEL_GRIMOIRE -> Color(0xFFE5B856)
    AppUiSkin.COZY_PIXEL_WOOD -> Color(0xFFD29E44)
    AppUiSkin.RETRO_EINK_DITHER -> Color(0xFFD97C6E)
    AppUiSkin.CLASSIC_EDITORIAL -> Color(0xFF8BC79E)
}

/**
 * Full-screen reading ruler overlay that dims content above and below an open reading band.
 * Neither the dimmed zones nor the clear reading band intercept pointer events, so WebView
 * text selection, PDF scrolling, and page-turn tap zones remain fully unobstructed. Only the
 * compact right-side pixel handle captures vertical drag gestures to reposition the ruler.
 */
@Composable
internal fun ReadingRulerOverlay(
    config: ReadingFocusConfig,
    onPositionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!config.rulerEnabled) return

    val skin = LocalUiSkin.current
    val scheme = MaterialTheme.colorScheme
    val frameAccent = rulerFrameAccentForSkin(skin)
    val safeConfig = remember(config) { ReadingFocusPrefs.clampConfig(config) }
    val density = LocalDensity.current

    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("reading-ruler-overlay")
            .onGloballyPositioned { containerCoords = it }
    ) {
        val containerHeightPx = constraints.maxHeight.toFloat()
        if (containerHeightPx <= 0f) return@BoxWithConstraints

        val bandHeightPx = with(density) { safeConfig.rulerBandHeightDp.dp.toPx() }
            .coerceIn(1f, containerHeightPx)
        val minCenterY = bandHeightPx / 2f
        val maxCenterY = (containerHeightPx - bandHeightPx / 2f).coerceAtLeast(minCenterY)
        val centerY = (safeConfig.rulerPositionFraction * containerHeightPx)
            .coerceIn(minCenterY, maxCenterY)
        val slotTopPx = (centerY - bandHeightPx / 2f).coerceAtLeast(0f)
        val slotBottomPx = (slotTopPx + bandHeightPx).coerceAtMost(containerHeightPx)

        val handleWidthDp = 34.dp
        val handleHeightDp = 46.dp
        val handleHeightPx = with(density) { handleHeightDp.toPx() }
        val handleTopPx = (centerY - handleHeightPx / 2f)
            .coerceIn(0f, (containerHeightPx - handleHeightPx).coerceAtLeast(0f))

        Canvas(modifier = Modifier.fillMaxSize()) {
            val dimColor = Color.Black.copy(alpha = safeConfig.rulerDimAlpha)
            if (slotTopPx > 0f) {
                drawRect(
                    color = dimColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, slotTopPx)
                )
            }
            if (slotBottomPx < size.height) {
                drawRect(
                    color = dimColor,
                    topLeft = Offset(0f, slotBottomPx),
                    size = Size(size.width, size.height - slotBottomPx)
                )
            }

            // 16-bit stepped horizontal pixel rails framing the clear reading window
            val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
            val borderColor = scheme.outline
            val glintColor = Color(0xFFFFF4DA).copy(alpha = 0.55f)
            val topRailY = (slotTopPx - u).coerceAtLeast(0f)
            val bottomRailY = slotBottomPx.coerceAtMost((size.height - u).coerceAtLeast(0f))

            // Top rail: outer dark pixel outline + inner skin-accent pixel bar + corner rivets
            drawRect(borderColor, Offset(0f, (topRailY - u).coerceAtLeast(0f)), Size(size.width, u))
            drawRect(frameAccent, Offset(0f, topRailY), Size(size.width, u))
            drawRect(glintColor, Offset(u * 2f, topRailY), Size((size.width - u * 4f).coerceAtLeast(0f), (u * 0.5f).coerceAtLeast(1f)))
            drawRect(frameAccent, Offset(0f, topRailY), Size(u * 2f, u * 2f))

            // Bottom rail: inner skin-accent pixel bar + outer dark pixel outline + corner rivets
            drawRect(frameAccent, Offset(0f, bottomRailY), Size(size.width, u))
            drawRect(
                borderColor,
                Offset(0f, (bottomRailY + u).coerceAtMost((size.height - u).coerceAtLeast(0f))),
                Size(size.width, u)
            )
            drawRect(
                frameAccent,
                Offset(0f, (bottomRailY - u).coerceAtLeast(0f)),
                Size(u * 2f, u * 2f)
            )
        }

        PixelRulerDragHandle(
            centerYPx = centerY,
            containerHeightPx = containerHeightPx,
            containerCoordsProvider = { containerCoords },
            frameAccent = frameAccent,
            onPositionChange = onPositionChange,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 6.dp)
                .offset { IntOffset(0, handleTopPx.roundToInt()) }
                .width(handleWidthDp)
                .height(handleHeightDp)
        )
    }
}

@Composable
private fun PixelRulerDragHandle(
    centerYPx: Float,
    containerHeightPx: Float,
    containerCoordsProvider: () -> LayoutCoordinates?,
    frameAccent: Color,
    onPositionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val latestCenterY by rememberUpdatedState(centerYPx)
    val latestContainerHeight by rememberUpdatedState(containerHeightPx)
    val latestOnPositionChange by rememberUpdatedState(onPositionChange)
    val latestContainerCoordsProvider by rememberUpdatedState(containerCoordsProvider)
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = modifier
            .testTag("reading-ruler-handle")
            .semantics { contentDescription = "Przesuń linijkę czytania" }
            .onGloballyPositioned { handleCoords = it }
            .pointerInput(Unit) {
                var grabOffsetFromCenterPx = 0f
                var fallbackCenterPx = latestCenterY
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        val container = latestContainerCoordsProvider()
                        val handle = handleCoords
                        if (container != null && handle != null && container.isAttached && handle.isAttached) {
                            val pointerYInContainer = container.localPositionOf(handle, startOffset).y
                            grabOffsetFromCenterPx = pointerYInContainer - latestCenterY
                        } else {
                            grabOffsetFromCenterPx = 0f
                            fallbackCenterPx = latestCenterY
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val height = latestContainerHeight.coerceAtLeast(1f)
                        val container = latestContainerCoordsProvider()
                        val handle = handleCoords
                        val nextCenterPx = if (container != null && handle != null && container.isAttached && handle.isAttached) {
                            container.localPositionOf(handle, change.position).y - grabOffsetFromCenterPx
                        } else {
                            fallbackCenterPx += dragAmount
                            fallbackCenterPx
                        }
                        val nextFraction = (nextCenterPx / height)
                            .coerceIn(ReadingFocusPrefs.MIN_RULER_POS, ReadingFocusPrefs.MAX_RULER_POS)
                        latestOnPositionChange(nextFraction)
                    }
                )
            }
            .drawBehind {
                val u = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)
                val bw = (size.width - u).coerceAtLeast(u * 4f)
                val bh = (size.height - u).coerceAtLeast(u * 4f)
                // Hard 16-bit drop shadow
                drawRect(scheme.onBackground.copy(alpha = 0.36f), Offset(u, u), Size(bw, bh))
                // Stone/parchment handle body
                drawRect(scheme.surface, Offset.Zero, Size(bw, bh))
                // Top-left bevel
                drawRect(Color(0xFFFFF4DA).copy(alpha = 0.28f), Offset(u, u), Size(bw - 2f * u, u))
                // Outer pixel frame
                drawRect(scheme.outline, Offset(u, 0f), Size(bw - 2f * u, u))
                drawRect(scheme.outline, Offset(u, bh - u), Size(bw - 2f * u, u))
                drawRect(scheme.outline, Offset(0f, u), Size(u, bh - 2f * u))
                drawRect(scheme.outline, Offset(bw - u, u), Size(u, bh - 2f * u))
                // Corner gold rivets
                drawRect(frameAccent, Offset(u, u), Size(u, u))
                drawRect(frameAccent, Offset(bw - 2f * u, u), Size(u, u))
                drawRect(frameAccent, Offset(u, bh - 2f * u), Size(u, u))
                drawRect(frameAccent, Offset(bw - 2f * u, bh - 2f * u), Size(u, u))
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(end = 2.dp, bottom = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(2.dp)
                        .background(frameAccent)
                )
            }
        }
    }
}

/**
 * Compact 16-bit RPG control section for Reader sheets and `Ustawienia -> Czytanie`,
 * exposing Bionic Reading strength (EPUB) and Reading Ruler toggle + tuning sliders.
 */
@Composable
internal fun FocusToolsSheetSection(
    config: ReadingFocusConfig,
    showBionicControls: Boolean,
    onConfigChange: (ReadingFocusConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalUiSkin.current
    val scheme = MaterialTheme.colorScheme
    val safeConfig = remember(config) { ReadingFocusPrefs.clampConfig(config) }
    val isAnyActive = safeConfig.bionicStrength != BionicStrength.OFF || safeConfig.rulerEnabled

    PixelPanelSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("focus-tools-sheet-section"),
        skin = skin,
        containerColor = scheme.surfaceVariant.copy(alpha = 0.52f),
        borderColor = if (isAnyActive) scheme.primary else scheme.outline
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelIcon16(
                    kind = PixelIconKind.CANDLE,
                    tint = if (isAnyActive) scheme.primary else scheme.onSurfaceVariant,
                    secondaryTint = scheme.tertiary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Tryb skupienia",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (isAnyActive) {
                    Text(
                        text = "AKTYWNY",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = scheme.primary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Bionic Reading",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = scheme.onSurface
                )
                if (!showBionicControls) {
                    Text(
                        text = "Bionic działa w EPUB",
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.testTag("bionic-epub-only-hint")
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .alpha(if (showBionicControls) 1f else 0.50f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BionicStrength.entries.forEach { strength ->
                        PixelRpgChip(
                            label = strength.labelPl,
                            selected = safeConfig.bionicStrength == strength,
                            onClick = {
                                if (showBionicControls) {
                                    onConfigChange(safeConfig.copy(bionicStrength = strength))
                                }
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = scheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Linijka czytania",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Szczelina tekstu i przyciemnienie tła",
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                PixelRpgSwitch(
                    checked = safeConfig.rulerEnabled,
                    onCheckedChange = { enabled ->
                        onConfigChange(safeConfig.copy(rulerEnabled = enabled))
                    }
                )
            }

            if (safeConfig.rulerEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Wysokość szczeliny: ${safeConfig.rulerBandHeightDp} dp",
                        fontSize = 12.sp,
                        color = scheme.onSurface
                    )
                    PixelRpgSlider(
                        value = safeConfig.rulerBandHeightDp.toFloat(),
                        onValueChange = { nextHeight ->
                            onConfigChange(
                                safeConfig.copy(
                                    rulerBandHeightDp = nextHeight.roundToInt().coerceIn(
                                        ReadingFocusPrefs.MIN_RULER_HEIGHT_DP,
                                        ReadingFocusPrefs.MAX_RULER_HEIGHT_DP
                                    )
                                )
                            )
                        },
                        valueRange = ReadingFocusPrefs.MIN_RULER_HEIGHT_DP.toFloat()..
                            ReadingFocusPrefs.MAX_RULER_HEIGHT_DP.toFloat(),
                        segments = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val dimPercent = (safeConfig.rulerDimAlpha * 100f).roundToInt()
                    Text(
                        text = "Przyciemnienie tła: $dimPercent%",
                        fontSize = 12.sp,
                        color = scheme.onSurface
                    )
                    PixelRpgSlider(
                        value = safeConfig.rulerDimAlpha,
                        onValueChange = { nextAlpha ->
                            onConfigChange(
                                safeConfig.copy(
                                    rulerDimAlpha = nextAlpha.coerceIn(
                                        ReadingFocusPrefs.MIN_RULER_DIM_ALPHA,
                                        ReadingFocusPrefs.MAX_RULER_DIM_ALPHA
                                    )
                                )
                            )
                        },
                        valueRange = ReadingFocusPrefs.MIN_RULER_DIM_ALPHA..ReadingFocusPrefs.MAX_RULER_DIM_ALPHA,
                        segments = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                PixelRpgButton(
                    text = "Wyśrodkuj linijkę",
                    onClick = {
                        onConfigChange(
                            safeConfig.copy(rulerPositionFraction = ReadingFocusPrefs.DEFAULT_RULER_POS)
                        )
                    },
                    primary = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
