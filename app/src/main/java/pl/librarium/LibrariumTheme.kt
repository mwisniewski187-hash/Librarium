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

/** 0 = Ocean blue, 1 = Amethyst, 2 = Warm stone. Reader page colors stay independent. */
@Composable
fun LibrariumTheme(
    dark: Boolean, palette: Int = 0, content: @Composable () -> Unit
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
    val scheme = when (palette.coerceIn(0, 2)) {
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
        else -> baseScheme
    }
    CompositionLocalProvider(LocalUiPalette provides palette.coerceIn(0, 2)) {
    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp)
        ),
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
