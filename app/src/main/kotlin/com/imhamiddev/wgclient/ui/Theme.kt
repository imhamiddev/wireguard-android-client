package com.imhamiddev.wgclient.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.imhamiddev.wgclient.R

/** Brand palette: violet, lime, cool grey and ink. */
object WgColors {
    val Purple = Color(0xFF634CF3)
    val PurpleSoft = Color(0xFF8E7CFF)
    val Lime = Color(0xFFBDFF78)
    val Gray = Color(0xFFD1D5DB)
    val Ink = Color(0xFF1E1E1E)
    val Amber = Color(0xFFFFB547)
}

/** Latin UI font (geometric sans, closest free match to Gilroy). */
val Poppins = FontFamily(
    Font(R.font.poppins_light, FontWeight.Light),
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

/** Persian UI font. */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private val DarkColors = darkColorScheme(
    primary = WgColors.Purple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B2278),
    onPrimaryContainer = Color(0xFFE1DCFF),
    secondary = WgColors.Gray,
    onSecondary = WgColors.Ink,
    secondaryContainer = Color(0xFF232A35),
    onSecondaryContainer = WgColors.Gray,
    tertiary = WgColors.Lime,
    onTertiary = WgColors.Ink,
    tertiaryContainer = Color(0xFF263A12),
    onTertiaryContainer = WgColors.Lime,
    background = Color(0xFF0C0F14),
    onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF0C0F14),
    onSurface = Color(0xFFF2F4F8),
    surfaceVariant = Color(0xFF1B212A),
    onSurfaceVariant = Color(0xFF8A93A3),
    surfaceContainerLowest = Color(0xFF080A0E),
    surfaceContainerLow = Color(0xFF11151B),
    surfaceContainer = Color(0xFF151A21),
    surfaceContainerHigh = Color(0xFF1B212A),
    surfaceContainerHighest = Color(0xFF232A35),
    outline = Color(0xFF2E3541),
    outlineVariant = Color(0xFF1F2530),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0A0A),
)

private val LightColors = lightColorScheme(
    primary = WgColors.Purple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E0FF),
    onPrimaryContainer = Color(0xFF1B1163),
    secondary = Color(0xFF5B6272),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E3EE),
    onSecondaryContainer = WgColors.Ink,
    tertiary = Color(0xFF4F8A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9FFB0),
    onTertiaryContainer = Color(0xFF1C3300),
    background = Color(0xFFF3F4F9),
    onBackground = WgColors.Ink,
    surface = Color(0xFFF3F4F9),
    onSurface = WgColors.Ink,
    surfaceVariant = Color(0xFFE6E8F0),
    onSurfaceVariant = Color(0xFF5B6272),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFAFD),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDEFF6),
    surfaceContainerHighest = Color(0xFFE0E3EE),
    outline = Color(0xFFC3C8D4),
    outlineVariant = Color(0xFFE1E4EC),
    error = Color(0xFFD93636),
    onError = Color.White,
)

private fun wgTypography(f: FontFamily): Typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
        displayMedium = displayMedium.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
        displaySmall = displaySmall.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
        headlineLarge = headlineLarge.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
        headlineMedium = headlineMedium.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = f, fontWeight = FontWeight.Medium),
        titleSmall = titleSmall.copy(fontFamily = f, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(fontFamily = f),
        bodyMedium = bodyMedium.copy(fontFamily = f),
        bodySmall = bodySmall.copy(fontFamily = f),
        labelLarge = labelLarge.copy(fontFamily = f, fontWeight = FontWeight.Medium),
        labelMedium = labelMedium.copy(fontFamily = f, fontWeight = FontWeight.Medium),
        labelSmall = labelSmall.copy(fontFamily = f, fontWeight = FontWeight.Medium),
    )
}

@Composable
fun WgTheme(content: @Composable () -> Unit) {
    val isFa = LocalConfiguration.current.locales[0].language == "fa"
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = wgTypography(if (isFa) Vazirmatn else Poppins),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(26.dp),
            extraLarge = RoundedCornerShape(34.dp),
        ),
        content = content,
    )
}
