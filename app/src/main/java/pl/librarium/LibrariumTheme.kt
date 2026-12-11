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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** UI palette shared by the app shell and the reader's outer chrome. */
internal val LocalUiPalette = compositionLocalOf { 0 }

/** 0–2 = core RPG themes; 3–11 = unlockable reward palettes. Reader page colors stay independent. */
@Composable
fun LibrariumTheme(
    dark: Boolean,
    palette: Int = 0,
    skin: AppUiSkin = AppUiSkin.PIXEL_GRIMOIRE,
    content: @Composable () -> Unit
) {
    // Default RPG world ("Gildia Skrybów: Pergamin i Dąb" / "Nocne Sanktuarium Maga")
    val baseScheme = if (dark) darkColorScheme(
        primary = Color(0xFFE5B856), onPrimary = Color(0xFF261806),
        primaryContainer = Color(0xFF4A3A1E), onPrimaryContainer = Color(0xFFFFE6A6),
        secondary = Color(0xFF6BC09A), onSecondary = Color(0xFF0E291D),
        secondaryContainer = Color(0xFF224436), onSecondaryContainer = Color(0xFFCFF5E2),
        tertiary = Color(0xFFE27C68), onTertiary = Color(0xFF34100A),
        tertiaryContainer = Color(0xFF4C2520), onTertiaryContainer = Color(0xFFFFDBD4),
        background = Color(0xFF141624), onBackground = Color(0xFFF3E6CE),
        surface = Color(0xFF1E2338), onSurface = Color(0xFFF3E6CE),
        surfaceVariant = Color(0xFF2A314D), onSurfaceVariant = Color(0xFFB9B0A0),
        outline = Color(0xFFD4A74A), outlineVariant = Color(0xFF444D70)
    ) else lightColorScheme(
        primary = Color(0xFF7D431A), onPrimary = Color(0xFFFFF5E4),
        primaryContainer = Color(0xFFCFA36B), onPrimaryContainer = Color(0xFF2A1405),
        secondary = Color(0xFF2D6B4F), onSecondary = Color(0xFFFFF5E4),
        secondaryContainer = Color(0xFFB7CEB1), onSecondaryContainer = Color(0xFF133022),
        tertiary = Color(0xFF9E3A2E), onTertiary = Color(0xFFFFF5E4),
        tertiaryContainer = Color(0xFFE7C2AC), onTertiaryContainer = Color(0xFF3E140E),
        background = Color(0xFFDDC7A4), onBackground = Color(0xFF23150B),
        surface = Color(0xFFECDDC0), onSurface = Color(0xFF23150B),
        surfaceVariant = Color(0xFFCDB48D), onSurfaceVariant = Color(0xFF5D432A),
        outline = Color(0xFF472C19), outlineVariant = Color(0xFF997C56)
    )

    val clampedPalette = palette.coerceIn(0, 11)
    val paletteScheme = when (clampedPalette) {
        1 -> if (dark) baseScheme.copy(
            primary = Color(0xFFE1BFE5), onPrimary = Color(0xFF3A2844),
            primaryContainer = Color(0xFF593B61), onPrimaryContainer = Color(0xFFF9E4FA),
            secondary = Color(0xFFD4BCD1), secondaryContainer = Color(0xFF4A3B4B),
            background = Color(0xFF1B1723), surface = Color(0xFF2C2434),
            surfaceVariant = Color(0xFF44384D), outline = Color(0xFFCBA6D6),
            outlineVariant = Color(0xFF5D4B69)
        ) else baseScheme.copy(
            primary = Color(0xFF745887), onPrimary = Color(0xFFFFF5FB),
            primaryContainer = Color(0xFFE1CFE9), onPrimaryContainer = Color(0xFF3D2448),
            secondary = Color(0xFF8C6B8A), secondaryContainer = Color(0xFFE8D7E7),
            background = Color(0xFFDFD2E3), surface = Color(0xFFEEE8EE),
            surfaceVariant = Color(0xFFCFBED6), onSurface = Color(0xFF24162B),
            onBackground = Color(0xFF24162B), onSurfaceVariant = Color(0xFF594163),
            outline = Color(0xFF462E52), outlineVariant = Color(0xFF9981A6)
        )
        2 -> if (dark) baseScheme.copy(
            primary = Color(0xFFE2C8A8), onPrimary = Color(0xFF463628),
            primaryContainer = Color(0xFF5D4939), onPrimaryContainer = Color(0xFFF6E4CD),
            secondary = Color(0xFFCBBFB1), secondaryContainer = Color(0xFF4D423B),
            background = Color(0xFF211E1B), surface = Color(0xFF312A25),
            surfaceVariant = Color(0xFF493F37), outline = Color(0xFFD5B793),
            outlineVariant = Color(0xFF635447)
        ) else baseScheme.copy(
            primary = Color(0xFF77624D), onPrimary = Color(0xFFFFF6E8),
            primaryContainer = Color(0xFFE1CEB6), onPrimaryContainer = Color(0xFF3F2D1D),
            secondary = Color(0xFF8D765C), secondaryContainer = Color(0xFFE8DCC9),
            background = Color(0xFFE3D5C0), surface = Color(0xFFEFEAE0),
            surfaceVariant = Color(0xFFD5C1A5), onSurface = Color(0xFF261B11),
            onBackground = Color(0xFF261B11), onSurfaceVariant = Color(0xFF5E4A36),
            outline = Color(0xFF4D3B28), outlineVariant = Color(0xFF9F896E)
        )
        3 -> if (dark) baseScheme.copy(
            primary = Color(0xFF9CD9C9), onPrimary = Color(0xFF113C36),
            primaryContainer = Color(0xFF244F48), onPrimaryContainer = Color(0xFFD8FFF0),
            secondary = Color(0xFFB4D4CA), background = Color(0xFF10241F),
            surface = Color(0xFF1D332D), surfaceVariant = Color(0xFF2C4840),
            outline = Color(0xFF7BC4B0), outlineVariant = Color(0xFF3B6055)
        ) else baseScheme.copy(
            primary = Color(0xFF286B62), onPrimary = Color(0xFFF2FBF6),
            primaryContainer = Color(0xFFC2DFD2), onPrimaryContainer = Color(0xFF123B33),
            secondary = Color(0xFF4A7466), background = Color(0xFFCDE0D6),
            surface = Color(0xFFE1EDE6), surfaceVariant = Color(0xFFB7D1C3),
            onSurface = Color(0xFF102822), onBackground = Color(0xFF102822),
            onSurfaceVariant = Color(0xFF36594E),
            outline = Color(0xFF1A473E), outlineVariant = Color(0xFF759B8C)
        )
        4 -> if (dark) baseScheme.copy(
            primary = Color(0xFFF3B4A7), onPrimary = Color(0xFF502922),
            primaryContainer = Color(0xFF633A37), onPrimaryContainer = Color(0xFFFFE7DC),
            secondary = Color(0xFFDFB8A8), background = Color(0xFF281B20),
            surface = Color(0xFF38282E), surfaceVariant = Color(0xFF51373E),
            outline = Color(0xFFE19E90), outlineVariant = Color(0xFF6B4A52)
        ) else baseScheme.copy(
            primary = Color(0xFF9F534B), onPrimary = Color(0xFFFFF4EE),
            primaryContainer = Color(0xFFEBCEC1), onPrimaryContainer = Color(0xFF522823),
            secondary = Color(0xFF9E6B52), background = Color(0xFFEAD4CA),
            surface = Color(0xFFF3E4DC), surfaceVariant = Color(0xFFDEC0B3),
            onSurface = Color(0xFF2C1513), onBackground = Color(0xFF2C1513),
            onSurfaceVariant = Color(0xFF663D38),
            outline = Color(0xFF5D2D27), outlineVariant = Color(0xFFA97B72)
        )
        5 -> if (dark) baseScheme.copy(
            primary = Color(0xFFC0C7FA), onPrimary = Color(0xFF263153),
            primaryContainer = Color(0xFF37476E), onPrimaryContainer = Color(0xFFE8E9FF),
            secondary = Color(0xFFB6B1D7), background = Color(0xFF161A2D),
            surface = Color(0xFF242B47), surfaceVariant = Color(0xFF353D60),
            outline = Color(0xFF9BA6E3), outlineVariant = Color(0xFF49537E)
        ) else baseScheme.copy(
            primary = Color(0xFF395687), onPrimary = Color(0xFFF3F5FF),
            primaryContainer = Color(0xFFCED5EE), onPrimaryContainer = Color(0xFF1F3256),
            secondary = Color(0xFF64669E), background = Color(0xFFD1D6EA),
            surface = Color(0xFFE4E7F4), surfaceVariant = Color(0xFFBEC5E0),
            onSurface = Color(0xFF161F38), onBackground = Color(0xFF161F38),
            onSurfaceVariant = Color(0xFF424E73),
            outline = Color(0xFF25375E), outlineVariant = Color(0xFF7B87AE)
        )
        6 -> if (dark) baseScheme.copy(
            primary = Color(0xFFEBCD84), onPrimary = Color(0xFF493413),
            primaryContainer = Color(0xFF62502B), onPrimaryContainer = Color(0xFFFFEDC3),
            secondary = Color(0xFFD8C29F), background = Color(0xFF262119),
            surface = Color(0xFF362E22), surfaceVariant = Color(0xFF4A3F2C),
            outline = Color(0xFFD9B663), outlineVariant = Color(0xFF65553A)
        ) else baseScheme.copy(
            primary = Color(0xFF916A26), onPrimary = Color(0xFFFFF7E5),
            primaryContainer = Color(0xFFEBD9AE), onPrimaryContainer = Color(0xFF4F3811),
            secondary = Color(0xFF8E7246), background = Color(0xFFE7D8B6),
            surface = Color(0xFFF2E8CE), surfaceVariant = Color(0xFFD9C59A),
            onSurface = Color(0xFF2B200B), onBackground = Color(0xFF2B200B),
            onSurfaceVariant = Color(0xFF634D25),
            outline = Color(0xFF593F15), outlineVariant = Color(0xFFA38853)
        )
        7 -> if (dark) baseScheme.copy(
            primary = Color(0xFFB4E6CD), onPrimary = Color(0xFF193B2B),
            primaryContainer = Color(0xFF305541), onPrimaryContainer = Color(0xFFE2FFE9),
            secondary = Color(0xFFB1D3C0), background = Color(0xFF14261F),
            surface = Color(0xFF20392F), surfaceVariant = Color(0xFF315144),
            outline = Color(0xFF8DCEAE), outlineVariant = Color(0xFF426A59)
        ) else baseScheme.copy(
            primary = Color(0xFF3F6E5B), onPrimary = Color(0xFFF2FBF5),
            primaryContainer = Color(0xFFC8E2D2), onPrimaryContainer = Color(0xFF1A4030),
            secondary = Color(0xFF567F69), background = Color(0xFFCFE2D4),
            surface = Color(0xFFE2EFE5), surfaceVariant = Color(0xFFBAD3C1),
            onSurface = Color(0xFF142B21), onBackground = Color(0xFF142B21),
            onSurfaceVariant = Color(0xFF3A5C4C),
            outline = Color(0xFF24493A), outlineVariant = Color(0xFF789B87)
        )
        8 -> if (dark) baseScheme.copy(
            primary = Color(0xFFD9C8FF), onPrimary = Color(0xFF322456),
            primaryContainer = Color(0xFF4F426F), onPrimaryContainer = Color(0xFFF3E9FF),
            secondary = Color(0xFFB5A9D3), background = Color(0xFF211B31),
            surface = Color(0xFF302742), surfaceVariant = Color(0xFF443855),
            outline = Color(0xFFBEA7EE), outlineVariant = Color(0xFF5C4D75)
        ) else baseScheme.copy(
            primary = Color(0xFF6D5D99), onPrimary = Color(0xFFF9F5FF),
            primaryContainer = Color(0xFFDCD2F0), onPrimaryContainer = Color(0xFF3B2B5C),
            secondary = Color(0xFF8371A6), background = Color(0xFFDED6EC),
            surface = Color(0xFFECE7F6), surfaceVariant = Color(0xFFCCC0E0),
            onSurface = Color(0xFF23193B), onBackground = Color(0xFF23193B),
            onSurfaceVariant = Color(0xFF524373),
            outline = Color(0xFF433267), outlineVariant = Color(0xFF9282B3)
        )
        9 -> if (dark) baseScheme.copy(
            primary = Color(0xFF91D9E5), onPrimary = Color(0xFF123A4A),
            primaryContainer = Color(0xFF245269), onPrimaryContainer = Color(0xFFD3F6FA),
            secondary = Color(0xFF9FBEC9), background = Color(0xFF0C242F),
            surface = Color(0xFF1B3946), surfaceVariant = Color(0xFF294C57),
            outline = Color(0xFF73C4D3), outlineVariant = Color(0xFF3A6775)
        ) else baseScheme.copy(
            primary = Color(0xFF176A7C), onPrimary = Color(0xFFF0FCFD),
            primaryContainer = Color(0xFFBEE0E5), onPrimaryContainer = Color(0xFF0E414E),
            secondary = Color(0xFF427D87), background = Color(0xFFC8E0E4),
            surface = Color(0xFFDCECEF), surfaceVariant = Color(0xFFB1D1D7),
            onSurface = Color(0xFF0D2830), onBackground = Color(0xFF0D2830),
            onSurfaceVariant = Color(0xFF305964),
            outline = Color(0xFF134857), outlineVariant = Color(0xFF6B97A2)
        )
        10 -> if (dark) baseScheme.copy(
            primary = Color(0xFFF4B8CE), onPrimary = Color(0xFF4B2437),
            primaryContainer = Color(0xFF694057), onPrimaryContainer = Color(0xFFFFE7F2),
            secondary = Color(0xFFCB9CAC), background = Color(0xFF2C1C29),
            surface = Color(0xFF422B3B), surfaceVariant = Color(0xFF583D4D),
            outline = Color(0xFFE09BB5), outlineVariant = Color(0xFF735166)
        ) else baseScheme.copy(
            primary = Color(0xFF964D68), onPrimary = Color(0xFFFFF3F7),
            primaryContainer = Color(0xFFECCCD9), onPrimaryContainer = Color(0xFF56253A),
            secondary = Color(0xFF9D647D), background = Color(0xFFEAD2DC),
            surface = Color(0xFFF4E4EB), surfaceVariant = Color(0xFFDCB9C8),
            onSurface = Color(0xFF2E1420), onBackground = Color(0xFF2E1420),
            onSurfaceVariant = Color(0xFF673B4F),
            outline = Color(0xFF5E2B3F), outlineVariant = Color(0xFFA5778B)
        )
        11 -> if (dark) baseScheme.copy(
            primary = Color(0xFFACDAB7), onPrimary = Color(0xFF173E2B),
            primaryContainer = Color(0xFF335845), onPrimaryContainer = Color(0xFFE5F8E6),
            secondary = Color(0xFFAAC4AF), background = Color(0xFF14241C),
            surface = Color(0xFF263D2F), surfaceVariant = Color(0xFF365443),
            outline = Color(0xFF87C296), outlineVariant = Color(0xFF496F59)
        ) else baseScheme.copy(
            primary = Color(0xFF3F614A), onPrimary = Color(0xFFF3FAF4),
            primaryContainer = Color(0xFFC5DAC9), onPrimaryContainer = Color(0xFF1D3B28),
            secondary = Color(0xFF627B62), background = Color(0xFFD0DEC9),
            surface = Color(0xFFE3ECE0), surfaceVariant = Color(0xFFBCCDB4),
            onSurface = Color(0xFF15291B), onBackground = Color(0xFF15291B),
            onSurfaceVariant = Color(0xFF3D5944),
            outline = Color(0xFF25422E), outlineVariant = Color(0xFF7A947C)
        )
        else -> baseScheme
    }

    val scheme = if (clampedPalette != 0) {
        paletteScheme
    } else {
        when (skin) {
            // World 1: Gildia Skrybów: Pergamin i Dąb (Light) / Nocne Sanktuarium Maga (Dark)
            AppUiSkin.PIXEL_GRIMOIRE -> baseScheme

            // World 2: Dębowa Tawerna 16-bit
            AppUiSkin.COZY_PIXEL_WOOD -> if (dark) baseScheme.copy(
                primary = Color(0xFFE9BA63),
                onPrimary = Color(0xFF2B1906),
                primaryContainer = Color(0xFF573B1A),
                onPrimaryContainer = Color(0xFFFFE9BE),
                secondary = Color(0xFFD59D55),
                onSecondary = Color(0xFF2E1B07),
                secondaryContainer = Color(0xFF452E18),
                onSecondaryContainer = Color(0xFFF7DFBF),
                tertiary = Color(0xFF8CC48A),
                onTertiary = Color(0xFF112912),
                tertiaryContainer = Color(0xFF254426),
                onTertiaryContainer = Color(0xFFD3F4D1),
                background = Color(0xFF1A110A),
                onBackground = Color(0xFFF6E7CE),
                surface = Color(0xFF271A10),
                onSurface = Color(0xFFF6E7CE),
                surfaceVariant = Color(0xFF372517),
                onSurfaceVariant = Color(0xFFCBB495),
                outline = Color(0xFFC9984D),
                outlineVariant = Color(0xFF563B24)
            ) else baseScheme.copy(
                primary = Color(0xFF7B461B),
                onPrimary = Color(0xFFFFF4E0),
                primaryContainer = Color(0xFFD9AE6E),
                onPrimaryContainer = Color(0xFF2F1705),
                secondary = Color(0xFF9C6924),
                onSecondary = Color(0xFFFFF4E0),
                secondaryContainer = Color(0xFFE5CFA4),
                onSecondaryContainer = Color(0xFF382307),
                tertiary = Color(0xFF416846),
                onTertiary = Color(0xFFFFF4E0),
                tertiaryContainer = Color(0xFFB9CEB5),
                onTertiaryContainer = Color(0xFF18311B),
                background = Color(0xFFD9BE96),
                onBackground = Color(0xFF241409),
                surface = Color(0xFFE9D7B8),
                onSurface = Color(0xFF241409),
                surfaceVariant = Color(0xFFC9AA7D),
                onSurfaceVariant = Color(0xFF5B3F28),
                outline = Color(0xFF4A2E17),
                outlineVariant = Color(0xFF9A7A55)
            )

            // World 3: Karmazynowy Grimuar
            AppUiSkin.RETRO_EINK_DITHER -> if (dark) baseScheme.copy(
                primary = Color(0xFFE2666B),
                onPrimary = Color(0xFF330A0E),
                primaryContainer = Color(0xFF5B232B),
                onPrimaryContainer = Color(0xFFFFDAD9),
                secondary = Color(0xFFE0B45A),
                onSecondary = Color(0xFF291B05),
                secondaryContainer = Color(0xFF4A371A),
                onSecondaryContainer = Color(0xFFFFE7B8),
                tertiary = Color(0xFFB993E0),
                onTertiary = Color(0xFF221336),
                tertiaryContainer = Color(0xFF3A2952),
                onTertiaryContainer = Color(0xFFEEDDFF),
                background = Color(0xFF191014),
                onBackground = Color(0xFFF5E6DE),
                surface = Color(0xFF26181E),
                onSurface = Color(0xFFF5E6DE),
                surfaceVariant = Color(0xFF38232C),
                onSurfaceVariant = Color(0xFFC8AFAF),
                outline = Color(0xFFC95A61),
                outlineVariant = Color(0xFF5A3944)
            ) else baseScheme.copy(
                primary = Color(0xFF8E242E),
                onPrimary = Color(0xFFFFF1ED),
                primaryContainer = Color(0xFFD99D99),
                onPrimaryContainer = Color(0xFF36080D),
                secondary = Color(0xFF7B5724),
                onSecondary = Color(0xFFFFF3E2),
                secondaryContainer = Color(0xFFE0C8A4),
                onSecondaryContainer = Color(0xFF312008),
                tertiary = Color(0xFF483354),
                onTertiary = Color(0xFFF9EFFC),
                tertiaryContainer = Color(0xFFCBB6D6),
                onTertiaryContainer = Color(0xFF22132B),
                background = Color(0xFFDCCAC0),
                onBackground = Color(0xFF241013),
                surface = Color(0xFFEBDFD6),
                onSurface = Color(0xFF241013),
                surfaceVariant = Color(0xFFCCAEA6),
                onSurfaceVariant = Color(0xFF5B363B),
                outline = Color(0xFF47181E),
                outlineVariant = Color(0xFF9C7674)
            )

            // World 4: Las Elfickich Kronik
            AppUiSkin.CLASSIC_EDITORIAL -> if (dark) baseScheme.copy(
                primary = Color(0xFF7AD29E),
                onPrimary = Color(0xFF0A2918),
                primaryContainer = Color(0xFF204C36),
                onPrimaryContainer = Color(0xFFD5FBE4),
                secondary = Color(0xFFE4C06D),
                onSecondary = Color(0xFF2A1D05),
                secondaryContainer = Color(0xFF473A1C),
                onSecondaryContainer = Color(0xFFFFEAB3),
                tertiary = Color(0xFF86C5DE),
                onTertiary = Color(0xFF0B2733),
                tertiaryContainer = Color(0xFF1E3E4C),
                onTertiaryContainer = Color(0xFFD3F2FF),
                background = Color(0xFF0E1B15),
                onBackground = Color(0xFFEAF2E3),
                surface = Color(0xFF172921),
                onSurface = Color(0xFFEAF2E3),
                surfaceVariant = Color(0xFF233B30),
                onSurfaceVariant = Color(0xFFA7BFA9),
                outline = Color(0xFF76B88D),
                outlineVariant = Color(0xFF375746)
            ) else baseScheme.copy(
                primary = Color(0xFF245D41),
                onPrimary = Color(0xFFF1FAEE),
                primaryContainer = Color(0xFF9EC5AC),
                onPrimaryContainer = Color(0xFF0A291A),
                secondary = Color(0xFF836126),
                onSecondary = Color(0xFFFFF5E0),
                secondaryContainer = Color(0xFFDFCEAA),
                onSecondaryContainer = Color(0xFF2E1E06),
                tertiary = Color(0xFF355C73),
                onTertiary = Color(0xFFEFF8FC),
                tertiaryContainer = Color(0xFFB4CFDC),
                onTertiaryContainer = Color(0xFF112A38),
                background = Color(0xFFCFD8C5),
                onBackground = Color(0xFF122117),
                surface = Color(0xFFE4EBD9),
                onSurface = Color(0xFF122117),
                surfaceVariant = Color(0xFFB8C7AC),
                onSurfaceVariant = Color(0xFF38503E),
                outline = Color(0xFF213C2B),
                outlineVariant = Color(0xFF7B917C)
            )
        }
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(0.dp),
        small = RoundedCornerShape(0.dp),
        medium = RoundedCornerShape(0.dp),
        large = RoundedCornerShape(0.dp),
        extraLarge = RoundedCornerShape(0.dp)
    )

    val typography = Typography(
        displayLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 42.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold),
        displayMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold),
        displaySmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
        headlineLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
        headlineMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold),
        headlineSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
        bodySmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
        labelLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.5.sp, fontWeight = FontWeight.Bold),
        labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.4.sp, fontWeight = FontWeight.Bold),
        labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.4.sp, fontWeight = FontWeight.Bold)
    )

    CompositionLocalProvider(
        LocalUiPalette provides clampedPalette,
        LocalUiSkin provides skin
    ) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = shapes,
            typography = typography,
            content = content
        )
    }
}
