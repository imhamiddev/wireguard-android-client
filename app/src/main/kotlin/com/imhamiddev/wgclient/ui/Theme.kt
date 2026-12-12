package com.imhamiddev.wgclient.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.imhamiddev.wgclient.R

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B8F6C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F5E6),
    onPrimaryContainer = Color(0xFF00382A),
    secondary = Color(0xFF3B6EF5),
    onSecondary = Color.White,
    tertiary = Color(0xFF3B6EF5),
    background = Color(0xFFF4F8F7),
    onBackground = Color(0xFF0F1C19),
    surface = Color(0xFFF4F8F7),
    onSurface = Color(0xFF0F1C19),
    surfaceVariant = Color(0xFFE2ECE9),
    onSurfaceVariant = Color(0xFF455854),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEAF2F0),
    outline = Color(0xFFB4C5C1),
    outlineVariant = Color(0xFFD5E1DE),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3DDBB0),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF0A4B3B),
    onPrimaryContainer = Color(0xFFC8F5E6),
    secondary = Color(0xFF7DA2FF),
    onSecondary = Color(0xFF0B2260),
    tertiary = Color(0xFF7DA2FF),
    background = Color(0xFF0C1211),
    onBackground = Color(0xFFE1EBE8),
    surface = Color(0xFF0C1211),
    onSurface = Color(0xFFE1EBE8),
    surfaceVariant = Color(0xFF1F2B29),
    onSurfaceVariant = Color(0xFF9DB1AC),
    surfaceContainerLow = Color(0xFF121A19),
    surfaceContainer = Color(0xFF151E1D),
    surfaceContainerHigh = Color(0xFF1C2827),
    outline = Color(0xFF3A4D49),
    outlineVariant = Color(0xFF2A3836),
    error = Color(0xFFFF8A80),
)

private fun Typography.withFont(f: FontFamily) = copy(
    displayLarge = displayLarge.copy(fontFamily = f),
    displayMedium = displayMedium.copy(fontFamily = f),
    displaySmall = displaySmall.copy(fontFamily = f),
    headlineLarge = headlineLarge.copy(fontFamily = f),
    headlineMedium = headlineMedium.copy(fontFamily = f),
    headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f),
    titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f),
    labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f),
)

@Composable
fun WgTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = Typography().withFont(Vazirmatn),
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(26.dp),
            extraLarge = RoundedCornerShape(32.dp),
        ),
        content = content,
    )
}
