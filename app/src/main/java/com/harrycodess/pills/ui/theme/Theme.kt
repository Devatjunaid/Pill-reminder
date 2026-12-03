package com.harrycodess.pills.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.harrycodess.pills.R

val JakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_400, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_500, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_600, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_700, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_800, FontWeight.ExtraBold),
)

// Cards use surfaceContainerLowest: white on the light sage background, lifted grey in dark.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6F5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3F1EC),
    onPrimaryContainer = Color(0xFF14503F),
    secondary = Color(0xFF16231D),
    onSecondary = Color.White,
    tertiary = Color(0xFFB4581A),
    tertiaryContainer = Color(0xFFFCEBD9),
    onTertiaryContainer = Color(0xFF6E3410),
    background = Color(0xFFF4F6F3),
    onBackground = Color(0xFF16231D),
    surface = Color(0xFFF4F6F3),
    onSurface = Color(0xFF16231D),
    onSurfaceVariant = Color(0xFF5B6B63),
    surfaceVariant = Color(0xFFE6ECE8),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FBFA),
    surfaceContainer = Color(0xFFEDF1EE),
    surfaceContainerHigh = Color(0xFFE6ECE8),
    surfaceContainerHighest = Color(0xFFDCE3DE),
    outline = Color(0xFF9AA8A0),
    outlineVariant = Color(0xFFDCE3DE),
    inverseSurface = Color(0xFF16231D),
    inverseOnSurface = Color.White,
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FCFB5),
    onPrimary = Color(0xFF003829),
    primaryContainer = Color(0xFF1E4A3E),
    onPrimaryContainer = Color(0xFFBDEBDB),
    secondary = Color(0xFFE1E8E3),
    onSecondary = Color(0xFF16231D),
    tertiary = Color(0xFFFFB781),
    tertiaryContainer = Color(0xFF4A2A12),
    onTertiaryContainer = Color(0xFFFFDCC3),
    background = Color(0xFF101512),
    onBackground = Color(0xFFE1E8E3),
    surface = Color(0xFF101512),
    onSurface = Color(0xFFE1E8E3),
    onSurfaceVariant = Color(0xFFA9B6AF),
    surfaceVariant = Color(0xFF26302B),
    surfaceContainerLowest = Color(0xFF1A211D),
    surfaceContainerLow = Color(0xFF161C19),
    surfaceContainer = Color(0xFF202824),
    surfaceContainerHigh = Color(0xFF26302B),
    surfaceContainerHighest = Color(0xFF2C3631),
    outline = Color(0xFF6E7C75),
    outlineVariant = Color(0xFF2C3631),
    inverseSurface = Color(0xFFE1E8E3),
    inverseOnSurface = Color(0xFF16231D),
    error = Color(0xFFF2B8B5),
)

/** Colour of each pill badge; a medication stores an index into this list. */
val PillColors = listOf(
    Color(0xFF1F8A6B),
    Color(0xFF2D7FB8),
    Color(0xFFE0A21B),
    Color(0xFFD9762B),
    Color(0xFF8A5CC2),
    Color(0xFFC2477A),
    Color(0xFF5F6E7A),
)

fun pillColor(index: Int): Color = PillColors[Math.floorMod(index, PillColors.size)]

private fun style(size: Int, weight: FontWeight, line: Int, spacing: Float = 0f) = TextStyle(
    fontFamily = JakartaSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
)

private val AppTypography = Typography(
    displaySmall = style(32, FontWeight.ExtraBold, 40, -0.5f),
    headlineMedium = style(26, FontWeight.ExtraBold, 32, -0.4f),
    headlineSmall = style(22, FontWeight.ExtraBold, 28, -0.2f),
    titleLarge = style(20, FontWeight.ExtraBold, 26),
    titleMedium = style(16, FontWeight.Bold, 22),
    titleSmall = style(15, FontWeight.Bold, 20),
    bodyLarge = style(16, FontWeight.Normal, 24),
    bodyMedium = style(14, FontWeight.Normal, 20),
    bodySmall = style(13, FontWeight.Normal, 18),
    labelLarge = style(14, FontWeight.Bold, 20),
    labelMedium = style(13, FontWeight.SemiBold, 18),
    labelSmall = style(11, FontWeight.SemiBold, 16, 0.2f),
)

@Composable
fun PillsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
