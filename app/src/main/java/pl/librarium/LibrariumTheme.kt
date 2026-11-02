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
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFFDEC18B), onPrimary = Color(0xFF26352C),
        primaryContainer = Color(0xFF345648), onPrimaryContainer = Color(0xFFECE7D7),
        secondary = Color(0xFFC5D3C9), onSecondary = Color(0xFF1C3029),
        background = Color(0xFF101A18), onBackground = Color(0xFFF1F0E8),
        surface = Color(0xFF192822), onSurface = Color(0xFFF1F0E8),
        surfaceVariant = Color(0xFF293D33), onSurfaceVariant = Color(0xFFADBDB0),
        outlineVariant = Color(0xFF3B4C42)
    ) else lightColorScheme(
        primary = Color(0xFF24463D), onPrimary = Color.White,
        primaryContainer = Color(0xFFDEE9DE), onPrimaryContainer = Color(0xFF193A31),
        secondary = Color(0xFFA27B47), onSecondary = Color.White,
        background = Color(0xFFF7F5EF), onBackground = Color(0xFF172D2C),
        surface = Color(0xFFFEFDF9), onSurface = Color(0xFF172D2C),
        surfaceVariant = Color(0xFFEDECE5), onSurfaceVariant = Color(0xFF66756B),
        outlineVariant = Color(0xFFD9DED3)
    )
    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(26.dp)
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 38.sp, lineHeight = 43.sp),
            headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 29.sp, lineHeight = 35.sp),
            titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, lineHeight = 29.sp)
        ),
        content = content
    )
}
