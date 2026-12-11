package pl.librarium

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import pl.librarium.data.HeroCardData
import pl.librarium.data.HeroProfilePrefs
import pl.librarium.data.PixelHeroCardExporter

/**
 * 16-bit RPG modal dialog displaying a live 4:5 pixel-art Reader Hero Card preview,
 * editable hero nickname field, and PNG share/save actions.
 */
@Composable
internal fun HeroCardDialog(
    data: HeroCardData,
    onNicknameChange: (String) -> Unit,
    onSharePng: () -> Unit,
    onSavePng: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val skin = LocalUiSkin.current
    val colors = MaterialTheme.colorScheme
    var nicknameDraft by remember { mutableStateOf(data.nickname) }

    LaunchedEffect(data.nickname) {
        val normalizedDraft = nicknameDraft.trim().take(HeroProfilePrefs.MAX_NICKNAME_LENGTH)
        if (data.nickname != normalizedDraft) {
            nicknameDraft = data.nickname
        }
    }

    val previewData = remember(data, nicknameDraft) {
        data.copy(nickname = nicknameDraft.trim().take(HeroProfilePrefs.MAX_NICKNAME_LENGTH))
    }
    val initialPreviewData = remember { previewData }
    var activeBitmap by remember {
        mutableStateOf<Bitmap?>(
            runCatching {
                PixelHeroCardExporter.renderHeroCardBitmap(
                    data = initialPreviewData,
                    width = 280,
                    height = 350
                )
            }.getOrNull()
        )
    }

    LaunchedEffect(previewData) {
        delay(150)
        val rendered = withContext(Dispatchers.Default) {
            val bitmap = runCatching {
                PixelHeroCardExporter.renderHeroCardBitmap(
                    data = previewData,
                    width = 540,
                    height = 675
                )
            }.getOrNull()
            if (bitmap != null && !isActive) {
                if (!bitmap.isRecycled) bitmap.recycle()
                null
            } else {
                bitmap
            }
        }
        if (rendered != null) {
            if (isActive) {
                activeBitmap = rendered
            } else if (!rendered.isRecycled) {
                rendered.recycle()
            }
        }
    }

    val bitmapForDisposal = activeBitmap
    DisposableEffect(bitmapForDisposal) {
        onDispose {
            if (bitmapForDisposal != null && !bitmapForDisposal.isRecycled) {
                bitmapForDisposal.recycle()
            }
        }
    }

    val previewImageBitmap = remember(activeBitmap) {
        activeBitmap?.takeUnless { it.isRecycled }?.asImageBitmap()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PixelPanelSurface(
            modifier = modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .heightIn(max = 880.dp),
            skin = skin,
            containerColor = colors.surface,
            borderColor = Color(0xFFE5BC54),
            shadowColor = Color(0xFF140D06)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIcon16(
                        kind = PixelIconKind.CROWN,
                        tint = Color(0xFFE5BC54),
                        secondaryTint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Karta Bohatera 16-bit",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = colors.onSurface
                        )
                        Text(
                            text = "LVL ${data.level.level} · ${data.milestoneTitle}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    PixelRpgIconButton(
                        icon = PixelIconKind.CLOSE,
                        contentDescription = "Zamknij",
                        onClick = onDismiss
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelRpgTextField(
                        value = nicknameDraft,
                        onValueChange = { raw ->
                            val clamped = raw.take(HeroProfilePrefs.MAX_NICKNAME_LENGTH)
                            nicknameDraft = clamped
                            onNicknameChange(clamped)
                        },
                        label = "Przydomek bohatera",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Box(
                        modifier = Modifier
                            .widthIn(max = 380.dp)
                            .fillMaxWidth()
                            .aspectRatio(4f / 5f)
                            .align(Alignment.CenterHorizontally)
                            .border(2.dp, Color(0xFFE5BC54)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewImageBitmap != null) {
                            Image(
                                bitmap = previewImageBitmap,
                                contentDescription = "Podgląd karty bohatera",
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "Brak podglądu karty",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 460.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelRpgButton(
                                text = "Udostępnij PNG",
                                onClick = onSharePng,
                                icon = PixelIconKind.SPARK,
                                primary = true,
                                modifier = Modifier.weight(1f)
                            )
                            PixelRpgButton(
                                text = "Zapisz PNG",
                                onClick = onSavePng,
                                icon = PixelIconKind.DOWNLOADS,
                                primary = false,
                                modifier = Modifier.weight(1f)
                            )
                            PixelRpgButton(
                                text = "Zamknij",
                                onClick = onDismiss,
                                icon = PixelIconKind.CLOSE,
                                primary = false
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PixelRpgButton(
                                    text = "Udostępnij PNG",
                                    onClick = onSharePng,
                                    icon = PixelIconKind.SPARK,
                                    primary = true,
                                    modifier = Modifier.weight(1f)
                                )
                                PixelRpgButton(
                                    text = "Zapisz PNG",
                                    onClick = onSavePng,
                                    icon = PixelIconKind.DOWNLOADS,
                                    primary = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            PixelRpgButton(
                                text = "Zamknij",
                                onClick = onDismiss,
                                icon = PixelIconKind.CLOSE,
                                primary = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
