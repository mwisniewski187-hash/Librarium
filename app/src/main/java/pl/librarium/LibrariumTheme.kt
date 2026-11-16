package pl.librarium

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** UI palette shared by the app shell and the reader's outer chrome. */
internal val LocalUiPalette = compositionLocalOf { 0 }

/** 0–2 = existing themes; 3–7 = unlockable rewards. Reader page colors stay independent. */
@Composable
fun LibrariumTheme(
    dark: Boolean,
    palette: Int = 0,
    skin: AppUiSkin = AppUiSkin.PIXEL_GRIMOIRE,
    content: @Composable () -> Unit
) {
    // Edition 32: calm contemporary library; navy, mist-blue, soft surfaces.
    val baseScheme = if (dark) darkColorScheme(
        primary = Color(0xFFBDCCF4), onPrimary = Color(0xFF172541),
        primaryContainer = Color(0xFF304765), onPrimaryContainer = Color(0xFFE2ECFF),
        secondary = Color(0xFFD5C2A2), onSecondary = Color(0xFF332718),
        secondaryContainer = Color(0xFF493F35), onSecondaryContainer = Color(0xFFF7E4C9),
        tertiary = Color(0xFFA8C0D6), onTertiary = Color(0xFF1A3247),
        tertiaryContainer = Color(0xFF344B61), onTertiaryContainer = Color(0xFFE1F0FF),
        background = Color(0xFF131D2C), onBackground = Color(0xFFEFF3FA),
        surface = Color(0xFF1C2A40), onSurface = Color(0xFFF0F3F9),
        surfaceVariant = Color(0xFF2B3D55), onSurfaceVariant = Color(0xFFBAC6D5),
        outline = Color(0xFF657B94), outlineVariant = Color(0xFF374960)
    ) else lightColorScheme(
        primary = Color(0xFF425F91), onPrimary = Color.White,
        primaryContainer = Color(0xFFE2EAF9), onPrimaryContainer = Color(0xFF263D66),
        secondary = Color(0xFF8D7156), onSecondary = Color.White,
        secondaryContainer = Color(0xFFF0E5D9), onSecondaryContainer = Color(0xFF5C442E),
        tertiary = Color(0xFF607F9F), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFDFEAF4), onTertiaryContainer = Color(0xFF294966),
        background = Color(0xFFF3F5F9), onBackground = Color(0xFF19283D),
        surface = Color(0xFFFFFFFF), onSurface = Color(0xFF19283D),
        surfaceVariant = Color(0xFFEAF0F7), onSurfaceVariant = Color(0xFF65738B),
        outline = Color(0xFF8492A5), outlineVariant = Color(0xFFDCE3EE)
    )
    val clampedPalette = palette.coerceIn(0, 11)
    val paletteScheme = when (clampedPalette) {
        1 -> if (dark) baseScheme.copy(
            primary = Color(0xFFE1BFE5), onPrimary = Color(0xFF3A2844),
            primaryContainer = Color(0xFF593B61), onPrimaryContainer = Color(0xFFF9E4FA),
            secondary = Color(0xFFD4BCD1), secondaryContainer = Color(0xFF4A3B4B),
            background = Color(0xFF1B1723), surface = Color(0xFF2C2434),
            surfaceVariant = Color(0xFF44384D)
        ) else baseScheme.copy(
            primary = Color(0xFF745887), onPrimary = Color.White,
            primaryContainer = Color(0xFFEFE4F4), onPrimaryContainer = Color(0xFF493051),
            secondary = Color(0xFF937591), secondaryContainer = Color(0xFFF2E6F1),
            background = Color(0xFFF8F5F8),
            surfaceVariant = Color(0xFFF0EAF2)
        )
        2 -> if (dark) baseScheme.copy(
            primary = Color(0xFFE2C8A8), onPrimary = Color(0xFF463628),
            primaryContainer = Color(0xFF5D4939), onPrimaryContainer = Color(0xFFF6E4CD),
            secondary = Color(0xFFCBBFB1), secondaryContainer = Color(0xFF4D423B),
            background = Color(0xFF211E1B), surface = Color(0xFF312A25),
            surfaceVariant = Color(0xFF493F37)
        ) else baseScheme.copy(
            primary = Color(0xFF77624D), onPrimary = Color.White,
            primaryContainer = Color(0xFFF0E6D9), onPrimaryContainer = Color(0xFF55402F),
            secondary = Color(0xFF96836D), secondaryContainer = Color(0xFFF2E9DE),
            background = Color(0xFFF7F5F0),
            surfaceVariant = Color(0xFFF0EAE0)
        )
        3 -> if (dark) baseScheme.copy(
            primary = Color(0xFF9CD9C9), onPrimary = Color(0xFF113C36),
            primaryContainer = Color(0xFF244F48), onPrimaryContainer = Color(0xFFD8FFF0),
            secondary = Color(0xFFB4D4CA), background = Color(0xFF10241F),
            surface = Color(0xFF1D332D), surfaceVariant = Color(0xFF2C4840)
        ) else baseScheme.copy(
            primary = Color(0xFF286B62), onPrimary = Color.White,
            primaryContainer = Color(0xFFD8EFE4), onPrimaryContainer = Color(0xFF17493F),
            secondary = Color(0xFF527C6F), background = Color(0xFFF0F7F3),
            surfaceVariant = Color(0xFFE2F1EA)
        )
        4 -> if (dark) baseScheme.copy(
            primary = Color(0xFFF3B4A7), onPrimary = Color(0xFF502922),
            primaryContainer = Color(0xFF633A37), onPrimaryContainer = Color(0xFFFFE7DC),
            secondary = Color(0xFFDFB8A8), background = Color(0xFF281B20),
            surface = Color(0xFF38282E), surfaceVariant = Color(0xFF51373E)
        ) else baseScheme.copy(
            primary = Color(0xFFAA5E56), onPrimary = Color.White,
            primaryContainer = Color(0xFFFCE3D8), onPrimaryContainer = Color(0xFF683A35),
            secondary = Color(0xFFAE775D), background = Color(0xFFFCF6F2),
            surfaceVariant = Color(0xFFF7EAE3)
        )
        5 -> if (dark) baseScheme.copy(
            primary = Color(0xFFC0C7FA), onPrimary = Color(0xFF263153),
            primaryContainer = Color(0xFF37476E), onPrimaryContainer = Color(0xFFE8E9FF),
            secondary = Color(0xFFB6B1D7), background = Color(0xFF161A2D),
            surface = Color(0xFF242B47), surfaceVariant = Color(0xFF353D60)
        ) else baseScheme.copy(
            primary = Color(0xFF395687), onPrimary = Color.White,
            primaryContainer = Color(0xFFE3E7FA), onPrimaryContainer = Color(0xFF283D68),
            secondary = Color(0xFF6F6FAD), background = Color(0xFFF2F4FA),
            surfaceVariant = Color(0xFFE9EBF8)
        )
        6 -> if (dark) baseScheme.copy(
            primary = Color(0xFFEBCD84), onPrimary = Color(0xFF493413),
            primaryContainer = Color(0xFF62502B), onPrimaryContainer = Color(0xFFFFEDC3),
            secondary = Color(0xFFD8C29F), background = Color(0xFF262119),
            surface = Color(0xFF362E22), surfaceVariant = Color(0xFF4A3F2C)
        ) else baseScheme.copy(
            primary = Color(0xFF98702D), onPrimary = Color.White,
            primaryContainer = Color(0xFFF7E9C9), onPrimaryContainer = Color(0xFF62491F),
            secondary = Color(0xFF9B7F52), background = Color(0xFFFBF7EB),
            surfaceVariant = Color(0xFFF3EBD8)
        )
        7 -> if (dark) baseScheme.copy(
            primary = Color(0xFFB4E6CD), onPrimary = Color(0xFF193B2B),
            primaryContainer = Color(0xFF305541), onPrimaryContainer = Color(0xFFE2FFE9),
            secondary = Color(0xFFB1D3C0), background = Color(0xFF14261F),
            surface = Color(0xFF20392F), surfaceVariant = Color(0xFF315144)
        ) else baseScheme.copy(
            primary = Color(0xFF477563), onPrimary = Color.White,
            primaryContainer = Color(0xFFDDF1E4), onPrimaryContainer = Color(0xFF285442),
            secondary = Color(0xFF608A73), background = Color(0xFFF1F8F2),
            surfaceVariant = Color(0xFFE5F2E8)
        )
        8 -> if (dark) baseScheme.copy(
            primary = Color(0xFFD9C8FF), onPrimary = Color(0xFF322456),
            primaryContainer = Color(0xFF4F426F), onPrimaryContainer = Color(0xFFF3E9FF),
            secondary = Color(0xFFB5A9D3), background = Color(0xFF211B31),
            surface = Color(0xFF302742), surfaceVariant = Color(0xFF443855)
        ) else baseScheme.copy(
            primary = Color(0xFF7666A2), onPrimary = Color.White,
            primaryContainer = Color(0xFFEBE3FB), onPrimaryContainer = Color(0xFF4C386A),
            secondary = Color(0xFF917CB2), background = Color(0xFFF9F6FD),
            surfaceVariant = Color(0xFFF0E9FA)
        )
        9 -> if (dark) baseScheme.copy(
            primary = Color(0xFF91D9E5), onPrimary = Color(0xFF123A4A),
            primaryContainer = Color(0xFF245269), onPrimaryContainer = Color(0xFFD3F6FA),
            secondary = Color(0xFF9FBEC9), background = Color(0xFF0C242F),
            surface = Color(0xFF1B3946), surfaceVariant = Color(0xFF294C57)
        ) else baseScheme.copy(
            primary = Color(0xFF176F82), onPrimary = Color.White,
            primaryContainer = Color(0xFFD6F2F2), onPrimaryContainer = Color(0xFF145462),
            secondary = Color(0xFF4A8791), background = Color(0xFFF0F9F9),
            surfaceVariant = Color(0xFFDCF1F3)
        )
        10 -> if (dark) baseScheme.copy(
            primary = Color(0xFFF4B8CE), onPrimary = Color(0xFF4B2437),
            primaryContainer = Color(0xFF694057), onPrimaryContainer = Color(0xFFFFE7F2),
            secondary = Color(0xFFCB9CAC), background = Color(0xFF2C1C29),
            surface = Color(0xFF422B3B), surfaceVariant = Color(0xFF583D4D)
        ) else baseScheme.copy(
            primary = Color(0xFF9F526D), onPrimary = Color.White,
            primaryContainer = Color(0xFFF9E0E9), onPrimaryContainer = Color(0xFF6B344F),
            secondary = Color(0xFFAB6D86), background = Color(0xFFFEF6F9),
            surfaceVariant = Color(0xFFF6E6ED)
        )
        11 -> if (dark) baseScheme.copy(
            primary = Color(0xFFACDAB7), onPrimary = Color(0xFF173E2B),
            primaryContainer = Color(0xFF335845), onPrimaryContainer = Color(0xFFE5F8E6),
            secondary = Color(0xFFAAC4AF), background = Color(0xFF14241C),
            surface = Color(0xFF263D2F), surfaceVariant = Color(0xFF365443)
        ) else baseScheme.copy(
            primary = Color(0xFF44654F), onPrimary = Color.White,
            primaryContainer = Color(0xFFDDEADD), onPrimaryContainer = Color(0xFF2A4835),
            secondary = Color(0xFF6D856C), background = Color(0xFFF3F7F1),
            surfaceVariant = Color(0xFFE5EDE3)
        )
        else -> baseScheme
    }
    val scheme = if (clampedPalette != 0) {
        paletteScheme
    } else {
        when (skin) {
            AppUiSkin.COZY_PIXEL_WOOD -> if (dark) paletteScheme.copy(
                primary = Color(0xFFE6BE7A),
                onPrimary = Color(0xFF3A230D),
                primaryContainer = Color(0xFF5A3D22),
                onPrimaryContainer = Color(0xFFFCE6C2),
                secondary = Color(0xFFC99E67),
                onSecondary = Color(0xFF34210E),
                secondaryContainer = Color(0xFF493221),
                onSecondaryContainer = Color(0xFFF5DFC3),
                tertiary = Color(0xFFA7C9A2),
                onTertiary = Color(0xFF1B3319),
                tertiaryContainer = Color(0xFF2B4729),
                onTertiaryContainer = Color(0xFFDDF3DA),
                background = Color(0xFF1D140E),
                onBackground = Color(0xFFF6EAD7),
                surface = Color(0xFF2A1D14),
                onSurface = Color(0xFFF6EAD7),
                surfaceVariant = Color(0xFF3B2A1E),
                onSurfaceVariant = Color(0xFFD1BEA4),
                outline = Color(0xFF9C764D),
                outlineVariant = Color(0xFF533C2B)
            ) else paletteScheme.copy(
                primary = Color(0xFF7A4B26),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF2DFC4),
                onPrimaryContainer = Color(0xFF472810),
                secondary = Color(0xFFB58238),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFF5E7CE),
                onSecondaryContainer = Color(0xFF4E3512),
                tertiary = Color(0xFF4D6B4A),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFDCE8D6),
                onTertiaryContainer = Color(0xFF233B21),
                background = Color(0xFFF6EFE2),
                onBackground = Color(0xFF2B1D12),
                surface = Color(0xFFFDF8EE),
                onSurface = Color(0xFF2B1D12),
                surfaceVariant = Color(0xFFEDE0CB),
                onSurfaceVariant = Color(0xFF6B533E),
                outline = Color(0xFF7A5A3A),
                outlineVariant = Color(0xFFD9C5A8)
            )

            AppUiSkin.RETRO_EINK_DITHER -> if (dark) paletteScheme.copy(
                primary = Color(0xFFF1F1EC),
                onPrimary = Color(0xFF121316),
                primaryContainer = Color(0xFF2D3036),
                onPrimaryContainer = Color(0xFFF5F5F0),
                secondary = Color(0xFFC6C7C2),
                onSecondary = Color(0xFF18191D),
                secondaryContainer = Color(0xFF26282E),
                onSecondaryContainer = Color(0xFFE5E6E1),
                tertiary = Color(0xFFA4A7AE),
                onTertiary = Color(0xFF15161A),
                tertiaryContainer = Color(0xFF2B2E34),
                onTertiaryContainer = Color(0xFFE5E6E1),
                background = Color(0xFF111214),
                onBackground = Color(0xFFF2F2EC),
                surface = Color(0xFF1B1D20),
                onSurface = Color(0xFFF2F2EC),
                surfaceVariant = Color(0xFF292C31),
                onSurfaceVariant = Color(0xFFC5C7CC),
                outline = Color(0xFFDADAD2),
                outlineVariant = Color(0xFF45484F)
            ) else paletteScheme.copy(
                primary = Color(0xFF181A1F),
                onPrimary = Color(0xFFFAFAFA),
                primaryContainer = Color(0xFFE3E4E6),
                onPrimaryContainer = Color(0xFF101215),
                secondary = Color(0xFF44484F),
                onSecondary = Color(0xFFFAFAFA),
                secondaryContainer = Color(0xFFEAEBED),
                onSecondaryContainer = Color(0xFF1D1F23),
                tertiary = Color(0xFF5A5E66),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFE4E5E8),
                onTertiaryContainer = Color(0xFF1D1F23),
                background = Color(0xFFF4F3EE),
                onBackground = Color(0xFF121316),
                surface = Color(0xFFFAF9F5),
                onSurface = Color(0xFF121316),
                surfaceVariant = Color(0xFFE6E5DF),
                onSurfaceVariant = Color(0xFF3E4147),
                outline = Color(0xFF25282E),
                outlineVariant = Color(0xFFC8C7C0)
            )

            AppUiSkin.PIXEL_GRIMOIRE, AppUiSkin.CLASSIC_EDITORIAL -> paletteScheme
        }
    }
    val shapes = if (skin.isPixelStyled) {
        Shapes(
            extraSmall = RoundedCornerShape(0.dp),
            small = RoundedCornerShape(0.dp),
            medium = RoundedCornerShape(0.dp),
            large = RoundedCornerShape(0.dp),
            extraLarge = RoundedCornerShape(0.dp)
        )
    } else {
        Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp)
        )
    }
    CompositionLocalProvider(
        LocalUiPalette provides clampedPalette,
        LocalUiSkin provides skin
    ) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = shapes,
            typography = Typography(
                headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 29.sp, lineHeight = 35.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp,
                    letterSpacing = .5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            ),
            content = content
        )
    }
}
