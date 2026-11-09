package pl.librarium

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One source of truth for the real Android app and visual snapshot tests. */
@Composable
fun LibrariumTheme(dark: Boolean, content: @Composable () -> Unit) {
    // Edition 32: calm contemporary library; navy, mist-blue, soft surfaces.
    val scheme = if (dark) darkColorScheme(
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
