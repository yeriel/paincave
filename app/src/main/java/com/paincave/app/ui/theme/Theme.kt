package com.paincave.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.paincave.app.domain.model.ZoneType

val StravaOrange = Color(0xFFFC5200)
val StravaOrangeDark = Color(0xFFE04800)
val EmeraldGreen = Color(0xFF10B981)
val AmberGold = Color(0xFFF59E0B)
val CrimsonRed = Color(0xFFEF4444)
val SkyBlue = Color(0xFF3B82F6)
val VioletPeak = Color(0xFFA855F7)

data class PainCavePalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceInput: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val positive: Color,
    val positiveSoft: Color,
    val warning: Color,
    val danger: Color
)

val DarkPalette = PainCavePalette(
    isDark = true,
    background = Color(0xFF121212),
    surface = Color(0xFF1E1E1E),
    surfaceElevated = Color(0xFF252525),
    surfaceInput = Color(0xFF171717),
    border = Color(0xFF2F2F33),
    textPrimary = Color(0xFFF4F4F5),
    textSecondary = Color(0xFFA1A1AA),
    textMuted = Color(0xFF71717A),
    accent = StravaOrange,
    accentSoft = Color(0x29FC5200),
    positive = EmeraldGreen,
    positiveSoft = Color(0x2410B981),
    warning = AmberGold,
    danger = CrimsonRed
)

val LightPalette = PainCavePalette(
    isDark = false,
    background = Color(0xFFF6F6F8),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF3F4F6),
    surfaceInput = Color(0xFFECEEF2),
    border = Color(0xFFE5E7EB),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF4B5563),
    textMuted = Color(0xFF9CA3AF),
    accent = StravaOrange,
    accentSoft = Color(0xFFFFF1EB),
    positive = Color(0xFF059669),
    positiveSoft = Color(0xFFECFDF5),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626)
)

val LocalPainCavePalette = staticCompositionLocalOf { DarkPalette }

val PainCaveTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Black, fontSize = 48.sp, fontFamily = FontFamily.Monospace),
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 0.6.sp)
)

fun ZoneType.composeColor(): Color = Color(colorHex)

@Composable
fun PainCaveTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = StravaOrange,
            onPrimary = Color.White,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = StravaOrange,
            onPrimary = Color.White,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    }

    CompositionLocalProvider(LocalPainCavePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PainCaveTypography,
            content = content
        )
    }
}
