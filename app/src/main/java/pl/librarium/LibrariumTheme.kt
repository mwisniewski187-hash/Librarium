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
    // Edition 31: editorial print palette, intentionally unlike the former forest-green UI.
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFFFFA181), onPrimary = Color(0xFF211C1B),
        primaryContainer = Color(0xFF563A35), onPrimaryContainer = Color(0xFFFFD6C6),
        secondary = Color(0xFFB3C4FF), onSecondary = Color(0xFF242F53),
        secondaryContainer = Color(0xFF3B414C), onSecondaryContainer = Color(0xFFDAE0EB),
        tertiary = Color(0xFFFFA181), onTertiary = Color(0xFF311D18),
        tertiaryContainer = Color(0xFF563A35), onTertiaryContainer = Color(0xFFFFD6C6),
        background = Color(0xFF14171D), onBackground = Color(0xFFF0EFEA),
        surface = Color(0xFF22262D), onSurface = Color(0xFFF0EFEA),
        surfaceVariant = Color(0xFF333840), onSurfaceVariant = Color(0xFFB5B6BB),
        outline = Color(0xFF777781), outlineVariant = Color(0xFF42454F)
    ) else lightColorScheme(
        primary = EditorialCoral, onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDDD3), onPrimaryContainer = Color(0xFF612916),
        secondary = EditorialBlue, onSecondary = Color.White,
        secondaryContainer = Color(0xFFDDD9D1), onSecondaryContainer = Color(0xFF292C33),
        tertiary = EditorialCoral, onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFDDD3), onTertiaryContainer = Color(0xFF612916),
        background = EditorialPaper, onBackground = EditorialInk,
        surface = EditorialCream, onSurface = EditorialInk,
        surfaceVariant = Color(0xFFE7E1D6), onSurfaceVariant = Color(0xFF696963),
        outline = Color(0xFF79756D), outlineVariant = Color(0xFFD9D3C9)
    )
    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(
            small = RoundedCornerShape(3.dp),
            medium = RoundedCornerShape(7.dp),
            large = RoundedCornerShape(11.dp)
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 40.sp, lineHeight = 45.sp),
            headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 31.sp, lineHeight = 36.sp),
            titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 23.sp, lineHeight = 29.sp),
            labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp,
                letterSpacing = .5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        ),
        content = content
    )
}
