package com.freethisapp.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One accent on quiet neutrals. Everything else is greys. */
object Palette {
    val Accent = Color(0xFF5B4CF0)
    val AccentDark = Color(0xFF9C92FF)
    val Positive = Color(0xFF1F9D55)
    val PositiveDark = Color(0xFF4CC38A)
    val Negative = Color(0xFFE5484D)
    val NegativeDark = Color(0xFFFF6B70)
}

@Immutable
data class ExtraColors(
    val positive: Color,
    val negative: Color,
    val subtle: Color, // hairlines and quiet fills
    val muted: Color, // secondary text
)

val LocalExtraColors = staticCompositionLocalOf {
    ExtraColors(Palette.Positive, Palette.Negative, Color(0xFFEDEDF0), Color(0xFF6B6B76))
}

private val Light = lightColorScheme(
    primary = Palette.Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECEAFF),
    onPrimaryContainer = Color(0xFF1E1665),
    secondaryContainer = Color(0xFFF0F0F3),
    onSecondaryContainer = Color(0xFF16161A),
    background = Color(0xFFF7F7F9),
    onBackground = Color(0xFF16161A),
    surface = Color(0xFFF7F7F9),
    onSurface = Color(0xFF16161A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF0F0F3),
    surfaceContainerHighest = Color(0xFFE8E8EC),
    surfaceVariant = Color(0xFFF0F0F3),
    onSurfaceVariant = Color(0xFF6B6B76),
    outline = Color(0xFFD9D9DF),
    outlineVariant = Color(0xFFEDEDF0),
    error = Palette.Negative,
)

private val Dark = darkColorScheme(
    primary = Palette.AccentDark,
    onPrimary = Color(0xFF140E4A),
    primaryContainer = Color(0xFF2A2366),
    onPrimaryContainer = Color(0xFFE4E0FF),
    secondaryContainer = Color(0xFF232328),
    onSecondaryContainer = Color(0xFFEDEDF0),
    background = Color(0xFF0E0E11),
    onBackground = Color(0xFFEDEDF0),
    surface = Color(0xFF0E0E11),
    onSurface = Color(0xFFEDEDF0),
    surfaceContainerLowest = Color(0xFF17171B),
    surfaceContainerLow = Color(0xFF17171B),
    surfaceContainer = Color(0xFF17171B),
    surfaceContainerHigh = Color(0xFF1F1F24),
    surfaceContainerHighest = Color(0xFF28282E),
    surfaceVariant = Color(0xFF1F1F24),
    onSurfaceVariant = Color(0xFF9B9BA6),
    outline = Color(0xFF34343B),
    outlineVariant = Color(0xFF24242A),
    error = Palette.NegativeDark,
)

private val base = Typography()
private val AppTypography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Medium),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Numbers line up in lists and animate without jitter. */
val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun FreeTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val extra = if (dark) {
        ExtraColors(Palette.PositiveDark, Palette.NegativeDark, Color(0xFF24242A), Color(0xFF9B9BA6))
    } else {
        ExtraColors(Palette.Positive, Palette.Negative, Color(0xFFEDEDF0), Color(0xFF6B6B76))
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalExtraColors provides extra) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

object FreeThemeExtras {
    val colors: ExtraColors
        @Composable get() = LocalExtraColors.current
}
